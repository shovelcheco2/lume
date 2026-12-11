package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.selection.toggleable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassIcon
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeConfirmPopover
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.PopoverAnchor
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassDefaults
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeEditIcons
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.edit.CropState
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.mirrored
import io.github.shovelcheco2.lume.core.media.edit.rotatedCounterclockwise

enum class EditorTool { VIDEO, LIVE, ADJUST, FILTERS, CROP }

typealias EditorPhoto = @Composable (recipe: EditRecipe?, thumbnail: Boolean, modifier: Modifier) -> Unit

class EditorMenuActions(
    val copy: () -> Unit,
    val paste: (() -> Unit)?,
    val saveCopy: (() -> Unit)? = null,
)

@Composable
fun EditorScreen(
    session: EditSession,
    aspect: Float,
    isLive: Boolean,
    photo: EditorPhoto,
    menu: EditorMenuActions,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    initialTool: EditorTool = EditorTool.ADJUST,
    onRevert: (() -> Unit)? = null,
    busy: Boolean = false,
    failed: Boolean = false,
    onDismissFailure: () -> Unit = {},
    live: LiveClip? = null,
    canMarkup: Boolean = true,
    isVideo: Boolean = false,
    video: EditorVideo? = null,
    exportProgress: Float? = null,
) {
    val colors = LumeTheme.colors
    val tools = remember(isLive, isVideo) {
        listOfNotNull(
            EditorTool.VIDEO.takeIf { isVideo },
            EditorTool.LIVE.takeIf { isLive && !isVideo },
            EditorTool.ADJUST,
            EditorTool.FILTERS,
            EditorTool.CROP,
        )
    }
    var tool by rememberSaveable { mutableStateOf(initialTool) }
    var adjustIndex by rememberSaveable { mutableStateOf(1) }
    var cropIndex by rememberSaveable { mutableStateOf(0) }
    var aspectOpen by rememberSaveable { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var markupAlert by remember { mutableStateOf(false) }
    var markupOpen by rememberSaveable { mutableStateOf(false) }
    var cancelBounds by remember { mutableStateOf(Rect.Zero) }
    var confirmRevert by remember { mutableStateOf(false) }
    var revertBounds by remember { mutableStateOf(Rect.Zero) }
    val recipe = session.recipe
    if (live != null) {
        LiveFrameFeed(live) {
            live.playheadUs?.takeIf { tool == EditorTool.LIVE } ?: session.recipe.motion.keyFrameUs
        }
    }

    fun cancel() {
        if (session.changed) confirmDiscard = true else onCancel()
    }
    BackHandler { cancel() }

    val background by animateColorAsState(
        if (tool == EditorTool.CROP) colors.secondaryBackground else colors.background,
        LumeMotion.smooth(),
        label = "editorBackground",
    )

    GlassBackdropHost(
        modifier = modifier,
        content = { layer ->
            Box(layer.fillMaxSize().background(background)) {
                val density = LocalDensity.current
                val top = WindowInsets.statusBars.getTop(density) + with(density) { (HeaderHeight + 12.dp).roundToPx() }
                val bottom = WindowInsets.navigationBars.getBottom(density) +
                    with(density) { (ToolPanelHeight + PhotoPanelGap + TabBarGap + TabBarHeight + 8.dp).roundToPx() }
                val cropDial = CropDials[cropIndex.coerceIn(CropDials.indices)]
                CropStage(
                    session = session,
                    aspect = aspect,
                    cropMode = tool == EditorTool.CROP,
                    dialDrag = if (tool == EditorTool.CROP && !aspectOpen && dragging) {
                        CropDialDrag(cropDial.label.takeIf { cropDial.key != "straighten" })
                    } else {
                        null
                    },
                    topPx = top,
                    bottomPx = bottom,
                ) { m -> photo(recipe, false, m) }
                if (video != null && (tool == EditorTool.ADJUST || tool == EditorTool.FILTERS)) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val crop = recipe.crop
                        val frame = CropMath.fit(
                            crop,
                            CropMath.canvasAspect(aspect, crop),
                            constraints.maxWidth.toFloat(),
                            constraints.maxHeight.toFloat(),
                            0f,
                            top.toFloat(),
                            bottom.toFloat(),
                        ).frame(crop)
                        VideoPlaybackBar(video, recipe.motion, frame)
                    }
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SmallCapsule(
                            stringResource(R.string.editor_cancel),
                            onClick = ::cancel,
                            modifier = Modifier.onGloballyPositioned { cancelBounds = it.boundsInWindow() },
                        )
                        SmallCapsule(
                            stringResource(R.string.editor_done),
                            onClick = onDone,
                            fill = if (session.changed) colors.yellow else null,
                            textColor = if (session.changed) Color.Black else colors.tertiaryLabel,
                            bold = true,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    HeaderToolRow(
                        tool = tool,
                        session = session,
                        isLive = isLive,
                        isVideo = isVideo,
                        aspectOpen = aspectOpen,
                        onAspect = { aspectOpen = !aspectOpen },
                        onMarkup = { if (isLive && !recipe.motion.liveOff) markupAlert = true else markupOpen = true },
                        canMarkup = canMarkup,
                        menu = menu,
                    )
                }
                Column(
                    Modifier.fillMaxWidth().align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(ToolPanelHeight), contentAlignment = Alignment.BottomCenter) {
                        when (tool) {
                            EditorTool.VIDEO -> VideoPanel(session, video)
                            EditorTool.LIVE -> LivePanel(session, live, photo)
                            EditorTool.ADJUST -> DialPanel(
                                dials = AdjustDials,
                                selected = adjustIndex,
                                onSelect = { adjustIndex = it },
                                session = session,
                                dragging = dragging,
                                onDragging = { dragging = it },
                            )
                            EditorTool.FILTERS -> FilterPanel(session, photo, dragging, onDragging = { dragging = it })
                            EditorTool.CROP -> if (aspectOpen) {
                                AspectPanel(session, aspect)
                            } else {
                                DialPanel(
                                    dials = CropDials,
                                    selected = cropIndex,
                                    onSelect = { cropIndex = it },
                                    session = session,
                                    dragging = dragging,
                                    onDragging = { dragging = it },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(TabBarGap))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ToolTabs(tools, tool, onSelect = { tool = it; aspectOpen = false })
                        if (onRevert != null) {
                            BasicText(
                                stringResource(R.string.editor_revert),
                                style = LumeTheme.typography.body.copy(color = colors.red, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 16.dp)
                                    .onGloballyPositioned { revertBounds = it.boundsInWindow() }
                                    .clickable(interactionSource = null, indication = null, role = Role.Button) {
                                        confirmRevert = true
                                    },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            LumeConfirmPopover(
                visible = confirmDiscard,
                message = stringResource(R.string.editor_discard_message),
                actionLabel = stringResource(R.string.editor_discard),
                onConfirm = {
                    confirmDiscard = false
                    onCancel()
                },
                onDismissRequest = { confirmDiscard = false },
                anchor = cancelBounds,
            )
            LumeConfirmPopover(
                visible = confirmRevert,
                message = stringResource(if (isVideo) R.string.editor_revert_message_video else R.string.editor_revert_message),
                actionLabel = stringResource(R.string.editor_revert_confirm),
                onConfirm = {
                    confirmRevert = false
                    onRevert?.invoke()
                },
                onDismissRequest = { confirmRevert = false },
                anchor = revertBounds,
            )
            LumeAlert(
                visible = failed,
                title = stringResource(R.string.editor_save_failed_title),
                message = stringResource(if (isVideo) R.string.editor_save_failed_message_video else R.string.editor_save_failed_message),
                actions = listOf(LumeAlertAction(stringResource(R.string.editor_ok), primary = true, onClick = onDismissFailure)),
                onDismissRequest = onDismissFailure,
            )
            if (exportProgress != null) VideoExportProgress(exportProgress)
            if (busy) {
                // Writing the file takes a moment on large photos; taps meanwhile would start a second write.
                Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
            }
            LumeAlert(
                visible = markupAlert,
                title = stringResource(R.string.editor_markup_live_title),
                message = stringResource(R.string.editor_markup_live_message),
                actions = listOf(
                    LumeAlertAction(stringResource(R.string.editor_cancel)) { markupAlert = false },
                    LumeAlertAction(stringResource(R.string.editor_ok), primary = true) {
                        markupAlert = false
                        session.apply(recipe.copy(motion = recipe.motion.copy(liveOff = true)))
                        markupOpen = true
                    },
                ),
                onDismissRequest = { markupAlert = false },
            )
            if (markupOpen) MarkupScreen(session, aspect, photo, onClose = { markupOpen = false })
        },
    )
}

internal val ToolPanelHeight = 170.dp
private val PhotoPanelGap = 16.dp
private val TabBarHeight = 60.dp
private val TabBarGap = 22.dp
private val HeaderHeight = 6.dp + 26.dp + 6.dp + 44.dp

@Composable
private fun HeaderToolRow(
    tool: EditorTool,
    session: EditSession,
    isLive: Boolean,
    isVideo: Boolean,
    aspectOpen: Boolean,
    onAspect: () -> Unit,
    onMarkup: () -> Unit,
    canMarkup: Boolean,
    menu: EditorMenuActions,
) {
    val colors = LumeTheme.colors
    val recipe = session.recipe
    var menuOpen by remember { mutableStateOf(false) }
    val menuSections = listOf(
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.editor_copy_edits), LumeIcons.Copy, onClick = menu.copy),
                LumeMenuItem(
                    stringResource(R.string.editor_paste_edits),
                    LumeIcons.Import,
                    enabled = menu.paste != null,
                    onClick = { menu.paste?.invoke() },
                ),
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(
                    stringResource(R.string.editor_save_copy),
                    LumeIcons.Duplicate,
                    enabled = menu.saveCopy != null,
                    onClick = { menu.saveCopy?.invoke() },
                ),
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.editor_undo), LumeEditIcons.Undo, enabled = session.canUndo, onClick = session::undo),
                LumeMenuItem(stringResource(R.string.editor_redo), LumeEditIcons.Redo, enabled = session.canRedo, onClick = session::redo),
            ),
        ),
    )
    val more: @Composable () -> Unit = {
        LumeMenuBox(expanded = menuOpen, onDismissRequest = { menuOpen = false }, sections = menuSections) {
            HeaderIcon(LumeIcons.Ellipsis, stringResource(R.string.editor_more), onClick = { menuOpen = true })
        }
    }
    Box(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 20.dp)) {
        when (tool) {
            EditorTool.CROP -> {
                HeaderPair(Modifier.align(Alignment.CenterStart)) {
                    HeaderIcon(LumeEditIcons.FlipHorizontal, stringResource(R.string.editor_flip)) {
                        session.apply(recipe.copy(crop = recipe.crop.mirrored()))
                    }
                    HeaderIcon(LumeEditIcons.RotateLeft, stringResource(R.string.editor_rotate)) {
                        session.apply(recipe.copy(crop = recipe.crop.rotatedCounterclockwise()))
                    }
                }
                if (!recipe.crop.copy(aspect = CropState.None.aspect, aspectLandscape = false).isIdentity) {
                    SmallCapsule(
                        stringResource(R.string.crop_reset),
                        onClick = { session.apply(recipe.copy(crop = CropState.None)) },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                HeaderPair(Modifier.align(Alignment.CenterEnd)) {
                    HeaderIcon(
                        LumeEditIcons.AspectRatioPicker,
                        stringResource(R.string.editor_aspect),
                        tint = if (aspectOpen) colors.yellow else Color.Unspecified,
                        onClick = onAspect,
                    )
                    more()
                }
            }
            EditorTool.LIVE -> {
                val muted = recipe.motion.muted
                GlassCircleButton(
                    icon = if (muted) LumeIcons.SpeakerSlash else LumeIcons.Speaker,
                    contentDescription = stringResource(if (muted) R.string.editor_unmute else R.string.editor_mute),
                    onClick = { session.apply(recipe.copy(motion = recipe.motion.copy(muted = !muted))) },
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                LiveToggle(
                    on = !recipe.motion.liveOff,
                    onToggle = { session.apply(recipe.copy(motion = recipe.motion.copy(liveOff = !recipe.motion.liveOff))) },
                    modifier = Modifier.align(Alignment.Center),
                )
                MarkupAndMore(onMarkup, more, Modifier.align(Alignment.CenterEnd))
            }
            EditorTool.VIDEO, EditorTool.ADJUST, EditorTool.FILTERS -> {
                if (tool == EditorTool.VIDEO) {
                    val muted = recipe.motion.muted
                    GlassCircleButton(
                        icon = if (muted) LumeIcons.SpeakerSlash else LumeIcons.Speaker,
                        contentDescription = stringResource(if (muted) R.string.editor_unmute else R.string.editor_mute),
                        onClick = { session.apply(recipe.copy(motion = recipe.motion.copy(muted = !muted))) },
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                } else {
                    HeaderPair(Modifier.align(Alignment.CenterStart)) {
                        HeaderIcon(LumeEditIcons.Undo, stringResource(R.string.editor_undo), enabled = session.canUndo, onClick = session::undo)
                        HeaderIcon(LumeEditIcons.Redo, stringResource(R.string.editor_redo), enabled = session.canRedo, onClick = session::redo)
                    }
                }
                BasicText(
                    stringResource(
                        when (tool) {
                            EditorTool.VIDEO -> R.string.editor_title_video
                            EditorTool.ADJUST -> R.string.editor_title_adjust
                            else -> R.string.editor_title_filters
                        },
                    ),
                    style = LumeTheme.typography.body.copy(color = colors.secondaryLabel, letterSpacing = LumeTheme.typography.caption2.letterSpacing),
                    modifier = Modifier.align(Alignment.Center).semantics { heading() },
                )
                if (!isVideo && (isLive || canMarkup)) {
                    MarkupAndMore(onMarkup, more, Modifier.align(Alignment.CenterEnd))
                } else {
                    LumeMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        sections = menuSections,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        GlassCircleButton(LumeIcons.Ellipsis, stringResource(R.string.editor_more), onClick = { menuOpen = true })
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkupAndMore(onMarkup: () -> Unit, more: @Composable () -> Unit, modifier: Modifier) {
    HeaderPair(modifier) {
        HeaderIcon(LumeEditIcons.Markup, stringResource(R.string.editor_markup), onClick = onMarkup)
        more()
    }
}

@Composable
private fun LiveToggle(on: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    val colors = LumeTheme.colors
    val content = if (on) Color.Black else colors.label
    Row(
        modifier
            .heightIn(min = 26.dp)
            .background(if (on) colors.yellow else colors.tertiaryFill, androidx.compose.foundation.shape.RoundedCornerShape(5.dp))
            .toggleable(value = on, interactionSource = null, indication = null, role = Role.Switch, onValueChange = { onToggle() })
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIcon(LumeIcons.Live, size = 17.dp, tint = content)
        BasicText(
            stringResource(R.string.editor_live_badge),
            style = LumeTheme.typography.body.copy(color = content, letterSpacing = LumeTheme.typography.caption2.letterSpacing),
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun HeaderPair(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier
            .height(44.dp)
            .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun HeaderIcon(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Box(
        Modifier
            .size(width = 46.dp, height = 44.dp)
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .clickable(enabled = enabled, interactionSource = null, indication = null, role = Role.Button) {
                PopoverAnchor.bounds = bounds
                onClick()
            }
            .semantics { contentDescription = description }
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        GlassIcon(icon, size = 22.dp, tint = if (tint == Color.Unspecified) LumeTheme.colors.label else tint)
    }
}

@Composable
private fun SmallCapsule(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color? = null,
    textColor: Color = LumeTheme.colors.label,
    bold: Boolean = false,
) {
    val shape = Capsule()
    val base = modifier.heightIn(min = 26.dp)
    Box(
        (if (fill != null) base.background(fill, shape) else base.lumeGlass(shape = { shape }, style = GlassStyle.Control))
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (bold) 19.dp else 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text,
            style = (if (bold) LumeTheme.typography.footnote else LumeTheme.typography.caption2)
                .copy(color = textColor, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ToolTabs(tools: List<EditorTool>, selected: EditorTool, onSelect: (EditorTool) -> Unit) {
    val colors = LumeTheme.colors
    val marker = colors.yellow
    Row(
        Modifier
            .height(TabBarHeight)
            .lumeGlass(shape = { Capsule() }, style = GlassStyle.Bar, surfaceTint = GlassDefaults.barTint())
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tools.forEach { t ->
            val active = t == selected
            val color = if (active) colors.label else colors.secondaryLabel
            val label = stringResource(
                when (t) {
                    EditorTool.VIDEO -> R.string.editor_tab_video
                    EditorTool.LIVE -> R.string.editor_tab_live
                    EditorTool.ADJUST -> R.string.editor_tab_adjust
                    EditorTool.FILTERS -> R.string.editor_tab_filters
                    EditorTool.CROP -> R.string.editor_tab_crop
                },
            )
            Column(
                Modifier
                    .width(52.dp)
                    .height(TabBarHeight)
                    .clickable(interactionSource = null, indication = null, role = Role.Tab) { onSelect(t) }
                    .semantics { this.selected = active }
                    .drawBehind {
                        if (active) {
                            val cx = size.width / 2
                            val top = 6.dp.toPx()
                            val half = 3.dp.toPx()
                            drawPath(
                                Path().apply {
                                    moveTo(cx - half, top)
                                    lineTo(cx + half, top)
                                    lineTo(cx, top + 4.dp.toPx())
                                    close()
                                },
                                marker,
                            )
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Spacer(Modifier.height(4.dp))
                GlassIcon(
                    when (t) {
                        EditorTool.VIDEO -> if (active) LumeIcons.VideoFill else LumeIcons.Video
                        EditorTool.LIVE -> LumeIcons.Live
                        EditorTool.ADJUST -> LumeEditIcons.AdjustTab
                        EditorTool.FILTERS -> LumeEditIcons.FiltersTab
                        EditorTool.CROP -> LumeEditIcons.CropTab
                    },
                    size = 26.dp,
                    tint = color,
                )
                BasicText(
                    label,
                    style = LumeTheme.typography.caption2.copy(color = color, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}
