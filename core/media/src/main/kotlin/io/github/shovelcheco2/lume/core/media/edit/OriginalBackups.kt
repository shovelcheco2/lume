package io.github.shovelcheco2.lume.core.media.edit

import java.io.File
import java.io.OutputStream
import java.util.Properties

data class OriginalInfo(val displayName: String, val mimeType: String, val dateTaken: Long)

/**
 * The untouched bytes of every photo whose edit was written over the file, one `<mediaId>` file per photo in [dir]
 * with a `<mediaId>.info` beside it. Only the first save keeps a copy: later saves render from it again, so edits never
 * stack on pixels that were already edited.
 */
class OriginalBackups(private val dir: File) {

    fun has(mediaId: Long): Boolean = file(mediaId).isFile && infoFile(mediaId).isFile

    fun file(mediaId: Long): File = File(dir, mediaId.toString())

    fun info(mediaId: Long): OriginalInfo? = runCatching {
        val p = Properties()
        infoFile(mediaId).inputStream().use(p::load)
        OriginalInfo(p.getProperty(NAME)!!, p.getProperty(MIME)!!, p.getProperty(TAKEN)!!.toLong())
    }.getOrNull()

    /**
     * Writes the original through [write] unless one is already kept. Returns true when this call created it, so a
     * save that fails before touching the file can [remove] it again. Bytes land under a temporary name first: a
     * crash halfway never leaves a truncated "original".
     */
    fun keep(mediaId: Long, info: OriginalInfo, write: (OutputStream) -> Unit): Boolean {
        if (has(mediaId)) return false
        dir.mkdirs()
        val partial = File(dir, "$mediaId.partial")
        try {
            partial.outputStream().use(write)
            val p = Properties().apply {
                setProperty(NAME, info.displayName)
                setProperty(MIME, info.mimeType)
                setProperty(TAKEN, info.dateTaken.toString())
            }
            infoFile(mediaId).outputStream().use { p.store(it, null) }
            check(partial.renameTo(file(mediaId))) { "could not keep the original of $mediaId" }
        } catch (e: Throwable) {
            partial.delete()
            infoFile(mediaId).delete()
            throw e
        }
        return true
    }

    fun remove(mediaId: Long) {
        file(mediaId).delete()
        infoFile(mediaId).delete()
    }

    fun ids(): Set<Long> = dir.listFiles().orEmpty().mapNotNullTo(HashSet()) { it.name.toLongOrNull() }

    private fun infoFile(mediaId: Long) = File(dir, "$mediaId.info")

    private companion object {
        const val NAME = "displayName"
        const val MIME = "mimeType"
        const val TAKEN = "dateTaken"
    }
}
