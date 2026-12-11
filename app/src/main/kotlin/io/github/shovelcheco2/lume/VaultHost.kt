package io.github.shovelcheco2.lume

import android.app.Activity
import android.content.IntentSender
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeConfirmPopover
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import io.github.shovelcheco2.lume.core.media.vault.HideOutcome
import io.github.shovelcheco2.lume.core.media.vault.Vault
import io.github.shovelcheco2.lume.core.media.vault.VaultRequest
import io.github.shovelcheco2.lume.core.media.vault.VaultRequests
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import javax.inject.Inject

enum class VaultAction { HIDE, PROTECT, UNHIDE, DELETE }

@Immutable
data class VaultSummary(val action: VaultAction, val photos: Int, val videos: Int) {
    val total: Int get() = photos + videos
}

sealed interface VaultUiState {
    data object Idle : VaultUiState
    data class Confirm(val summary: VaultSummary) : VaultUiState
    data class Working(val action: VaultAction) : VaultUiState
    data class Denied(val failedCopies: Int) : VaultUiState
    data class Partial(val failedCopies: Int, val keptVisible: Int, val undecided: Int) : VaultUiState
    data class RestoreFailed(val failed: Int) : VaultUiState
}

@HiltViewModel
class VaultHostViewModel @Inject constructor(
    requests: VaultRequests,
    private val vault: Vault,
    private val repository: MediaRepository,
    private val sync: MediaSync,
) : ViewModel() {
    private val _state = MutableStateFlow<VaultUiState>(VaultUiState.Idle)
    val state: StateFlow<VaultUiState> = _state.asStateFlow()

    private val _consents = Channel<IntentSender>(Channel.BUFFERED)
    val consents: Flow<IntentSender> = _consents.receiveAsFlow()

    private var request: VaultRequest? = null
    private var ids: List<Long> = emptyList()
    private var pendingBatch: Long? = null
    private var failedCopies = 0

    init {
        viewModelScope.launch { requests.requests.collect(::open) }
    }

    private suspend fun open(next: VaultRequest) {
        if (_state.value != VaultUiState.Idle) {
            next.onDone(false)
            return
        }
        val targets = if (next is VaultRequest.ProtectLegacy) vault.legacyHiddenIds() else next.ids
        val items = repository.getAll(targets)
        if (items.isEmpty()) {
            next.onDone(false)
            return
        }
        request = next
        ids = items.map { it.id }
        val action = when (next) {
            is VaultRequest.Hide -> VaultAction.HIDE
            is VaultRequest.ProtectLegacy -> VaultAction.PROTECT
            is VaultRequest.Unhide -> VaultAction.UNHIDE
            is VaultRequest.Delete -> VaultAction.DELETE
        }
        val videos = items.count { it.isVideo }
        _state.value = VaultUiState.Confirm(VaultSummary(action, items.size - videos, videos))
    }

    fun cancel() {
        finish(false)
    }

    fun confirm() {
        val summary = (_state.value as? VaultUiState.Confirm)?.summary ?: return
        viewModelScope.launch {
            when (summary.action) {
                VaultAction.HIDE, VaultAction.PROTECT -> {
                    _state.value = VaultUiState.Working(VaultAction.HIDE)
                    val plan = vault.prepareHide(ids)
                    failedCopies = plan.failed
                    if (plan.isEmpty) {
                        _state.value = VaultUiState.Partial(plan.failed, 0, 0)
                        request?.onDone?.invoke(false)
                        request = null
                        return@launch
                    }
                    pendingBatch = plan.batchId
                    val sender = runCatching { vault.deleteRequest(plan) }.getOrNull()
                    if (sender == null) onConsentResult(false) else _consents.send(sender)
                }
                VaultAction.UNHIDE -> {
                    _state.value = VaultUiState.Working(VaultAction.UNHIDE)
                    val outcome = vault.restore(ids)
                    sync.requestSync()
                    if (outcome.failed > 0) {
                        _state.value = VaultUiState.RestoreFailed(outcome.failed)
                        request?.onDone?.invoke(outcome.restored > 0)
                        request = null
                    } else {
                        finish(true)
                    }
                }
                VaultAction.DELETE -> {
                    val n = vault.deleteForever(ids)
                    finish(n > 0)
                }
            }
        }
    }

    /** The delete dialog closed. Its result code is not trusted: the vault checks which originals are gone. */
    fun onConsentResult(@Suppress("UNUSED_PARAMETER") ok: Boolean) {
        viewModelScope.launch {
            val batch = pendingBatch
            pendingBatch = null
            // Without a batch the process was recreated while the dialog was up.
            val outcome = if (batch != null) vault.completeHide(batch) else vault.completeAll()
            sync.requestSync()
            report(outcome)
        }
    }

    private fun report(outcome: HideOutcome) {
        val done = outcome.hidden > 0
        _state.value = when {
            outcome.hidden == 0 && outcome.keptVisible > 0 && outcome.undecided == 0 -> VaultUiState.Denied(failedCopies)
            failedCopies > 0 || outcome.keptVisible > 0 || outcome.undecided > 0 ->
                VaultUiState.Partial(failedCopies, outcome.keptVisible, outcome.undecided)
            else -> VaultUiState.Idle
        }
        request?.onDone?.invoke(done)
        request = null
        failedCopies = 0
    }

    fun dismissMessage() {
        _state.value = VaultUiState.Idle
    }

    private fun finish(done: Boolean) {
        request?.onDone?.invoke(done)
        request = null
        _state.value = VaultUiState.Idle
    }
}

