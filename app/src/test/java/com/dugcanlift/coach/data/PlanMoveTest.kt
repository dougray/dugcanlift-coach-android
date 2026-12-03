package com.dugcanlift.coach.data

import com.dugcanlift.kit.RecipeNutrition
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Move a planned meal (Cook week tools, spec 20): only its day and meal change; onto its own slot
 * it is no move; onto an occupied slot it is added beside. The Move dialog and a drag both end here.
 */
class PlanMoveTest {
    @get:Rule val tmp = TemporaryFolder()

    private val chili = Recipe(
        id = "chili", name = "Turkey chili", servings = 4.0,
        nutritionPerServing = RecipeNutrition(410.0, 32.0, 30.0, 14.0),
        nutritionUnknownKeys = JSONObject().put("potassiumMg", 600)
    )
    private val oats = Recipe(id = "oats", name = "Oats", nutritionPerServing = RecipeNutrition(389.0, 16.9, 66.3, 6.9))

    private val dinner = CookPlanWeek.book(chili, "jordan", "2026-12-07", "dinner", 1.5)
        .copy(unknownKeys = JSONObject().put("fromWeb", true))
    private val breakfast = CookPlanWeek.book(oats, "jordan", "2026-12-08", "breakfast")
    private val meals = listOf(dinner, breakfast)

    @Test fun testMoveChangesOnlyDayAndMeal() {
        val moved = CookPlanWeek.move(meals, dinner.id, "2026-12-09", "lunch")
        val after = moved.first { it.id == dinner.id }
        assertEquals("2026-12-09", after.dayKey)
        assertEquals("lunch", after.meal)
        // Everything else is the meal it was: id, recipe, client, servings, snapshot.
        assertEquals(dinner.copy(dayKey = "2026-12-09", meal = "lunch"), after)
        assertSame(dinner.unknownKeys, after.unknownKeys)
        assertEquals("jordan", after.clientId)
        // The other meal is untouched, and the order of the list is kept.
        assertEquals(listOf(dinner.id, breakfast.id), moved.map { it.id })
        assertSame(breakfast, moved[1])
    }

    @Test fun testMoveToItsOwnSlotIsANoOp() {
        assertSame(meals, CookPlanWeek.move(meals, dinner.id, "2026-12-07", "dinner"))
        // A meal stored under an unknown slot name reads as dinner, as the plan shows it.
        val odd = listOf(dinner.copy(meal = "supper"))
        assertSame(odd, CookPlanWeek.move(odd, dinner.id, dinner.dayKey, "dinner"))
    }

    @Test fun anUnknownMealIsNoMove() {
        assertSame(meals, CookPlanWeek.move(meals, "nope", "2026-12-09", "lunch"))
    }

    @Test fun aMoveOntoAnOccupiedSlotAddsBeside() {
        val moved = CookPlanWeek.move(meals, dinner.id, "2026-12-08", "breakfast")
        assertEquals(setOf(dinner.id, breakfast.id), CookPlanWeek.at(moved, "2026-12-08", "breakfast").map { it.id }.toSet())
        assertEquals(2, moved.size)
    }

    @Test fun theRepositoryWritesAMoveAndNothingForANoMove() {
        val repo = CookRepository(tmp.root)
        repo.upsertRecipe(chili)
        repo.upsertMeal(dinner)
        val file = tmp.root.resolve("cook-library.json")
        val before = file.readText()
        assertNull(repo.moveMeal(dinner.id, "2026-12-07", "dinner"))
        assertEquals(before, file.readText())

        val moved = repo.moveMeal(dinner.id, "2026-12-10", "snack")!!
        assertEquals("2026-12-10", moved.dayKey)
        assertEquals("snack", moved.meal)
        val stored = repo.load().meals.single()
        assertEquals(dinner.id, stored.id)
        assertEquals(1.5, stored.servings, 0.0)
        assertEquals("jordan", stored.clientId)
        assertEquals(dinner.snapshotNutrition, stored.snapshotNutrition)
    }

    @Test fun theDayTotalsFollowTheMovedMeal() {
        val recipes = listOf(chili, oats).associateBy { it.id }
        val moved = CookPlanWeek.move(meals, dinner.id, "2026-12-08", "dinner")
        assertEquals(emptyList<String>(), CookDayTotals.lines(moved, "2026-12-07", recipes, null))
        assertEquals(
            CookDayTotals.lines(listOf(breakfast, dinner.copy(dayKey = "2026-12-08")), "2026-12-08", recipes, null),
            CookDayTotals.lines(moved, "2026-12-08", recipes, null)
        )
    }

    @Test fun theMovedLineIsTheSpecs() {
        assertEquals("Moved Turkey chili to Tuesday, dinner.", CookPlanWeek.movedLine("Turkey chili", "Tuesday", "dinner"))
        assertEquals("Move Turkey chili", CookPlanWeek.moveTitle("Turkey chili"))
    }
}
