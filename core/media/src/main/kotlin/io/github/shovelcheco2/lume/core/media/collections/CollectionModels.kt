package io.github.shovelcheco2.lume.core.media.collections

import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.Place

data class UserAlbum(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val sortOrder: Int,
    val isFolder: Boolean,
    val parentFolderId: Long?,
    val count: Int,
    val explicitCoverId: Long?,
    val coverId: Long?,
) {
    val filter: MediaFilter get() = MediaFilter.UserAlbum(id)
}

enum class SmartCollection(val filter: MediaFilter) {
    VIDEOS(MediaFilter.Videos),
    SELFIES(MediaFilter.Selfies),
    LIVE_PHOTOS(MediaFilter.Live),
    PANORAMAS(MediaFilter.Panoramas),
    SCREENSHOTS(MediaFilter.Screenshots),
    SCREEN_RECORDINGS(MediaFilter.ScreenRecordings),
    ANIMATED(MediaFilter.Animated),
    FAVORITES(MediaFilter.Favorites),
    HIDDEN(MediaFilter.Hidden),
    RECENTLY_DELETED(MediaFilter.Trashed),
    IMPORTS(MediaFilter.Imports),
    NOT_IN_ANY_ALBUM(MediaFilter.NotInAnyAlbum),
    EDITED(MediaFilter.Edited),
    ;

    companion object {
        val MEDIA_TYPES = listOf(VIDEOS, SELFIES, LIVE_PHOTOS, PANORAMAS, SCREENSHOTS, SCREEN_RECORDINGS, ANIMATED)
        val UTILITIES = listOf(IMPORTS, SCREENSHOTS, SCREEN_RECORDINGS, HIDDEN, RECENTLY_DELETED)
    }
}

data class SmartCounts(val counts: Map<SmartCollection, Int> = emptyMap()) {
    operator fun get(collection: SmartCollection): Int = counts[collection] ?: 0
}

data class Trip(
    val fromDay: Int,
    val toDay: Int,
    val count: Int,
    val coverId: Long,
    val place: Place?,
    val cities: List<String>,
) {
    val filter: MediaFilter get() = MediaFilter.DayRange(fromDay, toDay)
    val key: String get() = "$fromDay-$toDay"
}

data class GeoPoint(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val dateTaken: Long,
    val city: String?,
)

enum class CollectionSection {
    MEMORIES,
    PINNED,
    ALBUMS,
    PEOPLE,
    FEATURED,
    RECENT_DAYS,
    TRIPS,
    MEDIA_TYPES,
    UTILITIES,
}

data class SectionState(
    val section: CollectionSection,
    val visible: Boolean = true,
    val collapsed: Boolean = false,
)

sealed interface CollectionRef {
    val key: String

    data class Device(val bucketId: Long) : CollectionRef {
        override val key get() = "device:$bucketId"
    }

    data class Album(val albumId: Long) : CollectionRef {
        override val key get() = "album:$albumId"
    }

    data class Smart(val collection: SmartCollection) : CollectionRef {
        override val key get() = "smart:${collection.name}"
    }

    data class TripRef(val fromDay: Int, val toDay: Int) : CollectionRef {
        override val key get() = "trip:$fromDay-$toDay"
    }

    data class PersonRef(val personId: Long) : CollectionRef {
        override val key get() = "person:$personId"
    }

    /** Opaque entries for later stages (people, memories, map); kept so they survive upgrades. */
    data class Other(override val key: String) : CollectionRef

    val filter: MediaFilter?
        get() = when (this) {
            is Device -> MediaFilter.Album(bucketId)
            is Album -> MediaFilter.UserAlbum(albumId)
            is Smart -> collection.filter
            is TripRef -> MediaFilter.DayRange(fromDay, toDay)
            is PersonRef -> MediaFilter.Person(personId)
            is Other -> null
        }

    companion object {
        fun parse(key: String): CollectionRef {
            val kind = key.substringBefore(':')
            val value = key.substringAfter(':', "")
            return when (kind) {
                "device" -> value.toLongOrNull()?.let(::Device)
                "album" -> value.toLongOrNull()?.let(::Album)
                "person" -> value.toLongOrNull()?.let(::PersonRef)
                "smart" -> SmartCollection.entries.firstOrNull { it.name == value }?.let(::Smart)
                "trip" -> {
                    val from = value.substringBefore('-').toIntOrNull()
                    val to = value.substringAfter('-', "").toIntOrNull()
                    if (from != null && to != null) TripRef(from, to) else null
                }
                else -> null
            } ?: Other(key)
        }

        val DEFAULT_PINNED: List<CollectionRef> = listOf(
            Smart(SmartCollection.FAVORITES),
            Smart(SmartCollection.SCREENSHOTS),
        )
    }
}
