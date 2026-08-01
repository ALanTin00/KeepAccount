package com.example.keepaccount

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.view.WindowCompat
import com.example.keepaccount.data.BillType
import com.example.keepaccount.ui.randomizeCategoryIconAssignments

class SplashActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quickEntryIntent(intent.action)?.let { target ->
            if (isTaskRoot) randomizeCategoryIconAssignments()
            startActivity(target)
            finish()
            return
        }
        if (!isTaskRoot) {
            finish()
            return
        }

        randomizeCategoryIconAssignments()

        prepareFullscreenWindow()
        val splashImage = ImageView(this).apply {
            setImageResource(R.drawable.splash_background)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }
        setContentView(splashImage)
        window.decorView.post { hideSystemBars() }

        splashImage.postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, SPLASH_DURATION_MILLIS)
    }

    private fun prepareFullscreenWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        applyLegacyFullscreenFlags()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.decorView.windowInsetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            applyLegacyFullscreenFlags()
        }
    }

    private fun applyLegacyFullscreenFlags() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    private fun quickEntryIntent(action: String?): Intent? = when (action) {
        ACTION_QUICK_EXPENSE -> AddBillActivity.createQuickIntent(this, BillType.EXPENSE)
        ACTION_QUICK_INCOME -> AddBillActivity.createQuickIntent(this, BillType.INCOME)
        ACTION_QUICK_TEMPLATE -> TemplateActivity.createIntent(this)
        else -> null
    }

    companion object {
        const val ACTION_QUICK_EXPENSE = "com.example.keepaccount.action.QUICK_EXPENSE"
        const val ACTION_QUICK_INCOME = "com.example.keepaccount.action.QUICK_INCOME"
        const val ACTION_QUICK_TEMPLATE = "com.example.keepaccount.action.QUICK_TEMPLATE"
        private const val SPLASH_DURATION_MILLIS = 1500L
    }
}
