package io.horizontalsystems.walletkit.modules.mandate

import java.time.Instant

/** A separately provisioned Testnet experiment can verify the same signed document format. */
class MandateTestnetRequest private constructor(private val payload: MandatePayload) {
    val id: String get() = payload.id
    val committee: String get() = payload.committee
    val recipient: String get() = payload.recipient
    val amountZatoshi: Long get() = payload.amountZatoshi
    val memo: String get() = payload.memo
    val commitment: String get() = checkNotNull(MandateCommitment.value(payload))
    val approvedDigest: String get() = MandateCommitment.approvedDigest(payload)

    fun isAuthorizedAt(time: Instant): Boolean = time.epochSecond in payload.issuedAt until payload.expiresAt

    fun preparationReceipt(proposal: MandateSdkProposal): String = preparationReceipt(payload, proposal)

    companion object {
        // Historical inspection verifies the signed terms before chain evidence supplies a block time.
        fun verifyHistorical(document: String, trustedPolicy: String): MandateTestnetRequest =
            verify(document, trustedPolicy, Instant.ofEpochSecond(decodeMandate(document).payload.issuedAt))

        fun verify(document: String, trustedPolicy: String, now: Instant): MandateTestnetRequest {
            val policy = MandatePolicy.parse(trustedPolicy)
            val result = MandateVerifier(policy, "testnet").verify(document, now)
            require(result is MandateResult.Verified)
            val payment = result.payload
            require(MandateCommitment.value(payment) != null)
            return MandateTestnetRequest(payment)
        }
    }
}
