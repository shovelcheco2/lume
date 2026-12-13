package io.github.shovelcheco2.lume.core.database.dao

/** SQL conditions on the `media` table shared by DAO queries and the raw queries built in core:media. */
object MediaSql {
    const val VISIBLE = MediaDao.VISIBLE
    const val LIVE = "(pairedVideoId IS NOT NULL OR motionState = 2)"
    const val ANIMATED = "(mimeType = 'image/gif' OR isAnimated = 1)"

    /** 2.5:1 or taller/wider; long scrolling screenshots would otherwise qualify. */
    const val PANORAMA =
        "(mediaType = 0 AND isScreenshot = 0 AND width > 0 AND height > 0 AND (width * 2 >= height * 5 OR height * 2 >= width * 5))"

    /** Added more than two days after capture. dateAdded is in seconds, dateTaken in millis. */
    const val IMPORT = "(dateAdded * 1000 - dateTaken > 172800000)"

    const val NOT_IN_ANY_ALBUM = "NOT EXISTS (SELECT 1 FROM album_item ai WHERE ai.mediaId = media.id)"

    const val IN_ALBUM = "id IN (SELECT mediaId FROM album_item WHERE albumId = ?)"

    const val NOT_TRIP_EXCLUDED = "id NOT IN (SELECT mediaId FROM trip_exclusion)"

    const val IN_PERSON = "id IN (SELECT mediaId FROM face WHERE personId = ?)"
}
