package com.dugcanlift.coach.data

import com.dugcanlift.kit.PlanDayTotals
import com.dugcanlift.kit.RecipeNutrition
import java.io.File
import java.security.MessageDigest
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Day totals in Cook -> Plan. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-11-30-plan-day-totals-design.md`, "Behavior to pin in tests" 1-6,
 * numbered here as there, so the six builds' suites read side by side.
 */
class CookDayTotalsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val day = "2026-11-30"

    private val chili = Recipe(
        id = "chili", name = "Chili", servings = 4.0, rawIngredients = listOf("500 g beef mince"),
        nutritionPerServing = RecipeNutrition(410.5, 30.25, 41.0, 12.5, 9.0)
    )
    private val oats = Recipe(
        id = "oats", name = "Oats", servings = 1.0,
        nutritionPerServing = RecipeNutrition(389.0, 16.9, 66.3, 6.9)
    )
    private val bread = Recipe(id = "bread", name = "Bread", servings = 8.0) // no nutrition
    private val sodiumOnly = Recipe(
        id = "salty", name = "Broth", servings = 2.0,
        nutritionPerServing = RecipeNutrition(sodiumMg = 900.0) // the all-zero "macros not set" shape
    )
    private val recipes = listOf(chili, oats, bread, sodiumOnly).associateBy { it.id }

    private fun meal(recipeId: String, slot: String = "dinner", servings: Double = 1.0, client: String = "jordan", on: String = day) =
        CookPlanWeek.book(recipes[recipeId] ?: Recipe(id = recipeId, name = "Gone"), client, on, slot, servings)

    private fun client(id: String, goal: Goal?) = Client(id, id, "lb", "and", 0, goal, emptyList())

    private val jordan = client("jordan", Goal(calories = 1748, proteinG = 160, fatG = 49, carbsG = 167, fiberG = 30))
    private val sam = client("sam", Goal(calories = 2400, proteinG = 180, fatG = 80, carbsG = 250, fiberG = 35))
    private val ana = client("ana", null)

    // --- 1. Every fixture case gives its exact lines --------------------------------------------

    private val fixture = File("src/test/resources/fixtures/plan-day-totals-cases.json")

    private fun figures(o: Any?): PlanDayTotals.Figures? =
        if (o == null || o == JSONObject.NULL) null else (o as JSONObject).let {
            PlanDayTotals.Figures(it.getDouble("calories"), it.getDouble("proteinG"), it.getDouble("carbsG"), it.getDouble("fatG"))
        }

    @Test fun everyFixtureCaseGivesItsLines() {
        val cases = JSONObject(fixture.readText()).getJSONArray("cases")
        assertEquals(11, cases.length())
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val meals = c.getJSONArray("meals").let { a -> (0 until a.length()).map { figures(a.get(it)) } }
            val want = c.getJSONArray("lines").let { a -> (0 until a.length()).map { a.getString(it) } }
            assertEquals(c.getString("id"), want, PlanDayTotals.lines(meals, figures(c.get("goal"))))
        }
    }

    @Test fun planDayTotalsFixtureIsTheKitsBytes() {
        val pinned = File("src/test/resources/fixtures/plan-day-totals-cases.sha256").readText().trim()
        assertTrue(Regex("^[0-9a-f]{64}$").matches(pinned))
        val actual = MessageDigest.getInstance("SHA-256").digest(fixture.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals(
            "Copy dugcanlift-kit/data/plan-day-totals-cases.json and plan-day-totals-cases.sha256 over together.",
            pinned, actual
        )
    }

    // --- 2. A meal without nutrition is never counted as zero -----------------------------------

    @Test fun aMealWithoutNutritionIsNeverCountedAsZero() {
        // Oats has nutrition; bread has none, the broth is all zeros, and "gone" lost its recipe.
        val full = listOf(meal("oats", "breakfast"))
        val partial = full + meal("bread", "lunch") + meal("salty", "snack") + meal("gone", "dinner")
        assertEquals(listOf("389 kcal", "Protein 17 g · Carbs 66 g · Fat 7 g"), CookDayTotals.lines(full, day, recipes, null))
        assertEquals(
            listOf("389 kcal · from 1 of 4 meals", "Protein 17 g · Carbs 66 g · Fat 7 g"),
            CookDayTotals.lines(partial, day, recipes, null)
        )
        // Every meal without nutrition: nothing at all, not "0 kcal".
        assertEquals(emptyList<String>(), CookDayTotals.lines(partial - full.toSet(), day, recipes, null))
        // No meals that day: nothing.
        assertEquals(emptyList<String>(), CookDayTotals.lines(partial, "2026-12-01", recipes, null))
        // Another day's meal never joins this one.
        assertEquals(
            listOf("389 kcal", "Protein 17 g · Carbs 66 g · Fat 7 g"),
            CookDayTotals.lines(full + meal("chili", on = "2026-12-01"), day, recipes, null)
        )
    }

    // --- 3. No goal shows totals only -----------------------------------------------------------

    @Test fun noGoalShowsTotalsOnly() {
        val meals = listOf(meal("oats", "breakfast"), meal("chili", servings = 2.0))
        val clients = listOf(jordan, ana, client("zero", Goal(0, 150, 60, 200, 30)))
        assertNull(CookDayTotals.goal(clients, "ana"))
        assertNull(CookDayTotals.goal(clients, null))
        val totalsOnly = listOf("1210 kcal", "Protein 77 g · Carbs 148 g · Fat 32 g")
        assertEquals(totalsOnly, CookDayTotals.lines(meals, day, recipes, CookDayTotals.goal(clients, "ana")))
        // A goal whose calories are 0 is no goal.
        assertEquals(totalsOnly, CookDayTotals.lines(meals, day, recipes, CookDayTotals.goal(clients, "zero")))
        assertEquals(
            listOf("1210 of 1748 kcal", "Protein 77 of 160 g · Carbs 148 of 167 g · Fat 32 of 49 g"),
            CookDayTotals.lines(meals, day, recipes, CookDayTotals.goal(clients, "jordan"))
        )
    }

    // --- 4. The selected client's goal, and switching clients changes it ------------------------

    @Test fun theSelectedClientsGoalIsTheOneRead() {
        val clients = listOf(jordan, sam, ana)
        assertEquals(PlanDayTotals.Figures(1748.0, 160.0, 167.0, 49.0), CookDayTotals.goal(clients, "jordan"))
        assertEquals(PlanDayTotals.Figures(2400.0, 180.0, 250.0, 80.0), CookDayTotals.goal(clients, "sam"))

        // The same food on both clients' Monday, as the screen shows each: their own week, their own goal.
        val all = listOf(meal("oats", client = "jordan"), meal("oats", client = "sam"), meal("chili", client = "sam"))
        fun shown(clientId: String) =
            CookDayTotals.lines(all.forClient(clientId), day, recipes, CookDayTotals.goal(clients, clientId))
        assertEquals(listOf("389 of 1748 kcal", "Protein 17 of 160 g · Carbs 66 of 167 g · Fat 7 of 49 g"), shown("jordan"))
        assertEquals(listOf("800 of 2400 kcal", "Protein 47 of 180 g · Carbs 107 of 250 g · Fat 19 of 80 g"), shown("sam"))
        assertNotEquals(shown("jordan"), shown("sam"))
        assertEquals(emptyList<String>(), shown("ana"))
    }

    // --- 5. Each meal's contribution is what the plan link sends --------------------------------

    @Test fun eachMealsFiguresAreTheRecipesCurrentFiguresTimesServings() {
        val meals = listOf(meal("oats", "breakfast", 1.5), meal("chili", "dinner", 0.5), meal("bread", "lunch"))
        // The recipe is edited after booking: the day follows the recipe, not the snapshot.
        val edited = chili.copy(nutritionPerServing = RecipeNutrition(455.25, 33.3, 40.1, 15.75, 9.0))
        val current = recipes + (chili.id to edited)
        assertEquals(410.5, meals[1].snapshotNutrition!!.calories, 0.0)

        // The plan link's own payload: `u` per recipe (`r`) and `q` per meal (`m`).
        val payload = CookPlanEncoder.payload(meals, current, "jordan", "Doug")
        val r = payload.getJSONArray("r")
        val m = payload.getJSONArray("m")
        val sent = (0 until m.length()).associate { i ->
            val entry = m.getJSONObject(i)
            val recipe = r.getJSONObject(entry.getInt("x"))
            val q = entry.getDouble("q")
            val u = recipe.optJSONArray("u")
            recipe.getString("n") to u?.let {
                PlanDayTotals.Figures(it.getDouble(0) * q, it.getDouble(1) * q, it.getDouble(2) * q, it.getDouble(3) * q)
            }
        }
        val input = CookDayTotals.dayMeals(meals, day, current)
        // Slot order: breakfast, lunch, dinner.
        assertEquals(listOf(sent["Oats"], sent["Bread"], sent["Chili"]), input)
        assertEquals(PlanDayTotals.Figures(227.625, 16.65, 20.05, 7.875), input[2]) // unrounded
        assertEquals(listOf(input[0], input[1], input[2]), meals.sortedBy { CookPlanWeek.SLOTS.indexOf(it.meal) }.map { CookDayTotals.mealFigures(it, current) })
    }

    @Test fun aMealWhoseRecipeIsGoneHasNoNutrition() {
        val meal = meal("chili")
        assertNull(CookDayTotals.mealFigures(meal, recipes - "chili"))
        // Even though the booking kept a snapshot: Coach reads the recipe, as the link does.
        assertTrue(meal.snapshotNutrition != null)
    }

    // --- 6. The plan link is byte-identical, and nothing new is stored ---------------------------

    @Test fun planLinkIsByteIdenticalAndNothingIsStored() {
        val cook = CookRepository(tmp.root)
        val meals = listOf(meal("oats", "breakfast"), meal("chili", servings = 2.0), meal("bread", "lunch"))
        cook.save(recipes.values.toList(), meals)
        val files = tmp.root.walkTopDown().filter { it.isFile }.associate { it.path to it.readBytes() }
        val link = CookPlanEncoder.encode(meals, recipes, "jordan", "Doug")

        repeat(2) { CookDayTotals.lines(meals, day, recipes, CookDayTotals.goal(listOf(jordan), "jordan")) }

        assertEquals(link, CookPlanEncoder.encode(meals, recipes, "jordan", "Doug"))
        val after = tmp.root.walkTopDown().filter { it.isFile }.associate { it.path to it.readBytes() }
        assertEquals(files.keys, after.keys)
        files.forEach { (path, bytes) -> assertArrayEquals(path, bytes, after.getValue(path)) }
    }
}
