package io.github.shovelcheco2.lume.core.designsystem.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBar
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBarDefaults
import io.github.shovelcheco2.lume.core.designsystem.chrome.rememberLargeTitleScroll
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.glass.LocalLumeBackdrop
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme

fun Modifier.photoLikeBackground(seed: Int = 0): Modifier {
    val palettes = listOf(
        listOf(Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFDD835)),
        listOf(Color(0xFFE53935), Color(0xFF8E24AA), Color(0xFFFFB300)),
        listOf(Color(0xFF00897B), Color(0xFF3949AB), Color(0xFFF4511E)),
        listOf(Color(0xFF6D4C41), Color(0xFF26A69A), Color(0xFFEC407A)),
    )
    val p = palettes[seed % palettes.size]
    return background(Brush.linearGradient(p, start = Offset.Zero, end = Offset(900f, 1600f)))
}

@Composable
fun CatalogSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        BasicText(
            title,
            style = LumeTheme.typography.footnote.copy(color = LumeTheme.colors.secondaryLabel),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        content()
    }
}

/**
 * Backdrop of the whole catalog page, for overlays that open in their own window (menus, context menu, sheet).
 * Glass drawn inside the page itself must not sample it: the page layer would end up drawing itself.
 */
internal val LocalCatalogScreenBackdrop = staticCompositionLocalOf<Backdrop> { emptyBackdrop() }

@Composable
internal fun WithScreenBackdrop(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLumeBackdrop provides LocalCatalogScreenBackdrop.current, content = content)
}

@Composable
internal fun GlassStage(
    modifier: Modifier = Modifier,
    background: @Composable (Modifier) -> Unit = { m -> PhotoMosaic(m, rows = 6) },
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth().clipToBounds()) {
        GlassBackdropHost(
            content = { m -> background(m.matchParentSize()) },
            chrome = { Box(Modifier.fillMaxWidth(), content = content) },
        )
    }
}

@Composable
fun CatalogScreen(initialScroll: Int = 0) {
    val scroll = rememberScrollState(initialScroll)
    val density = LocalDensity.current
    val top = with(density) { WindowInsets.statusBars.getTop(this).toDp() } +
        LargeTitleTopBarDefaults.contentTop(hasSubtitle = false)
    Box(Modifier.fillMaxSize()) {
        GlassBackdropHost(
            content = { m ->
                CompositionLocalProvider(
                    LocalCatalogScreenBackdrop provides LocalLumeBackdrop.current,
                    LocalLumeBackdrop provides emptyBackdrop(),
                ) {
                    Column(m.fillMaxSize().background(LumeTheme.colors.groupedBackground).verticalScroll(scroll)) {
                        Spacer(Modifier.height(top))
                        CatalogChrome()
                        CatalogContent()
                        Spacer(Modifier.navigationBarsPadding().height(120.dp))
                    }
                }
            },
        ) {
            LargeTitleTopBar(title = "Catálogo", scroll = rememberLargeTitleScroll(scroll))
        }
    }
}
