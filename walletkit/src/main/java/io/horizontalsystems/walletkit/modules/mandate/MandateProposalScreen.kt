package io.horizontalsystems.walletkit.modules.mandate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.ui.compose.ComposeAppTheme
import io.horizontalsystems.walletkit.ui.compose.WalletUi
import io.horizontalsystems.walletkit.ui.compose.components.HsDivider
import io.horizontalsystems.walletkit.uiv3.components.controls.ButtonVariant
import io.horizontalsystems.walletkit.uiv3.components.controls.HSButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant

@Composable
internal fun MandateProposalForm(policy: MandatePolicy, onCreated: (MandateDocument) -> Unit) {
    var purpose by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }
    var memo by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("24") }
    var error by remember { mutableStateOf<MandateError?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MandateSecondaryText(R.string.Mandate_NewProposalInfo)
        ProposalInput(R.string.Mandate_Purpose, purpose, 240) { purpose = it }
        ProposalInput(R.string.Mandate_ProposalAmount, amount, 24, KeyboardType.Decimal) { amount = it }
        ProposalInput(R.string.Mandate_Recipient, recipient, 1024) { recipient = it }
        ProposalInput(R.string.Mandate_Memo, memo, 403) { memo = it }
        ProposalInput(R.string.Mandate_ValidityHours, hours, 3, KeyboardType.Number) { hours = it }
        MandateSecondaryText(R.string.Mandate_CommitmentInfo)
        error?.let { MandateErrorText(if (it == MandateError.MALFORMED) R.string.Mandate_ErrorProposalInput else it.messageId()) }
        HSButton(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.Mandate_CreateProposal),
            enabled = !checking && purpose.isNotBlank() && amount.isNotBlank() && recipient.isNotBlank(),
            loadingIndicator = checking,
            onClick = {
                if (checking) return@HSButton
                checking = true
                scope.launch {
                    try {
                        val proposal = try {
                            MandateProposal.create(policy, recipient.trim(), amount, purpose, memo, hours.toLong(), Instant.now())
                        } catch (_: IllegalArgumentException) {
                            error = MandateError.MALFORMED
                            return@launch
                        } catch (_: ArithmeticException) {
                            error = MandateError.AMOUNT
                            return@launch
                        }
                        error = withContext(Dispatchers.IO) {
                            validateZcash(proposal.payload.recipient, proposal.payload.memo)
                        }
                        if (error == null && !App.lockGate.isLocked && lifecycle.currentState == Lifecycle.State.RESUMED) {
                            onCreated(proposal)
                        }
                    } finally {
                        checking = false
                    }
                }
            },
        )
    }
}

@Composable
internal fun ProposalInput(
    label: Int,
    value: String,
    maxLength: Int,
    keyboard: KeyboardType = KeyboardType.Text,
    onChanged: (String) -> Unit,
) {
    val colors = ComposeAppTheme.colors
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = value,
        onValueChange = { if (it.length <= maxLength) onChanged(it) },
        label = { Text(stringResource(label)) },
        textStyle = ComposeAppTheme.typography.body,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = WalletUi.control,
        singleLine = keyboard != KeyboardType.Text,
        colors = TextFieldDefaults.outlinedTextFieldColors(
            textColor = colors.leah, backgroundColor = colors.lawrence,
            focusedBorderColor = colors.jacob, unfocusedBorderColor = colors.line,
            focusedLabelColor = colors.jacob, unfocusedLabelColor = colors.grey,
            cursorColor = colors.jacob,
        ),
    )
}

