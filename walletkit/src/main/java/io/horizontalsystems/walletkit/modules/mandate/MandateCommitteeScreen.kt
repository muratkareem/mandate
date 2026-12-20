package io.horizontalsystems.walletkit.modules.mandate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.ui.compose.ComposeAppTheme
import io.horizontalsystems.walletkit.ui.compose.components.HsDivider
import io.horizontalsystems.walletkit.uiv3.components.controls.ButtonVariant
import io.horizontalsystems.walletkit.uiv3.components.controls.HSButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MandateCommitteeScreen(active: MandatePolicy?, onTrust: (MandatePolicy) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val level = App.userManager.currentUserLevelFlow.value
    var publicIdentity by remember { mutableStateOf<String?>(null) }
    var keys by remember { mutableStateOf(List(3) { "" }) }
    var candidate by remember { mutableStateOf<MandatePolicy?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var exportedPolicy by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            publicIdentity = withContext(Dispatchers.IO) { MandateApprovalKey.publicIdentity(context) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = R.string.Mandate_ApprovalKeyError
        }
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            candidate = null
            try {
                val contents = context.contentResolver.readMandate(uri) ?: error("Invalid policy")
                candidate = MandateCommittee.decode(contents)
                error = null
            } catch (_: Exception) {
                error = R.string.Mandate_CommitteeError
            }
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val configuration = exportedPolicy
        exportedPolicy = null
        if (uri != null && configuration != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use {
                            it.write(configuration.encodeToByteArray())
                        } ?: error("Policy file unavailable")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = R.string.Mandate_ExportError
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.Mandate_TrustedCommittee), color = ComposeAppTheme.colors.leah,
            style = ComposeAppTheme.typography.title3)
        if (active != null) {
            CommitteeConfiguration(active)
            HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
                title = stringResource(R.string.Mandate_ExportCommittee),
                onClick = {
                    exportedPolicy = active.configuration()
                    exportPicker.launch("mandate-committee.txt")
                })
        } else {
            MandateErrorText(R.string.Mandate_CommitteeError)
        }
        HsDivider()
        Text(stringResource(R.string.Mandate_DeviceKey), color = ComposeAppTheme.colors.leah,
            style = ComposeAppTheme.typography.section)
        MandateSecondaryText(R.string.Mandate_DeviceKeyInfo)
        val identity = publicIdentity
        if (identity == null) {
            HSButton(Modifier.fillMaxWidth(), title = stringResource(R.string.Mandate_GenerateKey),
                enabled = !busy, onClick = {
                    if (busy) return@HSButton
                    busy = true
                    scope.launch {
                        try {
                            publicIdentity = withContext(Dispatchers.IO) { MandateApprovalKey.generateIdentity(context, level) }
                            error = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = R.string.Mandate_ApprovalKeyError
                        } finally {
                            busy = false
                        }
                    }
                })
        } else {
            SelectionContainer { Text(identity, style = ComposeAppTheme.typography.identifier, color = ComposeAppTheme.colors.leah) }
        }
        HsDivider()
        Text(stringResource(R.string.Mandate_ConfigureCommittee), color = ComposeAppTheme.colors.leah,
            style = ComposeAppTheme.typography.section)
        MandateSecondaryText(R.string.Mandate_CommitteeTrustInfo)
        MandatePolicy.standardMembers.forEachIndexed { index, name ->
            Text(name, style = ComposeAppTheme.typography.subhead, color = ComposeAppTheme.colors.leah)
            ProposalInput(R.string.Mandate_PublicKey, keys[index], 43) { value ->
                keys = keys.toMutableList().also { it[index] = value }
                candidate = null
            }
        }
        HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
            title = stringResource(R.string.Mandate_ReviewCommittee), enabled = keys.all { it.isNotBlank() },
            onClick = {
                try {
                    candidate = MandatePolicy.createCommittee(MandatePolicy.standardMembers.zip(keys).toMap())
                    error = null
                } catch (_: IllegalArgumentException) {
                    error = R.string.Mandate_CommitteeError
                }
            })
        HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
            title = stringResource(R.string.Mandate_ImportCommittee),
            onClick = { importPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) })
        HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
            title = stringResource(R.string.Mandate_UseDemoCommittee),
            onClick = {
                candidate = MandateCommittee.bundled(context)
                error = if (candidate == null) R.string.Mandate_CommitteeError else null
            })
        candidate?.let { proposed ->
            HsDivider()
            MandateSecondaryText(R.string.Mandate_CommitteeConfirmInfo)
            CommitteeConfiguration(proposed)
            HSButton(Modifier.fillMaxWidth(), title = stringResource(R.string.Mandate_TrustCommittee),
                onClick = {
                    try {
                        onTrust(MandateCommittee.trust(context, proposed))
                        candidate = null
                        error = null
                    } catch (_: Exception) {
                        error = R.string.Mandate_CommitteeError
                    }
                })
        }
        error?.let { MandateErrorText(it) }
    }
}

@Composable
private fun CommitteeConfiguration(policy: MandatePolicy) {
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(policy.id, style = ComposeAppTheme.typography.identifier, color = ComposeAppTheme.colors.jacob)
            policy.memberIds.forEach { name ->
                Text(name, style = ComposeAppTheme.typography.subhead, color = ComposeAppTheme.colors.grey)
                Text(policy.publicKeyText(name), style = ComposeAppTheme.typography.identifier,
                    color = ComposeAppTheme.colors.leah)
            }
        }
    }
}
