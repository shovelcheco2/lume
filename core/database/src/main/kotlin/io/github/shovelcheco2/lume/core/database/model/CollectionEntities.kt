package io.github.shovelcheco2.lume.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "album",
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentFolderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["parentFolderId", "sortOrder"])],
)
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val sortOrder: Int,
    val coverMediaId: Long? = null,
    val parentFolderId: Long? = null,
    @ColumnInfo(defaultValue = "0") val isFolder: Boolean = false,
)

/**
 * Membership of a media row in an album. No foreign key to `media`: rows there are deleted and re-inserted by
 * sync (e.g. after a volume is unmounted), and album membership must survive that.
 */
@Entity(
    tableName = "album_item",
    primaryKeys = ["albumId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["mediaId"]), Index(value = ["albumId", "position"])],
)
data class AlbumItemEntity(
    val albumId: Long,
    val mediaId: Long,
    val addedAt: Long,
    val position: Int,
)

@Entity(tableName = "pinned_collection")
data class PinnedCollectionEntity(
    @PrimaryKey val key: String,
    val position: Int,
)

@Entity(tableName = "collection_section")
data class CollectionSectionEntity(
    @PrimaryKey val section: String,
    val position: Int,
    @ColumnInfo(defaultValue = "0") val collapsed: Boolean = false,
    @ColumnInfo(defaultValue = "1") val visible: Boolean = true,
)

data class AlbumRow(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val sortOrder: Int,
    val coverMediaId: Long?,
    val parentFolderId: Long?,
    val isFolder: Boolean,
    val count: Int,
    val coverId: Long?,
)

data class LocatedRow(
    val id: Long,
    val localDay: Int,
    val dateTaken: Long,
    val latitude: Double,
    val longitude: Double,
    val placeCity: String?,
    val placeRegion: String?,
    val placeCountry: String?,
)

data class MetaCandidate(
    val id: Long,
    val uri: String,
    val mimeType: String,
    val mediaType: Int,
    val dateModified: Long,
)

data class MetaResult(
    val id: Long,
    val latitude: Double?,
    val longitude: Double?,
    val isSelfie: Boolean,
    val isAnimated: Boolean,
    val stamp: Long,
)

data class GeoCandidate(val id: Long, val latitude: Double, val longitude: Double)

data class PlaceResult(val id: Long, val city: String?, val region: String?, val country: String)

data class SmartCountsRow(
    val videos: Int,
    val selfies: Int,
    val live: Int,
    val panoramas: Int,
    val screenshots: Int,
    val screenRecordings: Int,
    val animated: Int,
    val favorites: Int,
    val hidden: Int,
    val trashed: Int,
    val imports: Int,
    val notInAnyAlbum: Int,
    val edited: Int,
)
