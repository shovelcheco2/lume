package io.github.shovelcheco2.lume.core.designsystem.components.internal

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

private object WindowOrigin : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset.Zero
}

/**
 * Window-sized popup whose coordinates match the host window, so overlays can be placed with boundsInWindow.
 * A tap outside the content only dismisses (it is not passed to the screen below), as on iOS.
 */
@Composable
internal fun FullScreenPopup(
    onDismissRequest: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Popup(
        popupPositionProvider = WindowOrigin,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = false, clippingEnabled = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(onDismissRequest) { detectTapGestures { onDismissRequest() } },
            content = content,
        )
    }
}

/**
 * Keeps taps on an overlay's surface from reaching the [FullScreenPopup] dismiss layer. Only the release is consumed,
 * so drags and children's own gestures keep working.
 */
internal fun Modifier.blockDismissTaps(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent().changes.forEach { if (it.changedToUp()) it.consume() }
    }
}
