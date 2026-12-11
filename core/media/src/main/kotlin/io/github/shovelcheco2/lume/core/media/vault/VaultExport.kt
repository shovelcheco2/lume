package io.github.shovelcheco2.lume.core.media.vault

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.actions.DuplicateNaming
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

class VaultExport @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val resolver get() = context.contentResolver

    suspend fun toFolder(tree: Uri, items: List<MediaItem>): Int = withContext(Dispatchers.IO) {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        var n = 0
        for (file in files(items)) {
            val ok = runCatching {
                // The provider renames on collision ("name (1).jpg"), so nothing in the folder is overwritten.
                val doc = DocumentsContract.createDocument(resolver, parent, file.mimeType, file.name) ?: return@runCatching false
                resolver.openInputStream(file.uri)!!.use { input ->
                    resolver.openOutputStream(doc, "w")!!.use { input.copyTo(it) }
                }
                true
            }.getOrDefault(false)
            if (ok) n++
        }
        n
    }

    suspend fun toZip(target: Uri, items: List<MediaItem>): Int = withContext(Dispatchers.IO) {
        var n = 0
        val used = HashSet<String>()
        resolver.openOutputStream(target, "w")!!.use { out ->
            ZipOutputStream(out).use { zip ->
                // Photos and videos are already compressed.
                zip.setLevel(Deflater.NO_COMPRESSION)
                for (file in files(items)) {
                    val name = uniqueName(file.name, used)
                    val ok = runCatching {
                        resolver.openInputStream(file.uri)!!.use { input ->
                            zip.putNextEntry(ZipEntry(name).apply { time = file.dateTaken })
                            input.copyTo(zip)
                            zip.closeEntry()
                        }
                    }.isSuccess
                    if (ok) {
                        used += name.lowercase()
                        n++
                    }
                }
            }
        }
        n
    }

    private class ExportFile(val uri: Uri, val name: String, val mimeType: String, val dateTaken: Long)

    private fun files(items: List<MediaItem>): List<ExportFile> = items.flatMap { item ->
        listOfNotNull(
            ExportFile(item.uri, item.displayName, item.mimeType, item.dateTaken),
            item.livePhotoVideo?.let { ExportFile(it, item.displayName.substringBeforeLast('.') + ".MOV", "video/quicktime", item.dateTaken) },
        )
    }

    private fun uniqueName(name: String, used: Set<String>): String =
        if (name.lowercase() !in used) name else DuplicateNaming.nextNames(listOf(name), used)[0]
}
