package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.keepaccount.data.BillType
import com.example.keepaccount.ui.AnnualComparisonActivityContent
import com.example.keepaccount.ui.theme.KeepAccountTheme
import java.time.Year

class AnnualComparisonActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        enableEdgeToEdge()
        val year = intent.getIntExtra(EXTRA_YEAR, Year.now().value)
        val type = runCatching {
            BillType.valueOf(intent.getStringExtra(EXTRA_TYPE).orEmpty())
        }.getOrDefault(BillType.EXPENSE)
        setContent {
            KeepAccountTheme {
                AnnualComparisonActivityContent(year = year, type = type, onFinish = ::finish)
            }
        }
    }

    companion object {
        private const val EXTRA_YEAR = "extra_year"
        private const val EXTRA_TYPE = "extra_type"

        fun createIntent(context: Context, year: Int, type: BillType): Intent =
            Intent(context, AnnualComparisonActivity::class.java)
                .putExtra(EXTRA_YEAR, year)
                .putExtra(EXTRA_TYPE, type.name)
    }
}
