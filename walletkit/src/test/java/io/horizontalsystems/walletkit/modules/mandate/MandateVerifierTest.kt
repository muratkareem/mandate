package io.horizontalsystems.walletkit.modules.mandate

import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64

class MandateVerifierTest {
    private val now = Instant.ofEpochSecond(1_800_000_000)
    private val keys = listOf("alice", "bob", "charlie").associateWith {
        Ed25519PrivateKeyParameters(SecureRandom())
    }
    private val publicKeys = keys.mapValues { encode(it.value.generatePublicKey().encoded) }
    private val policy = MandatePolicy("demo-committee", publicKeys)
    private val verifier = MandateVerifier(policy, "mainnet")
    private val payload = MandatePayload(
        1, "demo-001", policy.id, "Community workshop", "ZEC", "mainnet", "u1signedrecipient",
        500_000, "Materials", now.epochSecond - 60, now.epochSecond + 600, "review-only",
    )

    @Test
    fun opensslFixturesMatchAndroidPolicy() {
        val policy = MandatePolicy.parse(File("../app/src/debug/assets/mandate-committee.txt").readText())
        val verifier = MandateVerifier(policy, "mainnet")
        fun fixture(name: String) = File("../docs/mandate/fixtures/mandate-$name.json").readText()
        val atIssue = Instant.ofEpochSecond(decodeMandate(fixture("approved")).payload.issuedAt + 1)
        for (name in listOf("approved", "invalid", "transparent", "tex", "sapling")) {
            val verified = verifier.verify(fixture(name), atIssue) as MandateResult.Verified
            assertEquals(listOf("reviewer-a", "reviewer-c"), verified.signers)
        }
        for ((name, reason) in mapOf(
            "insufficient" to MandateError.THRESHOLD, "tampered" to MandateError.SIGNATURE,
            "network" to MandateError.NETWORK, "expired" to MandateError.EXPIRED,
        )) {
            assertEquals(MandateResult.Rejected(reason), verifier.verify(fixture(name), atIssue))
        }
    }

    @Test
    fun draftRechecksWindowNetworkAndRecipient() = runBlocking {
        var time = now
        assertEquals(null, payload.checkDraft({ time }) { recipient, memo ->
            assertEquals(payload.recipient, recipient)
            assertEquals(payload.memo, memo)
            null
        })
        assertEquals(MandateError.NETWORK, payload.copy(network = "testnet").checkDraft({ time }) { _, _ -> error("wrong network") })
        assertEquals(MandateError.RECIPIENT, payload.checkDraft({ time }) { _, _ -> MandateError.RECIPIENT })
        assertEquals(MandateError.EXPIRED, payload.checkDraft({ time }) { _, _ ->
            time = Instant.ofEpochSecond(payload.expiresAt)
            null
        })
        assertEquals(MandateError.EXPIRED, payload.checkDraft({ time }) { _, _ -> error("expired") })
    }

    @Test
    fun validIndependentApprovalsProduceExactPayment() {
        val result = verifier.verify(json(payload), now) as MandateResult.Verified
        assertEquals(payload, result.payload)
        assertEquals(listOf("alice", "bob"), result.signers)
    }

    @Test
    fun insufficientDuplicateAndUnauthorizedApprovalsFail() {
        val alice = approval("alice")
        reject(MandateError.THRESHOLD, json(payload, listOf(alice)))
        reject(MandateError.DUPLICATE, json(payload, listOf(alice, alice)))
        reject(MandateError.UNAUTHORIZED, json(payload, listOf(alice, approval("bob").copy(signer = "mallory"))))
    }

    @Test(expected = IllegalArgumentException::class)
    fun policyCannotAliasOneKeyToTwoSigners() {
        MandatePolicy(policy.id, publicKeys + ("bob" to publicKeys.getValue("alice")))
    }

    @Test
    fun forgedAndMalformedSignatureFail() {
        reject(MandateError.SIGNATURE, json(payload, listOf(approval("alice"), approval("alice").copy(signer = "bob"))))
        reject(MandateError.SIGNATURE, json(payload, listOf(approval("alice"), MandateApproval("bob", "%%%"))))
    }

    @Test
    fun everyPaymentFieldIsBoundToTheSignature() {
        val originals = approvals(payload)
        listOf(
            payload.copy(id = "demo-002"),
            payload.copy(purpose = "Something else"),
            payload.copy(recipient = "u1different"),
            payload.copy(amountZatoshi = 900_000),
            payload.copy(memo = ""),
            payload.copy(issuedAt = payload.issuedAt - 1),
            payload.copy(expiresAt = payload.expiresAt + 1),
        ).forEach { reject(MandateError.SIGNATURE, json(it, originals)) }
        reject(MandateError.NETWORK, json(payload.copy(network = "testnet"), originals))
        reject(MandateError.POLICY, json(payload.copy(committee = "other-committee"), originals))
        reject(MandateError.ASSET, json(payload.copy(asset = "BTC"), originals))
        reject(MandateError.MODE, json(payload.copy(mode = "broadcast"), originals))
        reject(MandateError.SCHEMA, json(payload.copy(schema = 2), originals))
    }

