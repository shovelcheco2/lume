package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import coil3.compose.AsyncImage
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.map.MapAttribution
import io.github.shovelcheco2.lume.core.map.MapLibreMap
import io.github.shovelcheco2.lume.core.map.MapPinFrame
import io.github.shovelcheco2.lume.core.map.MapStyles
import io.github.shovelcheco2.lume.core.media.people.PhotoFace
import io.github.shovelcheco2.lume.core.media.thumbnail.FaceCrop
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.LocalInsetGroupColor
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun ColumnScope.InfoSheetContent(
    item: MediaItem,
    rawDetails: MediaDetails,
    faces: List<PhotoFace>,
    formats: ViewerFormats,
    onOpenPlace: (latitude: Double, longitude: Double, city: String?) -> Unit,
    onOpenPerson: (personId: Long) -> Unit,
    onCaptionChange: (MediaItem, String) -> Unit = { _, _ -> },
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val details = remember(rawDetails, item.latitude, item.longitude) { rawDetails.withLocationFallback(item) }
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        CaptionField(item, onCaptionChange)
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 4.dp)) {
            BasicText(
                stringResource(R.string.viewer_date_at, formats.fullDate(item.dateTaken), formats.time(item.dateTaken)),
                style = type.subheadline.copy(color = colors.label),
                modifier = Modifier.semantics { heading() },
            )
            BasicText(
                item.displayName,
                style = type.subheadline.copy(color = colors.secondaryLabel),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        CameraCard(item, details, formats)
        if (faces.isNotEmpty()) PeopleRow(item, faces, onOpenPerson)
        if (details.hasLocation) LocationCard(item, details, formats, onOpenPlace)
    }
}

/**
 * iOS keeps the caption in a full-width band at the top of the panel and saves it when editing ends; here that is
 * Done, losing focus, or the panel going away with the text still changed.
 */
@Composable
private fun CaptionField(item: MediaItem, onCaptionChange: (MediaItem, String) -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val draft = remember(item.id) { mutableStateOf(item.caption.orEmpty()) }
    var text by draft
    val save by rememberUpdatedState(onCaptionChange)
    val current by rememberUpdatedState(item)
    val focus = LocalFocusManager.current
    // Bound to this item's own draft, so paging to the next photo still saves what was typed on this one.
    DisposableEffect(item.id) {
        val owner = item
        onDispose { if (draft.value.trim() != owner.caption.orEmpty().trim()) save(owner, draft.value) }
    }
    val placeholder = stringResource(R.string.viewer_add_caption)
    BasicTextField(
        value = text,
        onValueChange = { text = it },
        textStyle = type.body.copy(color = colors.label),
        cursorBrush = SolidColor(colors.tint),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .onFocusChanged { if (!it.isFocused && text.trim() != current.caption.orEmpty().trim()) save(current, text) }
            .semantics { contentDescription = placeholder },
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (text.isEmpty()) BasicText(placeholder, style = type.body.copy(color = colors.tertiaryLabel))
                inner()
            }
        },
    )
}

/**
 * iOS 26 camera card (IMG_0194): a tinted header row with the device and format, the lens and size lines, and a row of
 * divided cells (exposure for photos, frame rate and length for videos). Smaller corners than the grouped lists.
 */
