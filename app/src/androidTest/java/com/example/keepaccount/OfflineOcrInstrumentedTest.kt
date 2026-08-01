package com.example.keepaccount

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.keepaccount.ocr.OcrEngineId
import com.example.keepaccount.ocr.OcrEnginePreferences
import com.example.keepaccount.ocr.OfflineOcrService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineOcrInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun bothBundledEngines_recognizeRepresentativeChineseSamplesAndReleaseResources() = runBlocking {
        val samples = listOf(
            createSample(
                name = "simplified",
                lines = listOf("微信支付", "商户 星城餐厅", "付款金额 32.50元", "2026-08-01 12:30"),
                expectedAmountDigits = "3250",
                expectedMerchant = "星城",
            ),
            createSample(
                name = "traditional",
                lines = listOf("街口支付", "商戶 台北茶館", "實付 88.00元", "2026-08-01 18:20"),
                expectedAmountDigits = "8800",
                expectedMerchant = "台北",
            ),
            createSample(
                name = "mixed",
                lines = listOf("ALIPAY 支付寶", "Merchant 茶百道", "Total ¥19.80", "2026/08/01"),
                expectedAmountDigits = "1980",
                expectedMerchant = "茶百道",
            ),
            createSample(
                name = "receipt",
                lines = listOf("消费小票", "咖啡 18.00元", "面包 12.00元", "合计 30.00元", "2026-08-01"),
                expectedAmountDigits = "3000",
                expectedMerchant = "咖啡",
                rotationDegrees = -3f,
            ),
        )

        try {
            val service = OfflineOcrService(context)
            try {
                OcrEngineId.entries.forEach { engine ->
                    samples.forEach { sample -> assertRecognized(service, engine, sample) }
                }
            } finally {
                service.close()
            }

            val reopened = OfflineOcrService(context)
            try {
                assertRecognized(reopened, OcrEngineId.PP_OCR_V5, samples.first())
            } finally {
                reopened.close()
                reopened.close()
            }
        } finally {
            samples.forEach { context.contentResolver.delete(it.uri, null, null) }
        }
    }

    @Test
    fun engineSelection_isPersistentAndAlternateDoesNotOverwriteSelection() {
        val preferences = OcrEnginePreferences(context)
        val original = preferences.selectedEngine
        try {
            preferences.selectedEngine = OcrEngineId.ML_KIT_CHINESE
            assertEquals(OcrEngineId.ML_KIT_CHINESE, OcrEnginePreferences(context).selectedEngine)
            assertEquals(OcrEngineId.PP_OCR_V5, preferences.selectedEngine.alternate())
            assertEquals(OcrEngineId.ML_KIT_CHINESE, preferences.selectedEngine)
        } finally {
            preferences.selectedEngine = original
        }
    }

    private suspend fun assertRecognized(
        service: OfflineOcrService,
        engine: OcrEngineId,
        sample: OcrSample,
    ) {
        val result = service.recognize(engine, sample.uri)
        val compact = result.text.filterNot(Char::isWhitespace)
        val digits = result.text.filter(Char::isDigit)
        assertEquals(engine, result.engine)
        assertTrue("OCR amount was not recognized", digits.contains(sample.expectedAmountDigits))
        assertTrue("OCR date was not recognized", digits.contains("20260801"))
        assertTrue("OCR merchant was not recognized", compact.contains(sample.expectedMerchant, ignoreCase = true))
    }

    private fun createSample(
        name: String,
        lines: List<String>,
        expectedAmountDigits: String,
        expectedMerchant: String,
        rotationDegrees: Float = 0f,
    ): OcrSample {
        val bitmap = Bitmap.createBitmap(1_200, 1_200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        if (rotationDegrees != 0f) canvas.rotate(rotationDegrees, bitmap.width / 2f, bitmap.height / 2f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 76f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        lines.forEachIndexed { index, line -> canvas.drawText(line, 90f, 190f + index * 185f, paint) }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "ocr_test_$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/KeepAccountOcrTests")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = requireNotNull(
            context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values),
        )
        context.contentResolver.openOutputStream(uri)?.use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        } ?: error("OCR test image cannot be written")
        bitmap.recycle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null,
            )
        }
        return OcrSample(uri, expectedAmountDigits, expectedMerchant)
    }

    private data class OcrSample(
        val uri: Uri,
        val expectedAmountDigits: String,
        val expectedMerchant: String,
    )
}
