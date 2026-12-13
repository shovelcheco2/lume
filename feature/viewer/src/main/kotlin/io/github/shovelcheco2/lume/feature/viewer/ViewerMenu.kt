package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

val LocalAddToAlbum = staticCompositionLocalOf<((List<Long>) -> Unit)?> { null }

/** Set by a screen whose items belong to a set the viewer can take them out of, such as a trip. */
class ViewerRemoval(val label: String, val onRemove: (MediaItem) -> Unit)

val LocalViewerRemoval = staticCompositionLocalOf<ViewerRemoval?> { null }

val LocalOpenEditor = staticCompositionLocalOf<((MediaItem) -> Unit)?> { null }

object ViewerJump {
    internal class Target(val itemId: Long, val at: Long)

    internal const val WINDOW_MS = 6_000L
    internal val target = kotlinx.coroutines.flow.MutableStateFlow<Target?>(null)

    fun show(itemId: Long) {
        target.value = Target(itemId, android.os.SystemClock.uptimeMillis())
    }
}

internal val ViewerSpeeds = listOf(0.5f, 1f, 1.25f, 1.5f, 2f)

internal class ViewerMenuActions(
    val copy: () -> Unit,
    val duplicate: (() -> Unit)?,
    val hide: () -> Unit,
    val hidden: Boolean,
    val addToAlbum: (() -> Unit)?,
    val delete: () -> Unit,
    val setSpeed: (Float) -> Unit,
    val pip: (() -> Unit)?,
    val wallpaper: () -> Unit,
    val openWith: () -> Unit,
    val removeLabel: String? = null,
    val remove: (() -> Unit)? = null,
)

@Composable
internal fun viewerMenuSections(
    isVideo: Boolean,
    speed: Float?,
    actions: ViewerMenuActions,
): List<LumeMenuSection> {
    val speedLabels = ViewerSpeeds.map { stringResource(R.string.viewer_speed_value, formatSpeed(it)) }
    val sections = mutableListOf(
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.viewer_copy), LumeIcons.Copy, onClick = actions.copy),
                LumeMenuItem(
                    stringResource(R.string.viewer_duplicate),
                    LumeIcons.Duplicate,
                    enabled = actions.duplicate != null,
                    onClick = actions.duplicate ?: {},
                ),
                if (actions.hidden) {
                    LumeMenuItem(stringResource(R.string.viewer_unhide), LumeIcons.Eye, onClick = actions.hide)
                } else {
                    LumeMenuItem(stringResource(R.string.viewer_hide), LumeIcons.EyeSlash, onClick = actions.hide)
                },
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(
                    stringResource(R.string.viewer_add_to_album),
                    LumeIcons.AddToAlbum,
                    enabled = actions.addToAlbum != null,
                    onClick = actions.addToAlbum ?: {},
                ),
                actions.remove?.let { remove ->
                    LumeMenuItem(actions.removeLabel.orEmpty(), LumeIcons.Trash, onClick = remove)
                },
            ).filterNotNull(),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.viewer_adjust_date), ViewerIcons.CalendarClock, enabled = false),
                LumeMenuItem(stringResource(R.string.viewer_adjust_location), LumeIcons.Location, enabled = false),
            ),
        ),
        LumeMenuSection(listOf(LumeMenuItem(stringResource(R.string.viewer_delete), LumeIcons.Trash, destructive = true, onClick = actions.delete))),
    )
    val extra = buildList {
        if (isVideo) {
            add(
                LumeMenuItem(
                    stringResource(R.string.viewer_speed),
                    ViewerIcons.Speed,
                    enabled = speed != null,
                    submenu = listOf(
                        LumeMenuSection(
                            ViewerSpeeds.mapIndexed { i, s ->
                                LumeMenuItem(speedLabels[i], checked = s == speed) { actions.setSpeed(s) }
                            },
                        ),
                    ),
                ),
            )
            actions.pip?.let { add(LumeMenuItem(stringResource(R.string.viewer_pip), LumeIcons.PictureInPicture, onClick = it)) }
        } else {
            add(LumeMenuItem(stringResource(R.string.viewer_wallpaper), LumeIcons.Photo, onClick = actions.wallpaper))
        }
        add(LumeMenuItem(stringResource(R.string.viewer_open_with), LumeIcons.OpenExternal, onClick = actions.openWith))
    }
    sections += LumeMenuSection(extra)
    return sections
}

private fun formatSpeed(speed: Float): String = DecimalFormat("0.##", DecimalFormatSymbols.getInstance()).format(speed)
