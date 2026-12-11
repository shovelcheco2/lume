package io.github.shovelcheco2.lume.core.designsystem.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.CollectionCard
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.InsetGroup
import io.github.shovelcheco2.lume.core.designsystem.components.InsetGroupedList
import io.github.shovelcheco2.lume.core.designsystem.components.LumeListRow
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuPanel
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuQuickAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.LumeToggle
import io.github.shovelcheco2.lume.core.designsystem.components.LumeToggleRow
import io.github.shovelcheco2.lume.core.designsystem.components.MediaCell
import io.github.shovelcheco2.lume.core.designsystem.components.MemoryCard
import io.github.shovelcheco2.lume.core.designsystem.components.PersonCircle
import io.github.shovelcheco2.lume.core.designsystem.components.SectionHeader
import io.github.shovelcheco2.lume.core.designsystem.components.UtilityPill
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeEditIcons

@Composable
fun CatalogContent() {
    CatalogSection("Ícones") { IconGrid() }
    CatalogSection("Cabeçalho de seção e cartões") { CollectionsSample() }
    CatalogSection("Pessoas") { PeopleSample() }
    CatalogSection("Célula de mídia") { MediaGridSample() }
    CatalogSection("Menu pull-down") { MenuSample() }
    CatalogSection("Menu de contexto (toque longo)") { ContextMenuSample() }
    CatalogSection("Sheet") { SheetSample() }
    CatalogSection("Lista agrupada e toggle") { ListSample() }
    CatalogSection("Toggle sobre fotos · arraste o botão") { ToggleStage() }
}

@Composable
internal fun ToggleStage() {
    var a by remember { mutableStateOf(true) }
    var b by remember { mutableStateOf(false) }
    GlassStage(background = { m -> PhotoMosaic(m, rows = 1, seedOffset = 6) }) {
        Row(
            Modifier.fillMaxWidth().height(96.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LumeToggle(a, { a = it })
            LumeToggle(b, { b = it })
        }
    }
}

@Composable
fun IconGrid(modifier: Modifier = Modifier) {
    val colors = LumeTheme.colors
    FlowRow(
        modifier.fillMaxWidth().padding(horizontal = 12.dp),
        maxItemsInEachRow = 6,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        (LumeIcons.all + LumeEditIcons.all).forEach { (name, icon) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                LumeIcon(icon, name, tint = colors.label, size = 28.dp)
                BasicText(
                    name,
                    style = LumeTheme.typography.caption2.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

@Composable
fun CollectionsSample() {
    var memoriesCollapsed by remember { mutableStateOf(false) }
    Column {
        SectionHeader("Memórias", onClick = {}, collapsed = memoriesCollapsed, onCollapsedChange = { memoriesCollapsed = it })
        if (!memoriesCollapsed) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MemoryCard("Reykjavík, Islândia", "7 de jul. de 2024", Modifier.width(240.dp), onClick = {}, onPlay = {}) {
                    Box(Modifier.fillMaxSize().photoLikeBackground(0))
                }
                MemoryCard("Verão", "2022", Modifier.width(240.dp), onClick = {}, onPlay = {}) {
                    Box(Modifier.fillMaxSize().photoLikeBackground(2))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        SectionHeader("Fixados", onClick = {}, collapsed = false, actionLabel = "Editar")
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf("Favoritos", "Salvos", "Vídeos", "Mapa").forEachIndexed { i, t ->
                CollectionCard(t, onClick = {}) { Box(Modifier.fillMaxSize().photoLikeBackground(i + 1)) }
            }
        }
        Spacer(Modifier.height(12.dp))
        SectionHeader("Utilitários", onClick = {}, collapsed = false)
        UtilitiesGrid()
    }
}

@Composable
fun UtilitiesGrid() {
    val items = listOf(
        Triple("Favoritos", LumeIcons.Heart, false),
        Triple("Desenhos", LumeIcons.Pencil, false),
        Triple("Ocultos", LumeIcons.EyeSlash, true),
        Triple("Importados", LumeIcons.Folder, false),
        Triple("Apagados", LumeIcons.Trash, true),
        Triple("Recentes", LumeIcons.Clock, false),
    )
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (t, icon, locked) -> UtilityPill(t, icon, Modifier.weight(1f), locked = locked, onClick = {}) }
            }
        }
    }
}

@Composable
fun PeopleSample() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        PersonCircle("Bruna", isFavorite = true, onClick = {}) { Box(Modifier.fillMaxSize().photoLikeBackground(1)) }
        PersonCircle("Ângela", isFavorite = true, onClick = {}) { Box(Modifier.fillMaxSize().photoLikeBackground(2)) }
        PersonCircle("Rex", onClick = {}) { Box(Modifier.fillMaxSize().photoLikeBackground(3)) }
    }
}

@Composable
fun MediaGridSample() {
    var selected by remember { mutableStateOf(setOf(4, 5)) }
    Column(verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
        (0 until 2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                (0 until 3).forEach { col ->
                    val i = row * 3 + col
                    MediaCell(
                        contentDescription = "Foto $i",
                        modifier = Modifier.weight(1f),
                        duration = if (i == 1) "0:25" else if (i == 4) "1:02" else null,
                        isFavorite = i == 2 || i == 5,
                        isLive = i == 3,
                        selectionMode = row == 1,
                        selected = i in selected,
                        onClick = { selected = if (i in selected) selected - i else selected + i },
                    ) { Box(Modifier.fillMaxSize().photoLikeBackground(i)) }
                }
            }
        }
    }
}

