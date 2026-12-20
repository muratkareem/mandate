package io.horizontalsystems.walletkit.modules.mandate

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.bouncycastle.math.ec.rfc8032.Ed25519
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.StringReader
import java.time.Instant
import java.security.MessageDigest
import java.util.Base64

internal const val MAX_MANDATE_BYTES = 16_384
private const val MAX_ZATOSHI = 2_100_000_000_000_000L
private const val MAX_LIFETIME_SECONDS = 30 * 24 * 60 * 60L
private val identifier = Regex("[a-z0-9][a-z0-9-]{0,63}")
private val decimal = Regex("0|[1-9][0-9]{0,18}")
private val base64 = Base64.getUrlDecoder()

internal data class MandatePayload(
    val schema: Long,
    val id: String,
    val committee: String,
    val purpose: String,
    val asset: String,
    val network: String,
    val recipient: String,
    val amountZatoshi: Long,
    val memo: String,
    val issuedAt: Long,
    val expiresAt: Long,
    val mode: String,
) {
    fun signingBytes(): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { stream ->
            stream.write("unstoppable.mandate.payment\u0000".toByteArray())
            for (field in listOf(
                schema.toString(), id, committee, purpose, asset, network, recipient,
                amountZatoshi.toString(), memo, issuedAt.toString(), expiresAt.toString(), mode,
            )) {
                val bytes = field.encodeToByteArray(throwOnInvalidSequence = true)
                stream.writeInt(bytes.size)
                stream.write(bytes)
            }
        }
        return buffer.toByteArray()
    }
}

internal data class MandateApproval(val signer: String, val signature: String)
internal data class MandateDocument(val payload: MandatePayload, val approvals: List<MandateApproval>)

internal class MandatePolicy(val id: String, keys: Map<String, String>) {
    private val publicKeys = keys.mapValues { decodeCanonical(it.value, 32) }

    init {
        require(identifier.matches(id))
        require(keys.size == 3 && keys.keys.all(identifier::matches))
        require(keys.values.toSet().size == keys.size)
        require(publicKeys.values.all { Ed25519.validatePublicKeyFull(it, 0) })
    }

    val memberIds: List<String> get() = publicKeys.keys.toList()

    fun key(signer: String): ByteArray? = publicKeys[signer]?.copyOf()

    fun publicKeyText(signer: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(publicKeys.getValue(signer))

    fun configuration(): String =
        id + "\n" + memberIds.joinToString("") { "$it ${publicKeyText(it)}\n" }

    companion object {
        const val REQUIRED_APPROVALS = 2
        val standardMembers = listOf("reviewer-a", "reviewer-b", "reviewer-c")

        fun createCommittee(keys: Map<String, String>): MandatePolicy {
            require(keys.keys == standardMembers.toSet())
            val ordered = standardMembers.associateWith(keys::getValue)
            val hash = MessageDigest.getInstance("SHA-256").apply {
                ordered.values.forEach { update(decodeCanonical(it, 32)) }
            }.digest().take(12).joinToString("") { "%02x".format(it.toInt() and 0xff) }
            return MandatePolicy("demo-$hash", ordered)
        }

        fun parse(config: String): MandatePolicy {
            val lines = config.trimEnd().lines()
            require(lines.size == 4)
            val entries = lines.drop(1).map {
                val pair = it.split(' ')
                require(pair.size == 2)
                pair[0] to pair[1]
            }
            require(entries.map { it.first }.toSet().size == 3)
            return MandatePolicy(lines.first(), entries.toMap())
        }
    }
}

internal enum class MandateError {
    MALFORMED, SCHEMA, POLICY, ASSET, NETWORK, MODE, AMOUNT, TIME, EXPIRED,
    UNAUTHORIZED, DUPLICATE, SIGNATURE, THRESHOLD, RECIPIENT, SHIELDED, UNAVAILABLE,
    COMMITMENT, DIFFERENT_PROPOSAL, PROPOSAL_MISMATCH,
}

internal sealed interface MandateResult {
    data class Rejected(val error: MandateError) : MandateResult
    data class Verified internal constructor(val payload: MandatePayload, val signers: List<String>) : MandateResult
}

internal sealed interface MandateInspection {
    data class Invalid(val error: MandateError) : MandateInspection
    data class Valid(val document: MandateDocument) : MandateInspection {
        val signers get() = document.approvals.map { it.signer }
        val quorum get() = signers.size >= MandatePolicy.REQUIRED_APPROVALS
    }
}

internal class MandateVerifier(private val policy: MandatePolicy, private val walletNetwork: String) {
    val committeeMembers: List<String> get() = policy.memberIds

    fun verify(input: String, now: Instant): MandateResult = when (val inspection = inspect(input, now)) {
        is MandateInspection.Invalid -> MandateResult.Rejected(inspection.error)
        is MandateInspection.Valid -> if (inspection.quorum) {
            MandateResult.Verified(inspection.document.payload, inspection.signers)
        } else {
            MandateResult.Rejected(MandateError.THRESHOLD)
        }
    }

