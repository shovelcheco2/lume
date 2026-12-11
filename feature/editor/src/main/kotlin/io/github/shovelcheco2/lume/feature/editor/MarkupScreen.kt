package io.github.shovelcheco2.lume.feature.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassIcon
import io.github.shovelcheco2.lume.core.designsystem.components.LumeConfirmPopover
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuQuickAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeEditIcons
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.edit.MarkupRenderer
import io.github.shovelcheco2.lume.core.media.edit.MarkupText
import io.github.shovelcheco2.lume.core.media.edit.ShapeKind
import kotlin.math.roundToInt

@Composable
internal fun MarkupScreen(editor: EditSession, aspect: Float, photo: EditorPhoto, onClose: () -> Unit) {
    val colors = LumeTheme.colors
    val session = remember { EditSession(editor.recipe) }
    val state = remember { MarkupUiState() }
    var colorsOpen by remember { mutableStateOf(false) }
    var plusOpen by remember { mutableStateOf(false) }
    var optionsOpen by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var closeBounds by remember { mutableStateOf(Rect.Zero) }
    var field by remember { mutableStateOf(TextFieldValue()) }

    fun markup() = session.recipe.markup

    fun startEdit(index: Int) {
        val t = markup().items.getOrNull(index) as? MarkupText ?: return
        state.selected = index
        state.editing = index
        field = TextFieldValue(t.text, TextRange(0, t.text.length))
    }

    fun endEdit() {
        val index = state.editing ?: return
        state.editing = null
        val t = markup().items.getOrNull(index) as? MarkupText
        if (t != null && t.text.isBlank()) {
            session.preview(session.recipe.copy(markup = markup().remove(index)))
            state.selected = null
        }
        session.commit()
    }

    fun close() {
        endEdit()
        if (session.changed) confirmDiscard = true else onClose()
    }

    fun done() {
        endEdit()
        if (session.recipe != editor.recipe) editor.apply(session.recipe)
        onClose()
    }

    fun recolor(color: Int) {
        val i = state.selected ?: return
        val item = markup().items.getOrNull(i) ?: return
        session.apply(session.recipe.copy(markup = markup().replace(i, item.withColor(color))))
    }

    BackHandler { close() }

    val defaultText = stringResource(R.string.markup_text_default)
    // Taps that reach this box would otherwise fall through to the editor underneath.
    Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
        GlassBackdropHost(
            content = { layer ->
                Box(layer.fillMaxSize().background(colors.background)) {
                    val density = LocalDensity.current
                    val top = WindowInsets.statusBars.getTop(density) + with(density) { (HeaderRow + 24.dp).roundToPx() }
                    val bottom = WindowInsets.navigationBars.getBottom(density) +
                        with(density) { (PaletteHeight + PaletteBottom + 24.dp).roundToPx() }
                    CropStage(
                        session = session,
                        aspect = aspect,
                        cropMode = false,
                        dialDrag = null,
                        topPx = top,
                        bottomPx = bottom,
                        markupLayer = { frame ->
                            MarkupCanvas(
                                session = session,
                                state = state,
                                frame = frame,
                                onEditText = ::startEdit,
                                onEndEdit = ::endEdit,
                                onTouch = { optionsOpen = false },
                            )
                        },
                    ) { m -> photo(session.recipe, false, m) }
                    val editing = state.editing
                    val text = editing?.let { markup().items.getOrNull(it) as? MarkupText }
                    if (editing != null && text != null) {
                        TextEditor(
                            value = field,
                            item = text,
                            frame = state.frame,
                            onValue = { v ->
                                field = v
                                session.preview(session.recipe.copy(markup = markup().replace(editing, text.copy(text = v.text))))
                            },
                            onDone = ::endEdit,
                        )
                    }
                }
            },
            chrome = {
                Box(Modifier.fillMaxSize()) {
                    Header(
                        session = session,
                        onClose = ::close,
                        onDone = ::done,
                        onCloseBounds = { closeBounds = it },
                        modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars),
                    )
                    SelectionBar(session, state, onEdit = ::startEdit, onChanged = { optionsOpen = false })
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(start = 20.dp, end = 20.dp, bottom = PaletteBottom),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        MarkupPalette(
                            state = state,
                            onToolAgain = { optionsOpen = !optionsOpen && state.brush != MarkupBrush.ERASER },
                            onColor = {
                                optionsOpen = false
                                colorsOpen = true
                            },
                            plus = {
                                val shape = { kind: ShapeKind ->
                                    {
                                        val f = state.frame
                                        val item = MarkupEditMath.newShape(kind, state.ink.color or OPAQUE, f.width, f.height)
                                        session.apply(session.recipe.copy(markup = markup().plus(item)))
                                        state.selected = markup().items.lastIndex
                                    }
                                }
                                LumeMenuBox(
                                    expanded = plusOpen,
                                    onDismissRequest = { plusOpen = false },
                                    quickActions = listOf(
                                        LumeMenuQuickAction(LumeEditIcons.ShapeRectangle, stringResource(R.string.markup_shape_rectangle), onClick = shape(ShapeKind.RECTANGLE)),
                                        LumeMenuQuickAction(LumeEditIcons.ShapeEllipse, stringResource(R.string.markup_shape_ellipse), onClick = shape(ShapeKind.ELLIPSE)),
                                        LumeMenuQuickAction(LumeEditIcons.ShapeLine, stringResource(R.string.markup_shape_line), onClick = shape(ShapeKind.LINE)),
                                        LumeMenuQuickAction(LumeEditIcons.ShapeArrow, stringResource(R.string.markup_shape_arrow), onClick = shape(ShapeKind.ARROW)),
                                    ),
                                    sections = listOf(
                                        LumeMenuSection(
                                            listOf(
                                                LumeMenuItem(stringResource(R.string.markup_add_text), LumeEditIcons.MarkupText) {
                                                    val item = MarkupText(defaultText, state.ink.color or OPAQUE, 0.5f, 0.5f, MarkupEditMath.NEW_TEXT_SIZE)
                                                    session.apply(session.recipe.copy(markup = markup().plus(item)))
                                                    startEdit(markup().items.lastIndex)
                                                },
                                            ),
                                        ),
                                    ),
                                ) {
                                    MarkupPlusButton {
                                        optionsOpen = false
                                        plusOpen = true
                                    }
                                }
                            },
                        )
                        if (optionsOpen) {
                            MarkupInkOptions(
                                state.brush,
                                state.inks.getValue(state.brush),
                                Modifier.padding(bottom = PaletteHeight + 10.dp),
                            )
                        }
                    }
                }
                MarkupColorSheet(
                    visible = colorsOpen,
                    ink = state.ink,
                    onPick = ::recolor,
                    onDismiss = { colorsOpen = false },
                )
                LumeConfirmPopover(
                    visible = confirmDiscard,
                    message = stringResource(R.string.markup_discard_message),
                    actionLabel = stringResource(R.string.editor_discard),
                    onConfirm = {
                        confirmDiscard = false
                        onClose()
                    },
                    onDismissRequest = { confirmDiscard = false },
                    anchor = closeBounds,
                )
            },
        )
    }
}

