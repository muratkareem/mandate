package io.horizontalsystems.walletkit.modules.mandate

import java.time.Instant

/** An immutable review. It carries no wallet, spend capability, or transaction proposal. */
internal class MandatePaymentReview private constructor(
    val payment: MandatePayload,
    val signers: List<String>,
    val members: List<String>,
    private val signedDocument: String,
) {
    val approvalCount: Int = signers.size

    fun reverify(policy: MandatePolicy, now: Instant): MandateResult =
        MandateVerifier(policy, payment.network).verify(signedDocument, now)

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
            return MandatePreparation.Ready(MandatePaymentReview(payment, verification.signers, verifier.committeeMembers, document))
        }
    }
}

internal sealed interface MandatePreparation {
    data class Ready(val review: MandatePaymentReview) : MandatePreparation
    data class Failed(val error: MandateError) : MandatePreparation
}

internal suspend fun MandatePayload.checkDraft(
    clock: () -> Instant,
    validate: suspend (String, String) -> MandateError?,
): MandateError? {
    if (network != "mainnet" || asset != "ZEC" || mode != "review-only") return MandateError.NETWORK
    if (clock().epochSecond !in issuedAt until expiresAt) return MandateError.EXPIRED
    validate(recipient, memo)?.let { return it }
    return if (clock().epochSecond in issuedAt until expiresAt) null else MandateError.EXPIRED
}
