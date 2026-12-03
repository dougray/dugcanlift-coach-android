package com.dugcanlift.coach.data

import com.dugcanlift.kit.FillWeek
import com.dugcanlift.kit.RecipeNutrition
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Cook week tools change no format (spec "Wire, backup and schema"): a library that uses none of
 * them backs up byte for byte as before, and Suggest, Back, Cancel and a move onto a meal's own slot
 * write nothing. A duplicate, a filled meal or a moved one is an ordinary record.
 */
class CookWeekBackupTest {
    @get:Rule val tmp = TemporaryFolder()

    private val chili = Recipe(
        id = "chili", name = "Turkey chili", servings = 4.0, rawIngredients = listOf("500 g turkey mince"),
        nutritionPerServing = RecipeNutrition(620.0, 45.0, 55.0, 18.0), tags = listOf("dinner")
    )
    private val jordan = Client("jordan", "Jordan Reyes", "lb", null, 0, Goal(1748, 160, 49, 167, 30), emptyList())
    private val meal = CookPlanWeek.book(chili, "jordan", "2026-12-08", "dinner")
    private val routine = Routine(id = "push", name = "Push A", exercises = listOf(RoutineExercise("Bench Press", "Barbell", sets = listOf(PrescribedSet(100.0, 5)))))

    private fun export(cook: CookRepository, train: TrainRepository): String {
        val c = cook.load()
        val t = train.load()
        return BackupCodec.export(
            listOf(jordan), null, c.recipes, c.meals, t.routines, t.sessions,
            emptyMap(), emptyList(), c.shopping.items, c.shopping.notes
        )
    }

    @Test fun testNothingNewInTheBackup() {
        val cook = CookRepository(tmp.root).apply { upsertRecipe(chili); upsertMeal(meal) }
        val train = TrainRepository(tmp.root).apply { upsertRoutine(routine) }
        val before = export(cook, train)
        val cookFile = tmp.root.resolve("cook-library.json").readText()
        val trainFile = tmp.root.resolve("train-library.json").readText()

        // Suggest, then Back or Cancel: a search and a review, nothing booked.
        val result = FillWeek.suggest(
            FillWeekInput.request("2026-12-07", PlanWeek("2026-12-07"), FillWeekInput.DEFAULT_SLOTS, null,
                listOf(jordan), "jordan", cook.load().recipes, cook.load().meals)
        )
        FillWeekReview.book(FillWeekReview.suggestions(result), mapOf(chili.id to chili), "jordan")
        // A move onto its own slot is no move.
        cook.moveMeal(meal.id, meal.dayKey, "dinner")

        assertEquals(cookFile, tmp.root.resolve("cook-library.json").readText())
        assertEquals(trainFile, tmp.root.resolve("train-library.json").readText())
        assertEquals(before, export(cook, train))

        // And the file restores to exactly what it was.
        val restored = BackupCodec.restore(before)
        assertEquals(chili.copy(), restored.recipes.single().copy(unknownKeys = null, nutritionUnknownKeys = null))
        assertEquals(listOf(meal.id), restored.meals.map { it.id })
    }

    @Test fun aDuplicateAndAMoveAreOrdinaryRecords() {
        val cook = CookRepository(tmp.root).apply { upsertRecipe(chili); upsertMeal(meal) }
        val copy = cook.duplicate(chili.id)!!
        cook.moveMeal(meal.id, "2026-12-09", "lunch")
        val c = cook.load()
        val file = BackupCodec.export(listOf(jordan), null, c.recipes, c.meals, emptyList(), emptyList(), emptyMap(), emptyList(), emptyList(), emptyList())
        val keys = org.json.JSONObject(file).keys().asSequence().toSet()
        assertEquals(setOf("v", "clients", "recipes", "meals"), keys)
        // The copy writes the keys the original writes, and no other.
        val json = org.json.JSONObject(file).getJSONArray("recipes")
        assertEquals(json.getJSONObject(0).keys().asSequence().toSet(), json.getJSONObject(1).keys().asSequence().toSet())
        assertEquals(copy.id, json.getJSONObject(1).getString("id"))
    }
}
