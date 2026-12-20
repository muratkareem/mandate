package io.horizontalsystems.walletkit.modules.mandate

import kotlinx.coroutines.runBlocking
import com.google.gson.JsonParser
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.Base64

class MandateProposalTest {
    private val now = Instant.ofEpochSecond(1_800_000_000)
    private val secrets = listOf(
        ByteArray(32) { 1 }, ByteArray(32) { 2 }, ByteArray(32) { 3 },
    )
    private val publicKeys = listOf("alice", "bob", "charlie").zip(secrets).associate { (name, secret) ->
        name to Base64.getUrlEncoder().withoutPadding().encodeToString(
            Ed25519PrivateKeyParameters(secret, 0).generatePublicKey().encoded,
        )
    }
    private val policy = MandatePolicy("demo-committee", publicKeys)
    private val verifier = MandateVerifier(policy, "mainnet")
    private val legacy = MandatePayload(1, "demo-001", policy.id, "Community workshop", "ZEC",
        "mainnet", "u1signedrecipient", 500_000, "Materials", now.epochSecond - 60,
        now.epochSecond + 600, "review-only")

    @Test
    fun commitmentMatchesIndependentPythonVector() {
        val memo = MandateCommitment.effectiveMemo(legacy, ByteArray(16) { it.toByte() })
        assertEquals("mandate:v1:000102030405060708090a0b0c0d0e0f:3c447598938e97c1034a1c711d4811e40edfb7907f1db4ae60dfa8e45b78512b|Materials", memo)
        val payment = legacy.copy(memo = memo)
        assertEquals("33a5bd9fd6d93662eaa18b2c78291405ec64d2d677731c8f55b47752c6722037", MandateCommitment.approvedDigest(payment))
        assertTrue(MandateCommitment.isValid(payment))
        assertFalse(MandateCommitment.isValid(payment.copy(amountZatoshi = 1)))
        assertFalse(MandateCommitment.isValid(payment.copy(network = "testnet")))
        assertFalse(MandateCommitment.isValid(payment.copy(recipient = "u1different")))
        assertFalse(MandateCommitment.isValid(payment.copy(memo = memo + "x")))
    }

    @Test
    fun unsignedNativeProposalsRequireQuorumAndExactDecimalAmounts() {
        val document = MandateProposal.create(policy, legacy.recipient, "0.00500001", "Workshop", "", 24, now)
        assertEquals(500_001L, document.payload.amountZatoshi)
        assertTrue(MandateCommitment.isValid(document.payload))
        assertTrue(MandateCommitment.value(document.payload) != null)
        assertEquals(MandateResult.Rejected(MandateError.THRESHOLD), verifier.verify(MandateProposal.serialize(document), now))
        assertNotEquals(document.payload.memo, MandateProposal.create(policy, legacy.recipient, "0.00500001", "Workshop", "", 24, now).payload.memo)
        for (amount in listOf("0", "-1", "1e-8", "0.000000001", "21000000.00000001")) {
            assertTrue(runCatching { MandateProposal.create(policy, legacy.recipient, amount, "Workshop", "", 24, now) }.isFailure)
        }
    }

    @Test
    fun independentApprovalsMergeAndDuplicatesDoNotCountTwice() {
        val document = MandateDocument(legacy, emptyList())
        val alice = signed(document, secrets[0])
        val bob = signed(document, secrets[1])
        assertEquals(MandateInspection.Invalid(MandateError.DUPLICATE), MandateProposal.sign(alice, policy, secrets[0], now))
        assertEquals(MandateInspection.Invalid(MandateError.UNAUTHORIZED), MandateProposal.sign(document, policy, ByteArray(32), now))
        val same = MandateProposal.merge(alice, alice, verifier, now) as MandateInspection.Valid
        assertFalse(same.quorum)
        assertEquals(listOf("alice"), same.signers)
        val merged = MandateProposal.merge(alice, bob, verifier, now) as MandateInspection.Valid
        assertTrue(merged.quorum)
        assertEquals(listOf("alice", "bob"), merged.signers)
        assertEquals(MandateResult.Verified(legacy, listOf("alice", "bob")), verifier.verify(MandateProposal.serialize(merged.document), now))
        val other = signed(document.copy(payload = legacy.copy(id = "different")), secrets[1])
        assertEquals(MandateInspection.Invalid(MandateError.DIFFERENT_PROPOSAL), MandateProposal.merge(alice, other, verifier, now))
        val forged = bob.copy(payload = legacy.copy(amountZatoshi = 1))
        assertEquals(MandateInspection.Invalid(MandateError.SIGNATURE), MandateProposal.merge(alice, forged, verifier, now))
    }

