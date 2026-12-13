package io.github.shovelcheco2.lume.core.designsystem

import androidx.compose.ui.graphics.Color

/** Overlay colors for text recognized in a photo (iOS Live Text look), the same in light and dark themes. */
object LumeLiveText {
    /** Match of the search text, a yellow wash over the undimmed word, stronger than iOS so it reads on light photos. */
    val SearchHighlight = Color(0x59FFE600)

    /** Photo dimming around search matches, so a thin highlight stands out (iOS darkens the photo to 75%). */
    val SearchDim = Color(0x40000000)

    /** Photo dimming while Live Text is on. */
    val Dim = Color(0x66000000)

    /** Lit lines of text while Live Text is on, a quarter white over the dimmed photo as measured on iOS. */
    val Line = Color(0x40FFFFFF)

    /** Selected text, the system blue. */
    fun selection(tint: Color): Color = tint.copy(alpha = 0.34f)
}
