package com.example.keepaccount.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

enum class OcrEngineId {
    PP_OCR_V5,
    ML_KIT_CHINESE;

    fun alternate(): OcrEngineId = when (this) {
        PP_OCR_V5 -> ML_KIT_CHINESE
        ML_KIT_CHINESE -> PP_OCR_V5
    }
}

data class OcrRecognitionResult(
    val engine: OcrEngineId,
    val text: String,
)

interface OcrEngine : Closeable {
    val id: OcrEngineId
    suspend fun recognize(imageUri: Uri): OcrRecognitionResult
}

class OcrEnginePreferences(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    var selectedEngine: OcrEngineId
        get() = preferences.getString(KEY_SELECTED_ENGINE, null)
            ?.let { value -> runCatching { OcrEngineId.valueOf(value) }.getOrNull() }
            ?: OcrEngineId.PP_OCR_V5
        set(value) {
            preferences.edit().putString(KEY_SELECTED_ENGINE, value.name).apply()
        }

    private companion object {
        const val PREFERENCES_NAME = "offline_ocr"
        const val KEY_SELECTED_ENGINE = "selected_engine"
    }
}

class OfflineOcrService(context: Context) : Closeable {
    private val applicationContext = context.applicationContext
    private val engines = mutableMapOf<OcrEngineId, OcrEngine>()

    suspend fun recognize(engineId: OcrEngineId, imageUri: Uri): OcrRecognitionResult =
        engine(engineId).recognize(imageUri)

    private fun engine(engineId: OcrEngineId): OcrEngine = synchronized(engines) {
        engines.getOrPut(engineId) {
            when (engineId) {
                OcrEngineId.PP_OCR_V5 -> PpOcrV5Engine(applicationContext)
                OcrEngineId.ML_KIT_CHINESE -> MlKitChineseOcrEngine(applicationContext)
            }
        }
    }

    override fun close() {
        synchronized(engines) {
            engines.values.forEach(OcrEngine::close)
            engines.clear()
        }
    }
}

internal object PpOcrV5Native {
    init {
        System.loadLibrary("keepaccount_ocr")
    }

    external fun nativeCreate(assetManager: android.content.res.AssetManager, targetSize: Int): Long
    external fun nativeRecognize(handle: Long, bitmap: Bitmap): String
    external fun nativeRelease(handle: Long)
}

private class PpOcrV5Engine(private val context: Context) : OcrEngine {
    override val id: OcrEngineId = OcrEngineId.PP_OCR_V5
    private var nativeHandle: Long = 0L

    override suspend fun recognize(imageUri: Uri): OcrRecognitionResult = withContext(Dispatchers.Default) {
        val bitmap = decodeBoundedBitmap(context, imageUri)
        try {
            val handle = synchronized(this@PpOcrV5Engine) {
                if (nativeHandle == 0L) {
                    nativeHandle = PpOcrV5Native.nativeCreate(context.assets, TARGET_SIZE)
                }
                nativeHandle
            }
            check(handle != 0L) { "PP-OCRv5 session could not be created" }
            OcrRecognitionResult(id, PpOcrV5Native.nativeRecognize(handle, bitmap).trim())
        } finally {
            bitmap.recycle()
        }
    }

    override fun close() {
        synchronized(this) {
            if (nativeHandle != 0L) {
                PpOcrV5Native.nativeRelease(nativeHandle)
                nativeHandle = 0L
            }
        }
    }

    private companion object {
        const val TARGET_SIZE = 640
    }
}

private class MlKitChineseOcrEngine(context: Context) : OcrEngine {
    override val id: OcrEngineId = OcrEngineId.ML_KIT_CHINESE
    private val applicationContext = context.applicationContext
    private val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    override suspend fun recognize(imageUri: Uri): OcrRecognitionResult {
        val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(applicationContext, imageUri) }
        val text = suspendCancellableCoroutine { continuation ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) continuation.resume(result.text.trim())
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
                .addOnCanceledListener { continuation.cancel() }
        }
        return OcrRecognitionResult(id, text)
    }

    override fun close() = recognizer.close()
}

private fun decodeBoundedBitmap(context: Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = resolver.openInputStream(uri) ?: error("Selected image cannot be opened")
    boundsStream.use { stream -> BitmapFactory.decodeStream(stream, null, bounds) }
    check(bounds.outWidth > 0 && bounds.outHeight > 0) { "Selected image cannot be decoded" }

    var sampleSize = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_IMAGE_DIMENSION) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    var bitmap = resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    } ?: error("Selected image cannot be decoded")

    val rotation = resolver.openInputStream(uri)?.use { stream ->
        runCatching { ExifInterface(stream).rotationDegrees }.getOrDefault(0)
    } ?: 0
    if (rotation != 0) {
        val rotated = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            Matrix().apply { postRotate(rotation.toFloat()) },
            true,
        )
        if (rotated !== bitmap) bitmap.recycle()
        bitmap = rotated
    }
    if (bitmap.config != Bitmap.Config.ARGB_8888) {
        val rgba = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            ?: error("Selected image cannot be converted")
        bitmap.recycle()
        bitmap = rgba
    }
    return bitmap
}

private const val MAX_IMAGE_DIMENSION = 2_048
