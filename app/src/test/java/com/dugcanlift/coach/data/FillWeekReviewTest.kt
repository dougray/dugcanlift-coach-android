package com.dugcanlift.coach.data

import com.dugcanlift.kit.FillWeek
import com.dugcanlift.kit.RecipeNutrition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Fill this week's review (Cook week tools, spec 19): nothing is booked until Add; each day reads
 * the kit's day lines over the planned meals plus the suggestions as they stand; and no word grades.
 */
class FillWeekReviewTest {
    @get:Rule val tmp = TemporaryFolder()

    private val week = PlanWeek("2026-12-07")
    private val today = "2026-12-07"

    private val chili = Recipe(id = "chili", name = "Turkey chili", nutritionPerServing = RecipeNutrition(620.0, 45.0, 55.0, 18.0), tags = listOf("dinner"))
    private val bowl = Recipe(id = "bowl", name = "Chicken burrito bowl", nutritionPerServing = RecipeNutrition(540.0, 40.0, 60.0, 14.0))
    private val oats = Recipe(id = "oats", name = "Overnight oats", nutritionPerServing = RecipeNutrition(420.0, 24.0, 58.0, 10.0), tags = listOf("breakfast"))
    private val salad = Recipe(id = "salad", name = "Salad", nutritionPerServing = RecipeNutrition(300.0, 12.0, 20.0, 18.0))
    private val bread = Recipe(id = "bread", name = "Bread")
    private val recipes = listOf(chili, bowl, oats, salad, bread)
    private val byId = recipes.associateBy { it.id }

    private val jordan = Client("jordan", "Jordan Reyes", "lb", null, 0, Goal(calories = 1748, proteinG = 160, fatG = 49, carbsG = 167, fiberG = 30), emptyList())
    private val clients = listOf(jordan)
    private val goal = CookDayTotals.goal(clients, "jordan")

    private val plannedOats = CookPlanWeek.book(oats, "jordan", "2026-12-08", "breakfast")

    private fun repo() = CookRepository(tmp.root).also { r -> recipes.forEach(r::upsertRecipe); r.upsertMeal(plannedOats) }

    private fun result(meals: List<PlannedMeal>) =
        FillWeek.suggest(FillWeekInput.request(today, week, FillWeekInput.DEFAULT_SLOTS, null, clients, "jordan", recipes, meals))

    @Test fun testFillBooksNothingUntilAdd() {
        val repo = repo()
        val file = tmp.root.resolve("cook-library.json")
        val before = file.readText()

        // Suggest, then edit, then Back or Cancel: the search and the review are values, and no write happens.
        val stored = repo.load()
        val res = result(stored.meals)
        var suggestions = FillWeekReview.suggestions(res)
        assertTrue(suggestions.isNotEmpty())
        suggestions = FillWeekReview.withServings(suggestions, suggestions.first().key, 3.0)
        suggestions = FillWeekReview.without(suggestions, suggestions.last().key)
        assertEquals(before, file.readText())

        // Add books what is left, in one save, for this client, as ordinary meals.
        val booked = FillWeekReview.book(suggestions, byId, "jordan")
        repo.addMeals(booked)
        val after = repo.load().meals
        assertEquals(1 + suggestions.size, after.size)
        assertTrue(after.all { it.clientId == "jordan" })
        assertEquals(3.0, after.first { it.id == booked.first().id }.servings, 0.0)
        assertEquals(suggestions.map { Triple(it.day, it.slot, it.recipeId) }, booked.map { Triple(it.dayKey, it.meal, it.recipeId) })
    }

    @Test fun testReviewLinesAreDayTotalsOfPlannedPlusSuggested() {
        val planned = listOf(plannedOats)
        val res = result(planned)
        var suggestions = FillWeekReview.suggestions(res)
        // An edit: the day is recomputed from the suggestions as they stand.
        val tuesday = suggestions.first { it.day == "2026-12-08" }
        suggestions = FillWeekReview.withServings(suggestions, tuesday.key, 1.5)
        suggestions = FillWeekReview.withRecipe(suggestions, tuesday.key, "salad")

        for (day in FillWeekReview.days(res)) {
            val review = FillWeekReview.dayLines(day, planned, suggestions, byId, goal)
            // What the plan's day card reads once those suggestions are booked.
            val afterAdd = planned + FillWeekReview.book(suggestions, byId, "jordan")
            assertEquals(day, CookDayTotals.lines(afterAdd, day, byId, goal), review)
        }
    }

    @Test fun aSuggestionChangedToARecipeWithoutMacrosIsNotCountedAsZero() {
        val res = result(emptyList())
        val s = FillWeekReview.suggestions(res).filter { it.day == "2026-12-07" }
        val changed = FillWeekReview.withRecipe(s, s.first().key, "bread")
        val lines = FillWeekReview.dayLines("2026-12-07", emptyList(), changed, byId, goal)
        assertTrue(lines.first(), lines.first().contains("from ${s.size - 1} of ${s.size} meals"))
    }

    @Test fun theAddButtonCountsWhatIsLeft() {
        assertEquals("Add 1 meal to the plan", FillWeekReview.addLabel(1))
        assertEquals("Add 18 meals to the plan", FillWeekReview.addLabel(18))
        assertNull(FillWeekReview.addLabel(0))
    }

    @Test fun theReviewListsTheDaysItPickedFor() {
        val res = result(listOf(plannedOats))
        assertEquals(res.picks.map { it.day }.distinct(), FillWeekReview.days(res))
        assertFalse(FillWeekReview.days(res).any { it < today })
    }

    @Test fun theAccessibleNamesAreTheSpecs() {
        assertEquals("Servings of Turkey chili", FillWeekReview.servingsName("Turkey chili"))
        assertEquals("Change Tuesday dinner", FillWeekReview.changeName("Tuesday", "dinner"))
        assertEquals("Remove Turkey chili from the suggestions", FillWeekReview.removeName("Turkey chili"))
        assertEquals("Already planned:", FillWeekReview.ALREADY_PLANNED)
    }

    /** Spec "Behavior to pin" 4: no Fill string grades. */
    @Test fun testFillWordsNeverGrade() {
        val banned = listOf("best", "optimal", "perfect", "balanced", "match", "%")
        val res = result(listOf(plannedOats))
        val words = buildList {
            add(FillWeekInput.BUTTON); add(FillWeekInput.NO_MACROS_LINE); add(FillWeekInput.MEALS_TO_FILL)
            add(FillWeekInput.RECIPES); add(FillWeekInput.SUGGEST); addAll(FillWeekInput.RULES)
            add(FillWeekInput.noGoalLine("Jordan Reyes")); addAll(FillWeekInput.intro("Jordan Reyes"))
            add(FillWeekReview.ALREADY_PLANNED); add(FillWeekReview.BACK); add(FillWeekReview.CANCEL)
            add(FillWeekReview.addLabel(1)!!); add(FillWeekReview.addLabel(18)!!)
            add(FillWeekReview.servingsName("x")); add(FillWeekReview.changeName("Mon", "lunch")); add(FillWeekReview.removeName("x"))
            addAll(FillWeek.summary(res))
            FillWeekReview.days(res).forEach { addAll(FillWeekReview.dayLines(it, listOf(plannedOats), FillWeekReview.suggestions(res), byId, goal)) }
        }
        for (w in words) for (b in banned) assertFalse("\"$w\" says \"$b\"", w.lowercase().contains(b))
    }
}
