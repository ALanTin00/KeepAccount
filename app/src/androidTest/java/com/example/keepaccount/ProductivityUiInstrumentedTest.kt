package com.example.keepaccount

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.keepaccount.data.AppDatabase
import com.example.keepaccount.data.BillType
import com.example.keepaccount.data.CategoryRepository
import com.example.keepaccount.data.TemplateMutationResult
import com.example.keepaccount.data.TemplateRepository
import com.example.keepaccount.ui.BillDraftInput
import com.example.keepaccount.ui.LedgerViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProductivityUiInstrumentedTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun productivityPages_renderCoreStatesAndControls() {
        ActivityScenario.launch(CategoryManagementActivity::class.java).use {
            composeRule.onNodeWithTag("category_management_screen").assertExists()
            composeRule.onNodeWithTag("category_row_1").assertExists()
        }

        ActivityScenario.launch(SearchActivity::class.java).use {
            composeRule.onNodeWithTag("search_screen").assertExists()
            composeRule.onNodeWithTag("search_action").performClick()
            composeRule.onNodeWithTag("search_action").assertExists()
        }

        ActivityScenario.launch(TemplateActivity::class.java).use {
            composeRule.onNodeWithTag("template_screen").assertExists()
            composeRule.onNodeWithTag("template_add_action").performClick()
            composeRule.onNodeWithTag("template_name_input").assertExists()
            composeRule.onNodeWithTag("template_icon_0").assertExists()
        }

        ActivityScenario.launch(TransactionCalendarActivity::class.java).use {
            composeRule.onNodeWithTag("calendar_screen").assertExists()
        }
    }

    @Test
    fun deletingTemplate_requiresConfirmation() = runBlocking {
        val database = AppDatabase.getInstance(context)
        database.billTemplateDao().deleteAll()
        CategoryRepository(database).ensureBuiltIns()
        val saved = TemplateRepository(database).save(
            name = "Morning coffee",
            type = BillType.EXPENSE,
            categoryId = 1,
            amountCents = 2_000,
            note = "",
            iconIndex = 6,
        ) as TemplateMutationResult.Success

        ActivityScenario.launch(TemplateActivity::class.java).use {
            composeRule.onNodeWithTag("template_delete_${saved.id}").performClick()
            composeRule.onNodeWithTag("template_delete_confirm_dialog").assertExists()
            assertTrue(database.billTemplateDao().getById(saved.id) != null)

            composeRule.onNodeWithTag("template_delete_confirm_action").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("template_delete_${saved.id}").fetchSemanticsNodes().isEmpty()
            }
            assertTrue(database.billTemplateDao().getById(saved.id) == null)
        }
    }

    @Test
    fun choosingTemplate_returnsToCurrentFormAndDoesNotCreateBill() = runBlocking {
        val database = AppDatabase.getInstance(context)
        database.billTemplateDao().deleteAll()
        CategoryRepository(database).ensureBuiltIns()
        val saved = TemplateRepository(database).save(
            name = "早餐模板",
            type = BillType.EXPENSE,
            categoryId = 1,
            amountCents = 1_234,
            note = "少糖",
            iconIndex = 4,
        ) as TemplateMutationResult.Success
        val countBefore = database.billRecordDao().countAllRecords()
        val selectedDate = LocalDate.of(2026, 7, 15)

        ActivityScenario.launch<AddBillActivity>(AddBillActivity.createDateIntent(context, selectedDate)).use { scenario ->
            waitForTag("add_bill_template_entry")
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }

        val selectedDraft = ActivityScenario.launchActivityForResult<TemplateActivity>(
            TemplateActivity.createSelectionIntent(context),
        ).use { scenario ->
            waitForTag("template_selection_screen")
            waitForTag("template_select_${saved.id}")
            composeRule.onNodeWithTag("template_select_${saved.id}").performClick()
            val result = scenario.result
            assertEquals(Activity.RESULT_OK, result.resultCode)
            requireNotNull(TemplateActivity.selectedTemplateDraft(result.resultData))
        }

        val viewModel = LedgerViewModel(context.applicationContext as Application)
        viewModel.openAddBillDraft(BillDraftInput(date = selectedDate))
        viewModel.applyTemplateToAddBill(selectedDraft)
        val form = requireNotNull(viewModel.uiState.value.addBillState)
        assertEquals("早餐模板", form.appliedTemplateName)
        assertEquals(BillType.EXPENSE, form.type)
        assertEquals(1, form.category)
        assertEquals("12.34", form.amountInput)
        assertEquals("少糖", form.note)
        assertEquals(selectedDate, form.date)
        assertEquals(countBefore, database.billRecordDao().countAllRecords())
    }

    @Test
    fun usingTemplateFromManagement_returnsToTemplatePageAfterClosingDraft() = runBlocking {
        val database = AppDatabase.getInstance(context)
        database.billTemplateDao().deleteAll()
        CategoryRepository(database).ensureBuiltIns()
        val saved = TemplateRepository(database).save(
            name = "Return flow template",
            type = BillType.EXPENSE,
            categoryId = 1,
            amountCents = 1_234,
            note = "",
            iconIndex = 4,
        ) as TemplateMutationResult.Success
        val countBefore = database.billRecordDao().countAllRecords()

        ActivityScenario.launch<TemplateActivity>(TemplateActivity.createIntent(context)).use {
            waitForTag("template_screen")
            composeRule.onNodeWithTag("template_select_${saved.id}").performClick()
            waitForTag("add_bill_screen")

            finishResumedActivity()

            waitForTag("template_screen")
            composeRule.onNodeWithTag("template_select_${saved.id}").assertExists()
            assertEquals(countBefore, database.billRecordDao().countAllRecords())
        }
    }

    @Test
    fun cancellingWidgetAndLauncherQuickEntries_doesNotCreateBill() = runBlocking {
        val database = AppDatabase.getInstance(context)
        database.billRecordDao().deleteAll()

        listOf(BillType.EXPENSE, BillType.INCOME).forEach { type ->
            ActivityScenario.launch<AddBillActivity>(AddBillActivity.createQuickIntent(context, type)).use { scenario ->
                composeRule.onNodeWithTag("add_bill_screen").assertExists()
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            }
        }

        listOf(SplashActivity.ACTION_QUICK_EXPENSE, SplashActivity.ACTION_QUICK_INCOME).forEach { action ->
            ActivityScenario.launch<SplashActivity>(
                Intent(context, SplashActivity::class.java).setAction(action),
            ).use {
                composeRule.onNodeWithTag("add_bill_screen").assertExists()
                finishResumedActivity()
            }
        }

        ActivityScenario.launch<TemplateActivity>(TemplateActivity.createIntent(context)).use { scenario ->
            composeRule.onNodeWithTag("template_screen").assertExists()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }
        ActivityScenario.launch<SplashActivity>(
            Intent(context, SplashActivity::class.java).setAction(SplashActivity.ACTION_QUICK_TEMPLATE),
        ).use {
            composeRule.onNodeWithTag("template_screen").assertExists()
            finishResumedActivity()
        }

        assertTrue(database.billRecordDao().getAllRecords().isEmpty())
    }

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            runCatching {
                composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }

    private fun finishResumedActivity() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .forEach { it.finish() }
        }
        instrumentation.waitForIdleSync()
    }
}
