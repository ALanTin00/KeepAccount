package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.keepaccount.ui.CategoryManagementActivityContent
import com.example.keepaccount.ui.SearchActivityContent
import com.example.keepaccount.ui.TemplateActivityContent
import com.example.keepaccount.ui.TransactionCalendarActivityContent
import com.example.keepaccount.ui.CurrentCategoryIconThemeProvider
import com.example.keepaccount.ui.theme.KeepAccountTheme

class SearchActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountTheme { CurrentCategoryIconThemeProvider { SearchActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, SearchActivity::class.java)
    }
}

class CategoryManagementActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountTheme { CurrentCategoryIconThemeProvider { CategoryManagementActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, CategoryManagementActivity::class.java)
    }
}

class TemplateActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountTheme { CurrentCategoryIconThemeProvider { TemplateActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, TemplateActivity::class.java)
    }
}

class TransactionCalendarActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountTheme { CurrentCategoryIconThemeProvider { TransactionCalendarActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, TransactionCalendarActivity::class.java)
    }
}
