package io.github.shovelcheco2.lume.feature.memories.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertPanel
import io.github.shovelcheco2.lume.feature.memories.R

private class ExportAlertContent(
    val title: String,
    val message: String?,
    val progress: Float?,
    val actions: List<LumeAlertAction>,
)

@Composable
private fun exportContent(state: MemoryExportUi, onCancel: () -> Unit, onDismiss: () -> Unit): ExportAlertContent? = when (state) {
    MemoryExportUi.Idle -> null
    is MemoryExportUi.Running -> ExportAlertContent(
        title = stringResource(if (state.forShare) R.string.memories_ui_exporting_share else R.string.memories_ui_exporting),
        message = state.title.takeIf { it.isNotBlank() },
        progress = state.progress ?: 0f,
        actions = listOf(LumeAlertAction(stringResource(R.string.memories_ui_cancel), onClick = onCancel)),
    )
    is MemoryExportUi.Saved -> ExportAlertContent(
        title = stringResource(R.string.memories_ui_saved),
        message = stringResource(R.string.memories_ui_saved_message, state.title),
        progress = null,
        actions = listOf(LumeAlertAction(stringResource(R.string.memories_ui_ok), primary = true, onClick = onDismiss)),
    )
    MemoryExportUi.Failed -> ExportAlertContent(
        title = stringResource(R.string.memories_ui_failed),
        message = stringResource(R.string.memories_ui_failed_message),
        progress = null,
        actions = listOf(LumeAlertAction(stringResource(R.string.memories_ui_ok), primary = true, onClick = onDismiss)),
    )
}

@Composable
fun MemoryExportAlert(state: MemoryExportUi, onCancel: () -> Unit, onDismiss: () -> Unit) {
    // Keeps the last content while the alert animates out.
    var last by remember { mutableStateOf<MemoryExportUi>(MemoryExportUi.Idle) }
    if (state != MemoryExportUi.Idle) last = state
    val content = exportContent(last, onCancel, onDismiss) ?: return
    LumeAlert(
        visible = state != MemoryExportUi.Idle,
        title = content.title,
        message = content.message,
        progress = content.progress,
        actions = content.actions,
        onDismissRequest = { if (state is MemoryExportUi.Running) onCancel() else onDismiss() },
    )
}

@Composable
fun MemoryExportPanel(state: MemoryExportUi, modifier: Modifier = Modifier) {
    val content = exportContent(state, {}, {}) ?: return
    LumeAlertPanel(content.title, content.actions, modifier, message = content.message, progress = content.progress)
}

@Composable
fun ShareExportEffect(uri: Uri?, onShared: () -> Unit) {
    val context = LocalContext.current
    val chooserTitle = stringResource(R.string.memories_ui_share_chooser)
    LaunchedEffect(uri) {
        if (uri == null) return@LaunchedEffect
        val send = Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
        onShared()
    }
}
