package io.github.shovelcheco2.lume.core.database.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 256-bit difference hash of an item's thumbnail, in four longs, valid while the file's dateModified equals [stamp].
 * Copies of one image (resized, re-encoded, metadata changed) land within a few bits of each other.
 */
@Entity(tableName = "media_hash")
data class MediaHashEntity(
    @PrimaryKey val mediaId: Long,
    val stamp: Long,
    val h0: Long,
    val h1: Long,
    val h2: Long,
    val h3: Long,
)

data class HashedMediaRow(
    val id: Long,
    val mediaType: Int,
    val width: Int,
    val height: Int,
    val orientation: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateTaken: Long,
    val isFavorite: Boolean,
    val h0: Long,
    val h1: Long,
    val h2: Long,
    val h3: Long,
)

data class HashCandidate(
    val id: Long,
    val uri: String,
    val dateModified: Long,
)
