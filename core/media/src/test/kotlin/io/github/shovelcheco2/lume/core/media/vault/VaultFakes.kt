package io.github.shovelcheco2.lume.core.media.vault

import android.content.IntentSender
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.security.MessageDigest

class FakeVaultStore : VaultStore {
    val files = LinkedHashMap<String, ByteArray>()

    /** Simulates a disk that silently loses the tail of what was written. */
    var truncateWrites = false

    override fun write(name: String, input: InputStream): Digest {
        val bytes = input.readBytes()
        files[name] = if (truncateWrites) bytes.copyOf(bytes.size / 2) else bytes
        return digestOf(bytes)
    }

    override fun digest(name: String): Digest? = files[name]?.let(::digestOf)

    override fun open(name: String): InputStream = ByteArrayInputStream(files.getValue(name))

    override fun delete(name: String) {
        files.remove(name)
    }

    override fun names(): List<String> = files.keys.toList()

    override fun uri(name: String): String = VaultFiles.uri("test.vault", name)

    private fun digestOf(bytes: ByteArray) =
        Digest(bytes.size.toLong(), MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
}

class FakePublicMedia : PublicMedia {
    class Entry(
        val id: Long,
        val volume: String,
        val folder: String,
        var name: String,
        var bytes: ByteArray,
        var pending: Boolean = false,
        var dateTaken: Long = 0,
        var favorite: Boolean = false,
    )

    val entries = LinkedHashMap<String, Entry>()
    var nextId = 1000L
    var readable = true
    var requested: List<String> = emptyList()
    var failWritesAfter: Int = Int.MAX_VALUE

    fun put(id: Long, name: String, bytes: ByteArray, folder: String = "DCIM/Camera/", volume: String = "external_primary"): String {
        val uri = "content://media/$volume/images/media/$id"
        entries[uri] = Entry(id, volume, folder, name, bytes)
        return uri
    }

    fun consent() = requested.forEach { entries.remove(it) }

    override fun open(uri: String): InputStream? = entries[uri]?.let { ByteArrayInputStream(it.bytes) }

    override fun size(uri: String): Long? = entries[uri]?.bytes?.size?.toLong()

    override fun exists(uri: String): Boolean? = if (!readable) null else uri in entries

    override fun namesIn(volume: String, relativePath: String): List<String> =
        entries.values.filter { it.volume == volume && it.folder == relativePath }.map { it.name }

    override fun insertPending(
        volume: String,
        isVideo: Boolean,
        displayName: String,
        mimeType: String,
        relativePath: String,
        dateTaken: Long,
    ): String {
        val id = nextId++
        val uri = "content://media/$volume/${if (isVideo) "video" else "images"}/media/$id"
        entries[uri] = Entry(id, volume, relativePath, displayName, ByteArray(0), pending = true, dateTaken = dateTaken)
        return uri
    }

    override fun write(uri: String, input: InputStream): Long {
        if (failWritesAfter-- <= 0) throw java.io.IOException("disk full")
        val bytes = input.readBytes()
        entries.getValue(uri).bytes = bytes
        return bytes.size.toLong()
    }

    override fun publish(uri: String, dateTaken: Long, favorite: Boolean): Published? {
        val e = entries[uri] ?: return null
        e.pending = false
        e.dateTaken = dateTaken
        e.favorite = favorite
        return info(uri)
    }

    override fun isPending(uri: String): Boolean? = entries[uri]?.pending

    override fun info(uri: String): Published? = entries[uri]?.let {
        Published(it.id, uri, it.volume, it.name, it.folder, it.folder.hashCode().toLong(), it.folder.trimEnd('/').substringAfterLast('/'), it.bytes.size.toLong(), 5)
    }

    override fun delete(uri: String) {
        entries.remove(uri)
    }

    override fun deleteRequest(uris: List<String>): IntentSender = throw UnsupportedOperationException()
}
