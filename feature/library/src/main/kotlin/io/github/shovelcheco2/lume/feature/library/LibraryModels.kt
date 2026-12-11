package io.github.shovelcheco2.lume.feature.library

import androidx.compose.runtime.Immutable
import io.github.shovelcheco2.lume.core.media.model.DateGroup
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState

enum class LibraryView { YEARS, MONTHS, ALL }

enum class LibraryFilter(val media: MediaFilter) {
    ALL(MediaFilter.All),
    FAVORITES(MediaFilter.Favorites),
    PHOTOS(MediaFilter.Photos),
    VIDEOS(MediaFilter.Videos),
    SCREENSHOTS(MediaFilter.Screenshots),
    NOT_IN_ANY_ALBUM(MediaFilter.NotInAnyAlbum),
    ;

    fun media(showScreenshots: Boolean): MediaFilter =
        if (showScreenshots || this == SCREENSHOTS) media else MediaFilter.WithoutScreenshots(media)
}

/** Both orders keep the newest item at the bottom, as the grid opens there. */
enum class LibrarySort(val order: SortOrder) {
    CAPTURED(SortOrder.OLDEST_FIRST),
    ADDED(SortOrder.ADDED_OLDEST_FIRST),
}

@Immutable
data class YearCard(val group: DateGroup, val cover: MediaItem?)

@Immutable
data class MonthCard(val group: DateGroup, val items: List<MediaItem>)

@Immutable
data class LibraryUiState(
    val permission: MediaPermissionState = MediaPermissionState.Full,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val sort: LibrarySort = LibrarySort.CAPTURED,
    val aspectGrid: Boolean = false,
    val showScreenshots: Boolean = true,
    val count: Int = -1,
    val years: List<YearCard> = emptyList(),
    val months: List<MonthCard> = emptyList(),
)

@Immutable
data class SelectionState(val active: Boolean = false, val ids: Set<Long> = emptySet())
