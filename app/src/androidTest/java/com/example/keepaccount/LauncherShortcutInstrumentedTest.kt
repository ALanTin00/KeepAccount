package com.example.keepaccount

import android.content.Context
import android.content.pm.ShortcutManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherShortcutInstrumentedTest {
    @Test
    fun dynamicShortcutLabels_followSelectedAppLanguage() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val originalLanguage = preferences.getString(KEY_LANGUAGE, null)
        val originalSource = preferences.getString(KEY_LANGUAGE_SOURCE, null)

        try {
            AppLocaleManager.saveLanguage(context, "zh-Hans")
            assertTrue(LauncherShortcutManager.sync(context))
            assertEquals(
                listOf("快速支出", "快速收入", "常用模板"),
                shortcutLabels(context),
            )

            AppLocaleManager.saveLanguage(context, "ja")
            assertTrue(LauncherShortcutManager.sync(context))
            assertEquals(
                listOf("支出を追加", "収入を追加", "テンプレート"),
                shortcutLabels(context),
            )
        } finally {
            preferences.edit().apply {
                if (originalLanguage == null) remove(KEY_LANGUAGE) else putString(KEY_LANGUAGE, originalLanguage)
                if (originalSource == null) remove(KEY_LANGUAGE_SOURCE) else putString(KEY_LANGUAGE_SOURCE, originalSource)
            }.commit()
            LauncherShortcutManager.sync(context)
        }
    }

    private fun shortcutLabels(context: Context): List<String> =
        context.getSystemService(ShortcutManager::class.java)
            .dynamicShortcuts
            .sortedBy { it.rank }
            .map { it.shortLabel.toString() }

    private companion object {
        const val PREFS_NAME = "keep_account_settings"
        const val KEY_LANGUAGE = "app_language"
        const val KEY_LANGUAGE_SOURCE = "app_language_source"
    }
}
