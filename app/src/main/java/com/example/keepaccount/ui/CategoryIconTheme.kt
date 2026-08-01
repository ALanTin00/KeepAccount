package com.example.keepaccount.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.keepaccount.R
import com.example.keepaccount.data.DefaultCategories

enum class CategoryIconTheme(
    val preferenceValue: String,
    @StringRes val labelResId: Int,
    @DrawableRes val previewIconResId: Int,
    private val iconResIds: IntArray,
) {
    ROLE(
        preferenceValue = "role",
        labelResId = R.string.category_icon_theme_role,
        previewIconResId = R.drawable.category_role_dining,
        iconResIds = intArrayOf(
            R.drawable.category_role_dining,
            R.drawable.category_role_traffic,
            R.drawable.category_role_shopping,
            R.drawable.category_role_utilities,
            R.drawable.category_role_medical,
            R.drawable.category_role_clothing,
            R.drawable.category_role_entertainment,
            R.drawable.category_role_service,
            R.drawable.category_role_education,
            R.drawable.category_role_sports,
            R.drawable.category_role_travel,
            R.drawable.category_role_pets,
            R.drawable.category_role_insurance,
            R.drawable.category_role_charity,
            R.drawable.category_role_salary,
            R.drawable.category_role_bonus,
            R.drawable.category_role_refund,
            R.drawable.category_role_investment,
            R.drawable.category_role_other,
        ),
    ),
    ACTION(
        preferenceValue = "action",
        labelResId = R.string.category_icon_theme_action,
        previewIconResId = R.drawable.category_action_dining,
        iconResIds = intArrayOf(
            R.drawable.category_action_dining,
            R.drawable.category_action_traffic,
            R.drawable.category_action_shopping,
            R.drawable.category_action_utilities,
            R.drawable.category_action_medical,
            R.drawable.category_action_clothing,
            R.drawable.category_action_entertainment,
            R.drawable.category_action_service,
            R.drawable.category_action_education,
            R.drawable.category_action_sports,
            R.drawable.category_action_travel,
            R.drawable.category_action_pets,
            R.drawable.category_action_insurance,
            R.drawable.category_action_charity,
            R.drawable.category_action_salary,
            R.drawable.category_action_bonus,
            R.drawable.category_action_refund,
            R.drawable.category_action_investment,
            R.drawable.category_action_other,
        ),
    ),
    FOOD(
        preferenceValue = "food",
        labelResId = R.string.category_icon_theme_food,
        previewIconResId = R.drawable.category_food_dining,
        iconResIds = intArrayOf(
            R.drawable.category_food_dining,
            R.drawable.category_food_traffic,
            R.drawable.category_food_shopping,
            R.drawable.category_food_utilities,
            R.drawable.category_food_medical,
            R.drawable.category_food_clothing,
            R.drawable.category_food_entertainment,
            R.drawable.category_food_service,
            R.drawable.category_food_education,
            R.drawable.category_food_sports,
            R.drawable.category_food_travel,
            R.drawable.category_food_pets,
            R.drawable.category_food_insurance,
            R.drawable.category_food_charity,
            R.drawable.category_food_salary,
            R.drawable.category_food_bonus,
            R.drawable.category_food_refund,
            R.drawable.category_food_investment,
            R.drawable.category_food_other,
        ),
    ),
    CAT(
        preferenceValue = "cat",
        labelResId = R.string.category_icon_theme_cat,
        previewIconResId = R.drawable.category_cat_dining,
        iconResIds = intArrayOf(
            R.drawable.category_cat_dining,
            R.drawable.category_cat_traffic,
            R.drawable.category_cat_shopping,
            R.drawable.category_cat_utilities,
            R.drawable.category_cat_medical,
            R.drawable.category_cat_clothing,
            R.drawable.category_cat_entertainment,
            R.drawable.category_cat_service,
            R.drawable.category_cat_education,
            R.drawable.category_cat_sports,
            R.drawable.category_cat_travel,
            R.drawable.category_cat_pets,
            R.drawable.category_cat_insurance,
            R.drawable.category_cat_charity,
            R.drawable.category_cat_salary,
            R.drawable.category_cat_bonus,
            R.drawable.category_cat_refund,
            R.drawable.category_cat_investment,
            R.drawable.category_cat_other,
        ),
    ),
    WELLNESS(
        preferenceValue = "wellness",
        labelResId = R.string.category_icon_theme_wellness,
        previewIconResId = R.drawable.category_wellness_dining,
        iconResIds = intArrayOf(
            R.drawable.category_wellness_dining,
            R.drawable.category_wellness_traffic,
            R.drawable.category_wellness_shopping,
            R.drawable.category_wellness_utilities,
            R.drawable.category_wellness_medical,
            R.drawable.category_wellness_clothing,
            R.drawable.category_wellness_entertainment,
            R.drawable.category_wellness_service,
            R.drawable.category_wellness_education,
            R.drawable.category_wellness_sports,
            R.drawable.category_wellness_travel,
            R.drawable.category_wellness_pets,
            R.drawable.category_wellness_insurance,
            R.drawable.category_wellness_charity,
            R.drawable.category_wellness_salary,
            R.drawable.category_wellness_bonus,
            R.drawable.category_wellness_refund,
            R.drawable.category_wellness_investment,
            R.drawable.category_wellness_other,
        ),
    ),
    CUTE_ANIMAL(
        preferenceValue = "cute_animal",
        labelResId = R.string.category_icon_theme_cute_animal,
        previewIconResId = R.drawable.category_cute_animal_dining,
        iconResIds = intArrayOf(
            R.drawable.category_cute_animal_dining,
            R.drawable.category_cute_animal_traffic,
            R.drawable.category_cute_animal_shopping,
            R.drawable.category_cute_animal_utilities,
            R.drawable.category_cute_animal_medical,
            R.drawable.category_cute_animal_clothing,
            R.drawable.category_cute_animal_entertainment,
            R.drawable.category_cute_animal_service,
            R.drawable.category_cute_animal_education,
            R.drawable.category_cute_animal_sports,
            R.drawable.category_cute_animal_travel,
            R.drawable.category_cute_animal_pets,
            R.drawable.category_cute_animal_insurance,
            R.drawable.category_cute_animal_charity,
            R.drawable.category_cute_animal_salary,
            R.drawable.category_cute_animal_bonus,
            R.drawable.category_cute_animal_refund,
            R.drawable.category_cute_animal_investment,
            R.drawable.category_cute_animal_other,
        ),
    ),
    ANIMAL_STICKER(
        preferenceValue = "animal_sticker",
        labelResId = R.string.category_icon_theme_animal_sticker,
        previewIconResId = R.drawable.category_animal_sticker_dining,
        iconResIds = intArrayOf(
            R.drawable.category_animal_sticker_dining,
            R.drawable.category_animal_sticker_traffic,
            R.drawable.category_animal_sticker_shopping,
            R.drawable.category_animal_sticker_utilities,
            R.drawable.category_animal_sticker_medical,
            R.drawable.category_animal_sticker_clothing,
            R.drawable.category_animal_sticker_entertainment,
            R.drawable.category_animal_sticker_service,
            R.drawable.category_animal_sticker_education,
            R.drawable.category_animal_sticker_sports,
            R.drawable.category_animal_sticker_travel,
            R.drawable.category_animal_sticker_pets,
            R.drawable.category_animal_sticker_insurance,
            R.drawable.category_animal_sticker_charity,
            R.drawable.category_animal_sticker_salary,
            R.drawable.category_animal_sticker_bonus,
            R.drawable.category_animal_sticker_refund,
            R.drawable.category_animal_sticker_investment,
            R.drawable.category_animal_sticker_other,
        ),
    );

    @DrawableRes
    fun iconResId(category: Int?): Int? = categoryIconIndex(category)
        ?.let(CategoryIconAssignments::iconIndexForCategory)
        ?.let(iconResIds::get)

    @DrawableRes
    fun iconResIdForIndex(iconIndex: Int?): Int? = iconIndex
        ?.takeIf { it in iconResIds.indices }
        ?.let(CategoryIconAssignments::iconIndexForCategory)
        ?.let(iconResIds::get)

    companion object {
        val default: CategoryIconTheme = ROLE

        fun fromPreference(value: String?): CategoryIconTheme =
            entries.firstOrNull { it.preferenceValue == value } ?: default
    }
}

