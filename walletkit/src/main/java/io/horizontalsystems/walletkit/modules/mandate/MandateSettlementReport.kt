package io.horizontalsystems.walletkit.modules.mandate

import com.google.gson.Gson
import java.security.MessageDigest
import java.time.Instant

/** Exported by the isolated SDK verifier after it observes a confirmed incoming transaction. */
class MandateSettlementReport(
    request: MandateTestnetRequest,
    candidateTxId: String,
    confirmedHeight: Long,
    observedTip: Long,
    receivedZatoshi: Long,
    recoveredMemo: String,
    blockTime: Instant?,
) {
    init {
        require(Regex("[0-9a-f]{64}").matches(candidateTxId))
        require(confirmedHeight > 0 && observedTip >= confirmedHeight)
        require(receivedZatoshi == request.amountZatoshi)
        require(recoveredMemo == request.memo)
    }

    private val fields = mapOf(
        "schema" to 1,
        "mandateId" to request.id,
        "policyId" to request.committee,
        "network" to "testnet",
        "approvedDigest" to request.approvedDigest,
        "commitment" to request.commitment,
        "txId" to candidateTxId,
        "confirmedHeight" to confirmedHeight,
        "observedTip" to observedTip,
        "confirmationDepth" to (observedTip - confirmedHeight + 1),
        "evidenceSource" to "android-zcash-sdk-lightwalletd",
        "verificationScope" to "fresh-recipient-ufvk-scan",
        "disclosedPaymentEvidence" to mapOf(
            "amountZatoshi" to receivedZatoshi,
            "memoSha256" to MessageDigest.getInstance("SHA-256").digest(recoveredMemo.encodeToByteArray())
                .joinToString("") { "%02x".format(it.toInt() and 0xff) },
            "receivingAccount" to "imported-view-only-account",
        ),
        "checks" to mapOf(
            "committeeAuthorization" to "verified",
            "signatures" to "verified",
            "mandateCommitment" to "verified",
            "candidateTxIdFormat" to "verified",
            "incomingTransaction" to "verified",
            "transactionConfirmation" to "verified",
            "paymentAmount" to "verified",
            "recoveredMemo" to "verified",
            "recipientAccount" to "verified",
            "authorizationAtBlockTime" to when {
                blockTime == null -> "insufficient-evidence"
                request.isAuthorizedAt(blockTime) -> "verified"
                else -> "failed"
            },
            "exactOutputAddress" to "insufficient-evidence",
            "settlementCorrespondence" to "partial",
        ),
        "limitations" to listOf(
            "The Android SDK does not expose exact incoming output addresses.",
            "Block time, when available, describes confirmation and cannot establish submission time.",
            "This unsigned report records SDK observations and is not independently verifiable by the CLI.",
        ),
    ) + if (blockTime == null) emptyMap() else mapOf("blockTimeEpochSeconds" to blockTime.epochSecond)

    fun toJson(): String = Gson().toJson(fields)
}
