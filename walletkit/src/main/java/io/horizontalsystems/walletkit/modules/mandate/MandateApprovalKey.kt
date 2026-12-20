package io.horizontalsystems.walletkit.modules.mandate

import android.content.Context
import android.net.Uri
import io.horizontalsystems.walletkit.core.App
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import java.security.SecureRandom
import java.util.Base64

internal object MandateApprovalKey {
    // RFC 8410: Ed25519 PKCS#8 PrivateKeyInfo containing the 32-byte seed only.
    private val prefix = byteArrayOf(0x30, 0x2e, 0x02, 0x01, 0x00, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x04, 0x22, 0x04, 0x20)

    fun decodePkcs8(data: ByteArray): ByteArray {
        val der = if (data.size == 48) data else {
            val text = data.decodeToString(throwOnInvalidSequence = true).trim()
            require(text.startsWith("-----BEGIN PRIVATE KEY-----") && text.endsWith("-----END PRIVATE KEY-----"))
            Base64.getDecoder().decode(text.removePrefix("-----BEGIN PRIVATE KEY-----")
                .removeSuffix("-----END PRIVATE KEY-----").filterNot(Char::isWhitespace))
        }
        return try {
            require(der.size == 48 && der.copyOfRange(0, prefix.size).contentEquals(prefix))
            der.copyOfRange(prefix.size, der.size)
        } finally {
            if (der !== data) der.fill(0)
        }
    }

    private fun file(context: Context, policy: MandatePolicy, level: Int) =
        MandatePrivateFile(context, "approval-${policy.id}", level)

    private fun deviceFile(context: Context, level: Int = App.userManager.currentUserLevelFlow.value) =
        MandatePrivateFile(context, "device-approval-key", level)

    fun exists(context: Context, policy: MandatePolicy): Boolean {
        return file(context, policy, App.userManager.currentUserLevelFlow.value).exists()
    }

    @Synchronized
    fun generateIdentity(context: Context, level: Int): String {
        check(!App.lockGate.isLocked)
        val destination = deviceFile(context, level)
        check(!destination.exists())
        val secret = ByteArray(32).also(SecureRandom()::nextBytes)
        return try {
            destination.write(Base64.getEncoder().encodeToString(secret))
            publicIdentity(secret)
        } finally {
            secret.fill(0)
        }
    }

    @Synchronized
    fun publicIdentity(context: Context): String? {
        val device = deviceFile(context)
        return if (device.exists()) readSecret(device, ::publicIdentity) else null
    }

    private fun publicIdentity(secret: ByteArray): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(Ed25519PrivateKeyParameters(secret, 0).generatePublicKey().encoded)

    @Synchronized
    fun member(context: Context, policy: MandatePolicy): String? {
        val level = App.userManager.currentUserLevelFlow.value
        val imported = file(context, policy, level)
        val device = deviceFile(context, level)
        val source = when {
            imported.exists() -> imported
            device.exists() -> device
            else -> return null
        }
        return readSecret(source) { MandateProposal.signerFor(policy, it) }
    }

    @Synchronized
    fun import(context: Context, policy: MandatePolicy, uri: Uri, level: Int): String {
        check(!App.lockGate.isLocked && App.userManager.currentUserLevelFlow.value == level)
        val destination = file(context, policy, level)
        check(!destination.exists() && member(context, policy) == null)
        val data = ByteArray(1025)
        val size = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                var length = 0
                while (length < data.size) {
                    val count = input.read(data, length, data.size - length)
                    if (count < 0) break
                    require(count > 0)
                    length += count
                }
                length
            } ?: error("Missing approval key")
        } catch (e: Exception) {
            data.fill(0)
            throw e
        }
        val encoded = data.copyOf(size)
        data.fill(0)
        val secret = try {
            require(size in 1..1024)
            decodePkcs8(encoded)
        } finally {
            encoded.fill(0)
        }
        try {
            val member = MandateProposal.signerFor(policy, secret) ?: error("Untrusted approval key")
            destination.write(Base64.getEncoder().encodeToString(secret))
            return member
        } finally {
            secret.fill(0)
        }
    }

    @Synchronized
    fun <T> use(context: Context, policy: MandatePolicy, level: Int, operation: (ByteArray) -> T): T {
        val imported = file(context, policy, level)
        val source = if (imported.exists()) imported else deviceFile(context, level)
        return readSecret(source) {
            check(MandateProposal.signerFor(policy, it) != null)
            operation(it)
        }
    }

    private fun <T> readSecret(source: MandatePrivateFile, operation: (ByteArray) -> T): T {
        check(!App.lockGate.isLocked)
        val secret = Base64.getDecoder().decode(source.read())
        return try {
            check(secret.size == 32)
            check(!App.lockGate.isLocked)
            operation(secret)
        } finally {
            secret.fill(0)
        }
    }
}