@Composable
fun VaultHost(viewModel: VaultHostViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onConsentResult(it.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(viewModel) {
        viewModel.consents.collect { sender ->
            runCatching { launcher.launch(IntentSenderRequest.Builder(sender).build()) }
                .onFailure { viewModel.onConsentResult(false) }
        }
    }

    val confirm = state as? VaultUiState.Confirm
    VaultConfirm(
        summary = confirm?.summary,
        onConfirm = viewModel::confirm,
        onDismiss = viewModel::cancel,
    )

    val working = state as? VaultUiState.Working
    LumeAlert(
        visible = working != null,
        title = stringResource(if (working?.action == VaultAction.UNHIDE) R.string.vault_working_unhide else R.string.vault_working_hide),
        message = stringResource(R.string.vault_working_message),
        actions = emptyList(),
        onDismissRequest = {},
    )

    val number = NumberFormat.getIntegerInstance()
    val message: Pair<String, String>? = when (val s = state) {
        is VaultUiState.Denied -> stringResource(R.string.vault_denied_title) to stringResource(R.string.vault_denied_message)
        is VaultUiState.Partial -> stringResource(R.string.vault_partial_title) to listOfNotNull(
            s.failedCopies.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.vault_copy_failed, it, number.format(it)) },
            s.keptVisible.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.vault_kept_visible, it, number.format(it)) },
            s.undecided.takeIf { it > 0 }?.let { stringResource(R.string.vault_undecided) },
        ).joinToString(" ")
        is VaultUiState.RestoreFailed ->
            stringResource(R.string.vault_restore_failed_title) to pluralStringResource(R.plurals.vault_restore_failed, s.failed, number.format(s.failed))
        else -> null
    }
    LumeAlert(
        visible = message != null,
        title = message?.first.orEmpty(),
        message = message?.second,
        actions = listOf(LumeAlertAction(stringResource(R.string.vault_ok), primary = true, onClick = viewModel::dismissMessage)),
        onDismissRequest = viewModel::dismissMessage,
    )
}

@Composable
fun VaultConfirm(summary: VaultSummary?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    // Keeps the last text while the popover animates away.
    val last = remember { mutableStateOf(summary) }
    if (summary != null) last.value = summary
    val s = last.value ?: VaultSummary(VaultAction.HIDE, 1, 0)
    val n = s.total
    val count = NumberFormat.getIntegerInstance().format(n)
    val onlyPhotos = s.videos == 0
    val onlyVideos = s.photos == 0
    val label = when (s.action) {
        VaultAction.HIDE -> when {
            onlyPhotos -> pluralStringResource(R.plurals.vault_hide_photos, n, count)
            onlyVideos -> pluralStringResource(R.plurals.vault_hide_videos, n, count)
            else -> pluralStringResource(R.plurals.vault_hide_items, n, count)
        }
        VaultAction.PROTECT -> pluralStringResource(R.plurals.vault_protect_items, n, count)
        VaultAction.UNHIDE -> when {
            onlyPhotos -> pluralStringResource(R.plurals.vault_unhide_photos, n, count)
            onlyVideos -> pluralStringResource(R.plurals.vault_unhide_videos, n, count)
            else -> pluralStringResource(R.plurals.vault_unhide_items, n, count)
        }
        VaultAction.DELETE -> when {
            onlyPhotos -> pluralStringResource(R.plurals.vault_delete_photos, n, count)
            onlyVideos -> pluralStringResource(R.plurals.vault_delete_videos, n, count)
            else -> pluralStringResource(R.plurals.vault_delete_items, n, count)
        }
    }
    val message = when (s.action) {
        VaultAction.HIDE -> stringResource(
            when {
                n == 1 && onlyPhotos -> R.string.vault_hide_message_photo
                n == 1 -> R.string.vault_hide_message_video
                onlyPhotos -> R.string.vault_hide_message_photos
                onlyVideos -> R.string.vault_hide_message_videos
                else -> R.string.vault_hide_message_items
            },
        )
        VaultAction.PROTECT -> stringResource(R.string.vault_protect_message)
        VaultAction.UNHIDE -> stringResource(if (n == 1) R.string.vault_unhide_message_one else R.string.vault_unhide_message_other)
        VaultAction.DELETE -> stringResource(if (n == 1) R.string.vault_delete_message_one else R.string.vault_delete_message_other)
    }
    LumeConfirmPopover(
        visible = summary != null,
        message = message,
        actionLabel = label,
        onConfirm = onConfirm,
        onDismissRequest = onDismiss,
        destructive = s.action == VaultAction.HIDE || s.action == VaultAction.DELETE,
    )
}
