package io.github.shovelcheco2.lume.core.database.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A file moved into the app's private storage. While [state] is [VaultState.SEALED] its media row has id `-id` and
 * volume [VaultState.VOLUME]; the other states mark a move or a restore in progress, which the vault repairs on the
 * next start if the process died in the middle. The original's metadata is kept here too, so a restore never depends
 * on the media row.
 */
@Entity(tableName = "vault_item", indices = [Index(value = ["batchId"]), Index(value = ["state"])])
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val state: Int,
    val batchId: Long,
    val fileName: String,
    val sha256: String?,
    val sizeBytes: Long,
    val originalId: Long,
    val originalUri: String,
    val volume: String,
    val relativePath: String?,
    val displayName: String,
    val mimeType: String,
    val mediaType: Int,
    val dateTaken: Long,
    val dateModified: Long,
    val orientation: Int,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val isFavorite: Boolean,
    val partnerId: Long?,
    /** MediaStore uri inserted (pending) while restoring; lets a restore cut short be cleaned up. */
    val restoreUri: String?,
    val createdAt: Long,
)

object VaultState {
    const val COPYING = 0

    const val AWAITING_DELETE = 1

    const val SEALED = 2

    const val RESTORING = 3

    /** `media.volume` of vault rows; never a MediaStore volume name. */
    const val VOLUME = "lume_vault"
}
