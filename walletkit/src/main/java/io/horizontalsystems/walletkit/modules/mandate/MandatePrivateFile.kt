package io.horizontalsystems.walletkit.modules.mandate

import android.content.Context
import android.util.AtomicFile
import io.horizontalsystems.walletkit.core.App
import java.io.File

// Duress PIN levels must not expose the primary committee identity or its proposals.
internal class MandatePrivateFile(
    context: Context,
    name: String,
    private val level: Int = App.userManager.currentUserLevelFlow.value,
) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "$PREFIX$level-$name"))

    fun exists(): Boolean = file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()

    fun read(): String {
        checkAccess()
        return App.encryptionManager.decrypt(file.readFully().decodeToString()).also { checkAccess() }
    }

    fun write(value: String) {
        checkAccess()
        val encrypted = App.encryptionManager.encrypt(value)
        checkAccess()
        val stream = file.startWrite()
        try {
            stream.write(encrypted.encodeToByteArray())
            checkAccess()
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    private fun checkAccess() {
        check(!App.lockGate.isLocked && App.userManager.currentUserLevelFlow.value == level)
    }

    companion object {
        private const val PREFIX = "mandate-v13-"

        fun clearAll(context: Context) {
            context.noBackupFilesDir.listFiles()?.filter { it.isFile && it.name.startsWith(PREFIX) }
                ?.forEach { it.delete() }
        }
    }
}
