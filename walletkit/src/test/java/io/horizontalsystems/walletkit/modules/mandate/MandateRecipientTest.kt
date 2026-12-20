package io.horizontalsystems.walletkit.modules.mandate

import io.horizontalsystems.walletkit.core.chain.SendMemoSupport
import io.horizontalsystems.walletkit.modules.memo.MemoVisibility
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class MandateRecipientTest {
    @Test
    fun missingShieldedCapabilityFailsEvenWithoutMemo() = runBlocking {
        for (memo in listOf("", "materials")) {
            assertEquals(MandateError.SHIELDED, checkRecipientMemo(memo) { null })
        }
    }

    @Test
    fun encryptedCapabilityRespectsUtf8Limit() = runBlocking {
        val support = SendMemoSupport(maxBytes = 512, visibility = MemoVisibility.Encrypted)
        assertEquals(null, checkRecipientMemo("") { support })
        assertEquals(null, checkRecipientMemo("é".repeat(256)) { support })
        assertEquals(MandateError.SHIELDED, checkRecipientMemo("é".repeat(257)) { support })
    }
}
