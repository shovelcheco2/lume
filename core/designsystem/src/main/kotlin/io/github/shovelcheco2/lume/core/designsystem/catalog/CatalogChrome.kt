package io.github.shovelcheco2.lume.core.designsystem.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassSegmentedCapsule
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabBar
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabItem
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassViewerToolbar
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBar
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBarDefaults
import io.github.shovelcheco2.lume.core.designsystem.chrome.rememberLargeTitleScroll
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons

private val NoInsets = WindowInsets(0)

@Composable
fun CatalogChrome() {
    CatalogSection("Barra de abas · sobre fotos") { ChromeDemoTabBar(overPhotos = true) }
    CatalogSection("Barra de abas · sobre conteúdo claro") { ChromeDemoTabBar(overPhotos = false) }
    CatalogSection("Botões de vidro") { ChromeDemoButtons() }
    CatalogSection("Barra do visualizador") { ChromeDemoViewerToolbar() }
    CatalogSection("Seletor de período") { ChromeDemoSegmented() }
    CatalogSection("Barra de título grande · role dentro do quadro") { ChromeDemoTopBar() }
    CatalogSection("Barra de título sobre fotos") { ChromeDemoTopBarOverMedia() }
}

@Composable
internal fun PhotoMosaic(modifier: Modifier = Modifier, rows: Int = 3, seedOffset: Int = 0) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
        repeat(rows) { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                repeat(3) { c ->
                    val seed = r * 3 + c + seedOffset
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .photoLikeBackground(seed)
                            .drawBehind {
                                drawCircle(
                                    Color.White.copy(alpha = 0.75f),
                                    radius = size.minDimension * (0.12f + 0.05f * (seed % 3)),
                                    center = Offset(size.width * (0.3f + 0.15f * (seed % 4)), size.height * 0.35f),
                                )
                                drawRect(
                                    Color.Black.copy(alpha = 0.35f),
                                    topLeft = Offset(0f, size.height * 0.7f),
                                )
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun CardsPage(modifier: Modifier = Modifier) {
    Column(
        modifier.background(LumeTheme.colors.background).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BasicText("Destaques", style = LumeTheme.typography.title2.copy(color = LumeTheme.colors.label))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(RoundedRectangle(18.dp))
                        .photoLikeBackground(i + 1),
                )
            }
        }
        BasicText(
            "Fixados",
            style = LumeTheme.typography.title2.copy(color = LumeTheme.colors.label),
        )
    }
}

@Composable
private fun DemoFrame(height: Dp, content: @Composable (Modifier) -> Unit, chrome: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedRectangle(0.dp))) {
        GlassBackdropHost(content = content, chrome = chrome)
    }
}

@Composable
internal fun ChromeDemoTabBar(overPhotos: Boolean) {
    var selected by remember { mutableIntStateOf(0) }
    DemoFrame(
        height = 190.dp,
        content = { m ->
            if (overPhotos) PhotoMosaic(m.fillMaxSize(), seedOffset = 2) else CardsPage(m.fillMaxSize())
        },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            GlassTabBar(
                items = listOf(
                    GlassTabItem("Biblioteca", LumeIcons.LibraryFill),
                    GlassTabItem("Coleções", LumeIcons.CollectionsFill),
                ),
                selectedIndex = selected,
                onSelect = { selected = it },
                searchIcon = LumeIcons.Search,
                searchContentDescription = "Buscar",
                onSearch = {},
                windowInsets = NoInsets,
            )
        }
    }
}

@Composable
internal fun ChromeDemoButtons() {
    DemoFrame(
        height = 190.dp,
        content = { m ->
            Column(m.fillMaxSize()) {
                PhotoMosaic(Modifier.fillMaxWidth(), rows = 1)
                Box(Modifier.fillMaxSize().background(LumeTheme.colors.background))
            }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(vertical = 24.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(LumeIcons.Filter, "Filtrar", {}, overMedia = true)
                GlassCapsuleButton("Selecionar", {}, overMedia = true)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(LumeIcons.ChevronLeft, "Voltar", {})
                Spacer(Modifier.weight(1f))
                GlassCapsuleButton("Editar", {}, tinted = true)
                GlassCapsuleButton("Selecionar", {})
                GlassCircleButton(LumeIcons.Ellipsis, "Mais", {})
            }
        }
    }
}

