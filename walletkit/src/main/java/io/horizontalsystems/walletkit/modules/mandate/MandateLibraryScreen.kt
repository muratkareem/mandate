package io.horizontalsystems.walletkit.modules.mandate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.AlertDialog
import androidx.compose.material.Text
import androidx.compose.material.TextButton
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.Instant

@Composable
internal fun MandateLibraryScreen(policy: MandatePolicy, onOpen: (MandateDocument) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val verifier = remember(policy) { MandateVerifier(policy, "mainnet") }
    val level = App.userManager.currentUserLevelFlow.value
    var records by remember { mutableStateOf<List<Pair<MandateDocument, MandateInspection>>?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var removal by remember { mutableStateOf<MandateDocument?>(null) }
    var busy by remember { mutableStateOf(false) }
    var observedAt by remember { mutableStateOf(Instant.now()) }
    val inspections = records.orEmpty().map { (document, result) ->
        val status = if (result is MandateInspection.Valid && document.payload.expiresAt <= observedAt.epochSecond) {
            MandateInspection.Invalid(MandateError.EXPIRED)
        } else result
        document to status
    }
    val approvedAmount = inspections.filter { (_, result) -> result is MandateInspection.Valid && result.quorum }
        .fold(BigDecimal.ZERO) { total, (document, _) -> total + BigDecimal.valueOf(document.payload.amountZatoshi, 8) }

    LaunchedEffect(policy.id) {
        try {
            records = withContext(Dispatchers.IO) {
                MandateProposalLibrary.load(context, policy, level).map {
                    it to verifier.inspect(MandateProposal.serialize(it), Instant.now())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = R.string.Mandate_LibraryError
        }
    }
    LaunchedEffect(records) {
        while (true) {
            observedAt = Instant.now()
            val nextExpiry = records.orEmpty().map { it.first.payload.expiresAt }
                .filter { it > observedAt.epochSecond }.minOrNull() ?: break
            delay((nextExpiry - observedAt.epochSecond) * 1_000)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.Mandate_ApprovedTotal, approvedAmount.stripTrailingZeros().toPlainString()),
            color = ComposeAppTheme.colors.leah, style = ComposeAppTheme.typography.title3,
        )
        MandateSecondaryText(R.string.Mandate_LibraryInfo)
        if (records?.isEmpty() == true) MandateSecondaryText(R.string.Mandate_NoProposals)
        error?.let { MandateErrorText(it) }
        inspections.forEach { (document, result) ->
            HsDivider()
            val status = when (result) {
                is MandateInspection.Valid -> if (result.quorum) R.string.Mandate_Verified else R.string.Mandate_WaitingApprovals
                is MandateInspection.Invalid -> result.error.messageId()
            }
            Text(document.payload.purpose, style = ComposeAppTheme.typography.body, color = ComposeAppTheme.colors.leah)
            Text(
                BigDecimal.valueOf(document.payload.amountZatoshi, 8).stripTrailingZeros().toPlainString() + " ZEC",
                style = ComposeAppTheme.typography.title3, color = ComposeAppTheme.colors.leah,
            )
            MandateSecondaryText(status)
            if (result is MandateInspection.Valid) {
                HSButton(Modifier.fillMaxWidth(), title = stringResource(R.string.Mandate_Proposal),
                    variant = ButtonVariant.Secondary, enabled = !busy, onClick = {
                        when (val latest = verifier.inspect(MandateProposal.serialize(document), Instant.now())) {
                            is MandateInspection.Valid -> onOpen(latest.document)
                            is MandateInspection.Invalid -> error = latest.error.messageId()
                        }
                    })
            }
            HSButton(Modifier.fillMaxWidth(), title = stringResource(R.string.Mandate_RemoveProposal),
                variant = ButtonVariant.Secondary, enabled = !busy, onClick = { removal = document })
        }
    }
    removal?.let { document ->
        AlertDialog(
            onDismissRequest = { removal = null },
            title = { Text(stringResource(R.string.Mandate_RemoveProposal)) },
            text = { Text(stringResource(R.string.Mandate_RemoveProposalInfo)) },
            confirmButton = {
                TextButton(onClick = {
                    if (busy) return@TextButton
                    removal = null
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { MandateProposalLibrary.remove(context, policy, document.payload.id, level) }
                            records = records?.filterNot { (saved, _) -> saved.payload.id == document.payload.id }
                            error = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = R.string.Mandate_LibraryError
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(stringResource(R.string.Mandate_RemoveProposal)) }
            },
            dismissButton = { TextButton(onClick = { removal = null }) { Text(stringResource(R.string.Button_Cancel)) } },
        )
    }
}
