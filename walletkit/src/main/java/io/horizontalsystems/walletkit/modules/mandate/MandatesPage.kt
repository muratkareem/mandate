package io.horizontalsystems.walletkit.modules.mandate

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.marketkit.models.BlockchainType
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.IAdapter
import io.horizontalsystems.walletkit.core.chain.ChainRegistry
import io.horizontalsystems.walletkit.core.chain.SendMemoSupport
import io.horizontalsystems.walletkit.entities.Address
import io.horizontalsystems.walletkit.modules.send.v2.SendRecipientPage
import io.horizontalsystems.walletkit.uiv3.components.controls.ButtonVariant
import java.math.BigDecimal
import io.horizontalsystems.walletkit.modules.memo.MemoVisibility
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nav3.HSPage
import io.horizontalsystems.walletkit.modules.send.address.AddressValidationError
import io.horizontalsystems.walletkit.ui.compose.WalletUi
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import io.horizontalsystems.walletkit.uiv3.components.controls.HSButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.IOException
import java.time.Instant

@Serializable
data object MandatesPage : HSPage() {
    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val level by App.userManager.currentUserLevelFlow.collectAsStateWithLifecycle()
        key(level) {
            MandatesScreen(navigation, level) { navigation.removeLastOrNull() }
        }
    }
}

internal enum class MandateScreen {
    HOME, IMPORT, RESULT, REVIEW, CREATE, PROPOSAL, COMMITTEE, LIBRARY,
}

// Navigation-entry scoped. Keep review data in memory only, never in saved state.
internal class MandateReviewState : ViewModel() {
    internal val preparation = mutableStateOf<MandatePreparation?>(null)
    internal val screen = mutableStateOf(MandateScreen.HOME)
    internal val proposal = mutableStateOf<MandateDocument?>(null)
    internal val fromProposal = mutableStateOf(false)
}

