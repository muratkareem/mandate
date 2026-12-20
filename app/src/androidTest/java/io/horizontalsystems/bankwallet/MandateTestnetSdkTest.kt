package io.horizontalsystems.bankwallet

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cash.z.ecc.android.sdk.Synchronizer
import cash.z.ecc.android.sdk.WalletInitMode
import cash.z.ecc.android.sdk.internal.jni.RustBackend
import cash.z.ecc.android.sdk.model.AccountCreateSetup
import cash.z.ecc.android.sdk.model.BlockHeight
import cash.z.ecc.android.sdk.model.FirstClassByteArray
import cash.z.ecc.android.sdk.model.Proposal
import cash.z.ecc.android.sdk.model.ZcashNetwork
import cash.z.ecc.android.sdk.model.Zatoshi
import cash.z.ecc.android.sdk.model.Zip32AccountIndex
import cash.z.ecc.android.sdk.model.TransactionState
import cash.z.ecc.android.sdk.model.TransactionSubmitResult
import cash.z.ecc.android.sdk.tool.DerivationTool
import co.electriccoin.lightwallet.client.model.LightWalletEndpoint
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.modules.mandate.MandateTestnetRequest
import io.horizontalsystems.walletkit.modules.mandate.MandateSdkProposal
import io.horizontalsystems.walletkit.modules.mandate.MandateExecutionLedger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.SecureRandom
import java.security.MessageDigest
import java.time.Instant
import java.util.Base64
import java.io.File
import java.util.UUID

