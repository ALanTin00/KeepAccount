package com.example.keepaccount

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.keepaccount.data.AppDatabase
import com.example.keepaccount.data.BillType
import com.example.keepaccount.data.CategoryRepository
import com.example.keepaccount.data.TemplateMutationResult
import com.example.keepaccount.data.TemplateRepository
import kotlinx.coroutines.runBlocking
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
