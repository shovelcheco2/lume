package io.github.shovelcheco2.lume.feature.viewer

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassIcon
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuQuickAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import kotlin.math.roundToInt

private val ButtonSize = 34.dp
private val CopyAllHeight = 33.dp
private val CornerMargin = 12.dp
private val ControlsGap = 8.dp
private val MenuHeight = 40.dp
private val MenuMargin = 8.dp
private val HandleReach = 14.dp
private val MenuGap = 6.dp
private val FullMenuMinWidth = 360.dp

/**
 * The Live Text button at the bottom right and, while the mode is on, "Copy All" at the bottom left, in the page's
 * available area rather than on the photo: just above the filmstrip and toolbar, or near the bottom edge once the
 * chrome is hidden. Both stay while the photo is zoomed.
 */
@Composable
internal fun LiveTextControls(state: LiveTextState, chromeShown: Boolean, chromeHeight: Int, modifier: Modifier = Modifier) {
    if (state.text == null) return
    val density = LocalDensity.current
    val context = LocalContext.current
    val navBottom = WindowInsets.navigationBarsIgnoringVisibility.getBottom(density)
    val target = controlsBottomOffset(
        chromeShown, chromeHeight.toFloat(), navBottom.toFloat(),
        with(density) { ControlsGap.toPx() }, with(density) { CornerMargin.toPx() },
    )
    val bottom by animateFloatAsState(target, LumeMotion.smooth(), label = "liveTextControlsBottom")
    val label = stringResource(R.string.viewer_live_text)
    Box(modifier.fillMaxSize().offset { IntOffset(0, -bottom.roundToInt()) }.padding(horizontal = CornerMargin)) {
        GlassCircleButton(
            icon = LumeIcons.TextScan,
            contentDescription = label,
            onClick = { state.mode = !state.mode },
            size = ButtonSize,
            iconSize = 18.dp,
            iconTint = Color.White,
            overMedia = true,
            surfaceTint = if (state.mode) LumeTheme.colors.tint else Color.Unspecified,
            modifier = Modifier.align(Alignment.BottomEnd).semantics { selected = state.mode },
        )
        if (state.mode) {
            val copyAll = stringResource(R.string.viewer_live_text_copy_all)
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .height(CopyAllHeight)
                    .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control, surfaceTint = GlassDefaults.MediaTint)
                    .clickable(role = Role.Button) { copyToClipboard(context, state.allText()) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIcon(LumeIcons.Copy, size = 16.dp, tint = GlassDefaults.MediaContent)
                Spacer(Modifier.width(6.dp))
                BasicText(copyAll, style = LumeTheme.typography.footnote.copy(color = GlassDefaults.MediaContent))
            }
        }
    }
}

/** The floating menu over the selected text: Copy, Select All, Search and an arrow that opens the longer menu. */
@Composable
internal fun LiveTextSelectionMenu(state: LiveTextState, modifier: Modifier = Modifier) {
    val text = state.text ?: return
    val selection = state.selection ?: return
    if (selection.isEmpty) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val selected = text.text(selection)
    var expanded by remember { mutableStateOf(false) }
    val canTranslate = remember(context) { translateIntent(context, "") != null }

    LaunchedEffect(state) {
        snapshotFlow { state.bounds().width }.collect { state.onScale(it) }
    }
    val visible = state.menuVisible
    LaunchedEffect(visible) { if (!visible) expanded = false }

    val copy = stringResource(R.string.viewer_copy)
    val selectAll = stringResource(R.string.viewer_live_text_select_all)
    val search = stringResource(R.string.viewer_live_text_search)
    val translate = stringResource(R.string.viewer_live_text_translate)
    val share = stringResource(R.string.viewer_live_text_share)
    val more = stringResource(R.string.viewer_more)

    val doCopy = {
        copyToClipboard(context, selected)
        state.clearSelection()
    }
    val doSearch = { webSearch(context, selected) }
    val sections = buildList {
        add(
            LumeMenuSection(
                buildList {
                    add(LumeMenuItem(search, LumeIcons.Search, onClick = doSearch))
                    if (canTranslate) add(LumeMenuItem(translate, LumeIcons.Translate, onClick = { translate(context, selected) }))
                },
            ),
        )
        add(LumeMenuSection(listOf(LumeMenuItem(share, LumeIcons.Share, onClick = { shareText(context, selected) }))))
    }
    val quick = listOf(
        LumeMenuQuickAction(LumeIcons.Copy, copy, showLabel = true, onClick = doCopy),
        LumeMenuQuickAction(LumeIcons.SelectAll, selectAll, showLabel = true, onClick = state::selectAll),
    )

    if (!visible) return
    BoxWithConstraints(modifier.fillMaxSize()) {
        val showSearch = maxWidth >= FullMenuMinWidth
        val reach = with(density) { HandleReach.toPx() }
        val gap = with(density) { MenuGap.toPx() }
        val topInset = WindowInsets.statusBarsIgnoringVisibility.getTop(density) + with(density) { 56.dp.toPx() }
        FloatingAt(
            anchor = {
                val bounds = state.bounds()
                boundingRect(text.selectionQuads(selection).flatMap { it.toScreen(bounds) })
            },
            gapAbove = reach + gap,
            gapBelow = reach + gap,
            minTop = topInset,
        ) {
            LumeMenuBox(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                sections = sections,
                quickActions = quick,
                growUp = true,
            ) {
                Row(
                    Modifier
                        .graphicsLayer { alpha = if (expanded) 0f else 1f }
                        .height(MenuHeight)
                        .lumeGlass(shape = { Capsule() }, style = GlassStyle.Panel, surfaceTint = GlassDefaults.FloatingMenuTint),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MenuLabel(copy, doCopy)
                    MenuDivider()
                    MenuLabel(selectAll, state::selectAll)
                    if (showSearch) {
                        MenuDivider()
                        MenuLabel(search, doSearch)
                    }
                    Box(
                        Modifier
                            .height(MenuHeight)
                            .clickable(role = Role.Button) { expanded = true }
                            .padding(horizontal = 14.dp)
                            .semantics { contentDescription = more },
                        contentAlignment = Alignment.Center,
                    ) { GlassIcon(LumeIcons.ChevronRight, size = 18.dp, tint = GlassDefaults.MediaContent) }
                }
            }
        }
    }
}