@Composable
private fun MandatesScreen(navigation: HSNavigation, userLevel: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state = viewModel<MandateReviewState>(key = "mandate-$userLevel")
    var screen by state.screen
    var preparation by state.preparation
    var proposal by state.proposal
    var fromProposal by state.fromProposal
    var bound by remember { mutableStateOf<MandateBoundResult?>(null) }
    var checking by remember { mutableStateOf(false) }
    var policy by remember { mutableStateOf(MandateCommittee.active(context)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !checking) {
            checking = true
            scope.launch {
                try {
                    val currentPolicy = policy
                    val inspection = withContext(Dispatchers.IO) {
                        val text = context.contentResolver.readMandate(uri)
                            ?: return@withContext MandateInspection.Invalid(MandateError.MALFORMED)
                        val trusted = currentPolicy ?: return@withContext MandateInspection.Invalid(MandateError.UNAVAILABLE)
                        MandateVerifier(trusted, "mainnet").inspect(text, Instant.now())
                    }
                    when (inspection) {
                        is MandateInspection.Invalid -> {
                            preparation = MandatePreparation.Failed(inspection.error)
                            screen = MandateScreen.RESULT
                        }
                        is MandateInspection.Valid -> {
                            proposal = inspection.document
                            if (inspection.quorum) {
                                val trusted = checkNotNull(currentPolicy)
                                preparation = withContext(Dispatchers.IO) {
                                    MandatePaymentReview.prepare(MandateVerifier(trusted, "mainnet"),
                                        MandateProposal.serialize(inspection.document), Instant::now, ::validateZcash)
                                }
                                fromProposal = false
                                screen = MandateScreen.RESULT
                            } else {
                                screen = MandateScreen.PROPOSAL
                            }
                        }
                    }
                } finally {
                    checking = false
                }
            }
        }
    }

    fun back() {
        if (checking) return
        screen = when (screen) {
            MandateScreen.HOME -> {
                onClose()
                return
            }
            MandateScreen.IMPORT -> MandateScreen.HOME
            MandateScreen.RESULT -> if (fromProposal) MandateScreen.PROPOSAL else MandateScreen.IMPORT
            MandateScreen.REVIEW -> {
                bound = null
                MandateScreen.RESULT
            }
            MandateScreen.CREATE, MandateScreen.PROPOSAL, MandateScreen.COMMITTEE, MandateScreen.LIBRARY -> MandateScreen.HOME
        }
    }

    BackHandler(screen != MandateScreen.HOME) { back() }
    val title = when (screen) {
        MandateScreen.HOME -> R.string.Mandate_Title
        MandateScreen.IMPORT -> R.string.Mandate_Import
        MandateScreen.RESULT -> R.string.Mandate_Verification
        MandateScreen.REVIEW -> R.string.Mandate_Review
        MandateScreen.CREATE -> R.string.Mandate_NewProposal
        MandateScreen.PROPOSAL -> R.string.Mandate_Proposal
        MandateScreen.COMMITTEE -> R.string.Mandate_Committee
        MandateScreen.LIBRARY -> R.string.Mandate_Library
    }
    val scrollState = key(screen) { rememberScrollState() }
    HSScaffold(title = stringResource(title), onBack = ::back) {
        Column(
            Modifier.align(Alignment.TopCenter)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(scrollState)
                .padding(horizontal = WalletUi.pageInset, vertical = 16.dp),
        ) {
            when (screen) {
                MandateScreen.HOME -> {
                    MandateHome()
                    MandateButton(R.string.Mandate_Import) {
                        proposal = null
                        fromProposal = false
                        screen = MandateScreen.IMPORT
                    }
                    HSButton(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        title = stringResource(R.string.Mandate_NewProposal),
                        variant = ButtonVariant.Secondary,
                        enabled = policy != null,
                        onClick = { screen = MandateScreen.CREATE },
                    )
                    HSButton(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        title = stringResource(R.string.Mandate_Committee),
                        variant = ButtonVariant.Secondary,
                        onClick = { screen = MandateScreen.COMMITTEE },
                    )
                    HSButton(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        title = stringResource(R.string.Mandate_Library),
                        variant = ButtonVariant.Secondary,
                        enabled = policy != null,
                        onClick = { screen = MandateScreen.LIBRARY },
                    )
                }
                MandateScreen.IMPORT -> {
                    MandateImport()
                    HSButton(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        title = stringResource(if (checking) R.string.Mandate_Checking else R.string.Mandate_Choose),
                        loadingIndicator = checking,
                        enabled = !checking,
                        onClick = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    )
                }
                MandateScreen.RESULT -> when (val result = preparation) {
                    is MandatePreparation.Ready -> {
                        MandateVerified(result.review)
                        MandateButton(R.string.Mandate_Review) {
                            if (Instant.now().epochSecond >= result.review.payment.expiresAt) {
                                preparation = MandatePreparation.Failed(MandateError.EXPIRED)
                            } else {
                                bound = null
                                screen = MandateScreen.REVIEW
                            }
                        }
                        if (proposal != null) {
                            HSButton(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                title = stringResource(R.string.Mandate_Proposal),
                                variant = ButtonVariant.Secondary,
                                onClick = { screen = MandateScreen.PROPOSAL },
                            )
                        }
                    }
                    is MandatePreparation.Failed -> {
                        MandateRejected(result.error.messageId())
                        MandateButton(R.string.Mandate_ImportAnother) {
                            proposal = null
                            fromProposal = false
                            screen = MandateScreen.IMPORT
                        }
                    }
                    null -> Unit
                }
                MandateScreen.REVIEW -> {
                    val review = (preparation as? MandatePreparation.Ready)?.review ?: return@Column
                    MandatePrepared(review)
                    val payment = review.payment
                    MandateSecondaryText(R.string.Mandate_BoundNotice)
                    HSButton(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        title = stringResource(R.string.Mandate_BoundPrepare),
                        enabled = !checking && policy != null,
                        loadingIndicator = checking,
                        onClick = {
                            val trusted = policy ?: return@HSButton
                            if (checking) return@HSButton
                            checking = true
                            bound = null
                            scope.launch {
                                try {
                                    val wallet = activeZcashWallet()
                                    val adapter = wallet?.let { App.adapterManager.getAdapterForWallet<IAdapter>(it) }
                                    val result = if (wallet == null || adapter == null) {
                                        MandateBoundResult.Rejected(MandateError.UNAVAILABLE)
                                    } else withContext(Dispatchers.IO) {
                                        prepareBoundPayment(review, trusted, Instant::now, ::validateZcash) {
                                            estimateMandateProposal(wallet, it)
                                        }
                                    }
                                    if (App.lockGate.isLocked || navigation.lastOrNull() != MandatesPage ||
                                        lifecycle.currentState != Lifecycle.State.RESUMED) return@launch
                                    bound = if (wallet != activeZcashWallet() ||
                                        (wallet != null && adapter !== App.adapterManager.getAdapterForWallet<IAdapter>(wallet))
                                    ) MandateBoundResult.Rejected(MandateError.UNAVAILABLE) else result
                                } finally {
                                    checking = false
                                }
                            }
                        },
                    )
                    when (val result = bound) {
                        is MandateBoundResult.Prepared -> {
                            policy?.let { MandatePreparationReceipt(result, review, it) }
                        }
                        is MandateBoundResult.Rejected -> MandateErrorText(result.error.messageId())
                        null -> Unit
                    }
                    // Native Send drops whitespace-only memos. Never silently change signed text.
                    if (payment.memo.isEmpty() || payment.memo.isNotBlank()) {
                        DraftNotice()
                        HSButton(
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            title = stringResource(R.string.Mandate_Draft),
                            variant = ButtonVariant.Secondary,
                            enabled = !checking,
                            loadingIndicator = checking,
                            onClick = {
                                if (checking) return@HSButton
                                checking = true
                                scope.launch {
                                    try {
                                        val wallet = activeZcashWallet()
                                        val error = payment.checkDraft(Instant::now) { address, memo ->
                                            withContext(Dispatchers.IO) { validateZcash(address, memo) }
                                        }
                                        // Don't queue a validated draft behind a lock screen or another destination.
                                        if (App.lockGate.isLocked || navigation.lastOrNull() != MandatesPage ||
                                            lifecycle.currentState != Lifecycle.State.RESUMED
                                        ) return@launch
                                        if (error != null || wallet == null || wallet != activeZcashWallet()) {
                                            preparation = MandatePreparation.Failed(error ?: MandateError.UNAVAILABLE)
                                            screen = MandateScreen.RESULT
                                        } else {
                                            navigation.slideFromRight(
                                                SendRecipientPage(
                                                    wallet = wallet,
                                                    address = payment.recipient,
                                                    amount = BigDecimal.valueOf(payment.amountZatoshi, 8),
                                                    memo = payment.memo,
                                                    sendEntryPointDestId = SendRecipientPage::class,
                                                )
                                            )
                                        }
                                    } finally {
                                        checking = false
                                    }
                                }
                            }
                        )
                    }
                    HSButton(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        title = stringResource(R.string.Button_Done),
                        variant = ButtonVariant.Secondary,
                        enabled = !checking,
                        onClick = onClose,
                    )
                }
                MandateScreen.CREATE -> {
                    val trusted = policy
                    if (trusted != null) {
                        MandateProposalForm(trusted) {
                            proposal = it
                            fromProposal = true
                            screen = MandateScreen.PROPOSAL
                        }
                    }
                }
                MandateScreen.PROPOSAL -> {
                    val document = proposal ?: return@Column
                    val trusted = policy ?: return@Column
                    MandateProposalDetails(navigation, trusted, document, onChanged = { proposal = it }, onReview = {
                        if (!checking) {
                            checking = true
                            scope.launch {
                                try {
                                    preparation = withContext(Dispatchers.IO) {
                                        MandatePaymentReview.prepare(MandateVerifier(trusted, "mainnet"),
                                            MandateProposal.serialize(document), Instant::now, ::validateZcash)
                                    }
                                    fromProposal = true
                                    screen = MandateScreen.RESULT
                                } finally {
                                    checking = false
                                }
                            }
                        }
                    })
                }
                MandateScreen.COMMITTEE -> {
                    MandateCommitteeScreen(policy) {
                        policy = it
                        proposal = null
                        preparation = null
                        bound = null
                    }
                }
                MandateScreen.LIBRARY -> {
                    policy?.let { trusted ->
                        MandateLibraryScreen(trusted) {
                            proposal = it
                            fromProposal = true
                            screen = MandateScreen.PROPOSAL
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MandateButton(label: Int, onClick: () -> Unit) {
    HSButton(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        title = stringResource(label),
        onClick = onClick,
    )
}

internal fun ContentResolver.readMandate(uri: Uri): String? = try {
    openInputStream(uri)?.use { input ->
        val bytes = ByteArray(MAX_MANDATE_BYTES + 1)
        var size = 0
        while (size < bytes.size) {
            val read = input.read(bytes, size, bytes.size - size)
            if (read < 0) break
            if (read == 0) return@use null
            size += read
        }
        if (size > MAX_MANDATE_BYTES) null else bytes.decodeToString(endIndex = size, throwOnInvalidSequence = true)
    }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

internal fun activeZcashWallet() =
    App.walletManager.activeWallets.firstOrNull { it.token.blockchainType == BlockchainType.Zcash }

internal suspend fun validateZcash(recipient: String, memo: String): MandateError? {
    val chain = BlockchainType.Zcash
    val wallet = activeZcashWallet() ?: return MandateError.UNAVAILABLE
    if (App.adapterManager.getAdapterForWallet<IAdapter>(wallet) == null) return MandateError.UNAVAILABLE
    val token = wallet.token
    val plugin = ChainRegistry[chain] ?: return MandateError.UNAVAILABLE
    val validator = plugin.addressValidator(token) ?: return MandateError.UNAVAILABLE
    // The SDK can throw on malformed encodings or addresses for another network.
    val supported = try {
        plugin.addressHandlers().any { it.isSupported(recipient) }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }
    if (!supported) return MandateError.RECIPIENT

    try {
        validator.validate(Address(recipient, blockchainType = chain))
        if (plugin !is ShieldedReceiverCheck || !plugin.hasShieldedReceiver(recipient)) return MandateError.SHIELDED
        return checkRecipientMemo(memo) { plugin.sendMemoSupport(token, recipient) }
    } catch (error: CancellationException) {
        throw error
    } catch (_: AddressValidationError) {
        return MandateError.RECIPIENT
    } catch (_: IllegalArgumentException) {
        return MandateError.RECIPIENT
    } catch (_: Exception) {
        return MandateError.UNAVAILABLE
    }
}

interface ShieldedReceiverCheck {
    suspend fun hasShieldedReceiver(address: String): Boolean
}

internal suspend fun checkRecipientMemo(memo: String, supportForRecipient: suspend () -> SendMemoSupport?): MandateError? {
    val support = supportForRecipient() ?: return MandateError.SHIELDED
    return if (support.visibility == MemoVisibility.Encrypted && memo.encodeToByteArray().size <= support.maxBytes) {
        null
    } else {
        MandateError.SHIELDED
    }
}

internal fun MandateError.messageId(): Int = when (this) {
    MandateError.MALFORMED -> R.string.Mandate_ErrorFormat
    MandateError.SCHEMA -> R.string.Mandate_ErrorSchema
    MandateError.POLICY, MandateError.UNAUTHORIZED -> R.string.Mandate_ErrorPolicy
    MandateError.ASSET, MandateError.NETWORK, MandateError.MODE -> R.string.Mandate_ErrorPayment
    MandateError.AMOUNT -> R.string.Mandate_ErrorAmount
    MandateError.TIME, MandateError.EXPIRED -> R.string.Mandate_ErrorTime
    MandateError.DUPLICATE, MandateError.THRESHOLD -> R.string.Mandate_ErrorThreshold
    MandateError.SIGNATURE -> R.string.Mandate_ErrorSignature
    MandateError.RECIPIENT -> R.string.Mandate_ErrorRecipient
    MandateError.SHIELDED -> R.string.Mandate_ErrorShielded
    MandateError.UNAVAILABLE -> R.string.Mandate_ErrorUnavailable
    MandateError.COMMITMENT -> R.string.Mandate_ErrorCommitment
    MandateError.DIFFERENT_PROPOSAL -> R.string.Mandate_ErrorDifferentProposal
    MandateError.PROPOSAL_MISMATCH -> R.string.Mandate_ErrorProposalMismatch
}
