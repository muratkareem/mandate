package io.horizontalsystems.walletkit.modules.mandate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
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
import io.horizontalsystems.walletkit.uiv3.components.controls.ButtonVariant
import io.horizontalsystems.walletkit.uiv3.components.controls.HSButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

@Composable
internal fun MandatePreparationReceipt(
    result: MandateBoundResult.Prepared,
    review: MandatePaymentReview,
    policy: MandatePolicy,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val level = App.userManager.currentUserLevelFlow.value
    var saving by remember(result) { mutableStateOf(false) }
    var message by remember(result) { mutableStateOf<Int?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && !saving) {
            saving = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        check(!App.lockGate.isLocked && App.userManager.currentUserLevelFlow.value == level)
                        val verified = review.reverify(policy, Instant.now()) as? MandateResult.Verified
                        check(verified?.payload == result.payment.payload)
                        context.contentResolver.openOutputStream(uri, "wt")?.use {
                            it.write(result.preparationReceipt().encodeToByteArray())
                        } ?: error("Receipt unavailable")
                    }
                    message = R.string.Mandate_PreparationSaved
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = R.string.Mandate_ReceiptExportError
                } finally {
                    saving = false
                }
            }
        }
    }
    Text(
        stringResource(if (result.proposalFee != null) R.string.Mandate_SdkProposal else R.string.Mandate_BoundPrepared),
        modifier = Modifier.padding(top = 12.dp),
        style = ComposeAppTheme.typography.body,
        color = ComposeAppTheme.colors.jacob,
    )
    result.proposalFee?.let {
        Text(stringResource(R.string.Mandate_ProposalFee, it.stripTrailingZeros().toPlainString()),
            color = ComposeAppTheme.colors.leah, style = ComposeAppTheme.typography.body)
    }
    MandateSecondaryText(R.string.Mandate_ApprovedDigest)
    SelectionContainer {
        Text(result.payment.digest, color = ComposeAppTheme.colors.leah, style = ComposeAppTheme.typography.identifier)
    }
    HSButton(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        variant = ButtonVariant.Secondary,
        title = stringResource(R.string.Mandate_ExportPreparation),
        enabled = !saving,
        onClick = { picker.launch("mandate-${result.payment.payload.id}-preparation.json") },
    )
    message?.let { MandateSecondaryText(it) }
}
