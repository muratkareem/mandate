package io.horizontalsystems.walletkit.modules.mandate

import android.content.Context
import com.google.gson.Gson
import java.time.Instant

internal object MandateProposalLibrary {
    private val gson = Gson()
    private const val MAX_PROPOSALS = 100

    private fun file(context: Context, policy: MandatePolicy, level: Int) =
        MandatePrivateFile(context, "proposals-${policy.id}", level)

    @Synchronized
    fun load(context: Context, policy: MandatePolicy, level: Int): List<MandateDocument> = load(file(context, policy, level), policy)

    private fun load(stored: MandatePrivateFile, policy: MandatePolicy): List<MandateDocument> {
        if (!stored.exists()) return emptyList()
        val records = gson.fromJson(stored.read(), Array<String>::class.java)
        require(records.size <= MAX_PROPOSALS)
        val documents = records.map(::decodeMandate)
        require(documents.all { it.payload.committee == policy.id })
        require(documents.map { it.payload.id }.distinct().size == documents.size)
        return documents.sortedByDescending { it.payload.issuedAt }
    }

    @Synchronized
    fun save(context: Context, policy: MandatePolicy, document: MandateDocument, now: Instant, level: Int): MandateInspection {
        val verifier = MandateVerifier(policy, "mainnet")
        val stored = file(context, policy, level)
        val records = load(stored, policy)
        val result = mergeRecord(records, document, verifier, now)
        if (result is MandateInspection.Valid) {
            val updated = records.filterNot { it.payload.id == document.payload.id } + result.document
            require(updated.size <= MAX_PROPOSALS)
            stored.write(gson.toJson(updated.map(MandateProposal::serialize)))
        }
        return result
    }

    @Synchronized
    fun remove(context: Context, policy: MandatePolicy, id: String, level: Int) {
        val stored = file(context, policy, level)
        val records = load(stored, policy).filterNot { it.payload.id == id }
        stored.write(gson.toJson(records.map(MandateProposal::serialize)))
    }

    fun mergeRecord(
        records: List<MandateDocument>,
        document: MandateDocument,
        verifier: MandateVerifier,
        now: Instant,
    ): MandateInspection {
        val prior = records.singleOrNull { it.payload.id == document.payload.id }
        return if (prior != null) MandateProposal.merge(prior, document, verifier, now)
        else verifier.inspect(MandateProposal.serialize(document), now)
    }
}
