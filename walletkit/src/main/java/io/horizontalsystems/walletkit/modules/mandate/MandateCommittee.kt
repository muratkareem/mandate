package io.horizontalsystems.walletkit.modules.mandate

import android.content.Context

internal object MandateCommittee {
    private const val BUNDLED_ASSET = "mandate-committee.txt"

    private fun file(context: Context) = MandatePrivateFile(context, "trusted-committee")

    fun bundled(context: Context): MandatePolicy? = try {
        context.assets.open(BUNDLED_ASSET).bufferedReader().use { MandatePolicy.parse(it.readText()) }
    } catch (_: Exception) {
        null
    }

    fun active(context: Context): MandatePolicy? = try {
        val stored = file(context)
        if (stored.exists()) decode(stored.read()) else bundled(context)
    } catch (_: Exception) {
        // Loss of the active trust anchor must not silently restore a different policy.
        null
    }

    fun decode(configuration: String): MandatePolicy {
        val imported = MandatePolicy.parse(configuration)
        val expected = MandatePolicy.createCommittee(imported.memberIds.associateWith(imported::publicKeyText))
        require(imported.id == expected.id)
        return expected
    }

    fun trust(context: Context, policy: MandatePolicy): MandatePolicy {
        val checked = decode(policy.configuration())
        file(context).write(checked.configuration())
        return checked
    }
}
