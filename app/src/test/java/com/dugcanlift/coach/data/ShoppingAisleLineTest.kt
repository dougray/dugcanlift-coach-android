package com.dugcanlift.coach.data

import com.dugcanlift.kit.ShoppingAisle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shopping list by aisle (ReciMe plan 2 Task 8, and the execution plan's Phase B deltas): where
 * a line is filed, and that grouping moves lines without changing one. The test names are the
 * plan's, so the six builds' suites read side by side. Which aisle a name belongs to is the kit's
 * table, tested there against `aisles-cases.json`; these pin what this app does with the answer.
 */
class ShoppingAisleLineTest {

    private fun recipe(id: String, servings: Double, vararg lines: String) =
        Recipe(id = id, name = id, servings = servings, rawIngredients = lines.toList())

    private fun meal(recipeId: String, client: String = "jordan", servings: Double = 1.0) =
        PlannedMeal(recipeId = recipeId, clientId = client, dayKey = "2026-11-30", servings = servings)

    private fun ids(vararg names: String): () -> String { val queue = ArrayDeque(names.toList()); return { queue.removeFirst() } }

    private val stew = recipe(
        "stew", 1.0,
        "600 g chicken thigh", "1 can (14 oz) tomatoes", "2 cups coconut milk", "2 lemons", "Salt to taste"
    )
    private val recipes = listOf(stew).associateBy { it.id }

    private fun shown(state: ShoppingState, client: String = "jordan", meals: List<PlannedMeal> = listOf(meal("stew"))) =
        CoachShopping.lines(CoachShoppingList.build(meals.filter { it.clientId == client }, recipes), state, client)

    @Test fun aParsedLineCarriesItsAisle() {
        val lines = CoachShoppingList.build(listOf(meal("stew")), recipes).associateBy { it.key }
        assertEquals(ShoppingAisle.CANNED, lines.getValue("coconut milk").aisle)
        assertEquals(ShoppingAisle.MEAT, lines.getValue("chicken thigh").aisle)
        assertEquals(ShoppingAisle.PRODUCE, lines.getValue("lemons").aisle)
    }

    @Test fun aCanUnitIsCanned() {
        // The parser moves "can" into the unit, leaving the item "(14 oz) tomatoes": by name alone
        // that is Produce, a wrong aisle. The unit decides first.
        val line = CoachShoppingList.build(listOf(meal("stew")), recipes).single { "can" in it.amounts }
        assertEquals("(14 oz) tomatoes", line.key)
        assertEquals(ShoppingAisle.CANNED, line.aisle)

        // A can on any ingredient behind a merged line makes the line canned.
        val mixed = recipe("mixed", 1.0, "2 tomatoes", "1 can tomatoes")
        val merged = CoachShoppingList.build(listOf(meal("mixed")), mapOf("mixed" to mixed)).single()
        assertEquals(ShoppingAisle.CANNED, merged.aisle)

        // And an added line in cans.
        val state = ShoppingState().add("jordan", listOf("2 cans black beans"), 1, ids("b1"))
        assertEquals(ShoppingAisle.CANNED, shown(state, meals = emptyList()).single().aisle)
    }

    @Test fun anUnparsedLineIsOther() {
        val line = CoachShoppingList.build(listOf(meal("stew")), recipes).single { it.unparsed.isNotEmpty() }
        assertEquals("Salt to taste", line.name)
        assertEquals(ShoppingAisle.OTHER, line.aisle)
    }

    @Test fun anAddedItemWithNoParsedItemIsOther() {
        val state = ShoppingState().add("jordan", listOf("paper towels", "Chicken thigh, 600 g", "2 lemons"), 1, ids("p1", "c1", "l1"))
        val byId = shown(state, meals = emptyList()).associateBy { it.addedItemId }
        assertEquals(ShoppingAisle.OTHER, byId.getValue("p1").aisle)
        assertEquals(ShoppingAisle.MEAT, byId.getValue("c1").aisle)
        assertEquals(ShoppingAisle.PRODUCE, byId.getValue("l1").aisle)
    }

    @Test fun addedAndDerivedOfOneNameShareAnAisle() {
        var state = ShoppingState().add("jordan", listOf("Chicken thigh, 600 g"), 5, ids("c1"))
        val meat = CoachShopping.sections(shown(state), grouped = true).single { it.first == ShoppingAisle.MEAT }.second
        // Adjacent, the plan's line first, then the added one.
        assertEquals(listOf("chicken thigh", "added:c1"), meat.map { it.key })

        // Their ticks are independent.
        state = state.toggle("jordan", "added:c1")
        val ticked = CoachShopping.sections(shown(state), grouped = true).single { it.first == ShoppingAisle.MEAT }.second
        assertEquals(listOf(false, true), ticked.map { it.checked })
    }

    @Test fun groupingKeepsTicksAndAmounts() {
        val state = ShoppingState()
            .add("jordan", listOf("paper towels"), 1, ids("p1"))
            .toggle("jordan", "lemons")
            .toggle("jordan", "added:p1")
        val flat = shown(state)
        val grouped = CoachShopping.sections(flat, grouped = true).flatMap { it.second }
        // The same lines, every one unchanged: grouping moves a line, it never edits one.
        assertEquals(flat.sortedBy { it.key }, grouped.sortedBy { it.key })
        // Headings in the kit's order, empty aisles left out.
        val aisles = CoachShopping.sections(flat, grouped = true).map { it.first!! }
        assertEquals(ShoppingAisle.entries.filter { it in aisles }, aisles)
        assertEquals(aisles.distinct(), aisles)
        // Within an aisle the list's own order holds.
        CoachShopping.sections(flat, grouped = true).forEach { (_, lines) ->
            assertEquals(flat.filter { it in lines }, lines)
        }
        // Off, it is today's flat list.
        assertEquals(listOf(null to flat), CoachShopping.sections(flat, grouped = false))
    }

    @Test fun noteStaysWithItsLineWhenGrouped() {
        val state = ShoppingState()
            .setNote("jordan", "coconut milk", null, "full fat")
            .add("jordan", listOf("paper towels"), 1, ids("p1"))
            .setNote("jordan", "added:p1", "p1", "the big pack")
        val sections = CoachShopping.sections(shown(state), grouped = true).toMap()
        assertEquals("full fat", sections.getValue(ShoppingAisle.CANNED).single { it.key == "coconut milk" }.note)
        assertEquals("the big pack", sections.getValue(ShoppingAisle.OTHER).single { it.key == "added:p1" }.note)

        val text = CoachShopping.text(shown(state), grouped = true).lines()
        val milk = text.indexOfFirst { it.contains("coconut milk") }
        assertEquals("    note: full fat", text[milk + 1].trim().let { "    $it" })
    }

    @Test fun sharedTextFollowsTheSwitch() {
        val state = ShoppingState().setNote("jordan", "lemons", null, "unwaxed")
        val lines = shown(state)

        val flat = CoachShopping.text(lines, grouped = false)
        assertEquals("Off, the flat list as it always was", CoachShopping.text(lines), flat)
        assertTrue(flat.lines().none { it.trim() == "Produce" })

        val grouped = CoachShopping.text(lines, grouped = true).lines()
        assertEquals("Shopping list", grouped.first())
        val headings = grouped.filter { it.isNotEmpty() && !it.startsWith(" ") }.drop(1)
        assertEquals(listOf("Produce", "Meat & seafood", "Canned & jarred", "Other"), headings)
        // A line is indented under its heading, and its note under it.
        val lemons = grouped.indexOf("  [ ] lemons, 2")
        assertEquals("Produce", grouped[lemons - 1])
        assertEquals("      note: unwaxed", grouped[lemons + 1])
    }

    @Test fun groupingLeavesTicksPerClient() {
        val bothEat = listOf(meal("stew", "jordan"), meal("stew", "sam"))
        val state = ShoppingState().toggle("jordan", "lemons").add("jordan", listOf("paper towels"), 1, ids("p1"))

        val jordan = CoachShopping.sections(shown(state, "jordan", bothEat), grouped = true).flatMap { it.second }
        val sam = CoachShopping.sections(shown(state, "sam", bothEat), grouped = true).flatMap { it.second }
        assertTrue(jordan.single { it.key == "lemons" }.checked)
        assertFalse("Jordan's tick is not Sam's", sam.single { it.key == "lemons" }.checked)
        assertTrue(sam.none { it.addedItemId == "p1" })
        assertNull(sam.firstOrNull { it.checked })
    }
}
