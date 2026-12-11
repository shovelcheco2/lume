package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertField
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertPanel

@Immutable
sealed interface AlbumAlert {
    data class NewAlbum(val parentFolderId: Long? = null) : AlbumAlert
    data class NewFolder(val parentFolderId: Long? = null) : AlbumAlert
    data class Rename(val albumId: Long, val current: String, val folder: Boolean) : AlbumAlert
    data class Delete(val albumId: Long, val title: String, val folder: Boolean) : AlbumAlert
    data class NamePerson(val personId: Long, val current: String) : AlbumAlert
    data class RemovePerson(val personId: Long, val title: String) : AlbumAlert
}

private class AlertContent(
    val title: String,
    val message: String?,
    val field: LumeAlertField?,
    val actions: List<LumeAlertAction>,
)

@Composable
private fun alertContent(
    alert: AlbumAlert,
    text: String,
    onText: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreateAlbum: (String, Long?) -> Unit,
    onCreateFolder: (String, Long?) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onNamePerson: (Long, String) -> Unit = { _, _ -> },
    onRemovePerson: (Long) -> Unit = {},
): AlertContent {
    val cancel = LumeAlertAction(stringResource(R.string.album_cancel), onClick = onDismiss)
    val placeholder = stringResource(R.string.album_title_placeholder)
    val valid = text.isNotBlank()
    val saveLabel = stringResource(R.string.album_save)
    fun save(block: () -> Unit) = LumeAlertAction(saveLabel, primary = true, enabled = valid) {
        block()
        onDismiss()
    }
    return when (alert) {
        is AlbumAlert.NewAlbum -> AlertContent(
            stringResource(R.string.album_new),
            stringResource(R.string.album_new_message),
            LumeAlertField(text, onText, placeholder),
            listOf(cancel, save { onCreateAlbum(text, alert.parentFolderId) }),
        )
        is AlbumAlert.NewFolder -> AlertContent(
            stringResource(R.string.folder_new),
            stringResource(R.string.folder_new_message),
            LumeAlertField(text, onText, placeholder),
            listOf(cancel, save { onCreateFolder(text, alert.parentFolderId) }),
        )
        is AlbumAlert.Rename -> AlertContent(
            stringResource(if (alert.folder) R.string.folder_rename_title else R.string.album_rename_title),
            null,
            LumeAlertField(text, onText, placeholder),
            listOf(cancel, save { onRename(alert.albumId, text) }),
        )
        is AlbumAlert.Delete -> AlertContent(
            stringResource(if (alert.folder) R.string.folder_delete_title else R.string.album_delete_title, alert.title),
            stringResource(if (alert.folder) R.string.folder_delete_message else R.string.album_delete_message),
            null,
            listOf(
                cancel,
                LumeAlertAction(
                    stringResource(R.string.detail_delete),
                    destructive = true,
                ) {
                    onDelete(alert.albumId)
                    onDismiss()
                },
            ),
        )
        is AlbumAlert.NamePerson -> AlertContent(
            stringResource(R.string.person_name_title),
            null,
            LumeAlertField(text, onText, stringResource(R.string.person_name_placeholder)),
            listOf(cancel, LumeAlertAction(saveLabel, primary = true) {
                onNamePerson(alert.personId, text)
                onDismiss()
            }),
        )
        is AlbumAlert.RemovePerson -> AlertContent(
            stringResource(R.string.person_remove_title, alert.title),
            stringResource(R.string.person_remove_message),
            null,
            listOf(
                cancel,
                LumeAlertAction(stringResource(R.string.person_remove), destructive = true) {
                    onRemovePerson(alert.personId)
                    onDismiss()
                },
            ),
        )
    }
}

@Composable
internal fun AlbumAlertHost(
    alert: AlbumAlert?,
    onDismiss: () -> Unit,
    callbacks: CollectionsCallbacks,
    onCreated: ((String) -> Unit)? = null,
) {
    // Keeps the last alert while it animates out. Plain remember: the caller's saved alert already brings it back.
    var shown by remember { mutableStateOf(alert) }
    var text by rememberSaveable { mutableStateOf(initialText(alert)) }
    if (alert != null && alert != shown) {
        shown = alert
        text = initialText(alert)
    }
    val current = shown ?: return
    val content = alertContent(
        alert = current,
        text = text,
        onText = { text = it },
        onDismiss = onDismiss,
        onCreateAlbum = { title, parent ->
            if (onCreated != null) onCreated(title) else callbacks.createAlbum(title, parent)
        },
        onCreateFolder = callbacks::createFolder,
        onRename = callbacks::rename,
        onDelete = callbacks::delete,
        onNamePerson = callbacks::namePerson,
        onRemovePerson = callbacks::removePerson,
    )
    LumeAlert(
        visible = alert != null,
        title = content.title,
        actions = content.actions,
        onDismissRequest = onDismiss,
        message = content.message,
        field = content.field,
    )
}

private fun initialText(alert: AlbumAlert?): String = when (alert) {
    is AlbumAlert.Rename -> alert.current
    is AlbumAlert.NamePerson -> alert.current
    else -> ""
}

@Composable
internal fun AlbumAlertPreview(alert: AlbumAlert, text: String, modifier: Modifier = Modifier) {
    val content = alertContent(alert, text, {}, {}, { _, _ -> }, { _, _ -> }, { _, _ -> }, {})
    LumeAlertPanel(content.title, content.actions, modifier, content.message, content.field)
}

/**
 * Saved as a tagged list. Restore takes any [Number] where it wrote an Int or a Long and turns an unknown shape into
 * no alert, so a slot that comes back holding something else cannot crash the screen.
 */
internal val AlbumAlertSaver = Saver<AlbumAlert?, Any>(
    save = { a ->
        when (a) {
            null -> listOf(0)
            is AlbumAlert.NewAlbum -> listOf(1, a.parentFolderId)
            is AlbumAlert.NewFolder -> listOf(2, a.parentFolderId)
            is AlbumAlert.Rename -> listOf(3, a.albumId, a.current, a.folder)
            is AlbumAlert.Delete -> listOf(4, a.albumId, a.title, a.folder)
            is AlbumAlert.NamePerson -> listOf(5, a.personId, a.current)
            is AlbumAlert.RemovePerson -> listOf(6, a.personId, a.title)
        }
    },
    restore = ::restoreAlbumAlert,
)

internal fun restoreAlbumAlert(saved: Any?): AlbumAlert? {
    val l = saved as? List<*> ?: return null
    val id = (l.getOrNull(1) as? Number)?.toLong()
    val title = l.getOrNull(2) as? String
    val folder = l.getOrNull(3) as? Boolean
    return when ((l.firstOrNull() as? Number)?.toLong()) {
        1L -> AlbumAlert.NewAlbum(id)
        2L -> AlbumAlert.NewFolder(id)
        3L -> if (id != null && title != null && folder != null) AlbumAlert.Rename(id, title, folder) else null
        4L -> if (id != null && title != null && folder != null) AlbumAlert.Delete(id, title, folder) else null
        5L -> if (id != null && title != null) AlbumAlert.NamePerson(id, title) else null
        6L -> if (id != null && title != null) AlbumAlert.RemovePerson(id, title) else null
        else -> null
    }
}
