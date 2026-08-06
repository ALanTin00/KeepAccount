package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.keepaccount.ui.AppPreferencesActivityContent
import com.example.keepaccount.ui.theme.KeepAccountTheme

class AppPreferencesActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            KeepAccountTheme {
                AppPreferencesActivityContent(onFinish = ::finish)
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent =
            Intent(context, AppPreferencesActivity::class.java)
    }
}