    // Partial proposals may be reviewed and collected, but only verify() authorizes preparation.
    fun inspect(input: String, now: Instant): MandateInspection {
        val document = try {
            decodeMandate(input)
        } catch (_: IllegalArgumentException) {
            return rejected(MandateError.MALFORMED)
        } catch (_: IllegalStateException) {
            return rejected(MandateError.MALFORMED)
        } catch (_: IOException) {
            return rejected(MandateError.MALFORMED)
        }
        val payload = document.payload
        val nowSeconds = now.epochSecond
        val error = when {
            payload.schema != 1L -> MandateError.SCHEMA
            payload.committee != policy.id -> MandateError.POLICY
            payload.asset != "ZEC" -> MandateError.ASSET
            payload.network != walletNetwork -> MandateError.NETWORK
            payload.mode != "review-only" -> MandateError.MODE
            payload.amountZatoshi !in 1..MAX_ZATOSHI -> MandateError.AMOUNT
            payload.issuedAt <= 0 || payload.issuedAt > nowSeconds ||
                payload.expiresAt <= payload.issuedAt ||
                payload.expiresAt - payload.issuedAt > MAX_LIFETIME_SECONDS -> MandateError.TIME
            payload.expiresAt <= nowSeconds -> MandateError.EXPIRED
            else -> null
        }
        if (error != null) return rejected(error)
        if (!MandateCommitment.isValid(payload)) return rejected(MandateError.COMMITMENT)

        val signed = payload.signingBytes()
        val seen = mutableSetOf<String>()
        for (approval in document.approvals) {
            val key = policy.key(approval.signer) ?: return rejected(MandateError.UNAUTHORIZED)
            if (!seen.add(Base64.getUrlEncoder().withoutPadding().encodeToString(key))) {
                return rejected(MandateError.DUPLICATE)
            }
            val signature = try {
                decodeCanonical(approval.signature, 64)
            } catch (_: IllegalArgumentException) {
                return rejected(MandateError.SIGNATURE)
            }
            val verifier = Ed25519Signer()
            verifier.init(false, Ed25519PublicKeyParameters(key, 0))
            verifier.update(signed, 0, signed.size)
            if (!verifier.verifySignature(signature)) return rejected(MandateError.SIGNATURE)
        }

        return MandateInspection.Valid(document)
    }

    private fun rejected(error: MandateError) = MandateInspection.Invalid(error)
}

private fun decodeCanonical(value: String, size: Int): ByteArray {
    val decoded = base64.decode(value)
    require(decoded.size == size && Base64.getUrlEncoder().withoutPadding().encodeToString(decoded) == value)
    return decoded
}

internal fun decodeMandate(input: String): MandateDocument {
    require(input.length <= MAX_MANDATE_BYTES && input.encodeToByteArray(throwOnInvalidSequence = true).size <= MAX_MANDATE_BYTES)
    JsonReader(StringReader(input)).use { reader ->
        reader.strictness = Strictness.STRICT
        lateinit var payload: MandatePayload
        val approvals = mutableListOf<MandateApproval>()
        reader.exactObject(setOf("payload", "approvals")) { field ->
            when (field) {
                "payload" -> payload = reader.payload()
                "approvals" -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        require(approvals.size < 3)
                        val fields = mutableMapOf<String, String>()
                        reader.exactObject(setOf("signer", "signature")) {
                            fields[it] = reader.text(100)
                        }
                        val signer = fields.getValue("signer")
                        require(identifier.matches(signer))
                        approvals.add(MandateApproval(signer, fields.getValue("signature")))
                    }
                    reader.endArray()
                }
            }
        }
        require(reader.peek() == JsonToken.END_DOCUMENT)
        return MandateDocument(payload, approvals.toList())
    }
}

private fun JsonReader.payload(): MandatePayload {
    val numbers = setOf("schema", "amountZatoshi", "issuedAt", "expiresAt")
    val texts = mapOf(
        "id" to 64, "committee" to 64, "purpose" to 240, "asset" to 16,
        "network" to 24, "recipient" to 1024, "memo" to 512, "mode" to 24,
    )
    val fields = mutableMapOf<String, String>()
    exactObject(numbers + texts.keys) { field ->
        fields[field] = if (field in numbers) {
            require(peek() == JsonToken.NUMBER)
            nextString().also { require(decimal.matches(it) && it.toLongOrNull() != null) }
        } else {
            text(texts.getValue(field))
        }
    }
    fun s(field: String) = fields.getValue(field)
    fun n(field: String) = s(field).toLong()
    require(identifier.matches(s("id")) && identifier.matches(s("committee")))
    require(s("purpose").isNotBlank() && s("recipient").all { it in '!'..'~' } && s("recipient").isNotEmpty())
    return MandatePayload(
        n("schema"), s("id"), s("committee"), s("purpose"), s("asset"), s("network"), s("recipient"),
        n("amountZatoshi"), s("memo"), n("issuedAt"), n("expiresAt"), s("mode"),
    )
}

private fun JsonReader.text(maxBytes: Int): String {
    require(peek() == JsonToken.STRING)
    return nextString().also { value ->
        require(value.codePoints().noneMatch {
            Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt()
        })
        require(value.encodeToByteArray(throwOnInvalidSequence = true).size <= maxBytes)
    }
}

private inline fun JsonReader.exactObject(fields: Set<String>, read: (String) -> Unit) {
    beginObject()
    val seen = mutableSetOf<String>()
    while (hasNext()) {
        val name = nextName()
        require(name in fields && seen.add(name))
        read(name)
    }
    endObject()
    require(seen == fields)
}