internal val LocalCategoryIconTheme = compositionLocalOf { CategoryIconTheme.default }
internal val LocalBillCategories = compositionLocalOf { DefaultCategories.all }

@Composable
internal fun CurrentCategoryIconThemeProvider(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val theme = remember(context) {
        CategoryIconTheme.fromPreference(
            context.getSharedPreferences("keep_account_settings", Context.MODE_PRIVATE)
                .getString("category_icon_theme", null),
        )
    }
    CompositionLocalProvider(LocalCategoryIconTheme provides theme, content = content)
}

@DrawableRes
internal fun categoryIconResId(
    category: Int?,
    theme: CategoryIconTheme,
): Int? = theme.iconResId(category)

@DrawableRes
internal fun categoryIconResId(
    category: Int?,
    iconIndex: Int?,
    theme: CategoryIconTheme,
): Int? = theme.iconResId(category) ?: theme.iconResIdForIndex(iconIndex)

internal fun randomizeCategoryIconAssignments() {
    CategoryIconAssignments.randomize()
}

private object CategoryIconAssignments {
    @Volatile
    private var iconIndices = shuffledIconIndices()

    fun iconIndexForCategory(categoryIndex: Int): Int = iconIndices[categoryIndex]

    fun randomize() {
        iconIndices = shuffledIconIndices()
    }

    private fun shuffledIconIndices(): IntArray =
        (0 until DefaultCategories.all.size).shuffled().toIntArray()
}

private fun categoryIconIndex(category: Int?): Int? = when {
    category == DefaultCategories.UNKNOWN_ID || category == 1 -> 0
    category != null && category in 2..14 -> category - 1
    category != null && category in 101..105 -> category - 87
    else -> null
}