@Composable
private fun Header(
    session: EditSession,
    onClose: () -> Unit,
    onDone: () -> Unit,
    onCloseBounds: (Rect) -> Unit,
    modifier: Modifier,
) {
    val colors = LumeTheme.colors
    Row(
        modifier.fillMaxWidth().height(HeaderRow).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(
            LumeIcons.Close,
            stringResource(R.string.markup_close),
            onClick = onClose,
            iconSize = 18.dp,
            modifier = Modifier.onGloballyPositioned { onCloseBounds(it.boundsInWindow()) },
        )
        Spacer(Modifier.width(12.dp))
        Row(
            Modifier.height(44.dp).lumeGlass(shape = { Capsule() }, style = GlassStyle.Control).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HistoryIcon(LumeEditIcons.Undo, stringResource(R.string.editor_undo), session.canUndo, session::undo)
            HistoryIcon(LumeEditIcons.Redo, stringResource(R.string.editor_redo), session.canRedo, session::redo)
        }
        Spacer(Modifier.width(14.dp))
        BasicText(
            stringResource(R.string.editor_markup),
            style = LumeTheme.typography.headline.copy(color = colors.label),
            maxLines = 1,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        val doneLabel = stringResource(R.string.markup_done)
        Box(
            Modifier
                .size(44.dp)
                .background(colors.tint, CircleShape)
                .semantics { contentDescription = doneLabel }
                .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onDone),
            contentAlignment = Alignment.Center,
        ) {
            GlassIcon(LumeIcons.Checkmark, size = 22.dp, tint = Color.White)
        }
    }
}

