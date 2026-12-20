package io.horizontalsystems.walletkit.modules.mandate

import android.content.Context
import com.google.gson.Gson

/** A durable one-shot guard. An uncertain submission remains reserved until reconciled. */
class MandateExecutionLedger(context: Context, session: String, level: Int) {
    private val file: MandatePrivateFile
    private val gson = Gson()

    init {
        require(Regex("mandate_funded_[a-f0-9]{16}").matches(session))
        file = MandatePrivateFile(context, "execution-$session", level)
    }

    fun snapshot(): MandateExecutionRecord? = synchronized(lock) { read() }

    fun reserve(request: MandateTestnetRequest, proposal: MandateSdkProposal): MandateExecutionRecord = synchronized(lock) {
        require(proposal.matches(request.amountZatoshi))
        check(read() == null) { "Mandate execution already reserved; reconcile before any further action" }
        val record = MandateExecutionRecord(
            1, request.id, request.committee, "testnet", request.approvedDigest,
            proposal.proposalDigest, request.recipient, request.amountZatoshi,
            proposal.feeZatoshi, "reserved", null, null,
        )
        write(record)
        record
    }

    fun submitted(digest: String, txId: String): MandateExecutionRecord = synchronized(lock) {
        require(Regex("[0-9a-f]{64}").matches(txId))
        val prior = checkNotNull(read())
        check(prior.approvedDigest == digest && prior.status == "reserved")
        prior.copy(status = "submitted", txId = txId).also(::write)
    }

    fun confirmed(digest: String, txId: String, height: Long): MandateExecutionRecord = synchronized(lock) {
        require(height > 0)
        val prior = checkNotNull(read())
        check(prior.approvedDigest == digest && prior.txId == txId && prior.status == "submitted")
        prior.copy(status = "confirmed", confirmedHeight = height).also(::write)
    }

    private fun read(): MandateExecutionRecord? {
        if (!file.exists()) return null
        val record = gson.fromJson(file.read(), MandateExecutionRecord::class.java)
        require(record.schema == 1 && record.network == "testnet")
        require(record.status in setOf("reserved", "submitted", "confirmed"))
        require(Regex("[0-9a-f]{64}").matches(record.approvedDigest))
        require(Regex("[0-9a-f]{64}").matches(record.proposalDigest))
        return record
    }

    private fun write(record: MandateExecutionRecord) = file.write(gson.toJson(record))

    companion object { private val lock = Any() }
}

data class MandateExecutionRecord(
    val schema: Int,
    val mandateId: String,
    val committee: String,
    val network: String,
    val approvedDigest: String,
    val proposalDigest: String,
    val recipient: String,
    val amountZatoshi: Long,
    val feeZatoshi: Long,
    val status: String,
    val txId: String?,
    val confirmedHeight: Long?,
)
