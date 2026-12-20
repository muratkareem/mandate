package io.horizontalsystems.walletkit.modules.mandate

import java.time.Instant

/** An immutable review. It carries no wallet, spend capability, or transaction proposal. */
internal class MandatePaymentReview private constructor(
    val payment: MandatePayload,
    val signers: List<String>,
    val members: List<String>,
) {
    val approvalCount: Int = signers.size

    companion object {
        suspend fun prepare(
            verifier: MandateVerifier,
            document: String,
            clock: () -> Instant,
            validateRecipient: suspend (recipient: String, memo: String) -> MandateError?,
        ): MandatePreparation {
            val verification = verifier.verify(document, clock())
            if (verification is MandateResult.Rejected) return MandatePreparation.Failed(verification.error)
            check(verification is MandateResult.Verified)
            val payment = verification.payload
            val error = validateRecipient(payment.recipient, payment.memo)
            if (error != null) return MandatePreparation.Failed(error)
            if (payment.expiresAt <= clock().epochSecond) {
                return MandatePreparation.Failed(MandateError.EXPIRED)
            }
            return MandatePreparation.Ready(MandatePaymentReview(payment, verification.signers, verifier.committeeMembers))
        }
    }
}

internal sealed interface MandatePreparation {
    data class Ready(val review: MandatePaymentReview) : MandatePreparation
    data class Failed(val error: MandateError) : MandatePreparation
}
