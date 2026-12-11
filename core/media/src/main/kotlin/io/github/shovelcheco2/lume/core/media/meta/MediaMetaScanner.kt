package io.github.shovelcheco2.lume.core.media.meta

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.MetaCandidate
import io.github.shovelcheco2.lume.core.database.model.MetaResult
import io.github.shovelcheco2.lume.core.database.model.PlaceResult
import io.github.shovelcheco2.lume.core.media.geo.ReverseGeocoder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import javax.inject.Inject

/**
 * Reads what MediaStore does not index (GPS, front camera, animated WebP) and resolves place names offline.
 * GPS is redacted without ACCESS_MEDIA_LOCATION, so items scanned without it are scanned again once it is granted.
 */
class MediaMetaScanner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val mediaDao: MediaDao,
    private val geocoder: ReverseGeocoder,
) {
    private val prefs by lazy { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    suspend fun scan(batch: Int = 300, onPending: (Int) -> Unit = {}): Int {
        val canLocate = context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (canLocate && !prefs.getBoolean(KEY_HAD_LOCATION, false)) {
            mediaDao.resetMetaScanWithoutLocation()
            prefs.edit().putBoolean(KEY_HAD_LOCATION, true).apply()
        } else if (!canLocate) {
            prefs.edit().putBoolean(KEY_HAD_LOCATION, false).apply()
        }
        var total = 0
        var pending = mediaDao.metaPendingCount()
        while (true) {
            onPending(pending)
            val candidates = mediaDao.metaCandidates(batch)
            if (candidates.isEmpty()) {
                onPending(0)
                return total
            }
            val results = candidates.map { c ->
                currentCoroutineContext().ensureActive()
                runCatching { read(c, canLocate) }.getOrElse { MetaResult(c.id, null, null, false, false, c.dateModified) }
            }
            mediaDao.setMetaAll(results)
            total += candidates.size
            pending = (pending - candidates.size).coerceAtLeast(0)
        }
    }

    suspend fun geocode(batch: Int = 1000): Int {
        var total = 0
        while (true) {
            val candidates = mediaDao.geoCandidates(batch)
            if (candidates.isEmpty()) return total
            val results = candidates.map { c ->
                currentCoroutineContext().ensureActive()
                val place = geocoder.lookup(c.latitude, c.longitude)
                PlaceResult(c.id, place?.city, place?.region, place?.countryCode.orEmpty())
            }
            mediaDao.setPlaceAll(results)
            total += candidates.size
        }
    }

    private fun read(c: MetaCandidate, canLocate: Boolean): MetaResult {
        val uri = Uri.parse(c.uri)
        val source = if (canLocate) runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri) else uri
        return if (c.mediaType == MediaKind.VIDEO) {
            val location = if (canLocate) videoLocation(source) else null
            MetaResult(c.id, location?.first, location?.second, false, false, c.dateModified)
        } else {
            val resolver = context.contentResolver
            val animated = c.mimeType == "image/webp" &&
                resolver.openInputStream(uri)?.use { MetaParsing.isAnimatedWebp(it.readNBytes(WEBP_HEADER)) } == true
            var lat: Double? = null
            var lon: Double? = null
            var selfie = false
            if (c.mimeType in EXIF_MIMES) {
                resolver.openInputStream(source)?.use { stream ->
                    val exif = ExifInterface(stream)
                    if (canLocate) exif.latLong?.takeIf { MetaParsing.isValid(it[0], it[1]) }?.let { lat = it[0]; lon = it[1] }
                    selfie = MetaParsing.isFrontLens(exif.getAttribute(ExifInterface.TAG_LENS_MODEL))
                }
            }
            MetaResult(c.id, lat, lon, selfie, animated, c.dateModified)
        }
    }

    private fun videoLocation(uri: Uri): Pair<Double, Double>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            MetaParsing.parseIso6709(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION))
        } finally {
            retriever.release()
        }
    }

    private companion object {
        const val PREFS = "lume_meta_scan"
        const val KEY_HAD_LOCATION = "had_location"
        const val WEBP_HEADER = 21
        val EXIF_MIMES = setOf("image/jpeg", "image/heic", "image/heif", "image/webp", "image/png", "image/x-adobe-dng", "image/avif")
    }
}

internal object MetaParsing {
    private val ISO6709 = Regex("""^([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""")

    /** "+37.4219-122.0840/" or "+37.4219-122.0840+010.5/" as written by cameras into MP4/MOV. */
    fun parseIso6709(value: String?): Pair<Double, Double>? {
        val m = ISO6709.find(value?.trim() ?: return null) ?: return null
        val lat = m.groupValues[1].toDoubleOrNull() ?: return null
        val lon = m.groupValues[2].toDoubleOrNull() ?: return null
        return if (isValid(lat, lon)) lat to lon else null
    }

    /** 0,0 is what many apps write when they have no fix. */
    fun isValid(lat: Double, lon: Double): Boolean =
        lat in -90.0..90.0 && lon in -180.0..180.0 && !(lat == 0.0 && lon == 0.0)

    /** iPhones write e.g. "iPhone 13 front camera 2.71mm f/2.2"; some Android OEMs "... Front Camera" or "frontal". */
    fun isFrontLens(lensModel: String?): Boolean =
        lensModel?.contains("front", ignoreCase = true) == true

    /** RIFF....WEBPVP8X with the animation bit (0x02) set in the VP8X flags byte. */
    fun isAnimatedWebp(header: ByteArray): Boolean {
        if (header.size < 21) return false
        fun tag(at: Int, s: String) = (0 until 4).all { header[at + it] == s[it].code.toByte() }
        return tag(0, "RIFF") && tag(8, "WEBP") && tag(12, "VP8X") && (header[20].toInt() and 0x02) != 0
    }
}
