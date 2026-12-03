package com.dugcanlift.coach.data

import com.dugcanlift.kit.RecipeNutrition
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Duplicate a recipe (Cook week tools, spec 31): a new record, the kit's copy name, and everything
 * else the original stores -- including the keys this app keeps for other builds -- with nothing
 * shared and no booking copied.
 */
class RecipeDuplicateTest {
    @get:Rule val tmp = TemporaryFolder()

    private val chili = Recipe(
        id = "chili",
        name = "Turkey chili",
        servings = 4.0,
        rawIngredients = listOf("500 g turkey mince", "1 can (14 oz) tomatoes", "a pinch of salt"),
        steps = listOf("Brown the turkey.", "Simmer."),
        nutritionPerServing = RecipeNutrition(410.0, 32.0, 30.0, 14.0, 8.0, estimated = true, saturatedFatG = 4.5, sugarG = 6.0, sodiumMg = 720.0),
        totalWeightGrams = 1600.0,
        nutritionUnknownKeys = JSONObject().put("potassiumMg", 600),
        tags = listOf("dinner", "Batch"),
        unknownKeys = JSONObject()
            .put("sourceUrl", "https://example.com/chili")
            .put("sourceAuthor", "A. Cook")
            .put("sourceTranscript", "From a card.")
            .put("prepMinutes", 10)
            .put("cookMinutes", 40)
            .put("nested", JSONObject().put("kept", true))
    )

    private fun repo() = CookRepository(tmp.root)

    @Test fun testDuplicateRecipeCopiesEveryField() {
        val copy = chili.duplicated("copy-id", "Turkey chili copy")
        // Every stored field, by reflection, so a field added later cannot be silently dropped: it
        // must be named here as identity (changed) or copied (equal).
        val identity = setOf("id", "name")
        val copied = setOf(
            "servings", "rawIngredients", "steps", "nutritionPerServing", "totalWeightGrams",
            "nutritionUnknownKeys", "tags", "unknownKeys"
        )
        val fields = Recipe::class.java.declaredFields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
        assertEquals(identity + copied, fields.map { it.name }.toSet())
        for (field in fields) {
            field.isAccessible = true
            val a = field.get(chili)
            val b = field.get(copy)
            when {
                field.name in identity -> assertNotEquals(field.name, a, b)
                a is JSONObject -> assertEquals(field.name, a.toString(), (b as JSONObject).toString())
                else -> assertEquals(field.name, a, b)
            }
        }
        assertEquals("copy-id", copy.id)
        assertEquals("Turkey chili copy", copy.name)
    }

    @Test fun testDuplicateRecipeCopiesTags() {
        repo().upsertRecipe(chili)
        val copy = repo().duplicate("chili")!!
        assertEquals(listOf("dinner", "Batch"), copy.tags)
        assertEquals(listOf("dinner", "Batch"), repo().load().recipes.first { it.id == copy.id }.tags)
    }

    @Test fun testDuplicateNamesFollowTheKit() {
        repo().upsertRecipe(chili)
        val first = repo().duplicate("chili")!!
        assertEquals("Turkey chili copy", first.name)
        // A copy of the original again, and a copy of the copy: never "copy copy".
        assertEquals("Turkey chili copy 2", repo().duplicate("chili")!!.name)
        assertEquals("Turkey chili copy 3", repo().duplicate(first.id)!!.name)
    }

    @Test fun aDuplicateSharesNothingWithItsOriginal() {
        val copy = chili.duplicated("copy-id", "Turkey chili copy")
        assertNotSame(chili.unknownKeys, copy.unknownKeys)
        assertNotSame(chili.nutritionUnknownKeys, copy.nutritionUnknownKeys)
        // Editing the copy's bag of unmodelled keys cannot reach the original's.
        copy.unknownKeys!!.put("sourceAuthor", "Someone else")
        copy.unknownKeys!!.getJSONObject("nested").put("kept", false)
        copy.nutritionUnknownKeys!!.put("potassiumMg", 1)
        assertEquals("A. Cook", chili.unknownKeys!!.getString("sourceAuthor"))
        assertTrue(chili.unknownKeys!!.getJSONObject("nested").getBoolean("kept"))
        assertEquals(600, chili.nutritionUnknownKeys!!.getInt("potassiumMg"))
    }

    @Test fun deletingEitherLeavesTheOtherWhole() {
        repo().upsertRecipe(chili)
        val copy = repo().duplicate("chili")!!
        repo().deleteRecipe("chili")
        val left = repo().load().recipes.single()
        assertEquals(copy, left.copy(unknownKeys = copy.unknownKeys, nutritionUnknownKeys = copy.nutritionUnknownKeys))
        assertEquals(chili.unknownKeys.toString(), left.unknownKeys.toString())

        repo().upsertRecipe(chili)
        repo().deleteRecipe(copy.id)
        assertEquals(listOf("chili"), repo().load().recipes.map { it.id })
    }

    @Test fun noBookingIsCopied() {
        repo().upsertRecipe(chili)
        repo().upsertMeal(CookPlanWeek.book(chili, "jordan", "2026-12-07", "dinner"))
        repo().updateShopping { it.add("jordan", listOf("chili, 1"), 1_000) }
        val before = repo().load()
        val copy = repo().duplicate("chili")!!
        val after = repo().load()
        assertEquals(before.meals.map { it.toJson().toString() }, after.meals.map { it.toJson().toString() })
        assertEquals(before.shopping, after.shopping)
        assertTrue(after.meals.none { it.recipeId == copy.id })
    }

    @Test fun anUnknownRecipeDuplicatesNothing() {
        repo().upsertRecipe(chili)
        assertNull(repo().duplicate("nope"))
        assertEquals(1, repo().load().recipes.size)
    }

    @Test fun theCopyIsSavedAtOnce() {
        repo().upsertRecipe(chili)
        val copy = repo().duplicate("chili")
        assertNotNull(copy)
        // The editor opens on a record that is already in the library, so Cancel keeps it.
        assertEquals(copy, repo().load().recipes.first { it.id == copy!!.id }.let {
            it.copy(unknownKeys = copy!!.unknownKeys, nutritionUnknownKeys = copy.nutritionUnknownKeys)
        })
    }
}