@Composable
private fun CameraCard(item: MediaItem, details: MediaDetails, formats: ViewerFormats) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val secondary = type.subheadline.copy(color = colors.secondaryLabel)
    val cells = if (item.isVideo) videoCells(item, details, formats) else exposureCells(details, formats)
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedRectangle(CardCorner))
            .background(LocalInsetGroupColor.current ?: colors.secondaryGroupedBackground),
    ) {
        Row(
            Modifier.fillMaxWidth().background(colors.tertiaryFill).height(30.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                details.camera ?: if (item.isVideo) stringResource(R.string.viewer_video) else stringResource(R.string.viewer_no_camera),
                style = type.subheadline.copy(color = if (details.camera != null || item.isVideo) colors.label else colors.secondaryLabel),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            FormatBadge(formatName(item.mimeType))
            if (item.isVideo) {
                LumeIcon(LumeIcons.Video, null, tint = colors.secondaryLabel, size = 20.dp, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)) {
            lensLine(details, formats)?.let { BasicText(it, style = secondary, modifier = Modifier.padding(bottom = 3.dp)) }
            BasicText(sizeLine(item, details, formats), style = secondary)
        }
        if (cells.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(0.5.dp).background(colors.separator))
            Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
                cells.forEachIndexed { i, cell ->
                    if (i > 0) Box(Modifier.width(0.5.dp).height(12.dp).background(colors.separator))
                    BasicText(
                        cell,
                        style = type.footnote.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private val CardCorner = 10.dp

@Composable
private fun FormatBadge(text: String) {
    if (text.isEmpty()) return
    val colors = LumeTheme.colors
    Box(
        Modifier.padding(start = 8.dp).clip(RoundedRectangle(5.dp)).background(colors.tertiaryFill).padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        BasicText(text, style = LumeTheme.typography.caption2.copy(color = colors.secondaryLabel, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun LocationCard(item: MediaItem, details: MediaDetails, formats: ViewerFormats, onOpenPlace: (Double, Double, String?) -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val lat = details.latitude ?: return
    val lon = details.longitude ?: return
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(RoundedRectangle(CardCorner))
            .background(LocalInsetGroupColor.current ?: colors.secondaryGroupedBackground),
    ) {
        // Created only while the sheet is open and only for the page on screen, so paging never builds several maps.
        val camera = remember(lat, lon) { CameraPosition.Builder().target(LatLng(lat, lon)).zoom(MINI_MAP_ZOOM).build() }
        val open = stringResource(R.string.viewer_open_map)
        Box(
            Modifier.fillMaxWidth().height(180.dp)
                .semantics { contentDescription = open; role = Role.Button }
                .pressable(onClick = { onOpenPlace(lat, lon, item.place?.city) }),
        ) {
            if (LocalViewerLoadsMap.current) {
                MapLibreMap(
                    styleUrl = if (colors.isDark) MapStyles.DARK else MapStyles.LIGHT,
                    initialCamera = camera,
                    interactive = false,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(colors.tertiaryFill))
            }
            MapPinFrame(Modifier.align(Alignment.Center).size(52.dp)) {
                LocalViewerStill.current(item, ContentScale.Crop, Modifier.fillMaxSize())
            }
            MapAttribution(Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 6.dp))
        }
        BasicText(
            coordinates(details, formats.locale),
            style = type.subheadline.copy(color = colors.label),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        )
    }
}

val LocalViewerLoadsMap = staticCompositionLocalOf { true }

private const val MINI_MAP_ZOOM = 13.0

@Composable
private fun PeopleRow(item: MediaItem, faces: List<PhotoFace>, onOpenPerson: (Long) -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val shown = remember(faces) { faces.distinctBy { it.personId ?: -it.faceId } }
    Column(Modifier.padding(top = 10.dp)) {
        BasicText(
            stringResource(R.string.viewer_people),
            style = type.headline.copy(color = colors.label),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).semantics { heading() },
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(shown, key = { it.faceId }) { face ->
                val name = face.name?.takeIf { it.isNotBlank() }
                val personId = face.personId
                val label = name ?: stringResource(R.string.viewer_add_name)
                Column(
                    Modifier.width(72.dp).then(
                        if (personId != null) Modifier.semantics { role = Role.Button }.pressable(onClick = { onOpenPerson(personId) }) else Modifier,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = remember(face.faceId) {
                            FaceCrop(item.uri, item.id, item.dateModified, face.left, face.top, face.right, face.bottom)
                        },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(colors.tertiaryFill),
                    )
                    if (personId != null) {
                        BasicText(
                            label,
                            style = type.caption1.copy(color = if (name != null) colors.label else colors.tint, textAlign = TextAlign.Center),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

internal fun formatName(mime: String): String = when (val sub = mime.substringAfter('/').lowercase(Locale.ROOT)) {
    "heic", "heif" -> "HEIF"
    "jpeg", "jpg" -> "JPEG"
    "quicktime" -> "MOV"
    "x-matroska" -> "MKV"
    "3gpp" -> "3GP"
    "x-adobe-dng" -> "RAW"
    else -> sub.substringAfter("x-").uppercase(Locale.ROOT)
}

@Composable
private fun lensLine(details: MediaDetails, formats: ViewerFormats): String? {
    val parts = buildList {
        details.focalLength35mm?.let { add("$it mm") } ?: details.focalLengthMm?.let { add(formats.number(it) + " mm") }
        details.aperture?.let { add("ƒ" + formats.number(it)) }
    }.joinToString(" ")
    val lens = details.lens?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        lens != null && parts.isNotEmpty() -> "$lens — $parts"
        lens != null -> lens
        parts.isNotEmpty() -> parts
        else -> null
    }
}

@Composable
private fun sizeLine(item: MediaItem, details: MediaDetails, formats: ViewerFormats): String {
    val parts = mutableListOf<String>()
    if (item.displayWidth > 0 && item.displayHeight > 0) {
        if (!item.isVideo) parts += stringResource(R.string.viewer_megapixels, formats.megapixels(item.displayWidth, item.displayHeight))
        parts += "${item.displayWidth} × ${item.displayHeight}"
    }
    if (item.sizeBytes > 0) parts += formats.fileSize(item.sizeBytes)
    return parts.joinToString(" • ")
}

@Composable
private fun videoCells(item: MediaItem, details: MediaDetails, formats: ViewerFormats): List<String> = buildList {
    details.frameRate?.let { add(stringResource(R.string.viewer_fps, formats.number(it.toDouble()))) }
    if (item.durationMs > 0) add(formats.clock(item.durationMs))
}

private fun exposureCells(details: MediaDetails, formats: ViewerFormats): List<String> = buildList {
    details.iso?.let { add("ISO $it") }
    details.focalLengthMm?.let { add(formats.number(it) + " mm") }
    details.exposureBias?.let { add((if (abs(it) < 0.05) "0" else formats.number(it)) + " ev") }
    details.aperture?.let { add("ƒ" + formats.number(it)) }
    details.exposureSeconds?.let { add(shutter(it, formats)) }
}

internal fun shutter(seconds: Double, formats: ViewerFormats): String =
    if (seconds < 1.0) "1/${(1.0 / seconds).roundToInt()} s" else formats.number(seconds) + " s"

private fun coordinates(details: MediaDetails, locale: Locale): String {
    val lat = details.latitude ?: return ""
    val lon = details.longitude ?: return ""
    fun dms(v: Double, pos: Char, neg: Char) = String.format(locale, "%.4f° %c", abs(v), if (v >= 0) pos else neg)
    return dms(lat, 'N', 'S') + ", " + dms(lon, 'E', 'W')
}

internal fun MediaDetails.withLocationFallback(item: MediaItem): MediaDetails =
    if (hasLocation) this else copy(latitude = item.latitude ?: latitude, longitude = item.longitude ?: longitude)
