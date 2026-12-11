package io.github.shovelcheco2.lume.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One MediaStore image or video. Columns from [MediaStoreFields] are overwritten on every sync;
 * the remaining columns belong to the app and survive re-syncs of the same MediaStore id.
 */
@Entity(
    tableName = "media",
    indices = [
        Index(value = ["isTrashed", "isHidden", "dateTaken"]),
        Index(value = ["localDay", "dateTaken"]),
        Index(value = ["bucketId", "dateTaken"]),
        Index(value = ["mediaType", "dateTaken"]),
        Index(value = ["isFavorite", "dateTaken"]),
        Index(value = ["generation"]),
        Index(value = ["isScreenshot", "dateTaken"]),
    ],
)
data class MediaEntity(
    @PrimaryKey val id: Long,
    val volume: String,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val mediaType: Int,
    val dateTaken: Long,
    val dateAdded: Long,
    val dateModified: Long,
    val localDay: Int,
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
    val generation: Long,
    @ColumnInfo(defaultValue = "0") val isScreenshot: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isScreenRecording: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
    @ColumnInfo(defaultValue = "0") val motionState: Int = MotionState.UNKNOWN,
    @ColumnInfo(defaultValue = "-1") val motionVideoOffset: Long = -1,
    @ColumnInfo(defaultValue = "-1") val motionPresentationUs: Long = -1,
    /** dateModified of the file when it was last inspected for an embedded video; -1 = never. */
    @ColumnInfo(defaultValue = "-1") val motionScannedStamp: Long = -1,
    @ColumnInfo(defaultValue = "NULL") val pairedVideoId: Long? = null,
    @ColumnInfo(defaultValue = "NULL") val pairedImageId: Long? = null,
    @ColumnInfo(defaultValue = "NULL") val caption: String? = null,
    @ColumnInfo(defaultValue = "NULL") val latitude: Double? = null,
    @ColumnInfo(defaultValue = "NULL") val longitude: Double? = null,
    /** dateModified of the file when its metadata (location, lens, animation) was last read; -1 = never. */
    @ColumnInfo(defaultValue = "-1") val metaScannedStamp: Long = -1,
    @ColumnInfo(defaultValue = "0") val isSelfie: Boolean = false,
    /** Animated WebP (GIFs are recognized by MIME type alone). */
    @ColumnInfo(defaultValue = "0") val isAnimated: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isEdited: Boolean = false,
    @ColumnInfo(defaultValue = "NULL") val placeCity: String? = null,
    @ColumnInfo(defaultValue = "NULL") val placeRegion: String? = null,
    /** ISO country code; "" = geocoded with no match, NULL = not geocoded yet. */
    @ColumnInfo(defaultValue = "NULL") val placeCountry: String? = null,
)

object MediaKind {
    const val IMAGE = 0
    const val VIDEO = 1
}

object MotionState {
    const val UNKNOWN = 0
    const val NONE = 1
    const val MOTION_PHOTO = 2
}

data class MediaStoreFields(
    val id: Long,
    val volume: String,
    val uri: String,
    val displayName: String,
    val mimeType: String,
    val mediaType: Int,
    val dateTaken: Long,
    val dateAdded: Long,
    val dateModified: Long,
    val localDay: Int,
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
    val generation: Long,
    val isScreenshot: Boolean = false,
    val isScreenRecording: Boolean = false,
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val volume: String,
    val mediaStoreVersion: String,
    val generation: Long,
    val lastSyncAt: Long,
    val lastFullSyncAt: Long,
)

data class DateGroupRow(
    val period: Int,
    val count: Int,
    val startDate: Long,
    val endDate: Long,
    val coverId: Long,
)

data class BucketRow(
    val bucketId: Long,
    val bucketName: String?,
    val relativePath: String?,
    val count: Int,
    val latestDate: Long,
    val coverId: Long,
)

data class CountsRow(
    val total: Int,
    val photos: Int,
    val videos: Int,
    val favorites: Int,
    val hidden: Int,
    val trashed: Int,
    val motionPhotos: Int,
    val livePhotos: Int,
)

data class MotionCandidate(
    val id: Long,
    val uri: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateModified: Long,
)

data class MotionResult(
    val id: Long,
    val state: Int,
    val videoOffset: Long,
    val presentationUs: Long,
    val stamp: Long,
)

data class PairingCandidate(
    val id: Long,
    val displayName: String,
    val mimeType: String,
    val mediaType: Int,
    val dateTaken: Long,
    val bucketId: Long,
    val pairedVideoId: Long?,
    val pairedImageId: Long?,
)
