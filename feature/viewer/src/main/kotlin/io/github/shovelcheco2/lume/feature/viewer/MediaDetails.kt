package io.github.shovelcheco2.lume.feature.viewer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import androidx.exifinterface.media.ExifInterface
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class MediaDetails(
    val make: String? = null,
    val model: String? = null,
    val lens: String? = null,
    val focalLengthMm: Double? = null,
    val focalLength35mm: Int? = null,
    val aperture: Double? = null,
    val exposureSeconds: Double? = null,
    val iso: Int? = null,
    val exposureBias: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val frameRate: Float? = null,
) {
    val camera: String?
        get() {
            val m = model?.trim().orEmpty()
            val k = make?.trim().orEmpty()
            return when {
                m.isEmpty() && k.isEmpty() -> null
                k.isEmpty() || m.startsWith(k, ignoreCase = true) -> m
                else -> "$k $m"
            }
        }

    val hasExposure: Boolean get() = iso != null || focalLengthMm != null || aperture != null || exposureSeconds != null
    val hasLocation: Boolean get() = latitude != null && longitude != null

    companion object {
        val Empty = MediaDetails()
    }
}

/** Reads EXIF (photos) or container metadata (videos). GPS needs the original file, so it only comes with ACCESS_MEDIA_LOCATION. */
internal suspend fun loadMediaDetails(context: Context, item: MediaItem): MediaDetails = withContext(Dispatchers.IO) {
    runCatching { if (item.isVideo) videoDetails(context, item) else photoDetails(context, item) }.getOrDefault(MediaDetails.Empty)
}

private fun photoDetails(context: Context, item: MediaItem): MediaDetails {
    val resolver = context.contentResolver
    val canLocate = context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) == PackageManager.PERMISSION_GRANTED
    val uri = if (canLocate) runCatching { MediaStore.setRequireOriginal(item.uri) }.getOrDefault(item.uri) else item.uri
    val exif = (runCatching { resolver.openInputStream(uri) }.getOrNull() ?: resolver.openInputStream(item.uri))?.use { ExifInterface(it) }
        ?: return MediaDetails.Empty
    val latLong = exif.latLong
    return MediaDetails(
        make = exif.getAttribute(ExifInterface.TAG_MAKE),
        model = exif.getAttribute(ExifInterface.TAG_MODEL),
        lens = exif.getAttribute(ExifInterface.TAG_LENS_MODEL),
        focalLengthMm = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0).takeIf { it > 0 },
        focalLength35mm = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, -1).takeIf { it > 0 },
        aperture = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0).takeIf { it > 0 },
        exposureSeconds = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0).takeIf { it > 0 },
        iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, -1).takeIf { it > 0 },
        exposureBias = exif.getAttribute(ExifInterface.TAG_EXPOSURE_BIAS_VALUE)?.let { exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_BIAS_VALUE, 0.0) },
        latitude = latLong?.get(0),
        longitude = latLong?.get(1),
    )
}

private fun videoDetails(context: Context, item: MediaItem): MediaDetails {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, item.uri)
        val location = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)?.let(::parseIso6709)
        MediaDetails(
            frameRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull(),
            latitude = location?.first,
            longitude = location?.second,
        )
    } finally {
        retriever.release()
    }
}

/** "+37.5090-122.2600/" style ISO 6709 strings as written by phone cameras. */
internal fun parseIso6709(value: String): Pair<Double, Double>? {
    val match = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""").find(value) ?: return null
    val lat = match.groupValues[1].toDoubleOrNull() ?: return null
    val lon = match.groupValues[2].toDoubleOrNull() ?: return null
    return lat to lon
}
