package io.horizontalsystems.walletkit.modules.mandate

import com.google.gson.GsonBuilder
import java.math.BigDecimal
import java.time.Instant

data class MandateSdkProposal(
    val amountZatoshi: Long,
    val feeZatoshi: Long,
    val transactionCount: Int,
    val proposalDigest: String,
) {
    internal fun matches(amount: Long): Boolean = amountZatoshi == amount &&
        feeZatoshi in 0..2_100_000_000_000_000L && transactionCount > 0 &&
        Regex("[0-9a-f]{64}").matches(proposalDigest)
}

interface MandateUnsignedProposalSource {
    suspend fun prepareMandateProposal(amountZatoshi: Long, recipient: String, memo: String): MandateSdkProposal
}

internal class MandateBoundPayment private constructor(
    val payload: MandatePayload,
    val digest: String,
) {
    val amount: BigDecimal get() = BigDecimal.valueOf(payload.amountZatoshi, 8)

    companion object {
        fun from(review: MandatePaymentReview) =
            MandateBoundPayment(review.payment, MandateCommitment.approvedDigest(review.payment))
    }
}

internal sealed interface MandateBoundResult {
    data class Prepared(val payment: MandateBoundPayment, val sdkProposal: MandateSdkProposal?) : MandateBoundResult {
        val proposalFee: BigDecimal? get() = sdkProposal?.let { BigDecimal.valueOf(it.feeZatoshi, 8) }

        fun preparationReceipt(): String = preparationReceipt(payment.payload, sdkProposal)
    }
    data class Rejected(val error: MandateError) : MandateBoundResult
}

internal fun preparationReceipt(payload: MandatePayload, sdkProposal: MandateSdkProposal?): String {
    require(sdkProposal == null || sdkProposal.matches(payload.amountZatoshi))
    val receipt = mapOf(
        "schema" to 1,
        "mandateId" to payload.id,
        "committee" to payload.committee,
        "network" to payload.network,
        "amountZatoshi" to payload.amountZatoshi,
        "approvedDigest" to MandateCommitment.approvedDigest(payload),
        "commitment" to MandateCommitment.value(payload),
        "status" to if (sdkProposal == null) "terms-prepared" else "sdk-proposal-generated",
        "feeZatoshi" to sdkProposal?.feeZatoshi,
        "proposalDigest" to sdkProposal?.proposalDigest,
        "transactionCount" to sdkProposal?.transactionCount,
    )
    return GsonBuilder().serializeNulls().create().toJson(receipt)
}

internal suspend fun prepareBoundPayment(
    review: MandatePaymentReview,
    policy: MandatePolicy,
    clock: () -> Instant,
    validate: suspend (String, String) -> MandateError?,
    propose: suspend (MandateBoundPayment) -> MandateSdkProposal?,
): MandateBoundResult {
    val payment = MandateBoundPayment.from(review)
    fun reverify(): MandateError? = when (val result = review.reverify(policy, clock())) {
        is MandateResult.Rejected -> result.error
        is MandateResult.Verified -> if (result.payload != payment.payload) MandateError.SIGNATURE else null
    }

    reverify()?.let { return MandateBoundResult.Rejected(it) }
    payment.payload.checkDraft(clock, validate)?.let { return MandateBoundResult.Rejected(it) }
    reverify()?.let { return MandateBoundResult.Rejected(it) }
    // A memo requires a shielded output in Zcash. A mixed Unified Address with an empty memo
    // may select a transparent receiver, so only nonblank signed memos reach SDK proposal.
    val proposal = if (payment.payload.memo.isNotBlank()) propose(payment) else null
    if (proposal != null && !proposal.matches(payment.payload.amountZatoshi)) {
        return MandateBoundResult.Rejected(MandateError.PROPOSAL_MISMATCH)
    }
    reverify()?.let { return MandateBoundResult.Rejected(it) }
    payment.payload.checkDraft(clock, validate)?.let { return MandateBoundResult.Rejected(it) }
    return MandateBoundResult.Prepared(payment, proposal)
}
