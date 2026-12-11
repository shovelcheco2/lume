package io.github.shovelcheco2.lume.core.media.people

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tflite.java.TfLite
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.search.ml.awaitTask
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.tensorflow.lite.InterpreterApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class DetectedFace(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val quality: Float,
    val embedding: FloatArray,
)

interface FaceAnalyzer {
    suspend fun prepare(): Boolean

    suspend fun analyze(uri: Uri): List<DetectedFace>?

    fun close() {}
}

/**
 * ML Kit face detection (model in Google Play services) for boxes and landmarks, then MobileFaceNet, bundled as a
 * 2.6 MB asset and run by the TensorFlow Lite runtime that Play services also provides, so the APK carries no
 * native libraries for it.
 */
@Singleton
class PlayServicesFaceAnalyzer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : FaceAnalyzer {
    private val detector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(MIN_FACE_FRACTION)
                .build(),
        )
    }
    private var interpreter: InterpreterApi? = null
    private val input: ByteBuffer = ByteBuffer.allocateDirect(4 * 3 * FaceAlign.SIZE * FaceAlign.SIZE).order(ByteOrder.nativeOrder())
    private val pixels = IntArray(FaceAlign.SIZE * FaceAlign.SIZE)

    override suspend fun prepare(): Boolean {
        if (GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
            return false
        }
        return runCatching {
            val modules = ModuleInstall.getClient(context)
            if (!modules.areModulesAvailable(detector).awaitTask().areModulesAvailable()) {
                modules.installModules(ModuleInstallRequest.newBuilder().addApi(detector).build()).awaitTask()
                val ready = withTimeoutOrNull(MODEL_WAIT_MS) {
                    while (!modules.areModulesAvailable(detector).awaitTask().areModulesAvailable()) delay(2_000)
                    true
                } ?: false
                if (!ready) return false
            }
            if (interpreter == null) {
                TfLite.initialize(context).awaitTask()
                interpreter = InterpreterApi.create(
                    loadModel(),
                    InterpreterApi.Options().setRuntime(InterpreterApi.Options.TfLiteRuntime.FROM_SYSTEM_ONLY),
                )
            }
            true
        }.getOrDefault(false)
    }

    override suspend fun analyze(uri: Uri): List<DetectedFace>? {
        val bitmap = runCatching { decode(uri) }.getOrNull() ?: return null
        try {
            val faces = detector.process(InputImage.fromBitmap(bitmap, 0)).awaitTask()
            return faces.mapNotNull { describe(bitmap, it) }
        } finally {
            bitmap.recycle()
        }
    }

    private fun describe(bitmap: Bitmap, face: Face): DetectedFace? {
        val box = face.boundingBox
        val side = min(box.width(), box.height())
        if (side < MIN_FACE_PX) return null
        val yaw = abs(face.headEulerAngleY)
        if (yaw > MAX_YAW) return null
        val points = landmarks(face) ?: return null
        val transform = FaceAlign.similarity(points) ?: return null
        val embedding = embed(bitmap, transform) ?: return null
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val size = (side.toFloat() / MIN_EDGE_FOR_FULL_QUALITY).coerceAtMost(1f)
        val frontal = 1f - yaw / MAX_YAW * 0.5f
        val roll = 1f - (abs(face.headEulerAngleZ) / 90f).coerceAtMost(0.5f)
        return DetectedFace(
            left = (box.left / w).coerceIn(0f, 1f),
            top = (box.top / h).coerceIn(0f, 1f),
            right = (box.right / w).coerceIn(0f, 1f),
            bottom = (box.bottom / h).coerceIn(0f, 1f),
            quality = size * frontal * roll,
            embedding = embedding,
        )
    }

    private fun landmarks(face: Face): FloatArray? {
        fun at(type: Int) = face.getLandmark(type)?.position
        val e1 = at(FaceLandmark.LEFT_EYE) ?: return null
        val e2 = at(FaceLandmark.RIGHT_EYE) ?: return null
        val nose = at(FaceLandmark.NOSE_BASE) ?: return null
        val m1 = at(FaceLandmark.MOUTH_LEFT) ?: return null
        val m2 = at(FaceLandmark.MOUTH_RIGHT) ?: return null
        val (el, er) = if (e1.x <= e2.x) e1 to e2 else e2 to e1
        val (ml, mr) = if (m1.x <= m2.x) m1 to m2 else m2 to m1
        return floatArrayOf(el.x, el.y, er.x, er.y, nose.x, nose.y, ml.x, ml.y, mr.x, mr.y)
    }

    private fun embed(bitmap: Bitmap, t: FloatArray): FloatArray? {
        val model = interpreter ?: return null
        val crop = Bitmap.createBitmap(FaceAlign.SIZE, FaceAlign.SIZE, Bitmap.Config.ARGB_8888)
        try {
            val matrix = Matrix().apply { setValues(floatArrayOf(t[0], t[1], t[2], t[3], t[4], t[5], 0f, 0f, 1f)) }
            Canvas(crop).drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
            crop.getPixels(pixels, 0, FaceAlign.SIZE, 0, 0, FaceAlign.SIZE, FaceAlign.SIZE)
        } finally {
            crop.recycle()
        }
        input.rewind()
        for (p in pixels) {
            input.putFloat(((p shr 16 and 0xFF) - 127.5f) * SCALE)
            input.putFloat(((p shr 8 and 0xFF) - 127.5f) * SCALE)
            input.putFloat(((p and 0xFF) - 127.5f) * SCALE)
        }
        input.rewind()
        val out = Array(1) { FloatArray(EMBEDDING_SIZE) }
        model.run(input, out)
        return FaceMath.normalize(out[0])
    }

    private fun loadModel(): ByteBuffer {
        val bytes = context.assets.open(MODEL).use { it.readBytes() }
        return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.rewind() }
    }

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
        runCatching { detector.close() }
        interpreter?.close()
        interpreter = null
    }

    private companion object {
        const val MODEL = "people/mobilefacenet.tflite"
        const val EMBEDDING_SIZE = 128
        const val SCALE = 1f / 128f
        const val MAX_EDGE = 1600
        const val MIN_FACE_FRACTION = 0.05f
        const val MIN_FACE_PX = 40
        const val MIN_EDGE_FOR_FULL_QUALITY = 160f
        const val MAX_YAW = 40f
        const val MODEL_WAIT_MS = 60_000L
    }
}
