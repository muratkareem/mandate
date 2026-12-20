package io.horizontalsystems.walletkit.modules.mandate

import android.content.Context
import com.google.gson.Gson
import java.time.Instant

/** A durable one-shot guard. An uncertain submission remains reserved until reconciled. */
class MandateExecutionLedger internal constructor(
    private val readStored: () -> String?,
    private val writeStored: (String) -> Unit,
    private val now: () -> Instant,
) {
    constructor(context: Context, session: String, level: Int) : this(executionFile(context, session, level))

    private constructor(file: MandatePrivateFile) : this(
        { if (file.exists()) file.read() else null }, file::write, Instant::now,
    )

    private val gson = Gson()

    fun snapshot(): MandateExecutionRecord? = synchronized(lock) { read() }

    fun reserve(request: MandateTestnetRequest, proposal: MandateSdkProposal): MandateExecutionRecord = synchronized(lock) {
        require(request.isAuthorizedAt(now()))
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
        check(prior.approvedDigest == digest && prior.txId == txId)
        if (prior.status == "confirmed") {
            check(prior.confirmedHeight == height)
            return@synchronized prior
        }
        check(prior.status == "submitted")
        prior.copy(status = "confirmed", confirmedHeight = height).also(::write)
    }

    private fun read(): MandateExecutionRecord? {
        val stored = readStored() ?: return null
        val record = checkNotNull(gson.fromJson(stored, MandateExecutionRecord::class.java))
        require(record.schema == 1 && record.network == "testnet")
        require(Regex("[0-9a-f]{64}").matches(record.approvedDigest))
        require(Regex("[0-9a-f]{64}").matches(record.proposalDigest))
        require(when (record.status) {
            "reserved" -> record.txId == null && record.confirmedHeight == null
            "submitted" -> record.txId?.matches(Regex("[0-9a-f]{64}")) == true && record.confirmedHeight == null
            "confirmed" -> record.txId?.matches(Regex("[0-9a-f]{64}")) == true &&
                (record.confirmedHeight ?: 0) > 0
            else -> false
        })
        return record
    }

    private fun write(record: MandateExecutionRecord) = writeStored(gson.toJson(record))

    companion object {
        private val lock = Any()

        private fun executionFile(context: Context, session: String, level: Int): MandatePrivateFile {
            require(Regex("mandate_funded_[a-f0-9]{16}").matches(session))
            return MandatePrivateFile(context, "execution-$session", level)
        }
    }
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