    @Test
    fun preparationSuppliesOnlyApprovedTermsAndSeparateFee() = runBlocking {
        val review = review(legacy)
        val result = prepareBoundPayment(review, policy, { now }, { address, memo ->
            assertEquals(legacy.recipient, address)
            assertEquals(legacy.memo, memo)
            null
        }) { payment ->
            assertEquals(legacy, payment.payload)
            assertEquals(BigDecimal("0.00500000"), payment.amount)
            assertEquals(MandateCommitment.approvedDigest(legacy), payment.digest)
            sdkProposal()
        } as MandateBoundResult.Prepared
        assertEquals(BigDecimal("0.00010000"), result.proposalFee)
        assertEquals(legacy, result.payment.payload)
    }

    @Test
    fun preparationNeverGeneratesProposalForEmptyMemoOrExpiredApproval() = runBlocking {
        val empty = review(legacy.copy(memo = ""))
        assertEquals(null, (prepareBoundPayment(empty, policy, { now }, { _, _ -> null }) {
            error("Empty memo may select a transparent receiver")
        } as MandateBoundResult.Prepared).proposalFee)
        val review = review(legacy)
        var time = now
        assertEquals(MandateBoundResult.Rejected(MandateError.EXPIRED),
            prepareBoundPayment(review, policy, { time }, { _, _ -> null }) {
                time = Instant.ofEpochSecond(legacy.expiresAt)
                sdkProposal()
            })
        assertEquals(MandateBoundResult.Rejected(MandateError.EXPIRED),
            prepareBoundPayment(review, policy, { time }, { _, _ -> error("Expired") }) { error("Expired") })
    }

    @Test
    fun preparationRechecksPolicyAndRecipientBeforeSdk() = runBlocking {
        val review = review(legacy)
        val other = MandatePolicy("other-committee", publicKeys)
        assertEquals(MandateBoundResult.Rejected(MandateError.POLICY),
            prepareBoundPayment(review, other, { now }, { _, _ -> error("Untrusted policy") }) { error("Untrusted policy") })
        assertEquals(MandateBoundResult.Rejected(MandateError.SHIELDED),
            prepareBoundPayment(review, policy, { now }, { _, _ -> MandateError.SHIELDED }) { error("Invalid recipient") })
    }

    @Test
    fun dedicatedKeyImportAcceptsOnlyExactEd25519Pkcs8() {
        val prefix = "302e020100300506032b657004220420".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val der = prefix + secrets[0]
        val pem = "-----BEGIN PRIVATE KEY-----\n${Base64.getEncoder().encodeToString(der)}\n-----END PRIVATE KEY-----"
        val key = MandateApprovalKey.decodePkcs8(pem.encodeToByteArray())
        assertTrue(key.contentEquals(secrets[0]))
        assertEquals("alice", MandateProposal.signerFor(policy, key))
        assertTrue(runCatching { MandateApprovalKey.decodePkcs8(der.copyOf(49)) }.isFailure)
        assertTrue(runCatching { MandateApprovalKey.decodePkcs8(der.copyOf().also { it[11] = 0x71 }) }.isFailure)
    }

    @Test
    fun explicitCommitteeConfigurationRejectsMisnamedOrDuplicateKeys() {
        val keys = MandatePolicy.standardMembers.zip(publicKeys.values).toMap()
        val created = MandatePolicy.createCommittee(keys)
        assertEquals(created.configuration(), MandateCommittee.decode(created.configuration()).configuration())
        assertTrue(runCatching { MandateCommittee.decode(created.configuration().replaceFirst(created.id, "different")) }.isFailure)
        assertTrue(runCatching { MandatePolicy.createCommittee(keys + ("reviewer-c" to keys.getValue("reviewer-a"))) }.isFailure)
        assertNotEquals(created.id, MandatePolicy.createCommittee(keys + mapOf(
            "reviewer-a" to keys.getValue("reviewer-b"), "reviewer-b" to keys.getValue("reviewer-a")
        )).id)
    }