@Composable
private fun HistoryIcon(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(width = 46.dp, height = 44.dp)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        GlassIcon(icon, size = 22.dp, tint = LumeTheme.colors.label)
    }
}

@Composable
private fun SelectionBar(session: EditSession, state: MarkupUiState, onEdit: (Int) -> Unit, onChanged: () -> Unit) {
    val index = state.selected ?: return
    if (state.editing != null) return
    val markup = session.recipe.markup
    val item = markup.items.getOrNull(index) ?: return
    val frame = state.frame
    if (frame.width <= 0f) return
    val box = MarkupEditMath.bounds(item, frame.width, frame.height).translate(frame.topLeft)
    val colors = LumeTheme.colors
    val style = LumeTheme.typography.subheadline.copy(color = colors.label, fontWeight = FontWeight.Medium)
    val actions = buildList {
        if (item is MarkupText) add(stringResource(R.string.markup_edit) to { onEdit(index) })
        add(
            stringResource(R.string.markup_duplicate) to {
                session.apply(session.recipe.copy(markup = markup.plus(item.moved(0.03f, 0.03f))))
                state.selected = session.recipe.markup.items.lastIndex
            },
        )
        add(
            stringResource(R.string.markup_delete) to {
                session.apply(session.recipe.copy(markup = markup.remove(index)))
                state.selected = null
            },
        )
    }
    Row(
        Modifier
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(0, 0) {
                    val gap = 18.dp.toPx()
                    val x = (box.center.x - p.width / 2f).coerceIn(8.dp.toPx(), constraints.maxWidth - p.width - 8.dp.toPx())
                    val above = box.top - gap - p.height
                    val y = if (above > frame.top - p.height) above else box.bottom + gap
                    p.place(x.roundToInt(), y.roundToInt())
                }
            }
            .height(38.dp)
            .lumeGlass(shape = { Capsule() }, style = GlassStyle.Panel)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { (label, action) ->
            BasicText(
                label,
                style = style,
                maxLines = 1,
                modifier = Modifier
                    .clickable(interactionSource = null, indication = null, role = Role.Button) {
                        onChanged()
                        action()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun TextEditor(value: TextFieldValue, item: MarkupText, frame: Rect, onValue: (TextFieldValue) -> Unit, onDone: () -> Unit) {
    val density = LocalDensity.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val px = item.size * MarkupRenderer.unit(frame.width, frame.height)
    val fontSize = with(density) { (px / fontScale).toSp() }
    val style = TextStyle(
        color = Color(item.color),
        fontSize = fontSize,
        fontFamily = FontFamily.SansSerif,
        textAlign = TextAlign.Center,
        lineHeight = fontSize * 1.17f,
    )
    BasicTextField(
        value = value,
        onValueChange = onValue,
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(LumeTheme.colors.tint),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .focusRequester(focus)
            .layout { measurable, constraints ->
                val p = measurable.measure(Constraints(minWidth = 0, maxWidth = constraints.maxWidth))
                layout(0, 0) {
                    val cx = frame.left + item.x * frame.width
                    val cy = frame.top + item.y * frame.height
                    p.place((cx - p.width / 2f).roundToInt(), (cy - p.height / 2f).roundToInt())
                }
            },
    )
}

private val HeaderRow = 50.dp
private val PaletteBottom = 4.dp
private const val OPAQUE = 0xFF000000.toInt()
