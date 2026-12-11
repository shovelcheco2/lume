package io.github.shovelcheco2.lume.feature.library

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuPopup
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuQuickAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.PopoverAnchor
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.model.MediaItem

val LocalShowInLibrary = staticCompositionLocalOf<((Long) -> Unit)?> { null }

@Immutable
class ContextMenuExtras(
    val onAddToAlbum: ((List<Long>) -> Unit)? = null,
    val onShowInLibrary: ((MediaItem) -> Unit)? = null,
    val onSetCover: ((MediaItem) -> Unit)? = null,
    val onRemoveFromAlbum: ((MediaItem) -> Unit)? = null,
    val onUnhide: ((MediaItem) -> Unit)? = null,
    val removeLabel: String? = null,
)

@Immutable
class LibraryContextMenuModel(val quickActions: List<LumeMenuQuickAction>, val sections: List<LumeMenuSection>)

@Composable
fun libraryContextMenu(item: MediaItem, callbacks: LibraryCallbacks, extras: ContextMenuExtras): LibraryContextMenuModel {
    val context = LocalContext.current
    val ids = listOf(item.id)
    val quick = listOf(
        LumeMenuQuickAction(LumeIcons.Share, stringResource(R.string.library_share), showLabel = true) { callbacks.share(ids) },
        LumeMenuQuickAction(
            if (item.isFavorite) LumeIcons.HeartFill else LumeIcons.Heart,
            stringResource(if (item.isFavorite) R.string.library_ctx_unfavorite else R.string.library_ctx_favorite),
            showLabel = true,
        ) { callbacks.favorite(ids, !item.isFavorite) },
        LumeMenuQuickAction(LumeIcons.Trash, stringResource(R.string.library_delete), showLabel = true, destructive = true) {
            callbacks.trash(ids)
        },
    )
    val unhide = extras.onUnhide
    val rows = listOfNotNull(
        LumeMenuItem(stringResource(R.string.library_ctx_copy), LumeIcons.Copy) {
            context.getSystemService(ClipboardManager::class.java)
                ?.setPrimaryClip(ClipData.newUri(context.contentResolver, item.displayName, item.uri))
        },
        // A duplicate of a vault item would land in MediaStore, public again.
        if (item.isInVault) null else LumeMenuItem(stringResource(R.string.library_ctx_duplicate), LumeIcons.Duplicate) { callbacks.duplicate(ids) },
        if (unhide != null) {
            LumeMenuItem(stringResource(R.string.library_ctx_unhide), LumeIcons.Eye) { unhide(item) }
        } else {
            LumeMenuItem(stringResource(R.string.library_hide), LumeIcons.EyeSlash) {
                PopoverAnchor.bounds = Rect.Zero
                callbacks.hide(ids)
            }
        },
        extras.onShowInLibrary?.let { show -> LumeMenuItem(stringResource(R.string.library_ctx_show_in_library), LumeIcons.Library) { show(item) } },
        extras.onSetCover?.let { set -> LumeMenuItem(stringResource(R.string.library_ctx_set_cover), LumeIcons.Photo) { set(item) } },
        extras.onAddToAlbum?.let { add -> LumeMenuItem(stringResource(R.string.library_ctx_add_to_album), LumeIcons.AddToAlbum) { add(ids) } },
        extras.onRemoveFromAlbum?.let { remove ->
            LumeMenuItem(extras.removeLabel ?: stringResource(R.string.library_ctx_remove_from_album), LumeIcons.Trash) { remove(item) }
        },
    )
    return LibraryContextMenuModel(quick, listOf(LumeMenuSection(rows)))
}

@Composable
fun LibraryContextMenu(screen: LibraryScreenState, callbacks: LibraryCallbacks, extras: ContextMenuExtras = ContextMenuExtras()) {
    val target = screen.contextTarget ?: return
    val item = target.item
    val model = libraryContextMenu(item, callbacks, extras)
    ContextMenuPopup(
        expanded = screen.contextExpanded,
        anchor = target.bounds,
        sections = model.sections,
        quickActions = model.quickActions,
        onDismissRequest = { screen.contextExpanded = false },
        onClosed = { screen.contextTarget = null },
        previewAspectRatio = item.previewAspect(),
    ) {
        MediaImage(item, Modifier.fillMaxSize())
    }
}

/** Width over height of the whole photo, so the lifted preview is not the grid's square crop. */
fun MediaItem.previewAspect(): Float =
    if (displayWidth > 0 && displayHeight > 0) displayWidth.toFloat() / displayHeight else 1f