@Composable
private fun MenuLabel(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(MenuHeight).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = LumeTheme.typography.subheadline.copy(color = GlassDefaults.MediaContent), maxLines = 1)
    }
}

@Composable
private fun MenuDivider() {
    Box(Modifier.width(0.5.dp).height(16.dp).background(Color.White.copy(alpha = 0.25f)))
}

/**
 * Places [content] with [floatingOrigin] around the anchor, which is read while laying out so that it follows the
 * photo through every pinch and pan frame without recomposing.
 */
@Composable
private fun FloatingAt(
    anchor: () -> Rect?,
    gapAbove: Float,
    gapBelow: Float,
    minTop: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier.fillMaxSize()) { measurables, constraints ->
        val margin = MenuMargin.roundToPx()
        val placeable = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth - 2 * margin))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val rect = anchor() ?: return@layout
            val origin = floatingOrigin(
                anchor = rect,
                size = Size(placeable.width.toFloat(), placeable.height.toFloat()),
                container = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()),
                gapAbove = gapAbove,
                gapBelow = gapBelow,
                margin = margin.toFloat(),
                minTop = minTop,
            )
            placeable.place(origin.x.roundToInt(), origin.y.roundToInt())
        }
    }
}

internal fun copyToClipboard(context: Context, text: String) {
    if (text.isEmpty()) return
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    // Android 13 and later confirm the copy themselves.
    clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
}

internal fun webSearch(context: Context, text: String) {
    val search = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(search) }.onFailure {
        val url = Uri.parse("https://www.google.com/search").buildUpon().appendQueryParameter("q", text).build()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

internal fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private const val ACTION_TRANSLATE = "android.intent.action.TRANSLATE"

/**
 * An intent that translates [text], or null when no installed app does. There is no public translate action:
 * apps either answer the TRANSLATE action or offer themselves as a text processor, and among those only the ones that
 * name themselves as translators are used, so "Translate" never opens a list of unrelated text tools.
 */
internal fun translateIntent(context: Context, text: String): Intent? {
    val pm = context.packageManager
    val translate = Intent(ACTION_TRANSLATE).putExtra(Intent.EXTRA_TEXT, text)
    if (pm.queryIntentActivities(translate, 0).isNotEmpty()) return translate
    val process = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
        .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
        .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
    val match = pm.queryIntentActivities(process, 0).firstOrNull { info ->
        val label = info.loadLabel(pm).toString().lowercase()
        "transl" in label || "tradu" in label || "transl" in info.activityInfo.name.lowercase()
    } ?: return null
    return Intent(process).setClassName(match.activityInfo.packageName, match.activityInfo.name)
}

internal fun translate(context: Context, text: String) {
    val intent = translateIntent(context, text) ?: return
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
