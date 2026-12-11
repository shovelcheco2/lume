package io.github.shovelcheco2.lume.core.media.search.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.search.LabelVocabulary
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

data class Recognized(val text: String, val labels: List<String>)

interface ImageRecognizers {
    suspend fun prepare(): Boolean

    suspend fun recognize(uri: Uri): Recognized?

    fun close() {}
}

@Singleton
class MlKitRecognizers @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ImageRecognizers {
    private val text by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val labeler by lazy {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(LabelVocabulary.MIN_CONFIDENCE).build())
    }

    override suspend fun prepare(): Boolean {
        val available = GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context)
        if (available != ConnectionResult.SUCCESS) return false
        val modules = ModuleInstall.getClient(context)
        return runCatching {
            if (modules.areModulesAvailable(text, labeler).awaitTask().areModulesAvailable()) return true
            modules.installModules(ModuleInstallRequest.newBuilder().addApi(text).addApi(labeler).build()).awaitTask()
            // The install finishes in the background; give it a short while, the next run picks it up otherwise.
            withTimeoutOrNull(MODEL_WAIT_MS) {
                while (!modules.areModulesAvailable(text, labeler).awaitTask().areModulesAvailable()) {
                    kotlinx.coroutines.delay(2_000)
                }
                true
            } ?: false
        }.getOrDefault(false)
    }

    override suspend fun recognize(uri: Uri): Recognized? {
        val bitmap = runCatching { decode(uri) }.getOrNull() ?: return null
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val read = text.process(image).awaitTask().text
            val labels = labeler.process(image).awaitTask().map { it.text }
            return Recognized(read, labels)
        } finally {
            bitmap.recycle()
        }
    }

    /** Software bitmap no larger than [MAX_EDGE], upright. Small text in screenshots stays legible at this size. */
    private fun decode(uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val edge = max(info.size.width, info.size.height)
            if (edge > MAX_EDGE) {
                val scale = MAX_EDGE.toFloat() / edge
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }
    }

    override fun close() {
        runCatching { text.close() }
        runCatching { labeler.close() }
    }

    private companion object {
        const val MAX_EDGE = 2048
        const val MODEL_WAIT_MS = 60_000L
    }
}

internal suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
