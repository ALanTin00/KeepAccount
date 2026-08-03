package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.keepaccount.ui.OfflineOcrActivityContent
import com.example.keepaccount.ui.theme.KeepAccountToolTheme

class OfflineOcrActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountToolTheme { OfflineOcrActivityContent(::finish) } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, OfflineOcrActivity::class.java)
    }
}
