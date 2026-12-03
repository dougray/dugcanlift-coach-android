package com.dugcanlift.coach

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.dugcanlift.coach.data.Client
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.coach.data.CookPlanWeek
import com.dugcanlift.coach.data.CookRepository
import com.dugcanlift.coach.data.Goal
import com.dugcanlift.coach.data.Recipe
import com.dugcanlift.coach.ui.CookScreen
import com.dugcanlift.kit.DayKey
import com.dugcanlift.kit.RecipeNutrition
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Cook week tools through the real Cook screen: a meal moved with the Move dialog alone, no drag
 * (spec "Behavior to pin" 7), and Fill this week booking nothing until Add.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h1800dp")
class CookWeekToolsFlowTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var root: File
    private lateinit var cook: CookRepository
    private val today = DayKey.today()

    private val chili = Recipe(
        id = "chili", name = "Turkey chili", servings = 4.0, rawIngredients = listOf("500 g turkey mince"),
        nutritionPerServing = RecipeNutrition(620.0, 45.0, 55.0, 18.0)
    )

    @Before fun setUp() {
        root = Files.createTempDirectory("coach-cookweek").toFile()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.filesDir.resolve("cook-library.json").delete()
        cook = CookRepository(context.filesDir)
        cook.upsertRecipe(chili)
        ClientRepository(root).save(
            Client("jordan", "Jordan Reyes", "lb", null, 0, Goal(1748, 160, 49, 167, 30), emptyList())
        )
    }

    @After fun tearDown() {
        root.deleteRecursively()
        ApplicationProvider.getApplicationContext<android.content.Context>().filesDir.resolve("cook-library.json").delete()
    }

    private fun openPlan() {
        compose.setContent { CookScreen(repo = ClientRepository(root), onBack = {}) }
        compose.onNodeWithText("Plan").performClick()
        compose.waitForIdle()
    }

    @Test fun moveWithoutDragging() {
        val meal = CookPlanWeek.book(chili, "jordan", today, "dinner", 1.5)
        cook.upsertMeal(meal)
        openPlan()

        compose.onNodeWithContentDescription("Move Turkey chili").performClick()
        // Move is off until the day or the meal changes.
        compose.onAllNodesWithText("Move").onLast().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Meal, Dinner").performClick()
        compose.onAllNodesWithText("Lunch").onLast().performClick()
        compose.onAllNodesWithText("Move").onLast().performClick()
        compose.waitForIdle()

        val moved = cook.load().meals.single()
        assertEquals(meal.id, moved.id)
        assertEquals(today, moved.dayKey)
        assertEquals("lunch", moved.meal)
        assertEquals(1.5, moved.servings, 0.0)
        assertEquals("jordan", moved.clientId)
    }

    @Test fun fillBooksNothingUntilAdd() {
        openPlan()
        val file = ApplicationProvider.getApplicationContext<android.content.Context>().filesDir.resolve("cook-library.json")
        val before = file.readText()

        compose.onNodeWithText("Fill this week").performClick()
        compose.onNodeWithText("Suggest").performClick()
        compose.waitForIdle()
        // The review is open; Back and Cancel book nothing.
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Suggest").performClick()
        compose.onAllNodesWithText("Cancel").onFirst().performClick()
        compose.waitForIdle()
        assertEquals(before, file.readText())

        compose.onNodeWithText("Fill this week").performClick()
        compose.onNodeWithText("Suggest").performClick()
        compose.waitForIdle()
        val add = compose.onAllNodesWithText("meals to the plan", substring = true).onFirst()
        add.performClick()
        compose.waitForIdle()
        val meals = cook.load().meals
        assertTrue(meals.isNotEmpty())
        assertTrue(meals.all { it.clientId == "jordan" && it.recipeId == "chili" })
    }
}
