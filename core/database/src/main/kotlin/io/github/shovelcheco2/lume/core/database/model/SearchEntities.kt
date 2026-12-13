package io.github.shovelcheco2.lume.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey

/**
 * Full-text document of one media row, rebuilt from [MediaEntity], albums, [SearchMlEntity] and [GeoCacheEntity]
 * whenever one of them changes. Text is stored already folded (lower case, no accents), so the default tokenizer
 * matches "São" with "sao" on every SQLite build. Columns are separate so a query can ask for one of them
 * (`ocr:recibo*`) and the results can say why an item matched.
 */
@Fts4
@Entity(tableName = "search_fts")
data class SearchFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val mediaId: Long,
    val name: String,
    val place: String,
    val album: String,
    val ocr: String,
    val labels: String,
    val caption: String,
)

/**
 * Results of the on-device recognizers for an image. [stamp] is the file's dateModified when it was read, so an edited
 * file is read again; [version] is bumped when the label vocabulary or recognizers change.
 */
@Entity(tableName = "search_ml")
data class SearchMlEntity(
    @PrimaryKey val mediaId: Long,
    val stamp: Long,
    val version: Int,
    val ocr: String,
    val labels: String,
)

/**
 * Place names from the platform geocoder for a 0.01° cell (about 1 km), so each neighborhood is asked once.
 * Null names with a [fetchedAt] mean the geocoder had nothing for that spot.
 */
@Entity(tableName = "geo_cache")
data class GeoCacheEntity(
    @PrimaryKey val cell: String,
    val subLocality: String?,
    val locality: String?,
    val adminArea: String?,
    val fetchedAt: Long,
)

/** A query the user ran, newest first in the suggestions. [key] is the folded text, so "Praia" and "praia" are one. */
@Entity(tableName = "search_recent")
data class SearchRecentEntity(
    @PrimaryKey val key: String,
    val text: String,
    val usedAt: Long,
)

data class SearchDocSource(
    val id: Long,
    val displayName: String,
    val bucketName: String?,
    val placeCity: String?,
    val placeRegion: String?,
    val placeCountry: String?,
    val latitude: Double?,
    val longitude: Double?,
    val caption: String?,
    val ocr: String?,
    val labels: String?,
    val albums: String?,
    val people: String?,
    val docName: String?,
    val docPlace: String?,
    val docAlbum: String?,
    val docOcr: String?,
    val docLabels: String?,
    val docCaption: String?,
) {
    companion object {
        const val ALBUM_SEPARATOR = "\u001F"
        const val ME_MARK = "\u001E"
    }
}

data class SearchMlCandidate(
    val id: Long,
    val uri: String,
    val mimeType: String,
    val dateModified: Long,
)

data class GeoCell(val lat: Int, val lon: Int) {
    val key: String get() = "$lat,$lon"
}

data class PlaceRow(
    val country: String,
    val region: String?,
    val city: String,
    val count: Int,
    val latest: Long,
    val coverId: Long,
)

/**
 * Word and character geometry of the text in an image, as encoded by core:media's live text codec. [stamp] is the
 * file's dateModified when it was read; [version] is the codec's format version.
 */
@Entity(tableName = "live_text")
class LiveTextEntity(
    @PrimaryKey val mediaId: Long,
    val stamp: Long,
    val version: Int,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val data: ByteArray,
)