@Composable
internal fun MandateProposalDetails(
    navigation: HSNavigation,
    policy: MandatePolicy,
    document: MandateDocument,
    onChanged: (MandateDocument) -> Unit,
    onReview: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val verifier = remember(policy) { MandateVerifier(policy, "mainnet") }
    var checking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var exported by remember { mutableStateOf(false) }
    var savedLocally by remember { mutableStateOf(false) }
    var member by remember { mutableStateOf<String?>(null) }
    var keyInstalled by remember { mutableStateOf(MandateApprovalKey.exists(context, policy)) }
    var exportDocument by remember { mutableStateOf<String?>(null) }
    val signers = document.approvals.map { it.signer }
    val quorum = signers.size >= MandatePolicy.REQUIRED_APPROVALS
    val expectedLevel = App.userManager.currentUserLevelFlow.value

    fun accept(result: MandateInspection) {
        when (result) {
            is MandateInspection.Valid -> {
                onChanged(result.document)
                message = null
                savedLocally = false
            }
            is MandateInspection.Invalid -> message = result.error.messageId()
        }
    }

    LaunchedEffect(keyInstalled, policy.id) {
        member = try {
            withContext(Dispatchers.IO) {
                MandateApprovalKey.member(context, policy)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            message = R.string.Mandate_ApprovalKeyError
            null
        }
    }

    val mergePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !checking) {
            checking = true
            scope.launch {
                try {
                    val merged = withContext(Dispatchers.IO) {
                        val text = context.contentResolver.readMandate(uri)
                            ?: return@withContext MandateInspection.Invalid(MandateError.MALFORMED)
                        when (val incoming = verifier.inspect(text, Instant.now())) {
                            is MandateInspection.Invalid -> incoming
                            is MandateInspection.Valid -> MandateProposal.merge(document, incoming.document, verifier, Instant.now())
                        }
                    }
                    accept(merged)
                } finally {
                    checking = false
                }
            }
        }
    }
    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !checking && !keyInstalled) {
            checking = true
            scope.launch {
                try {
                    member = withContext(Dispatchers.IO) { MandateApprovalKey.import(context, policy, uri, expectedLevel) }
                    keyInstalled = true
                    message = null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = R.string.Mandate_ApprovalKeyError
                } finally {
                    checking = false
                }
            }
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val serialized = exportDocument
        exportDocument = null
        if (uri != null && serialized != null && !checking) {
            checking = true
            scope.launch {
                try {
                    check(!App.lockGate.isLocked && App.userManager.currentUserLevelFlow.value == expectedLevel)
                    withContext(Dispatchers.IO) {
                        val result = verifier.inspect(serialized, Instant.now())
                        check(result is MandateInspection.Valid)
                        check(!App.lockGate.isLocked && App.userManager.currentUserLevelFlow.value == expectedLevel)
                        context.contentResolver.openOutputStream(uri, "wt")?.use {
                            it.write(serialized.encodeToByteArray())
                        } ?: error("Document unavailable")
                    }
                    exported = true
                    message = null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = R.string.Mandate_ExportError
                } finally {
                    checking = false
                }
            }
        }
    }
    val approve = navigation.authorizedAction {
        val signer = member
        if (signer != null && signer !in signers && !checking && App.userManager.currentUserLevelFlow.value == expectedLevel) {
            checking = true
            scope.launch {
                try {
                    // PIN confirmation can deliver its result before the review entry resumes.
                    val resumed = withTimeoutOrNull(5_000) {
                        lifecycle.currentStateFlow.first { it == Lifecycle.State.RESUMED }
                    }
                    if (resumed == null) return@launch
                    val validation = withContext(Dispatchers.IO) {
                        validateZcash(document.payload.recipient, document.payload.memo)
                    }
                    if (validation != null) {
                        message = validation.messageId()
                        return@launch
                    }
                    if (App.lockGate.isLocked || App.userManager.currentUserLevelFlow.value != expectedLevel ||
                        lifecycle.currentState != Lifecycle.State.RESUMED) return@launch
                    val signed = withContext(Dispatchers.IO) {
                        check(App.userManager.currentUserLevelFlow.value == expectedLevel)
                        MandateApprovalKey.use(context, policy, expectedLevel) { secret ->
                            check(MandateProposal.signerFor(policy, secret) == signer)
                            MandateProposal.sign(document, policy, secret, Instant.now())
                        }
                    }
                    if (!App.lockGate.isLocked && App.userManager.currentUserLevelFlow.value == expectedLevel &&
                        lifecycle.currentState == Lifecycle.State.RESUMED) accept(signed)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    message = R.string.Mandate_ApprovalKeyError
                } finally {
                    checking = false
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(if (quorum) R.string.Mandate_Verified else R.string.Mandate_WaitingApprovals),
            style = ComposeAppTheme.typography.title3,
            color = if (quorum) ComposeAppTheme.colors.remus else ComposeAppTheme.colors.jacob,
        )
        MandateTerms(document.payload) { Committee(policy.memberIds, signers) }
        HsDivider()
        MandateSecondaryText(R.string.Mandate_ApprovalKeyInfo)
        message?.let { MandateErrorText(it) }
        if (exported) MandateSecondaryText(R.string.Mandate_Exported)
        if (savedLocally) MandateSecondaryText(R.string.Mandate_ProposalSaved)
        if (quorum) {
            HSButton(Modifier.fillMaxWidth(), title = stringResource(R.string.Mandate_Review),
                enabled = !checking, onClick = onReview)
        }
        val signer = member
        if (signer != null && signer !in signers) {
            HSButton(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.Mandate_ApproveAs, signer),
                enabled = !checking,
                onClick = {
                    if (!checking && navigation.lastOrNull() == MandatesPage) approve()
                },
            )
        } else if (signer == null && !keyInstalled) {
            HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
                title = stringResource(R.string.Mandate_ImportApprovalKey), enabled = !checking,
                onClick = { keyPicker.launch(arrayOf("*/*")) })
        }
        HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
            title = stringResource(R.string.Mandate_MergeApprovals), enabled = !checking && signers.size < policy.memberIds.size,
            onClick = { mergePicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
        HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
            title = stringResource(R.string.Mandate_ExportProposal), enabled = !checking,
            onClick = {
                exported = false
                exportDocument = MandateProposal.serialize(document)
                exportPicker.launch("mandate-${document.payload.id}.json")
            })
        HSButton(Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary,
            title = stringResource(R.string.Mandate_SaveProposal), enabled = !checking,
            onClick = {
                if (checking) return@HSButton
                checking = true
                scope.launch {
                    try {
                        val saved = withContext(Dispatchers.IO) {
                            MandateProposalLibrary.save(context, policy, document, Instant.now(), expectedLevel)
                        }
                        accept(saved)
                        if (saved is MandateInspection.Valid) savedLocally = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = R.string.Mandate_LibraryError
                    } finally {
                        checking = false
                    }
                }
            })
    }
}

@Composable
internal fun MandateSecondaryText(label: Int) =
    Text(stringResource(label), color = ComposeAppTheme.colors.grey, style = ComposeAppTheme.typography.subhead)

@Composable
internal fun MandateErrorText(label: Int) =
    Text(stringResource(label), color = ComposeAppTheme.colors.lucian, style = ComposeAppTheme.typography.subhead)
