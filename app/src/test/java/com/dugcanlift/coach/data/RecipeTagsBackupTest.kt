package com.dugcanlift.coach.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Recipe tags on this app's own recipe record (ReciMe plan 3 Task 4): the file, the backup, the
 * restore's union, and that a tag never reaches a plan. The rule itself (trim, case, chips) is the
 * kit's `RecipeTags`, tested there; the test names are the plan's.
 */
class RecipeTagsBackupTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun client(id: String) = Client(id, id.replaceFirstChar { it.uppercase() }, "lb", "and", 0, null, emptyList())

    private fun service(root: File) = BackupService(
        ClientRepository(root), File(root, "preserved-library.json"), CookRepository(root),
        TrainRepository(root), RoadPickRepository(root), SentPlanRepository(root)
    )

    private fun backup(vararg recipes: JSONObject) = JSONObject()
        .put("v", 2)
        .put("clients", JSONArray().put(JSONObject().put("id", "jordan").put("name", "Jordan").put("displayUnit", "lb").put("days", JSONArray())))
        .put("recipes", JSONArray(recipes.toList()))
        .toString()

    private fun iosRecipe(id: String, tags: Any?) = JSONObject()
        .put("id", id).put("name", "Chili").put("servings", 4)
        .put("ingredients", JSONArray(listOf("600 g chicken thigh")))
        .put("steps", JSONArray(listOf("Brown the chicken.")))
        .apply { if (tags != null) put("tags", tags) }

    private fun restore(root: File, json: String) = runBlocking {
        assertFalse(service(root).restore { ByteArrayInputStream(json.toByteArray()) }.isError)
    }

    @Test fun restoreUnionsIgnoringCase() {
        val root = tmp.newFolder()
        CookRepository(root).upsertRecipe(Recipe(id = "ABC-1", name = "Chili", tags = listOf("Dinner")))
        restore(root, backup(iosRecipe("abc-1", JSONArray(listOf("dinner", "meal prep")))))
        // The device's spelling kept, nothing doubled, the file's new tag added.
        assertEquals(listOf("Dinner", "meal prep"), CookRepository(root).load().recipes.single().tags)
    }

    @Test fun anOlderFileNeverTakesATagAway() {
        val root = tmp.newFolder()
        CookRepository(root).upsertRecipe(Recipe(id = "r1", name = "Chili", tags = listOf("quick", "dinner")))
        restore(root, backup(iosRecipe("r1", null)))
        assertEquals(listOf("quick", "dinner"), CookRepository(root).load().recipes.single().tags)
    }

    @Test fun restoreTakesTagsForANewRecipe() {
        val root = tmp.newFolder()
        restore(root, backup(iosRecipe("r9", JSONArray(listOf("High protein", " ", "high protein ")))))
        assertEquals(listOf("High protein"), CookRepository(root).load().recipes.single().tags)
    }

    @Test fun aFileWithoutTagsChangesNothing() {
        val json = javaClass.classLoader!!.getResource("fixtures/coach-ios-backup-v2.json")!!.readText()
        val decoded = BackupCodec.restore(json)
        assertTrue(decoded.recipes.isNotEmpty())
        assertTrue(decoded.recipes.all { it.tags.isEmpty() })
        // And writes back with no `tags` key anywhere.
        decoded.recipes.forEach { assertFalse(it.toJson().has("tags")) }
    }

    @Test fun emptyTagsAreOmittedFromTheFile() {
        assertFalse(Recipe(name = "Oats").toJson().has("tags"))
        assertEquals(JSONArray(listOf("breakfast")).toString(), Recipe(name = "Oats", tags = listOf("breakfast")).toJson().getJSONArray("tags").toString())

        // The library file too, and a backup.
        val root = tmp.newFolder()
        val cook = CookRepository(root)
        cook.upsertRecipe(Recipe(id = "a", name = "Oats"))
        cook.upsertRecipe(Recipe(id = "b", name = "Eggs", tags = listOf("breakfast")))
        ClientRepository(root).save(client("jordan"))
        val out = ByteArrayOutputStream()
        runBlocking { assertFalse(service(root).export { out }.isError) }
        val recipes = JSONObject(out.toString()).getJSONArray("recipes")
        val byId = (0 until recipes.length()).map { recipes.getJSONObject(it) }.associateBy { it.getString("id") }
        assertFalse(byId.getValue("a").has("tags"))
        assertEquals("breakfast", byId.getValue("b").getJSONArray("tags").getString(0))
    }

    @Test fun lenientTagsInAFile() {
        assertEquals(listOf("a", "b"), recipeFromJson(iosRecipe("r", JSONArray().put("a").put(3).put(JSONObject.NULL).put("b"))).tags)
        assertEquals(emptyList<String>(), recipeFromJson(iosRecipe("r", "a")).tags)
        assertEquals(emptyList<String>(), recipeFromJson(iosRecipe("r", JSONObject().put("a", 1))).tags)
        // Junk is not carried back out as an unknown key either: `tags` is this app's field.
        assertFalse(recipeFromJson(iosRecipe("r", "a")).toJson().has("tags"))
    }

    @Test fun aLongTagFromAFileIsKeptWhole() {
        val long = "a tag that runs well past the editor's forty characters"
        assertEquals(listOf(long), recipeFromJson(iosRecipe("r", JSONArray(listOf(long)))).tags)
    }

    @Test fun anIosFileWithTagsRestores() {
        // The iPhone shape: ingredients as bare strings, tags as an array on the recipe.
        val root = tmp.newFolder()
        restore(root, backup(iosRecipe("r2", JSONArray(listOf("dinner")))))
        val recipe = CookRepository(root).load().recipes.single()
        assertEquals(listOf("dinner"), recipe.tags)
        assertEquals(listOf("600 g chicken thigh"), recipe.rawIngredients)
    }

    @Test fun aWebFileWithTagsRestores() {
        // Coach web's shape: ingredients as {rawText} objects, the same `tags` key.
        val web = JSONObject().put("id", "w1").put("name", "Soup").put("servings", 2)
            .put("ingredients", JSONArray().put(JSONObject().put("rawText", "1 l stock")))
            .put("tags", JSONArray(listOf("lunch", "Lunch")))
        val root = tmp.newFolder()
        restore(root, backup(web))
        val recipe = CookRepository(root).load().recipes.single()
        assertEquals(listOf("lunch"), recipe.tags)
        assertEquals(listOf("1 l stock"), recipe.rawIngredients)
    }

    @Test fun deletingARecipeTakesItsTags() {
        val root = tmp.newFolder()
        val cook = CookRepository(root)
        cook.upsertRecipe(Recipe(id = "a", name = "Oats", tags = listOf("breakfast")))
        cook.deleteRecipe("a")
        assertTrue(cook.load().recipes.isEmpty())
        // The tags lived on the record, so nothing is left behind to come back.
        assertFalse(File(root, "cook-library.json").readText().contains("breakfast"))
    }

    @Test fun aTagNeverReachesAPlanLink() {
        val plain = Recipe(id = "r1", name = "Chili", servings = 4.0, rawIngredients = listOf("600 g chicken thigh"))
        val tagged = plain.copy(tags = listOf("dinner", "meal prep"))
        val meal = PlannedMeal(recipeId = "r1", clientId = "jordan", dayKey = "2026-11-30")
        val a = CookPlanEncoder.payload(listOf(meal), mapOf("r1" to plain), "jordan", "Coach")
        val b = CookPlanEncoder.payload(listOf(meal), mapOf("r1" to tagged), "jordan", "Coach")
        assertEquals(a.toString(), b.toString())
        assertEquals(PlanEnvelope.fragment(a), PlanEnvelope.fragment(b))
        assertFalse(b.toString().contains("dinner"))
    }

    @Test fun aTagNeverReachesTheShoppingList() {
        val plain = Recipe(id = "r1", name = "Chili", servings = 4.0, rawIngredients = listOf("600 g chicken thigh"))
        val meal = PlannedMeal(recipeId = "r1", clientId = "jordan", dayKey = "2026-11-30")
        assertEquals(
            CoachShoppingList.build(listOf(meal), mapOf("r1" to plain)),
            CoachShoppingList.build(listOf(meal), mapOf("r1" to plain.copy(tags = listOf("dinner"))))
        )
    }
}
