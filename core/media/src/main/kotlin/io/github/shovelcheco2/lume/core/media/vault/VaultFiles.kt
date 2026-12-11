package io.github.shovelcheco2.lume.core.media.vault

import android.content.Context
import android.net.Uri
import java.io.File

object VaultFiles {
    /** Under `filesDir`: app-private, encrypted with the user's credentials, excluded from backups. */
    const val DIR = "vault"

    const val THUMB_DIR = "vault-thumbs"

    const val URI_SEGMENT = "v"

    fun authority(context: Context): String = context.packageName + AUTHORITY_SUFFIX

    fun dir(context: Context): File = File(context.filesDir, DIR)

    fun thumbDir(context: Context): File = File(context.noBackupFilesDir, THUMB_DIR)

    fun uri(authority: String, name: String): String = "content://$authority/$URI_SEGMENT/$name"

    fun isVault(uri: Uri): Boolean =
        uri.scheme == "content" && uri.authority?.endsWith(AUTHORITY_SUFFIX) == true &&
            uri.pathSegments.size == 2 && uri.pathSegments[0] == URI_SEGMENT

    fun nameOf(uri: Uri): String? = if (isVault(uri)) uri.lastPathSegment else null

    /** Live Photo companions are always QuickTime, so the still's row can name its video's file from the id alone. */
    fun companionUri(stillUri: Uri, partnerVaultId: Long): Uri =
        stillUri.buildUpon().path("/$URI_SEGMENT/$partnerVaultId.$QUICKTIME_EXT").build()

    /**
     * "<vault id>.<ext>". The extension comes from the MIME type first so the FileProvider reports the right type
     * to apps a hidden item is shared with; the original name is kept in the database, never in the file system.
     */
    fun fileName(vaultId: Long, mimeType: String, displayName: String): String = "$vaultId.${extension(mimeType, displayName)}"

    fun extension(mimeType: String, displayName: String): String =
        MIME_EXT[mimeType.lowercase()]
            ?: displayName.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() && it.length <= 5 && it.all(Char::isLetterOrDigit) }
            ?: "bin"

    private const val AUTHORITY_SUFFIX = ".vault"
    private const val QUICKTIME_EXT = "mov"

    private val MIME_EXT = mapOf(
        "video/quicktime" to QUICKTIME_EXT,
        "image/jpeg" to "jpg",
        "image/heic" to "heic",
        "image/heif" to "heif",
        "image/png" to "png",
        "image/webp" to "webp",
        "image/gif" to "gif",
        "image/avif" to "avif",
        "image/x-adobe-dng" to "dng",
        "image/bmp" to "bmp",
        "video/mp4" to "mp4",
        "video/3gpp" to "3gp",
        "video/webm" to "webm",
        "video/x-matroska" to "mkv",
    )
}