/** Opt-in live Testnet check. Uses a disposable SDK alias, never the application's wallets. */
@RunWith(AndroidJUnit4::class)
class MandateTestnetSdkTest {
    @Test
    fun isolatedTestnetWalletHasShieldedReceiverAndNetworkHeight() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("mandateTestnet") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val network = ZcashNetwork.Testnet
        val alias = "mandate_testnet_" + UUID.randomUUID().toString().replace("-", "").take(16)
        val seed = ByteArray(32).also(SecureRandom()::nextBytes)
        try {
            val endpoint = LightWalletEndpoint("testnet.fastz.cash", 443, true)
            val birthday = BlockHeight.ofLatestCheckpoint(context, network)
            val wallet = withTimeout(90_000) {
                Synchronizer.new(
                    alias = alias, birthday = birthday, context = context, lightWalletEndpoint = endpoint,
                    setup = AccountCreateSetup("Mandate isolated testnet", null, FirstClassByteArray(seed)),
                    walletInitMode = WalletInitMode.NewWallet, zcashNetwork = network,
                    isTorEnabled = false, isExchangeRateEnabled = false,
                )
            }
            wallet.use {
                assertEquals(network, wallet.network)
                val account = withTimeout(90_000) { wallet.accountsFlow.filterNotNull().first { it.isNotEmpty() }.first() }
                val address = wallet.getUnifiedAddress(account)
                assertTrue(address.startsWith("utest1"))
                RustBackend.loadLibrary()
                val shielded = RustBackend.orchardOnlyUnifiedAddress(address)
                assertNotNull(shielded)
                assertTrue(checkNotNull(shielded).startsWith("utest1"))
                val height = withTimeout(90_000) { wallet.networkHeight.filterNotNull().first { it.value >= 4_726_000 } }
                Log.i("MandateTestnet", "Verified SDK Testnet network, live height ${height.value}, Orchard receiver")
            }
        } finally {
            seed.fill(0)
            Synchronizer.erase(context, network, alias)
        }
        Unit
    }

    /**
     * Manual funded experiment. A host operator provisions one public Testnet faucet claim
     * and supplies independently signed payment terms to the private test directory.
     * Submission is a separate explicit opt-in and only uses this isolated Testnet wallet.
     */
    @Test
    fun fundedUnsignedTestnetProposal() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("mandateFundedTestnet") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val network = ZcashNetwork.Testnet
        val folder = context.noBackupFilesDir
        val existingSession = InstrumentationRegistry.getArguments().getString("mandateFundedSession")
            ?: folder.listFiles()?.mapNotNull { file ->
                file.name.removeSuffix("-approved.json").takeIf {
                    file.name.endsWith("-approved.json") &&
                        File(folder, "$it-policy.txt").isFile &&
                        File(folder, "$it-sender.key").isFile
                }
            }?.singleOrNull()
        val alias = existingSession ?: "mandate_funded_" + UUID.randomUUID().toString().replace("-", "").take(16)
        require(Regex("mandate_funded_[a-f0-9]{16}").matches(alias))
        fun seed(name: String): ByteArray = if (existingSession != null) {
            Base64.getDecoder().decode(App.encryptionManager.decrypt(File(folder, "$alias-$name.key").readText()))
                .also { require(it.size == 32) }
        } else ByteArray(32).also(SecureRandom()::nextBytes)
        val senderSeed = seed("sender")
        val recipientSeed = seed("recipient")
        val documentFile = File(folder, "$alias-approved.json")
        val policyFile = File(folder, "$alias-policy.txt")
        try {
            val endpoint = LightWalletEndpoint("testnet.fastz.cash", 443, true)
            val birthday = BlockHeight.ofLatestCheckpoint(context, network)
            val wallet = withTimeout(90_000) {
                Synchronizer.new(alias = alias, birthday = birthday, context = context,
                    lightWalletEndpoint = endpoint,
                    setup = AccountCreateSetup("Mandate funded testnet", null, FirstClassByteArray(senderSeed)),
                    walletInitMode = if (existingSession == null) WalletInitMode.NewWallet else WalletInitMode.ExistingWallet,
                    zcashNetwork = network,
                    isTorEnabled = false, isExchangeRateEnabled = false)
            }
            wallet.use {
                assertEquals(network, wallet.network)
                val account = withTimeout(90_000) { wallet.accountsFlow.filterNotNull().first { it.isNotEmpty() }.first() }
                RustBackend.loadLibrary()
                val fundingAddress = checkNotNull(RustBackend.orchardOnlyUnifiedAddress(wallet.getUnifiedAddress(account)))
                val recipientAddress = checkNotNull(RustBackend.orchardOnlyUnifiedAddress(
                    DerivationTool.getInstance().deriveUnifiedAddress(recipientSeed, network, Zip32AccountIndex.new(0))
                ))
                assertTrue(fundingAddress.startsWith("utest1") && recipientAddress.startsWith("utest1"))
                // Preserve disposable Testnet keys for recovery of faucet funds. They are
                // encrypted in this test device's no-backup directory and never logged.
                if (existingSession == null) {
                    File(folder, "$alias-sender.key").writeText(App.encryptionManager.encrypt(Base64.getEncoder().encodeToString(senderSeed)))
                    File(folder, "$alias-recipient.key").writeText(App.encryptionManager.encrypt(Base64.getEncoder().encodeToString(recipientSeed)))
                }
                if (InstrumentationRegistry.getArguments().getString("mandateExportTestnetViewingKey") == "true") {
                    val viewingKey = checkNotNull(account.ufvk)
                    check(viewingKey.startsWith("uviewtest1"))
                    File(folder, "$alias-sender.ufvk").writeText(viewingKey)
                }
                Log.i("MandateTestnet", "SESSION=$alias FUNDING=$fundingAddress RECIPIENT=$recipientAddress")
                withTimeout(300_000) {
                    while (!documentFile.isFile || !policyFile.isFile) delay(500)
                }
                val trustedPolicy = policyFile.readText()
                val document = documentFile.readText()
                val approved = MandateTestnetRequest.verify(document, trustedPolicy, Instant.now())
                assertEquals(recipientAddress, approved.recipient)
                assertTrue(approved.amountZatoshi in 1..10_000_000)
                val fresh = MandateTestnetRequest.verify(document, trustedPolicy, Instant.now())
                assertEquals(approved.approvedDigest, fresh.approvedDigest)
                val submit = InstrumentationRegistry.getArguments().getString("mandateSubmitTestnet") == "true"
                val ledger = if (submit) MandateExecutionLedger(context, alias, App.userManager.currentUserLevelFlow.value) else null
                var record = ledger?.snapshot()
                var proposal: Proposal? = null
                var evidence: MandateSdkProposal? = null
                if (record == null) {
                    withTimeout(1_200_000) {
                        wallet.walletBalances.filterNotNull().first { accounts ->
                            accounts.values.any {
                                it.orchard.available.value + it.ironwood.available.value >= fresh.amountZatoshi + 20_000
                            }
                        }
                    }
                    val created = wallet.proposeTransfer(account, fresh.recipient, Zatoshi(fresh.amountZatoshi), fresh.memo)
                    assertEquals(fresh.amountZatoshi, created.totalPaymentAmount().value)
                    val digest = MessageDigest.getInstance("SHA-256").digest(created.toByteArray())
                        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                    proposal = created
                    evidence = MandateSdkProposal(created.totalPaymentAmount().value,
                        created.totalFeeRequired().value, created.transactionCount(), digest)
                    File(folder, "$alias-preparation.json").writeText(fresh.preparationReceipt(evidence))
                    Log.i("MandateTestnet", "UNSIGNED terms=${fresh.approvedDigest} amount=${fresh.amountZatoshi} fee=${created.totalFeeRequired().value} transactions=${created.transactionCount()} proposal=$digest")
                }
                if (submit) {
                    val executionLedger = checkNotNull(ledger)
                    val recipientAlias = "$alias-recipient"
                    val recipientWallet = withTimeout(90_000) {
                        Synchronizer.new(alias = recipientAlias, birthday = birthday, context = context,
                            lightWalletEndpoint = endpoint,
                            setup = AccountCreateSetup("Mandate recipient testnet", null, FirstClassByteArray(recipientSeed)),
                            walletInitMode = if (record == null) WalletInitMode.NewWallet else WalletInitMode.ExistingWallet,
                            zcashNetwork = network, isTorEnabled = false, isExchangeRateEnabled = false)
                    }
                    recipientWallet.use { receiver ->
                        assertEquals(network, receiver.network)
                        val recipientAccount = withTimeout(90_000) {
                            receiver.accountsFlow.filterNotNull().first { it.isNotEmpty() }.single()
                        }
                        if (InstrumentationRegistry.getArguments().getString("mandateExportTestnetViewingKey") == "true") {
                            val viewingKey = checkNotNull(recipientAccount.ufvk)
                            check(viewingKey.startsWith("uviewtest1"))
                            File(folder, "$alias-recipient.ufvk").writeText(viewingKey)
                        }
                        if (record == null) {
                            // This durable write happens before any call that could broadcast.
                            val reconfirmed = MandateTestnetRequest.verify(documentFile.readText(), policyFile.readText(), Instant.now())
                            assertEquals(fresh.approvedDigest, reconfirmed.approvedDigest)
                            check(checkNotNull(proposal).transactionCount() == 1) { "A multi-transaction proposal needs a separate recovery path" }
                            record = executionLedger.reserve(reconfirmed, checkNotNull(evidence))
                            val spendingKey = DerivationTool.getInstance().deriveUnifiedSpendingKey(
                                senderSeed, network, Zip32AccountIndex.new(0))
                            val results = wallet.createProposedTransactions(checkNotNull(proposal), spendingKey).toList()
                            val success = results.singleOrNull() as? TransactionSubmitResult.Success
                                ?: error("Submission uncertain: reserved record blocks replay; inspect SDK transaction history")
                            record = executionLedger.submitted(fresh.approvedDigest, success.txIdString().lowercase())
                            Log.i("MandateTestnet", "SUBMITTED tx=${record.txId} terms=${record.approvedDigest}")
                        }
                        check(record.approvedDigest == fresh.approvedDigest && record.recipient == fresh.recipient &&
                            record.amountZatoshi == fresh.amountZatoshi)
                        if (record.txId == null) {
                            // A killed process may lose the SDK result after broadcast. Search the
                            // unique signed memo before deciding whether the reservation can advance.
                            val recoveredId = withTimeoutOrNull(120_000) {
                                wallet.getTransactionsByMemoSubstring(fresh.memo)
                                    .first { it.isNotEmpty() }.singleOrNull()?.txIdString()?.lowercase()
                            } ?: error("Submission uncertain: reservation remains locked")
                            val recovered = withTimeout(90_000) {
                                wallet.allTransactions.first { transactions ->
                                    transactions.any { it.txId.txIdString().equals(recoveredId, true) && it.isSentTransaction }
                                }.single { it.txId.txIdString().equals(recoveredId, true) }
                            }
                            check(recovered.isSentTransaction)
                            record = executionLedger.submitted(fresh.approvedDigest, recoveredId)
                        }
                        val txId = record.txId ?: error("Submission uncertain: reservation remains locked")
                        val incoming = withTimeout(900_000) {
                            receiver.allTransactions.first { transactions ->
                                transactions.any { it.txId.txIdString().equals(txId, true) &&
                                    !it.isSentTransaction && it.transactionState == TransactionState.Confirmed &&
                                    it.netValue.value == fresh.amountZatoshi }
                            }.single { it.txId.txIdString().equals(txId, true) }
                        }
                        val memo = withTimeout(90_000) { receiver.getMemos(incoming).first { it == fresh.memo } }
                        assertEquals(fresh.memo, memo)
                        val outgoing = withTimeout(90_000) {
                            wallet.allTransactions.first { transactions ->
                                transactions.any { it.txId.txIdString().equals(txId, true) &&
                                    it.isSentTransaction && it.transactionState == TransactionState.Confirmed }
                            }.single { it.txId.txIdString().equals(txId, true) }
                        }
                        assertTrue(outgoing.isSentTransaction)
                        val height = checkNotNull(incoming.minedHeight).value
                        val confirmed = if (record.status == "confirmed") record else executionLedger.confirmed(fresh.approvedDigest, txId, height)
                        File(folder, "$alias-execution.json").writeText(com.google.gson.Gson().toJson(confirmed))
                        Log.i("MandateTestnet", "CONFIRMED tx=$txId height=$height recipientAmount=${incoming.netValue.value} memoMatched=true")
                        try {
                            executionLedger.reserve(fresh, evidence ?: MandateSdkProposal(
                                record.amountZatoshi, record.feeZatoshi, 1, record.proposalDigest))
                            error("Replay was permitted")
                        } catch (expected: IllegalStateException) {
                            assertTrue(expected.message?.contains("already reserved") == true)
                        }
                        Log.i("MandateTestnet", "REPLAY_BLOCKED id=${fresh.id}")
                    }
                }
            }
        } finally {
            senderSeed.fill(0)
            recipientSeed.fill(0)
        }
        Unit
    }
}