@Composable
internal fun ChromeDemoViewerToolbar() {
    val leading = GlassAction(LumeIcons.Share, "Compartilhar", {})
    val trailing = GlassAction(LumeIcons.Trash, "Apagar", {})
    val group = listOf(
        GlassAction(LumeIcons.Heart, "Favoritar", {}),
        GlassAction(LumeIcons.Info, "Informações", {}),
        GlassAction(LumeIcons.Adjust, "Editar", {}),
    )
    DemoFrame(
        height = 220.dp,
        content = { m ->
            Column(m.fillMaxSize().background(LumeTheme.colors.background)) {
                PhotoMosaic(Modifier.fillMaxWidth(), rows = 1, seedOffset = 5)
            }
        },
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            GlassViewerToolbar(leading, group, trailing, overMedia = true, windowInsets = NoInsets)
            GlassViewerToolbar(leading, group, trailing, windowInsets = NoInsets)
        }
    }
}

@Composable
internal fun ChromeDemoSegmented() {
    var a by remember { mutableIntStateOf(2) }
    var b by remember { mutableIntStateOf(0) }
    DemoFrame(
        height = 160.dp,
        content = { m ->
            Column(m.fillMaxSize()) {
                PhotoMosaic(Modifier.fillMaxWidth(), rows = 1, seedOffset = 7)
                Box(Modifier.fillMaxSize().background(LumeTheme.colors.background))
            }
        },
    ) {
        val segments = listOf("Anos", "Meses", "Todas")
        Column(
            Modifier.fillMaxSize().padding(vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GlassSegmentedCapsule(segments, a, { a = it }, overMedia = true)
            GlassSegmentedCapsule(segments, b, { b = it })
        }
    }
}

@Composable
internal fun ChromeDemoTopBar(initialScroll: Int = 0) {
    val state = rememberScrollState(initialScroll)
    DemoFrame(
        height = 360.dp,
        content = { m ->
            Column(m.fillMaxSize().background(LumeTheme.colors.background).verticalScroll(state)) {
                Spacer(Modifier.height(LargeTitleTopBarDefaults.contentTop(hasSubtitle = false)))
                CardsPage()
                PhotoMosaic(Modifier.fillMaxWidth(), rows = 4, seedOffset = 1)
            }
        },
    ) {
        LargeTitleTopBar(
            title = "Coleções",
            scroll = rememberLargeTitleScroll(state),
            windowInsets = NoInsets,
        ) {
            GlassCircleButton(LumeIcons.Ellipsis, "Mais", {})
        }
    }
}

@Composable
internal fun ChromeDemoTopBarOverMedia() {
    DemoFrame(
        height = 260.dp,
        content = { m -> PhotoMosaic(m.fillMaxSize(), seedOffset = 3) },
    ) {
        LargeTitleTopBar(
            title = "Biblioteca",
            subtitle = "282 itens",
            overMedia = true,
            windowInsets = NoInsets,
        ) {
            GlassCircleButton(LumeIcons.Filter, "Filtrar", {}, overMedia = true)
            GlassCapsuleButton("Selecionar", {}, overMedia = true)
        }
    }
}

@Composable
internal fun ChromeDemoScreen() {
    var selected by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        GlassBackdropHost(
            content = { m -> PhotoMosaic(m.fillMaxSize(), rows = 7) },
        ) {
            LargeTitleTopBar(
                title = "Biblioteca",
                subtitle = "282 itens",
                overMedia = true,
            ) {
                GlassCircleButton(LumeIcons.Filter, "Filtrar", {}, overMedia = true)
                GlassCapsuleButton("Selecionar", {}, overMedia = true)
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                GlassTabBar(
                    items = listOf(
                        GlassTabItem("Biblioteca", LumeIcons.LibraryFill),
                        GlassTabItem("Coleções", LumeIcons.CollectionsFill),
                    ),
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    searchIcon = LumeIcons.Search,
                    searchContentDescription = "Buscar",
                    onSearch = {},
                )
            }
        }
    }
}
