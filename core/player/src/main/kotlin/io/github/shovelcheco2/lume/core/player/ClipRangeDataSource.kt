package io.github.shovelcheco2.lume.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException

internal data class ClipWindow(val start: Long, val length: Long) {
    fun map(position: Long, length: Long): Pair<Long, Long> {
        if (position < 0 || position > this.length) throw IOException("Position $position outside clip of ${this.length} bytes")
        val remaining = this.length - position
        val mapped = if (length == C.LENGTH_UNSET.toLong()) remaining else minOf(length, remaining)
        return (start + position) to mapped
    }

    companion object {
        fun of(fileLength: Long, offsetFromEnd: Long): ClipWindow {
            if (fileLength <= 0 || offsetFromEnd <= 0 || offsetFromEnd > fileLength) {
                throw IOException("Bad motion photo offset $offsetFromEnd for file of $fileLength bytes")
            }
            return ClipWindow(start = fileLength - offsetFromEnd, length = offsetFromEnd)
        }
    }
}

/**
 * Exposes only the trailing [offsetFromEnd] bytes of the upstream resource, so the extractor
 * sees a plain MP4 starting at its `ftyp` box. Works for Google XMP and Samsung SEF layouts alike,
 * which Media3's own JPEG extractor does not.
 */
internal class ClipRangeDataSource(
    private val upstream: DataSource,
    private val offsetFromEnd: Long,
) : DataSource {
    private var window: ClipWindow? = null
    private var uri: Uri? = null

    override fun addTransferListener(transferListener: TransferListener) = upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        val clip = window ?: ClipWindow.of(measure(dataSpec), offsetFromEnd).also { window = it }
        val (position, length) = clip.map(dataSpec.position, dataSpec.length)
        upstream.open(dataSpec.buildUpon().setPosition(position).setLength(length).build())
        return length
    }

    private fun measure(dataSpec: DataSpec): Long {
        val whole = DataSpec.Builder().setUri(dataSpec.uri).setFlags(dataSpec.flags).build()
        try {
            val length = upstream.open(whole)
            if (length == C.LENGTH_UNSET.toLong()) throw IOException("Unknown length for ${dataSpec.uri}")
            return length
        } finally {
            upstream.close()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = upstream.read(buffer, offset, length)

    override fun getUri(): Uri? = uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        uri = null
        upstream.close()
    }

}

/**
 * Marks a URI as "only the trailing N bytes", in the fragment so it never reaches the provider
 * and so the trailer gets a distinct media id from the still image.
 */
internal object TrailerUri {
    private const val PREFIX = "lume-trailer="

    fun encode(uri: Uri, offsetFromEnd: Long): Uri = uri.buildUpon().fragment("$PREFIX$offsetFromEnd").build()

    fun decode(uri: Uri): Pair<Uri, Long>? {
        val fragment = uri.fragment ?: return null
        if (!fragment.startsWith(PREFIX)) return null
        val offset = fragment.removePrefix(PREFIX).toLongOrNull() ?: return null
        return uri.buildUpon().fragment(null).build() to offset
    }
}

internal class TrailerAwareDataSource(private val upstream: DataSource) : DataSource {
    private var active: DataSource = upstream
    private var clipSource: ClipRangeDataSource? = null
    private var clipKey: Pair<Uri, Long>? = null

    override fun addTransferListener(transferListener: TransferListener) = upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        val trailer = TrailerUri.decode(dataSpec.uri)
        if (trailer == null) {
            active = upstream
            return upstream.open(dataSpec)
        }
        // Reused across seeks so the file length is measured once per clip.
        if (clipSource == null || clipKey != trailer) {
            clipSource = ClipRangeDataSource(upstream, trailer.second)
            clipKey = trailer
        }
        active = clipSource!!
        return active.open(dataSpec.withUri(trailer.first))
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = active.read(buffer, offset, length)

    override fun getUri(): Uri? = active.uri

    override fun getResponseHeaders(): Map<String, List<String>> = active.responseHeaders

    override fun close() = active.close()

    class Factory(private val upstream: DataSource.Factory) : DataSource.Factory {
        override fun createDataSource(): DataSource = TrailerAwareDataSource(upstream.createDataSource())
    }
}
