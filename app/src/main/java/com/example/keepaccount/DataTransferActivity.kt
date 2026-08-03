package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.keepaccount.ui.DataTransferActivityContent
import com.example.keepaccount.ui.CurrentCategoryIconThemeProvider
import com.example.keepaccount.ui.theme.KeepAccountToolTheme

class DataTransferActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountToolTheme { CurrentCategoryIconThemeProvider { DataTransferActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, DataTransferActivity::class.java)
    }
}
