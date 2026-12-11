package io.github.shovelcheco2.lume.core.media.vault

import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

data class Digest(val size: Long, val sha256: String)

interface VaultStore {
    fun write(name: String, input: InputStream): Digest

    fun digest(name: String): Digest?

    fun open(name: String): InputStream

    fun delete(name: String)

    fun names(): List<String>

    fun uri(name: String): String
}

class FileVaultStore(
    private val dir: File,
    private val thumbDir: File,
    private val authority: String,
) : VaultStore {

    override fun write(name: String, input: InputStream): Digest {
        dir.mkdirs()
        val part = File(dir, "$name$PART")
        val md = MessageDigest.getInstance("SHA-256")
        var size = 0L
        try {
            FileOutputStream(part).use { out ->
                val buffer = ByteArray(BUFFER)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    md.update(buffer, 0, n)
                    out.write(buffer, 0, n)
                    size += n
                }
                out.flush()
                out.fd.sync()
            }
            if (!part.renameTo(File(dir, name))) throw IOException("rename failed for $name")
            // The rename itself is only durable once the directory entry is.
            runCatching {
                val fd = Os.open(dir.path, OsConstants.O_RDONLY, 0)
                try {
                    Os.fsync(fd)
                } finally {
                    Os.close(fd)
                }
            }
        } catch (e: Exception) {
            part.delete()
            throw e
        }
        return Digest(size, md.digest().toHex())
    }

    override fun digest(name: String): Digest? {
        val file = File(dir, name)
        if (!file.isFile) return null
        return FileInputStream(file).use { digestOf(it) }
    }

    override fun open(name: String): InputStream = FileInputStream(File(dir, name))

    override fun delete(name: String) {
        File(dir, name).delete()
        File(dir, "$name$PART").delete()
        File(thumbDir, "$name${VaultThumbnails.SUFFIX}").delete()
    }

    override fun names(): List<String> = dir.list()?.toList().orEmpty()

    override fun uri(name: String): String = VaultFiles.uri(authority, name)

    private companion object {
        const val PART = ".part"
        const val BUFFER = 256 * 1024
    }
}

internal fun digestOf(input: InputStream): Digest {
    val md = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(256 * 1024)
    var size = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        md.update(buffer, 0, n)
        size += n
    }
    return Digest(size, md.digest().toHex())
}

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
