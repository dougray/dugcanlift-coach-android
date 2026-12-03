package com.dugcanlift.coach.data

import com.dugcanlift.kit.FillWeek
import com.dugcanlift.kit.PlanDayTotals
import com.dugcanlift.kit.RecipeNutrition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fill this week's input (Cook week tools, spec 19): the selected plan client's own goal, only
 * their meals in the shown week read as day totals read them, the days before today skipped, and
 * the slots remembered on the device.
 */
class FillWeekInputTest {

    private val week = PlanWeek("2026-12-07")
    private val today = "2026-12-09"

    private fun recipe(id: String, kcal: Double?, vararg tags: String) = Recipe(
        id = id, name = id, servings = 1.0,
        nutritionPerServing = kcal?.let { RecipeNutrition(it, it / 20, it / 10, it / 40) },
        tags = tags.toList()
    )

    private val chili = recipe("chili", 600.0, "dinner")
    private val oats = recipe("oats", 400.0, "breakfast")
    private val wrap = recipe("wrap", 550.0)
    private val bread = recipe("bread", null)
    private val broth = Recipe(id = "broth", name = "broth", nutritionPerServing = RecipeNutrition(sodiumMg = 900.0))
    private val recipes = listOf(chili, oats, wrap, bread, broth)

    private fun client(id: String, name: String, goal: Goal?) = Client(id, name, "lb", null, 0, goal, emptyList())
    private val jordan = client("jordan", "Jordan Reyes", Goal(calories = 1800, proteinG = 150, fatG = 60, carbsG = 180, fiberG = 30))
    private val sam = client("sam", "Sam Ortiz", Goal(calories = 2600, proteinG = 190, fatG = 80, carbsG = 300, fiberG = 35))
    private val ana = client("ana", "Ana Lima", null)
    private val zero = client("zero", "Zed Zero", Goal(calories = 0, proteinG = 120, fatG = 50, carbsG = 100, fiberG = 30))
    private val clients = listOf(jordan, sam, ana, zero)

    @Test fun testNoGoalDisablesFill() {
        assertEquals("Ana Lima hasn't sent a goal, so there is nothing to aim at.", FillWeekInput.disabledLine(clients, "ana", recipes))
        // A goal with calories not above 0 is no goal.
        assertEquals("Zed Zero hasn't sent a goal, so there is nothing to aim at.", FillWeekInput.disabledLine(clients, "zero", recipes))
        assertNull(FillWeekInput.goal(clients, "zero"))
        assertNull(FillWeekInput.disabledLine(clients, "jordan", recipes))
        // No client picked: the plan says "Pick a client", and the button is not shown at all.
        assertNull(FillWeekInput.disabledLine(clients, null, recipes))
    }

    @Test fun noRecipeWithMacrosDisablesFill() {
        assertEquals("None of your recipes has macros yet.", FillWeekInput.disabledLine(clients, "jordan", listOf(bread, broth)))
        assertEquals("None of your recipes has macros yet.", FillWeekInput.disabledLine(clients, "jordan", emptyList()))
    }

    @Test fun testSwitchingClientsChangesTheGoal() {
        val forJordan = FillWeekInput.request(today, week, FillWeekInput.DEFAULT_SLOTS, null, clients, "jordan", recipes, emptyList())
        val forSam = FillWeekInput.request(today, week, FillWeekInput.DEFAULT_SLOTS, null, clients, "sam", recipes, emptyList())
        assertEquals(PlanDayTotals.Figures(1800.0, 150.0, 180.0, 60.0), forJordan.goal)
        assertEquals(PlanDayTotals.Figures(2600.0, 190.0, 300.0, 80.0), forSam.goal)
        // The same goal day totals read against.
        assertEquals(CookDayTotals.goal(clients, "sam"), forSam.goal)
    }

