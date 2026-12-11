package io.github.shovelcheco2.lume.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A generated memory. [key] identifies what it is about (kind plus dates or place), so a nightly run updates the
 * same row instead of creating a new one, and a blocked memory stays blocked. Fields the user changed are listed in
 * [editedFlags] and never overwritten by the generator.
 */
@Entity(
    tableName = "memory",
    indices = [
        Index(value = ["key"], unique = true),
        Index(value = ["feedback", "score"]),
    ],
)
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val kind: String,
    val subject: String?,
    val title: String,
    val subtitle: String?,
    val fromDay: Int,
    val toDay: Int,
    val startDate: Long,
    val endDate: Long,
    val coverId: Long?,
    val keyIds: String,
    /** `none`, `builtin:<name>` or `device:<uri>`; null lets the player choose. */
    val music: String?,
    val look: String,
    val duration: String,
    /** Null follows the duration preset (on for the complete movie). */
    val fullVideos: Boolean?,
    @ColumnInfo(defaultValue = "0") val editedFlags: Int = 0,
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false,
    /** 0 none, 1 show less, 2 never show. */
    @ColumnInfo(defaultValue = "0") val feedback: Int = 0,
    val score: Double,
    val createdAt: Long,
    val generatedAt: Long,
    val lastShownAt: Long? = null,
    @ColumnInfo(defaultValue = "NULL") val musicTitle: String? = null,
)

/** Curated item of a memory, in play order. No foreign key to `media`, for the same reason as `album_item`. */
@Entity(
    tableName = "memory_item",
    primaryKeys = ["memoryId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["mediaId"]), Index(value = ["memoryId", "position"])],
)
data class MemoryItemEntity(
    val memoryId: Long,
    val mediaId: Long,
    val position: Int,
)

@Entity(tableName = "media_feature")
data class MediaFeatureEntity(
    @PrimaryKey val mediaId: Long,
    val stamp: Long,
    val dHash: Long,
    /** Mean per-channel standard deviation of a tiny thumbnail, 0..1; documents and blank shots score low. */
    val colorSpread: Float,
)