fun sampleMenuSections(check: Int = 0, onCheck: (Int) -> Unit = {}): List<LumeMenuSection> = listOf(
    LumeMenuSection(
        listOf(
            LumeMenuItem("Ambas as bibliotecas", LumeIcons.Library, checked = check == 0) { onCheck(0) },
            LumeMenuItem("Biblioteca pessoal", LumeIcons.PersonFill, checked = check == 1) { onCheck(1) },
            LumeMenuItem("Biblioteca compartilhada", LumeIcons.People, checked = check == 2) { onCheck(2) },
        ),
    ),
    LumeMenuSection(
        listOf(
            LumeMenuItem("Mostrar tudo") {},
            LumeMenuItem("Recolher tudo") {},
        ),
    ),
    LumeMenuSection(listOf(LumeMenuItem("Reordenar") {})),
    LumeMenuSection(listOf(LumeMenuItem("Apagar", LumeIcons.Trash, destructive = true) {})),
)

fun sampleQuickActions(selected: Int = 0, onSelect: (Int) -> Unit = {}) = listOf(
    LumeMenuQuickAction(LumeIcons.Grid1x2Fill, "Cartões grandes", selected == 0) { onSelect(0) },
    LumeMenuQuickAction(LumeIcons.Grid3x3Fill, "Grade pequena", selected == 1) { onSelect(1) },
    LumeMenuQuickAction(LumeIcons.Grid2x2Fill, "Grade média", selected == 2) { onSelect(2) },
)

@Composable
fun MenuSample() {
    var expanded by remember { mutableStateOf(false) }
    var check by remember { mutableIntStateOf(0) }
    var grid by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassStage {
            Row(
                Modifier.fillMaxWidth().height(440.dp).padding(16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                LumeMenuBox(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    sections = sampleMenuSections(check) { check = it },
                    quickActions = sampleQuickActions(grid) { grid = it },
                ) {
                    GlassCircleButton(LumeIcons.Ellipsis, "Mais", { expanded = true }, overMedia = true)
                }
            }
        }
        GlassStage(background = { m -> PhotoMosaic(m, rows = 6, seedOffset = 4) }) {
            Box(Modifier.fillMaxWidth().height(400.dp), contentAlignment = Alignment.Center) {
                LumeMenuPanel(sampleMenuSections(check) { check = it }, {}, quickActions = sampleQuickActions(grid) { grid = it })
            }
        }
    }
}

@Composable
fun ContextMenuSample() {
    val sections = listOf(
        LumeMenuSection(
            listOf(
                LumeMenuItem("Copiar", LumeIcons.Share) {},
                LumeMenuItem("Compartilhar", LumeIcons.Share) {},
                LumeMenuItem("Favoritar", LumeIcons.Heart) {},
            ),
        ),
        LumeMenuSection(listOf(LumeMenuItem("Apagar", LumeIcons.Trash, destructive = true) {})),
    )
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        WithScreenBackdrop {
            ContextMenuBox(sections, previewAspectRatio = 0.75f) {
                CollectionCard("Segure aqui") { Box(Modifier.fillMaxSize().photoLikeBackground(3)) }
            }
        }
    }
}

@Composable
fun SheetSample() {
    var open by remember { mutableStateOf(false) }
    var on by remember { mutableStateOf(true) }
    Box(Modifier.padding(horizontal = 20.dp)) {
        UtilityPill("Abrir sheet", LumeIcons.ChevronUp, Modifier.width(200.dp), onClick = { open = true })
    }
    WithScreenBackdrop {
        LumeSheet(open, onDismissRequest = { open = false }) {
            BasicText(
                "Opções",
                style = LumeTheme.typography.headline.copy(color = LumeTheme.colors.label, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                InsetGroup {
                    LumeToggleRow("Mostrar no álbum", on, { on = it }, icon = LumeIcons.Eye)
                    LumeListRow("Local", icon = LumeIcons.Location, value = "Lisboa", showChevron = true, onClick = {})
                }
                InsetGroup(header = "Rolagem interna") {
                    repeat(14) { i -> LumeListRow("Item ${i + 1}", icon = LumeIcons.Photo, showChevron = true, onClick = {}) }
                }
            }
        }
    }
}

@Composable
fun ListSample() {
    var a by remember { mutableStateOf(true) }
    var b by remember { mutableStateOf(false) }
    InsetGroupedList {
        InsetGroup(header = "Álbuns", footer = "Os álbuns ocultos ficam bloqueados com a biometria do aparelho.") {
            LumeListRow("Vídeos", icon = LumeIcons.Video, value = "112", showChevron = true, onClick = {})
            LumeListRow("Selfies", icon = LumeIcons.Person, value = "48", showChevron = true, onClick = {})
            LumeListRow("Ocultos", icon = LumeIcons.EyeSlash, trailing = {
                LumeIcon(LumeIcons.LockFill, null, tint = LumeTheme.colors.tertiaryLabel, size = 13.dp)
            }, showChevron = true, onClick = {})
        }
        InsetGroup(header = "Ajustes") {
            LumeToggleRow("Mostrar memórias", a, { a = it }, icon = LumeIcons.Play, iconBackground = LumeTheme.colors.pink)
            LumeToggleRow("Usar a senha", b, { b = it }, icon = LumeIcons.Lock, iconBackground = LumeTheme.colors.gray)
            LumeListRow("Simples, sem ícone", value = "Valor")
        }
        Row(
            Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LumeToggle(true, {})
            LumeToggle(false, {})
            LumeToggle(true, {}, enabled = false)
        }
    }
}
