package io.github.shovelcheco2.lume.core.media.model

import android.net.Uri

enum class MediaType { IMAGE, VIDEO }

const val VAULT_VOLUME = "lume_vault"

data class MediaItem(
    val id: Long,
    val volume: String,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val type: MediaType,
    val dateTaken: Long,
    /** Local calendar day of [dateTaken] as `yyyyMMdd`, computed with the device zone at sync time. */
    val localDay: Int,
    val dateModified: Long,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val bucketId: Long,
    val bucketName: String?,
    val relativePath: String?,
    val isFavorite: Boolean,
    val isTrashed: Boolean,
    val isHidden: Boolean,
    val motionPhoto: MotionPhotoInfo?,
    val livePhotoVideo: Uri?,
    val caption: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val place: Place? = null,
    val isScreenshot: Boolean = false,
    val isScreenRecording: Boolean = false,
) {
    val isVideo: Boolean get() = type == MediaType.VIDEO

    /**
     * Moved into the app's private vault: [uri] is the app's own content uri, MediaStore requests (favorite, trash,
     * delete) do not apply, and [id] is negative.
     */
    val isInVault: Boolean get() = volume == VAULT_VOLUME

    val displayWidth: Int get() = if (orientation % 180 == 0) width else height
    val displayHeight: Int get() = if (orientation % 180 == 0) height else width
}

/**
 * Embedded video of a Google Motion Photo or Samsung Motion Photo.
 * The MP4 starts [videoOffsetFromEnd] bytes before the end of the file.
 */
data class MotionPhotoInfo(
    val videoOffsetFromEnd: Long,
    val presentationTimestampUs: Long,
)

sealed interface MediaFilter {
    data object All : MediaFilter
    data object Photos : MediaFilter
    data object Videos : MediaFilter
    data object Favorites : MediaFilter
    data object LivePhotos : MediaFilter
    data object MotionPhotos : MediaFilter
    data object Hidden : MediaFilter
    data object Trashed : MediaFilter
    data class Album(val bucketId: Long) : MediaFilter
    data class DayRange(val fromDay: Int, val toDay: Int) : MediaFilter

    /** A trip's items: its days minus those the user removed from trips. */
    data class Trip(val fromDay: Int, val toDay: Int) : MediaFilter

    data class UserAlbum(val albumId: Long) : MediaFilter
    data object Live : MediaFilter
    data object Screenshots : MediaFilter
    data object ScreenRecordings : MediaFilter
    data object Animated : MediaFilter
    data object Panoramas : MediaFilter
    data object Selfies : MediaFilter
    data object Imports : MediaFilter
    data object NotInAnyAlbum : MediaFilter
    data object Edited : MediaFilter
    data class WithoutScreenshots(val base: MediaFilter) : MediaFilter
    data class Search(val query: io.github.shovelcheco2.lume.core.media.search.SearchQuery) : MediaFilter
    data class Place(val countryCode: String, val region: String?, val city: String) : MediaFilter
    /**
     * Geotagged items inside a latitude/longitude box, bounds included. [minLon] greater than [maxLon] means the box
     * crosses the antimeridian.
     */
    data class Area(val minLat: Double, val maxLat: Double, val minLon: Double, val maxLon: Double) : MediaFilter
    data class Person(val personId: Long) : MediaFilter
    data class Both(val first: MediaFilter, val second: MediaFilter) : MediaFilter

    companion object {
        const val IMPORT_GAP_DAYS = 2
    }
}

data class Place(
    val city: String?,
    val region: String?,
    val countryCode: String?,
) {
    fun countryName(locale: java.util.Locale = java.util.Locale.getDefault()): String? =
        countryCode?.takeIf { it.isNotEmpty() }?.let { java.util.Locale.of("", it).getDisplayCountry(locale) }
}

enum class SortOrder(internal val column: String, val descending: Boolean) {
    NEWEST_FIRST("dateTaken", true),
    OLDEST_FIRST("dateTaken", false),
    ADDED_NEWEST_FIRST("dateAdded", true),
    ADDED_OLDEST_FIRST("dateAdded", false),
    ;

    val byCaptureDate: Boolean get() = column == "dateTaken"
}

enum class DateGranularity(internal val divisor: Int) { DAY(1), MONTH(100), YEAR(10000) }

data class DateGroup(
    val granularity: DateGranularity,
    val key: Int,
    val count: Int,
    val startDate: Long,
    val endDate: Long,
    val coverId: Long,
) {
    val year: Int get() = when (granularity) {
        DateGranularity.DAY -> key / 10000
        DateGranularity.MONTH -> key / 100
        DateGranularity.YEAR -> key
    }

    val month: Int get() = when (granularity) {
        DateGranularity.DAY -> key / 100 % 100
        DateGranularity.MONTH -> key % 100
        DateGranularity.YEAR -> 0
    }

    val dayRange: MediaFilter.DayRange get() = when (granularity) {
        DateGranularity.DAY -> MediaFilter.DayRange(key, key)
        DateGranularity.MONTH -> MediaFilter.DayRange(key * 100, key * 100 + 99)
        DateGranularity.YEAR -> MediaFilter.DayRange(key * 10000, key * 10000 + 9999)
    }
}

data class DeviceAlbum(
    val bucketId: Long,
    val name: String,
    val relativePath: String?,
    val count: Int,
    val latestDate: Long,
    val coverId: Long,
)

data class MediaCounts(
    val total: Int = 0,
    val photos: Int = 0,
    val videos: Int = 0,
    val favorites: Int = 0,
    val hidden: Int = 0,
    val trashed: Int = 0,
    val motionPhotos: Int = 0,
    val livePhotos: Int = 0,
)
