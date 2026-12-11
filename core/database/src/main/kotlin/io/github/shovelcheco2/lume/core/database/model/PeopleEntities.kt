package io.github.shovelcheco2.lume.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A group of faces believed to be one person. Rows without a [name] come and go with clustering; a named row, or one
 * the user touched in any way ([userEdited]), is never deleted or merged away by the clusterer.
 */
@Entity(tableName = "person")
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String? = null,
    /** Face shown in the circle; [keyChosen] keeps the clusterer from replacing it. */
    val keyFaceId: Long? = null,
    @ColumnInfo(defaultValue = "0") val keyChosen: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isFavorite: Boolean = false,
    /** 0 shown, 1 removed from Pessoas e Animais by the user (kept so the same faces do not come back). */
    @ColumnInfo(defaultValue = "0") val hidden: Int = 0,
    @ColumnInfo(defaultValue = "0") val kind: Int = 0,
    @ColumnInfo(defaultValue = "0") val userEdited: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isMe: Boolean = false,
    /** Mean embedding of the member faces, unit length, as little-endian floats. */
    val centroid: ByteArray? = null,
    val createdAt: Long,
) {
    override fun equals(other: Any?): Boolean = other is PersonEntity && other.id == id && other.name == name &&
        other.keyFaceId == keyFaceId && other.keyChosen == keyChosen && other.isFavorite == isFavorite &&
        other.hidden == hidden && other.kind == kind && other.userEdited == userEdited && other.isMe == isMe &&
        other.createdAt == createdAt && other.centroid.contentEqualsNullable(centroid)

    override fun hashCode(): Int = id.hashCode()
}

private fun ByteArray?.contentEqualsNullable(other: ByteArray?) =
    if (this == null || other == null) this === other else contentEquals(other)

/**
 * A face found in an image. The box is normalized to the upright image (0..1). No foreign key to `media`, for the
 * same reason as `album_item`: the indexer drops faces of items that left the library.
 */
@Entity(
    tableName = "face",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["mediaId"]), Index(value = ["personId"])],
)
data class FaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: Long,
    val boxLeft: Float,
    val boxTop: Float,
    val boxRight: Float,
    val boxBottom: Float,
    val quality: Float,
    val embedding: ByteArray,
    val personId: Long? = null,
    /** Placed by the user: the clusterer never moves it. */
    @ColumnInfo(defaultValue = "0") val locked: Boolean = false,
    /** Person the user removed this face from; the clusterer never puts it back there. */
    val rejectedPersonId: Long? = null,
) {
    override fun equals(other: Any?): Boolean = other is FaceEntity && other.id == id && other.mediaId == mediaId &&
        other.boxLeft == boxLeft && other.boxTop == boxTop && other.boxRight == boxRight && other.boxBottom == boxBottom &&
        other.quality == quality && other.personId == personId && other.locked == locked &&
        other.rejectedPersonId == rejectedPersonId && other.embedding.contentEquals(embedding)

    override fun hashCode(): Int = id.hashCode()
}

@Entity(tableName = "face_scan")
data class FaceScanEntity(
    @PrimaryKey val mediaId: Long,
    val stamp: Long,
    val version: Int,
    val faces: Int,
)

data class FaceVector(
    val id: Long,
    val personId: Long?,
    val locked: Boolean,
    val rejectedPersonId: Long?,
    val quality: Float,
    val embedding: ByteArray,
)

data class PersonRow(
    val id: Long,
    val name: String?,
    val isFavorite: Boolean,
    val isMe: Boolean,
    val kind: Int,
    val photoCount: Int,
    val keyMediaId: Long?,
    val keyUri: String?,
    val keyDateModified: Long?,
    val keyLeft: Float?,
    val keyTop: Float?,
    val keyRight: Float?,
    val keyBottom: Float?,
)

data class MediaFaceRow(
    val faceId: Long,
    val personId: Long?,
    val name: String?,
    val boxLeft: Float,
    val boxTop: Float,
    val boxRight: Float,
    val boxBottom: Float,
)