    @Test
    fun signedButDisallowedParametersFail() {
        reject(MandateError.AMOUNT, json(payload.copy(amountZatoshi = 0)))
        reject(MandateError.AMOUNT, json(payload.copy(amountZatoshi = Long.MAX_VALUE)))
        reject(MandateError.EXPIRED, json(payload.copy(expiresAt = now.epochSecond)))
        reject(MandateError.TIME, json(payload.copy(issuedAt = now.epochSecond + 1)))
        reject(MandateError.TIME, json(payload.copy(expiresAt = now.epochSecond + 31 * 86_400)))
        assertEquals(
            MandateResult.Rejected(MandateError.NETWORK),
            MandateVerifier(policy, "testnet").verify(json(payload), now),
        )
    }

    @Test
    fun strictImportRejectsAmbiguityAndOverflow() {
        val valid = json(payload)
        listOf(
            "{", valid + " null", valid.replace("\"schema\":1", "\"schema\":1,\"schema\":1"),
            valid.replace("\"payload\"", "\"committeeKeys\":{},\"payload\""),
            valid.replace("500000", "9223372036854775808"),
            valid.replace("500000", "5e5"), valid.replace("500000", "\"500000\""),
            valid.replace("Materials", "\\uD800"), " ".repeat(MAX_MANDATE_BYTES + 1) + valid,
        ).forEach { reject(MandateError.MALFORMED, it) }
    }

    @Test
    fun verifiedPayloadIsIndependentOfLaterChangesToInput() {
        val serialized = StringBuilder(json(payload))
        val verified = verifier.verify(serialized.toString(), now) as MandateResult.Verified
        serialized.replace(0, serialized.length, json(payload.copy(amountZatoshi = 1), approvals(payload)))
        assertEquals(500_000L, verified.payload.amountZatoshi)
        assertTrue(verifier.verify(serialized.toString(), now) is MandateResult.Rejected)
    }

    @Test
    fun reviewUsesOnlyExactSignedValuesAndRecipientValidation() = runBlocking {
        var validations = 0
        val result = MandatePaymentReview.prepare(verifier, json(payload), { now }) { recipient, memo ->
            validations++
            assertEquals(payload.recipient, recipient)
            assertEquals(payload.memo, memo)
            null
        } as MandatePreparation.Ready
        assertEquals(1, validations)
        assertEquals(payload, result.review.payment)
        assertEquals(2, result.review.approvalCount)
    }

    @Test
    fun tamperedParametersNeverReachRecipientValidation() = runBlocking {
        val altered = json(payload.copy(recipient = "u1changed"), approvals(payload))
        val result = MandatePaymentReview.prepare(verifier, altered, { now }) { _, _ ->
            error("The wallet must never process an unverified payment")
        }
        assertEquals(MandatePreparation.Failed(MandateError.SIGNATURE), result)
    }

    @Test
    fun recipientRejectionAndExpiryDuringValidationPreventReview() = runBlocking {
        val invalid = MandatePaymentReview.prepare(verifier, json(payload), { now }) { _, _ ->
            MandateError.RECIPIENT
        }
        assertEquals(MandatePreparation.Failed(MandateError.RECIPIENT), invalid)

        var time = now
        val expired = MandatePaymentReview.prepare(verifier, json(payload), { time }) { _, _ ->
            time = Instant.ofEpochSecond(payload.expiresAt)
            null
        }
        assertEquals(MandatePreparation.Failed(MandateError.EXPIRED), expired)
    }

    @Test
    fun correctlySignedBroadcastModeNeverReachesWalletValidation() = runBlocking {
        val executable = json(payload.copy(mode = "broadcast"))
        val result = MandatePaymentReview.prepare(verifier, executable, { now }) { _, _ ->
            error("Only review-only requests may reach the address validator")
        }
        assertEquals(MandatePreparation.Failed(MandateError.MODE), result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun trustedPolicyRejectsInvalidEd25519PublicKey() {
        MandatePolicy(policy.id, publicKeys + ("charlie" to encode(ByteArray(32))))
    }

    @Test
    fun signedTextRejectsSupplementaryFormattingCharacters() {
        val hiddenFormat = String(Character.toChars(0xE0001))
        reject(MandateError.MALFORMED, json(payload.copy(purpose = "Workshop${hiddenFormat} materials")))
    }

    @Test
    fun strictImportRejectsDuplicateApprovalFieldAndNonCanonicalSignature() {
        val valid = json(payload)
        val duplicate = valid.replace("\"signer\":\"alice\"", "\"signer\":\"alice\",\"signer\":\"alice\"")
        reject(MandateError.MALFORMED, duplicate)
        val alice = approval("alice")
        reject(MandateError.SIGNATURE, json(payload, listOf(alice.copy(signature = alice.signature + "=="), approval("bob"))))
    }

    private fun reject(error: MandateError, input: String) {
        assertEquals(MandateResult.Rejected(error), verifier.verify(input, now))
    }

    private fun json(body: MandatePayload, signatures: List<MandateApproval> = approvals(body)) =
        Gson().toJson(MandateDocument(body, signatures))

    private fun approvals(body: MandatePayload) = listOf(approval("alice", body), approval("bob", body))

    private fun approval(signer: String, body: MandatePayload = payload): MandateApproval {
        val message = body.signingBytes()
        val signerApi = Ed25519Signer()
        signerApi.init(true, keys.getValue(signer))
        signerApi.update(message, 0, message.size)
        return MandateApproval(signer, encode(signerApi.generateSignature()))
    }

    private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}