    @Test
    fun libraryMergesPreviouslySavedApprovalsWithoutReplacingTerms() {
        val document = MandateDocument(legacy, emptyList())
        val one = signed(document, secrets[0])
        val two = signed(document, secrets[1])
        val merged = MandateProposalLibrary.mergeRecord(listOf(one), two, verifier, now) as MandateInspection.Valid
        assertTrue(merged.quorum)
        val changed = signed(document.copy(payload = legacy.copy(amountZatoshi = 1)), secrets[1])
        assertEquals(MandateInspection.Invalid(MandateError.DIFFERENT_PROPOSAL),
            MandateProposalLibrary.mergeRecord(listOf(one), changed, verifier, now))
    }

    @Test
    fun preparationReceiptDoesNotClaimSettlement() = runBlocking {
        val result = prepareBoundPayment(review(legacy), policy, { now }, { _, _ -> null }) {
            sdkProposal()
        } as MandateBoundResult.Prepared
        val receipt = JsonParser.parseString(result.preparationReceipt()).asJsonObject
        assertEquals("sdk-proposal-generated", receipt.get("status").asString)
        assertEquals(10_000, receipt.get("feeZatoshi").asInt)
        assertEquals("a".repeat(64), receipt.get("proposalDigest").asString)
        assertEquals(1, receipt.get("transactionCount").asInt)
        assertEquals(legacy.amountZatoshi, receipt.get("amountZatoshi").asLong)
        assertEquals(MandateCommitment.approvedDigest(legacy), receipt.get("approvedDigest").asString)
        assertFalse(receipt.has("txId"))
    }

    @Test
    fun sdkProposalAmountMustExactlyMatchApprovedAmount() = runBlocking {
        val review = review(legacy)
        assertEquals(MandateBoundResult.Rejected(MandateError.PROPOSAL_MISMATCH),
            prepareBoundPayment(review, policy, { now }, { _, _ -> null }) {
                sdkProposal().copy(amountZatoshi = legacy.amountZatoshi - 1)
            })
    }

    @Test
    fun separateTestnetRequestRequiresTestnetQuorumAndCommitment() {
        val terms = legacy.copy(network = "testnet", recipient = "utest1fixture")
        val payload = terms.copy(memo = MandateCommitment.effectiveMemo(terms, ByteArray(16)))
        fun approval(index: Int, name: String): MandateApproval {
            val signer = Ed25519Signer()
            val message = payload.signingBytes()
            signer.init(true, Ed25519PrivateKeyParameters(secrets[index], 0))
            signer.update(message, 0, message.size)
            return MandateApproval(name, Base64.getUrlEncoder().withoutPadding().encodeToString(signer.generateSignature()))
        }
        val signed = MandateDocument(payload, listOf(approval(0, "alice"), approval(1, "bob")))
        val verified = MandateTestnetRequest.verify(MandateProposal.serialize(signed), policy.configuration(), now)
        assertEquals(payload.recipient, verified.recipient)
        assertEquals(payload.amountZatoshi, verified.amountZatoshi)
        assertEquals(payload.memo, verified.memo)
        assertTrue(runCatching {
            MandateTestnetRequest.verify(MandateProposal.serialize(signed.copy(approvals = signed.approvals.take(1))), policy.configuration(), now)
        }.isFailure)
        assertTrue(runCatching {
            MandateTestnetRequest.verify(MandateProposal.serialize(signed.copy(payload = payload.copy(network = "mainnet"))),
                policy.configuration(), now)
        }.isFailure)
        assertTrue(runCatching { verified.preparationReceipt(sdkProposal().copy(amountZatoshi = 1)) }.isFailure)
        val receipt = JsonParser.parseString(verified.preparationReceipt(sdkProposal())).asJsonObject
        assertEquals("testnet", receipt.get("network").asString)
        assertEquals(verified.approvedDigest, receipt.get("approvedDigest").asString)
    }

    @Test
    fun settlementReportPreservesEvidenceScopeAndRejectsMismatches() {
        val request = testnetRequest()
        val txId = "a".repeat(64)
        fun report(id: String = txId, amount: Long = request.amountZatoshi, memo: String = request.memo,
                   height: Long = 100, time: Instant? = now) =
            MandateSettlementReport(request, id, height, 102, amount, memo, time)
        val json = JsonParser.parseString(report().toJson()).asJsonObject
        assertEquals(1, json.get("schema").asInt)
        assertEquals(3, json.get("confirmationDepth").asInt)
        assertEquals(request.approvedDigest, json.get("approvedDigest").asString)
        assertFalse(report().toJson().contains(request.memo))
        val checks = json.getAsJsonObject("checks")
        assertEquals("partial", checks.get("settlementCorrespondence").asString)
        assertEquals("insufficient-evidence", checks.get("exactOutputAddress").asString)
        assertEquals("verified", checks.get("authorizationAtBlockTime").asString)
        for ((time, status) in listOf(null to "insufficient-evidence", now.plusSeconds(600) to "failed")) {
            val historical = JsonParser.parseString(report(time = time).toJson()).asJsonObject
            assertEquals(status, historical.getAsJsonObject("checks").get("authorizationAtBlockTime").asString)
        }
        assertTrue(runCatching { report(id = "invalid") }.isFailure)
        assertTrue(runCatching { report(amount = 1) }.isFailure)
        assertTrue(runCatching { report(memo = "different memo") }.isFailure)
        assertTrue(runCatching { report(height = 103) }.isFailure)
    }

