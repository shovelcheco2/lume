package io.github.shovelcheco2.lume.core.media.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.dao.MediaSql
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.search.SearchSql

internal object MediaQueries {

    fun where(filter: MediaFilter): Pair<String, Array<Any>> = when (filter) {
        MediaFilter.All -> MediaDao.VISIBLE to emptyArray()
        MediaFilter.Photos -> "${MediaDao.VISIBLE} AND mediaType = 0" to emptyArray()
        MediaFilter.Videos -> "${MediaDao.VISIBLE} AND mediaType = 1" to emptyArray()
        MediaFilter.Favorites -> "${MediaDao.VISIBLE} AND isFavorite = 1" to emptyArray()
        MediaFilter.LivePhotos -> "${MediaDao.VISIBLE} AND pairedVideoId IS NOT NULL" to emptyArray()
        MediaFilter.MotionPhotos -> "${MediaDao.VISIBLE} AND motionState = 2" to emptyArray()
        MediaFilter.Hidden -> "isTrashed = 0 AND isHidden = 1 AND pairedImageId IS NULL" to emptyArray()
        MediaFilter.Trashed -> "isTrashed = 1 AND pairedImageId IS NULL" to emptyArray()
        is MediaFilter.Album -> "${MediaDao.VISIBLE} AND bucketId = ?" to arrayOf(filter.bucketId)
        is MediaFilter.DayRange ->
            "${MediaDao.VISIBLE} AND localDay BETWEEN ? AND ?" to arrayOf(filter.fromDay, filter.toDay)
        is MediaFilter.Trip -> "${MediaDao.VISIBLE} AND ${MediaSql.NOT_TRIP_EXCLUDED} AND localDay BETWEEN ? AND ?" to
            arrayOf(filter.fromDay, filter.toDay)
        is MediaFilter.UserAlbum -> "${MediaDao.VISIBLE} AND ${MediaSql.IN_ALBUM}" to arrayOf(filter.albumId)
        MediaFilter.Live -> "${MediaDao.VISIBLE} AND ${MediaSql.LIVE}" to emptyArray()
        MediaFilter.Screenshots -> "${MediaDao.VISIBLE} AND isScreenshot = 1" to emptyArray()
        MediaFilter.ScreenRecordings -> "${MediaDao.VISIBLE} AND isScreenRecording = 1" to emptyArray()
        MediaFilter.Animated -> "${MediaDao.VISIBLE} AND ${MediaSql.ANIMATED}" to emptyArray()
        MediaFilter.Panoramas -> "${MediaDao.VISIBLE} AND ${MediaSql.PANORAMA}" to emptyArray()
        MediaFilter.Selfies -> "${MediaDao.VISIBLE} AND isSelfie = 1" to emptyArray()
        MediaFilter.Imports -> "${MediaDao.VISIBLE} AND ${MediaSql.IMPORT}" to emptyArray()
        MediaFilter.NotInAnyAlbum -> "${MediaDao.VISIBLE} AND ${MediaSql.NOT_IN_ANY_ALBUM}" to emptyArray()
        MediaFilter.Edited -> "${MediaDao.VISIBLE} AND isEdited = 1" to emptyArray()
        is MediaFilter.Search -> SearchSql.where(filter.query) { type -> where(type.filter!!) }
            .let { (w, a) -> "${MediaDao.VISIBLE} AND ($w)" to a }
        is MediaFilter.Place ->
            "${MediaDao.VISIBLE} AND placeCountry = ? AND IFNULL(placeRegion, '') = ? AND placeCity = ?" to
                arrayOf(filter.countryCode, filter.region.orEmpty(), filter.city)
        is MediaFilter.Area -> {
            val lon = if (filter.minLon <= filter.maxLon) "longitude BETWEEN ? AND ?" else "(longitude >= ? OR longitude <= ?)"
            "${MediaDao.VISIBLE} AND latitude BETWEEN ? AND ? AND $lon" to
                arrayOf(filter.minLat, filter.maxLat, filter.minLon, filter.maxLon)
        }
        is MediaFilter.Person -> "${MediaDao.VISIBLE} AND ${MediaSql.IN_PERSON}" to arrayOf(filter.personId)
        is MediaFilter.WithoutScreenshots -> where(filter.base).let { (w, a) -> "($w) AND isScreenshot = 0" to a }
        is MediaFilter.Both -> {
            val (w1, a1) = where(filter.first)
            val (w2, a2) = where(filter.second)
            "($w1) AND ($w2)" to arrayOf<Any>(*a1, *a2)
        }
    }

    fun select(filter: MediaFilter, order: SortOrder, limit: Int? = null): SimpleSQLiteQuery {
        val (where, args) = where(filter)
        val dir = if (order.descending) "DESC" else "ASC"
        val sql = buildString {
            append("SELECT * FROM media WHERE ").append(where)
            append(" ORDER BY ").append(order.column).append(' ').append(dir).append(", id ").append(dir)
            if (limit != null) append(" LIMIT ").append(limit)
        }
        return SimpleSQLiteQuery(sql, args)
    }

    fun selectIds(filter: MediaFilter, order: SortOrder): SimpleSQLiteQuery {
        val (where, args) = where(filter)
        val dir = if (order.descending) "DESC" else "ASC"
        return SimpleSQLiteQuery("SELECT id FROM media WHERE $where ORDER BY ${order.column} $dir, id $dir", args)
    }

    fun count(filter: MediaFilter): SimpleSQLiteQuery {
        val (where, args) = where(filter)
        return SimpleSQLiteQuery("SELECT COUNT(*) FROM media WHERE $where", args)
    }

    fun countBeforeDay(filter: MediaFilter, order: SortOrder, day: Int): SimpleSQLiteQuery {
        val (where, args) = where(filter)
        val cmp = if (order.descending) "localDay > ?" else "localDay < ?"
        return SimpleSQLiteQuery("SELECT COUNT(*) FROM media WHERE $where AND $cmp", args + day)
    }
}
