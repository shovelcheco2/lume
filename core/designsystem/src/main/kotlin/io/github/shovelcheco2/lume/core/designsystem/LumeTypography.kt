package io.github.shovelcheco2.lume.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Inter ships Text and Display optical cuts, mirroring the system font's split at 20pt.
val InterText = FontFamily(
    Font(R.font.inter_text_regular, FontWeight.Normal),
    Font(R.font.inter_text_medium, FontWeight.Medium),
    Font(R.font.inter_text_semibold, FontWeight.SemiBold),
    Font(R.font.inter_text_bold, FontWeight.Bold),
)

val InterDisplay = FontFamily(
    Font(R.font.inter_display_regular, FontWeight.Normal),
    Font(R.font.inter_display_medium, FontWeight.Medium),
    Font(R.font.inter_display_semibold, FontWeight.SemiBold),
    Font(R.font.inter_display_bold, FontWeight.Bold),
)

@Immutable
data class LumeTypography(
    val largeTitle: TextStyle,
    val title1: TextStyle,
    val title2: TextStyle,
    val title3: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val callout: TextStyle,
    val subheadline: TextStyle,
    val footnote: TextStyle,
    val caption1: TextStyle,
    val caption2: TextStyle,
)

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun style(family: FontFamily, size: Int, line: Int, tracking: Double, weight: FontWeight = FontWeight.Normal) =
    TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = tracking.em,
        lineHeightStyle = trim,
    )

val DefaultLumeTypography = LumeTypography(
    largeTitle = style(InterDisplay, 34, 41, -0.012, FontWeight.Bold),
    title1 = style(InterDisplay, 28, 34, -0.010, FontWeight.Bold),
    title2 = style(InterDisplay, 22, 28, -0.012, FontWeight.Bold),
    title3 = style(InterDisplay, 20, 25, -0.014, FontWeight.SemiBold),
    headline = style(InterText, 17, 22, -0.022, FontWeight.SemiBold),
    body = style(InterText, 17, 22, -0.022),
    callout = style(InterText, 16, 21, -0.019),
    subheadline = style(InterText, 15, 20, -0.015),
    footnote = style(InterText, 13, 18, -0.006),
    caption1 = style(InterText, 12, 16, 0.0),
    caption2 = style(InterText, 11, 13, 0.006),
)