    @Test fun testDaysBeforeTodayAreSkipped() {
        val request = FillWeekInput.request(today, week, listOf("dinner"), null, clients, "jordan", recipes, emptyList())
        assertEquals(week.days, request.days)
        val result = FillWeek.suggest(request)
        assertEquals(2, result.daysSkipped)
        assertTrue(result.picks.all { it.day >= today })
        assertEquals(listOf("2 days before today were skipped."), FillWeek.summary(result).filter { "before today" in it })
    }

    @Test fun onlyThisClientsMealsInTheShownWeekCount() {
        val mine = CookPlanWeek.book(chili, "jordan", "2026-12-10", "dinner", 2.0)
        val theirs = CookPlanWeek.book(oats, "sam", "2026-12-10", "breakfast")
        val nextWeek = CookPlanWeek.book(oats, "jordan", "2026-12-20", "breakfast")
        val request = FillWeekInput.request(today, week, FillWeekInput.DEFAULT_SLOTS, null, clients, "jordan", recipes, listOf(mine, theirs, nextWeek))
        assertEquals(
            listOf(FillWeek.Planned("2026-12-10", "dinner", "chili", PlanDayTotals.Figures(chili.nutritionPerServing!!, 2.0))),
            request.planned
        )
    }

    @Test fun aPlannedMealReadsItsRecipesCurrentFiguresNotItsSnapshot() {
        val booked = CookPlanWeek.book(chili, "jordan", "2026-12-10", "dinner")
        val edited = chili.copy(nutritionPerServing = RecipeNutrition(700.0, 40.0, 50.0, 20.0))
        val request = FillWeekInput.request(today, week, listOf("dinner"), null, clients, "jordan", listOf(edited), listOf(booked))
        assertEquals(PlanDayTotals.Figures(700.0, 40.0, 50.0, 20.0), request.planned.single().figures)
        // A meal whose recipe is gone has no figures: never counted as zero.
        val gone = FillWeekInput.request(today, week, listOf("dinner"), null, clients, "jordan", listOf(oats), listOf(booked))
        assertNull(gone.planned.single().figures)
    }

    @Test fun testARecipeWithoutMacrosIsNeverPicked() {
        val request = FillWeekInput.request(today, week, FillWeek.MEAL_WORDS, null, clients, "jordan", recipes, emptyList())
        val result = FillWeek.suggest(request)
        assertTrue(result.picks.isNotEmpty())
        assertTrue(result.picks.none { it.recipeId == "bread" || it.recipeId == "broth" })
        // Counted in the summary instead: bread has none, broth has the all-zero "macros not set" shape.
        assertEquals(2, result.recipesWithoutMacros)
        assertTrue("2 recipes have no macros, so they were not used." in FillWeek.summary(result))
    }

    @Test fun theChipIsTheListsOwn() {
        val request = FillWeekInput.request(today, week, listOf("dinner"), "DINNER", clients, "jordan", recipes, emptyList())
        val result = FillWeek.suggest(request)
        assertTrue(result.picks.all { it.recipeId == "chili" })
    }

    @Test fun testFillRemembersSlotsOnTheDevice() {
        assertEquals(listOf("breakfast", "lunch", "dinner"), FillWeekInput.slotsFrom(null))
        val stored = FillWeekInput.slotsToStore(setOf("snack", "breakfast"))
        assertEquals("breakfast,snack", stored)
        assertEquals(listOf("breakfast", "snack"), FillWeekInput.slotsFrom(stored))
        // None chosen is remembered as none (Suggest is then off), not read back as the default.
        assertEquals(emptyList<String>(), FillWeekInput.slotsFrom(FillWeekInput.slotsToStore(emptySet())))
        // Junk is dropped; case is forgiven.
        assertEquals(listOf("lunch"), FillWeekInput.slotsFrom("Lunch,brunch"))
        assertEquals("fillWeekSlots", FillWeekInput.SLOTS_KEY)
    }

    @Test fun theSheetsWordsAreTheSpecs() {
        assertEquals("Fill this week", FillWeekInput.BUTTON)
        assertEquals(
            listOf("Picks from your recipes to come close to Jordan Reyes's goal each day.", "Nothing is planned until you add it."),
            FillWeekInput.intro("Jordan Reyes")
        )
    }
}
