package io.horizontalsystems.bankwallet

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cash.z.ecc.android.sdk.Synchronizer
import cash.z.ecc.android.sdk.WalletInitMode
import cash.z.ecc.android.sdk.internal.jni.RustBackend
import cash.z.ecc.android.sdk.model.AccountImportSetup
import cash.z.ecc.android.sdk.model.AccountPurpose
import cash.z.ecc.android.sdk.model.BlockHeight
import cash.z.ecc.android.sdk.model.TransactionState
import cash.z.ecc.android.sdk.model.UnifiedFullViewingKey
import cash.z.ecc.android.sdk.model.ZcashNetwork
import cash.z.ecc.android.sdk.tool.DerivationTool
import co.electriccoin.lightwallet.client.model.LightWalletEndpoint
import com.google.gson.Gson
import io.horizontalsystems.walletkit.modules.mandate.MandateTestnetRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

/** Fresh view-only scan: signed terms and a candidate TXID are inputs, app payment status is not. */
@RunWith(AndroidJUnit4::class)
class MandateIndependentSettlementTest {
    @Test
    fun verifyFromViewingKeyAndChain() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("mandateIndependentVerify") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val folder = context.noBackupFilesDir
        val session = args.getString("mandateFundedSession")
            ?: folder.listFiles()?.mapNotNull { file ->
                file.name.removeSuffix("-recipient.ufvk").takeIf {
                    file.name.endsWith("-recipient.ufvk") && File(folder, "$it-approved.json").isFile
                }
            }?.singleOrNull() ?: error("Exactly one provisioned viewing session is required")
        require(Regex("mandate_funded_[a-f0-9]{16}").matches(session))
        val document = File(folder, "$session-approved.json").readText()
        val policy = File(folder, "$session-policy.txt").readText()
        val ufvk = File(folder, "$session-recipient.ufvk").readText().trim()
        val candidateTxId = args.getString("mandateExpectedTxid")
            ?: Gson().fromJson(File(folder, "$session-execution.json").readText(), Map::class.java)["txId"] as? String
            ?: error("Candidate TXID required")
        require(Regex("[0-9a-f]{64}").matches(candidateTxId))
        val birthdayHeight = args.getString("mandateBirthday")?.toLongOrNull() ?: 4_765_900L
        require(birthdayHeight >= 4_726_000)
        val request = MandateTestnetRequest.verify(document, policy, Instant.now())
        val network = ZcashNetwork.Testnet
        RustBackend.loadLibrary()
        val derived = DerivationTool.getInstance().deriveUnifiedAddress(ufvk, network)
        assertEquals(request.recipient, RustBackend.orchardOnlyUnifiedAddress(derived))
        val alias = "mandate_view_verify_" + UUID.randomUUID().toString().replace("-", "").take(16)
        val birthday = BlockHeight.new(birthdayHeight)
        val endpoint = LightWalletEndpoint("testnet.fastz.cash", 443, true)
        try {
            val wallet = withTimeout(90_000) {
                Synchronizer.new(alias = alias, birthday = birthday, context = context,
                    lightWalletEndpoint = endpoint, setup = null,
                    walletInitMode = WalletInitMode.NewWallet, zcashNetwork = network,
                    isTorEnabled = false, isExchangeRateEnabled = false)
            }
            wallet.use {
                assertEquals(network, wallet.network)
                val account = wallet.importAccountByUfvk(AccountImportSetup(
                    "Mandate independent viewer", null, AccountPurpose.ViewOnly,
                    UnifiedFullViewingKey(ufvk), birthday))
                assertEquals(ufvk, account.ufvk)
                val incoming = withTimeout(300_000) {
                    wallet.allTransactions.first { transactions ->
                        transactions.any {
                            it.txId.txIdString().equals(candidateTxId, true) &&
                                !it.isSentTransaction && it.transactionState == TransactionState.Confirmed
                        }
                    }.single { it.txId.txIdString().equals(candidateTxId, true) }
                }
                val height = checkNotNull(incoming.minedHeight).value
                assertEquals(request.amountZatoshi, incoming.netValue.value)
                val memo = withTimeout(90_000) { wallet.getMemos(incoming).first { it == request.memo } }
                assertEquals(request.memo, memo)
                val tip = withTimeout(90_000) {
                    wallet.networkHeight.first { it != null && it.value >= height + 2 }!!
                }.value
                // The SDK exposes recipients only for outgoing transactions. A recipient
                // viewing key proves the receiving account, not the exact output address.
                val exactOutput = false
                val memoHash = MessageDigest.getInstance("SHA-256").digest(memo.encodeToByteArray())
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                val report = linkedMapOf<String, Any>(
                    "schema" to 1,
                    "mandateId" to request.id,
                    "policyId" to request.committee,
                    "network" to "testnet",
                    "approvedDigest" to request.approvedDigest,
                    "commitment" to request.commitment,
                    "txId" to candidateTxId,
                    "confirmedHeight" to height,
                    "observedTip" to tip,
                    "verificationScope" to "fresh-recipient-ufvk-scan",
                    "disclosedPaymentEvidence" to mapOf(
                        "amountZatoshi" to incoming.netValue.value,
                        "recipientAccountAddress" to derived,
                        "memoSha256" to memoHash,
                    ),
                    "checks" to mapOf(
                        "committeeAuthorization" to "verified",
                        "mandateCommitment" to "verified",
                        "transactionConfirmation" to "verified",
                        "paymentAmount" to "verified",
                        "recoveredMemo" to "verified",
                        "recipientAccount" to "verified",
                        "exactOutputAddress" to if (exactOutput) "verified" else "insufficient-evidence",
                        "settlementCorrespondence" to if (exactOutput) "verified" else "partial",
                    ),
                )
                File(folder, "$session-independent-verification.json").writeText(Gson().toJson(report))
                Log.i("MandateIndependent", "TX=$candidateTxId HEIGHT=$height TIP=$tip AMOUNT=${incoming.netValue.value} MEMO=verified ACCOUNT=verified EXACT_OUTPUT=${if (exactOutput) "verified" else "insufficient"}")
                assertTrue(tip >= height + 2)
            }
        } finally {
            Synchronizer.erase(context, network, alias)
        }
        Unit
    }
}
