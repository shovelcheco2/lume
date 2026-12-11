package io.github.shovelcheco2.lume.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalLumeColors = staticCompositionLocalOf { LightLumeColors }
val LocalLumeTypography = staticCompositionLocalOf { DefaultLumeTypography }

object LumeTheme {
    val colors: LumeColors
        @Composable @ReadOnlyComposable get() = LocalLumeColors.current
    val typography: LumeTypography
        @Composable @ReadOnlyComposable get() = LocalLumeTypography.current
}

@Composable
fun LumeTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkLumeColors else LightLumeColors
    CompositionLocalProvider(
        LocalLumeColors provides colors,
        LocalLumeTypography provides DefaultLumeTypography,
        LocalTextSelectionColors provides TextSelectionColors(colors.tint, colors.tint.copy(alpha = 0.3f)),
        content = content,
    )
}
