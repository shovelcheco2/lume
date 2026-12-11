package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun sectionTitle(section: CollectionSection): String = stringResource(
    when (section) {
        CollectionSection.MEMORIES -> R.string.section_memories
        CollectionSection.PINNED -> R.string.section_pinned
        CollectionSection.ALBUMS -> R.string.section_albums
        CollectionSection.PEOPLE -> R.string.section_people
        CollectionSection.FEATURED -> R.string.section_featured
        CollectionSection.RECENT_DAYS -> R.string.section_recent_days
        CollectionSection.TRIPS -> R.string.section_trips
        CollectionSection.MEDIA_TYPES -> R.string.section_media_types
        CollectionSection.UTILITIES -> R.string.section_utilities
    },
)

@Composable
internal fun smartTitle(smart: SmartCollection): String = stringResource(
    when (smart) {
        SmartCollection.VIDEOS -> R.string.smart_videos
        SmartCollection.SELFIES -> R.string.smart_selfies
        SmartCollection.LIVE_PHOTOS -> R.string.smart_live
        SmartCollection.PANORAMAS -> R.string.smart_panoramas
        SmartCollection.SCREENSHOTS -> R.string.smart_screenshots
        SmartCollection.SCREEN_RECORDINGS -> R.string.smart_screen_recordings
        SmartCollection.ANIMATED -> R.string.smart_animated
        SmartCollection.FAVORITES -> R.string.smart_favorites
        SmartCollection.HIDDEN -> R.string.smart_hidden
        SmartCollection.RECENTLY_DELETED -> R.string.smart_deleted
        SmartCollection.IMPORTS -> R.string.smart_imports
        SmartCollection.NOT_IN_ANY_ALBUM -> R.string.smart_no_album
        SmartCollection.EDITED -> R.string.smart_edited
    },
)

internal fun smartIcon(smart: SmartCollection): ImageVector = when (smart) {
    SmartCollection.VIDEOS -> LumeIcons.Video
    SmartCollection.SELFIES -> LumeIcons.Selfie
    SmartCollection.LIVE_PHOTOS -> LumeIcons.Live
    SmartCollection.PANORAMAS -> LumeIcons.Panorama
    SmartCollection.SCREENSHOTS -> LumeIcons.Screenshot
    SmartCollection.SCREEN_RECORDINGS -> LumeIcons.ScreenRecording
    SmartCollection.ANIMATED -> LumeIcons.Animated
    SmartCollection.FAVORITES -> LumeIcons.Heart
    SmartCollection.HIDDEN -> LumeIcons.EyeSlash
    SmartCollection.RECENTLY_DELETED -> LumeIcons.Trash
    SmartCollection.IMPORTS -> LumeIcons.Import
    SmartCollection.NOT_IN_ANY_ALBUM -> LumeIcons.CollectionsSlash
    SmartCollection.EDITED -> LumeIcons.Adjust
}

@Composable
internal fun pillTitle(pill: CollectionPill): String = when {
    pill.smart != null -> smartTitle(pill.smart)
    pill.extra == CollectionPill.Extra.DUPLICATES -> stringResource(R.string.smart_duplicates)
    else -> stringResource(R.string.map_title)
}

internal fun pillIcon(pill: CollectionPill): ImageVector = when {
    pill.smart != null -> smartIcon(pill.smart)
    pill.extra == CollectionPill.Extra.DUPLICATES -> LumeIcons.Copy
    else -> LumeIcons.Map
}

@Composable
internal fun tileTitle(tile: CollectionTile): String = when {
    tile.title != null -> tile.title
    tile.smart != null -> smartTitle(tile.smart)
    tile.kind == TileKind.MAP -> stringResource(R.string.map_title)
    tile.kind == TileKind.DAY -> dayTitle(tile.day)
    tile.kind == TileKind.TRIP -> stringResource(R.string.trip_untitled)
    else -> ""
}

internal fun tileIcon(tile: CollectionTile): ImageVector = when (tile.kind) {
    TileKind.FOLDER -> LumeIcons.Folder
    TileKind.MAP -> LumeIcons.Map
    TileKind.PLACE -> LumeIcons.Location
    TileKind.SMART -> tile.smart?.let(::smartIcon) ?: LumeIcons.Library
    else -> LumeIcons.Library
}

internal fun parseDay(day: Int): LocalDate? =
    runCatching { LocalDate.of(day / 10000, day / 100 % 100, day % 100) }.getOrNull()

@Composable
internal fun dayTitle(day: Int): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val today = stringResource(R.string.day_today)
    val yesterday = stringResource(R.string.day_yesterday)
    return remember(day, locale, today, yesterday) {
        val date = parseDay(day) ?: return@remember ""
        val now = LocalDate.now()
        when (date) {
            now -> today
            now.minusDays(1) -> yesterday
            else -> date.format(dayFormatter(locale, sameYear = date.year == now.year))
        }
    }
}

internal fun dayFormatter(locale: Locale, sameYear: Boolean): DateTimeFormatter {
    val pattern = when {
        locale.language == "pt" -> if (sameYear) "d 'de' MMMM" else "d 'de' MMMM 'de' yyyy"
        else -> if (sameYear) "MMMM d" else "MMMM d, yyyy"
    }
    return DateTimeFormatter.ofPattern(pattern, locale)
}

internal fun dayRangeText(from: LocalDate, to: LocalDate, locale: Locale): String {
    val pt = locale.language == "pt"
    if (from == to) return from.format(DateTimeFormatter.ofPattern(if (pt) "d 'de' MMM 'de' yyyy" else "MMM d, yyyy", locale))
    return when {
        from.year == to.year && from.month == to.month ->
            if (pt) "${from.dayOfMonth}–${to.format(DateTimeFormatter.ofPattern("d 'de' MMM 'de' yyyy", locale))}"
            else "${from.format(DateTimeFormatter.ofPattern("MMM d", locale))}–${to.dayOfMonth}, ${to.year}"
        from.year == to.year ->
            if (pt) "${from.format(DateTimeFormatter.ofPattern("d 'de' MMM", locale))} – ${to.format(DateTimeFormatter.ofPattern("d 'de' MMM 'de' yyyy", locale))}"
            else "${from.format(DateTimeFormatter.ofPattern("MMM d", locale))} – ${to.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale))}"
        else -> {
            val f = DateTimeFormatter.ofPattern(if (pt) "d 'de' MMM 'de' yyyy" else "MMM d, yyyy", locale)
            "${from.format(f)} – ${to.format(f)}"
        }
    }
}
