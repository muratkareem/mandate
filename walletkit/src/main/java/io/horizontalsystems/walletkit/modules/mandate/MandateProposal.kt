package io.horizontalsystems.walletkit.modules.mandate

import com.google.gson.Gson
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import java.math.BigDecimal
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.UUID

internal object MandateCommitment {
    private const val PREFIX = "mandate:v1:"
    private val format = Regex("mandate:v1:([0-9a-f]{32}):([0-9a-f]{64})\\|(.*)", RegexOption.DOT_MATCHES_ALL)

    fun effectiveMemo(payload: MandatePayload, salt: ByteArray): String {
        require(salt.size == 16)
        val digest = MessageDigest.getInstance("SHA-256").apply {
            update("unstoppable.mandate.commitment.v1\u0000".encodeToByteArray())
            update(salt)
            update(payload.signingBytes())
        }.digest().hex()
        return "$PREFIX${salt.hex()}:$digest|${payload.memo}".also {
            require(it.encodeToByteArray().size <= 512)
        }
    }

    fun isValid(payload: MandatePayload): Boolean {
        if (!payload.memo.startsWith(PREFIX)) return true
        val match = format.matchEntire(payload.memo) ?: return false
        val (salt, _, memo) = match.destructured
        val bytes = salt.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return runCatching { effectiveMemo(payload.copy(memo = memo), bytes) == payload.memo }
            .getOrDefault(false)
    }

    fun value(payload: MandatePayload): String? =
        format.matchEntire(payload.memo)?.groupValues?.get(2)?.takeIf { isValid(payload) }

    fun approvedDigest(payload: MandatePayload): String =
        MessageDigest.getInstance("SHA-256").digest(payload.signingBytes()).hex()

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

internal object MandateProposal {
    private val gson = Gson()

    fun serialize(document: MandateDocument): String = gson.toJson(document)

    fun create(
        policy: MandatePolicy,
        recipient: String,
        amountZec: String,
        purpose: String,
        memo: String,
        hours: Long,
        now: Instant,
    ): MandateDocument {
        require(hours in 1..720)
        require(Regex("[0-9]+(\\.[0-9]{1,8})?").matches(amountZec))
        val amount = BigDecimal(amountZec).movePointRight(8).longValueExact()
        val unsigned = MandatePayload(
            schema = 1, id = UUID.randomUUID().toString(), committee = policy.id,
            purpose = purpose, asset = "ZEC", network = "mainnet", recipient = recipient,
            amountZatoshi = amount, memo = memo, issuedAt = now.epochSecond,
            expiresAt = now.plusSeconds(hours * 3600).epochSecond, mode = "review-only",
        )
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val document = MandateDocument(unsigned.copy(memo = MandateCommitment.effectiveMemo(unsigned, salt)), emptyList())
        val result = MandateVerifier(policy, unsigned.network).inspect(serialize(document), now)
        require(result is MandateInspection.Valid)
        return result.document
    }

    fun merge(
        first: MandateDocument,
        second: MandateDocument,
        verifier: MandateVerifier,
        now: Instant,
    ): MandateInspection {
        val a = verifier.inspect(serialize(first), now)
        if (a is MandateInspection.Invalid) return a
        val b = verifier.inspect(serialize(second), now)
        if (b is MandateInspection.Invalid) return b
        if (first.payload != second.payload) return MandateInspection.Invalid(MandateError.DIFFERENT_PROPOSAL)
        val approvals = (first.approvals + second.approvals).distinct()
        if (approvals.map { it.signer }.distinct().size != approvals.size) {
            return MandateInspection.Invalid(MandateError.DUPLICATE)
        }
        return verifier.inspect(serialize(MandateDocument(first.payload, approvals)), now)
    }

    fun signerFor(policy: MandatePolicy, secret: ByteArray): String? {
        if (secret.size != 32) return null
        val publicKey = Ed25519PrivateKeyParameters(secret, 0).generatePublicKey().encoded
        return policy.memberIds.singleOrNull { policy.key(it)?.contentEquals(publicKey) == true }
    }

    fun sign(
        document: MandateDocument,
        policy: MandatePolicy,
        secret: ByteArray,
        now: Instant,
    ): MandateInspection {
        val verifier = MandateVerifier(policy, "mainnet")
        val checked = verifier.inspect(serialize(document), now)
        if (checked is MandateInspection.Invalid) return checked
        val member = signerFor(policy, secret) ?: return MandateInspection.Invalid(MandateError.UNAUTHORIZED)
        if (document.approvals.any { it.signer == member }) return MandateInspection.Invalid(MandateError.DUPLICATE)
        val message = document.payload.signingBytes()
        val signer = Ed25519Signer()
        signer.init(true, Ed25519PrivateKeyParameters(secret, 0))
        signer.update(message, 0, message.size)
        val signature = Base64.getUrlEncoder().withoutPadding().encodeToString(signer.generateSignature())
        return verifier.inspect(serialize(document.copy(approvals = document.approvals + MandateApproval(member, signature))), now)
    }
}
