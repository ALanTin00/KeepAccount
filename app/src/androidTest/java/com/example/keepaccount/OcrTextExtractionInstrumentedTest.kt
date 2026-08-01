package com.example.keepaccount

import android.content.ClipboardManager
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.keepaccount.data.AppDatabase
import com.example.keepaccount.ui.copyOcrTextToClipboard
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OcrTextExtractionInstrumentedTest {
    @Test
    fun copiedOcrText_matchesEditedTextAndDoesNotCreateBill() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val recordDao = AppDatabase.getInstance(context).billRecordDao()
        val countBefore = recordDao.countAllRecords()
        val expected = "第一行\n第二行 123.45"

        ActivityScenario.launch(OfflineOcrActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(copyOcrTextToClipboard(activity, expected))
                val clipboard = activity.getSystemService(ClipboardManager::class.java)
                assertEquals(expected, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
            }
        }

        assertEquals(countBefore, recordDao.countAllRecords())
    }
}
