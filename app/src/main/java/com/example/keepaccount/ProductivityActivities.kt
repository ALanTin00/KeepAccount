package com.example.keepaccount

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.keepaccount.data.BillTemplateEntity
import com.example.keepaccount.data.BillType
import com.example.keepaccount.ui.BillDraftInput
import com.example.keepaccount.ui.CategoryManagementActivityContent
import com.example.keepaccount.ui.SearchActivityContent
import com.example.keepaccount.ui.TemplateActivityContent
import com.example.keepaccount.ui.TransactionCalendarActivityContent
import com.example.keepaccount.ui.CurrentCategoryIconThemeProvider
import com.example.keepaccount.ui.theme.KeepAccountToolTheme

class SearchActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountToolTheme { CurrentCategoryIconThemeProvider { SearchActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, SearchActivity::class.java)
    }
}

class CategoryManagementActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountToolTheme { CurrentCategoryIconThemeProvider { CategoryManagementActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, CategoryManagementActivity::class.java)
    }
}

class TemplateActivity : LocalizedComponentActivity() {
    private val selectionMode: Boolean
        get() = intent.getBooleanExtra(EXTRA_SELECTION_MODE, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KeepAccountToolTheme {
                CurrentCategoryIconThemeProvider {
                    TemplateActivityContent(
                        onFinish = ::finish,
                        selectionMode = selectionMode,
                        onTemplateSelected = ::selectTemplate,
                    )
                }
            }
        }
    }

    private fun selectTemplate(template: BillTemplateEntity) {
        if (selectionMode) {
            setResult(RESULT_OK, selectionResult(template))
            finish()
        } else {
            startActivity(AddBillActivity.createTemplateIntent(this, template))
        }
    }

    companion object {
        private const val EXTRA_SELECTION_MODE = "extra_selection_mode"
        private const val EXTRA_RESULT_NAME = "extra_result_name"
        private const val EXTRA_RESULT_TYPE = "extra_result_type"
        private const val EXTRA_RESULT_CATEGORY = "extra_result_category"
        private const val EXTRA_RESULT_AMOUNT = "extra_result_amount"
        private const val EXTRA_RESULT_NOTE = "extra_result_note"

        fun createIntent(context: Context) = Intent(context, TemplateActivity::class.java)

        fun createSelectionIntent(context: Context): Intent =
            createIntent(context).putExtra(EXTRA_SELECTION_MODE, true)

        fun selectedTemplateDraft(data: Intent?): BillDraftInput? {
            data ?: return null
            val name = data.getStringExtra(EXTRA_RESULT_NAME)?.takeIf { it.isNotBlank() } ?: return null
            val type = runCatching {
                BillType.valueOf(data.getStringExtra(EXTRA_RESULT_TYPE).orEmpty())
            }.getOrNull() ?: return null
            val category = data.getIntExtra(EXTRA_RESULT_CATEGORY, 0).takeIf { it > 0 } ?: return null
            return BillDraftInput(
                type = type,
                category = category,
                amountCents = data.getLongExtra(EXTRA_RESULT_AMOUNT, 0L).takeIf { it > 0 },
                note = data.getStringExtra(EXTRA_RESULT_NOTE).orEmpty(),
                templateName = name,
            )
        }

        private fun selectionResult(template: BillTemplateEntity): Intent = Intent()
            .putExtra(EXTRA_RESULT_NAME, template.name)
            .putExtra(EXTRA_RESULT_TYPE, template.type.name)
            .putExtra(EXTRA_RESULT_CATEGORY, template.categoryId)
            .putExtra(EXTRA_RESULT_AMOUNT, template.amountCents ?: 0L)
            .putExtra(EXTRA_RESULT_NOTE, template.note)
    }
}

class TransactionCalendarActivity : LocalizedComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KeepAccountToolTheme { CurrentCategoryIconThemeProvider { TransactionCalendarActivityContent(::finish) } } }
    }

    companion object {
        fun createIntent(context: Context) = Intent(context, TransactionCalendarActivity::class.java)
    }
}