    @Test
    fun executionReservationSurvivesConcurrentAttemptsAndUnknownOutcome() {
        val request = testnetRequest()
        var stored: String? = null
        fun ledger() = MandateExecutionLedger({ stored }, { stored = it }, { now })
        val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            val reserve = java.util.concurrent.Callable {
                runCatching { ledger().reserve(request, sdkProposal()) }.isSuccess
            }
            assertEquals(1, pool.invokeAll(listOf(reserve, reserve)).count { it.get() })
        } finally {
            pool.shutdownNow()
        }

        val restarted = ledger()
        assertEquals("reserved", restarted.snapshot()?.status)
        assertTrue(runCatching { restarted.reserve(request, sdkProposal()) }.isFailure)
        val txId = "a".repeat(64)
        val competing = testnetRequest("different terms")
        assertEquals(request.id, competing.id)
        assertTrue(runCatching { restarted.submitted(competing.approvedDigest, txId) }.isFailure)
        assertTrue(runCatching { restarted.submitted(request.approvedDigest, "invalid") }.isFailure)
        assertEquals("reserved", ledger().snapshot()?.status)
        restarted.submitted(request.approvedDigest, txId)
        assertTrue(runCatching { restarted.confirmed(request.approvedDigest, "b".repeat(64), 100) }.isFailure)
        val confirmed = restarted.confirmed(request.approvedDigest, txId, 100)
        assertEquals(confirmed, ledger().confirmed(request.approvedDigest, txId, 100))
        assertTrue(runCatching { ledger().confirmed(request.approvedDigest, txId, 101) }.isFailure)
        assertTrue(runCatching { ledger().reserve(request, sdkProposal()) }.isFailure)
    }

    @Test
    fun expiredReservationAndFailedStorageCannotAuthorizeBroadcast() {
        val request = testnetRequest()
        val expired = MandateExecutionLedger({ null }, { throw AssertionError("Unexpected write") }, { now.plusSeconds(600) })
        assertTrue(runCatching { expired.reserve(request, sdkProposal()) }.exceptionOrNull() is IllegalArgumentException)
        val unavailable = MandateExecutionLedger({ null }, { error("Storage unavailable") }, { now })
        assertTrue(runCatching { unavailable.reserve(request, sdkProposal()) }.isFailure)
    }

    private fun testnetRequest(purpose: String = legacy.purpose): MandateTestnetRequest {
        val terms = legacy.copy(network = "testnet", recipient = "utest1fixture", purpose = purpose)
        val payload = terms.copy(memo = MandateCommitment.effectiveMemo(terms, ByteArray(16)))
        val approvals = listOf("alice", "bob").mapIndexed { index, name ->
            val signer = Ed25519Signer()
            val message = payload.signingBytes()
            signer.init(true, Ed25519PrivateKeyParameters(secrets[index], 0))
            signer.update(message, 0, message.size)
            MandateApproval(name, Base64.getUrlEncoder().withoutPadding().encodeToString(signer.generateSignature()))
        }
        val document = MandateProposal.serialize(MandateDocument(payload, approvals))
        return MandateTestnetRequest.verifyHistorical(document, policy.configuration())
    }

    private fun sdkProposal() = MandateSdkProposal(legacy.amountZatoshi, 10_000, 1, "a".repeat(64))

    private fun signed(document: MandateDocument, key: ByteArray) =
        (MandateProposal.sign(document, policy, key, now) as MandateInspection.Valid).document

    private suspend fun review(payload: MandatePayload): MandatePaymentReview {
        val document = signed(signed(MandateDocument(payload, emptyList()), secrets[0]), secrets[1])
        return (MandatePaymentReview.prepare(verifier, MandateProposal.serialize(document), { now }) { _, _ -> null }
            as MandatePreparation.Ready).review
    }
}
