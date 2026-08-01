package com.example.keepaccount.ui

import com.example.keepaccount.data.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryIconThemeTest {
    @Test
    fun everyThemeMapsAllBuiltInCategoriesToDistinctResources() {
        CategoryIconTheme.entries.forEach { theme ->
            val resourceIds = DefaultCategories.all.map { category ->
                categoryIconResId(category.id, theme)
            }

            assertEquals(19, resourceIds.filterNotNull().size)
            assertEquals(19, resourceIds.toSet().size)
        }
    }

    @Test
    fun randomizationKeepsOneUniqueIconPerBuiltInCategory() {
        repeat(10) {
            randomizeCategoryIconAssignments()

            CategoryIconTheme.entries.forEach { theme ->
                val resourceIds = DefaultCategories.all.map { category ->
                    categoryIconResId(category.id, theme)
                }

                assertEquals(19, resourceIds.toSet().size)
            }
        }
    }

    @Test
    fun preferenceValuesRoundTripAndUnknownValuesUseDefault() {
        CategoryIconTheme.entries.forEach { theme ->
            assertEquals(theme, CategoryIconTheme.fromPreference(theme.preferenceValue))
        }

        assertEquals(CategoryIconTheme.default, CategoryIconTheme.fromPreference(null))
        assertEquals(CategoryIconTheme.default, CategoryIconTheme.fromPreference("unknown"))
    }

    @Test
    fun unsupportedCategoryHasNoIcon() {
        CategoryIconTheme.entries.forEach { theme ->
            assertNull(categoryIconResId(null, theme))
            assertNull(categoryIconResId(999, theme))
        }
    }
}
