package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.RequiresApi

object LauncherShortcutManager {
    private const val ID_EXPENSE = "quick_expense"
    private const val ID_INCOME = "quick_income"
    private const val ID_TEMPLATE = "quick_template"

    fun sync(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return true
        val appContext = context.applicationContext
        val shortcutManager = appContext.getSystemService(ShortcutManager::class.java) ?: return false
        val localizedContext = AppLocaleManager.wrap(appContext)
        val shortcuts = listOf(
            shortcut(
                context = appContext,
                id = ID_EXPENSE,
                label = localizedContext.getString(R.string.shortcut_expense),
                action = SplashActivity.ACTION_QUICK_EXPENSE,
                rank = 0,
            ),
            shortcut(
                context = appContext,
                id = ID_INCOME,
                label = localizedContext.getString(R.string.shortcut_income),
                action = SplashActivity.ACTION_QUICK_INCOME,
                rank = 1,
            ),
            shortcut(
                context = appContext,
                id = ID_TEMPLATE,
                label = localizedContext.getString(R.string.shortcut_template),
                action = SplashActivity.ACTION_QUICK_TEMPLATE,
                rank = 2,
            ),
        )
        val currentLabels = shortcutManager.dynamicShortcuts.associate { it.id to it.shortLabel.toString() }
        val expectedLabels = shortcuts.associate { it.id to it.shortLabel.toString() }
        if (currentLabels == expectedLabels) return true
        return runCatching { shortcutManager.setDynamicShortcuts(shortcuts) }.getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.N_MR1)
    private fun shortcut(
        context: Context,
        id: String,
        label: String,
        action: String,
        rank: Int,
    ): ShortcutInfo = ShortcutInfo.Builder(context, id)
        .setShortLabel(label)
        .setLongLabel(label)
        .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
        .setIntent(
            Intent(context, SplashActivity::class.java)
                .setAction(action),
        )
        .setRank(rank)
        .build()
}
