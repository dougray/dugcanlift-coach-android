package com.dugcanlift.coach.data

import com.dugcanlift.coach.ui.recipesShown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Add all to the list" (Cook week tools, spec 30): the recipes shown -- the chip and the search
 * text both apply -- at each one's servings, as one aggregate, stored as added lines exactly as
 * "Add ingredients" stores them, to one client.
 */
class AddAllToListTest {

    private fun recipe(id: String, servings: Double, tags: List<String>, vararg lines: String) =
        Recipe(id = id, name = id, servings = servings, rawIngredients = lines.toList(), tags = tags)

    private val turkey = recipe("Roast turkey", 8.0, listOf("Thanksgiving"), "4000 g turkey", "2 onions", "50 g butter")
    private val stuffing = recipe("Cornbread stuffing", 6.0, listOf("Thanksgiving"), "1 onions", "100 g butter", "300 g cornbread")
    private val sauce = recipe("Cranberry sauce", 4.0, listOf("thanksgiving"), "340 g cranberries")
    private val bare = recipe("Gravy", 4.0, listOf("Thanksgiving"))
    private val chili = recipe("Chili", 4.0, listOf("dinner"), "500 g beef", "1 onions")
    private val library = listOf(turkey, stuffing, sauce, bare, chili)

    @Test fun testAddAllUsesTheRecipesShown() {
        // A chip and search text: only the recipes both leave on screen.
        val shown = recipesShown(library, "butter", "Thanksgiving")
        assertEquals(listOf(turkey, stuffing), shown)
        val texts = CoachShopping.addAllTexts(shown.map { it to it.servings })
        // One onion line and one butter line across the two recipes, not two of each.
        assertEquals(listOf("butter, 150 g", "cornbread, 300 g", "onions, 3", "turkey, 4000 g"), texts)
        // Nothing from a recipe the search or the chip left out.
        assertTrue(texts.none { it.startsWith("cranberries") || it.startsWith("beef") })
    }

    @Test fun eachRecipeAtItsOwnServings() {
        val texts = CoachShopping.addAllTexts(listOf(turkey to 4.0, sauce to 8.0))
        assertEquals(listOf("butter, 25 g", "cranberries, 680 g", "onions, 1", "turkey, 2000 g"), texts)
    }

    @Test fun onePortionIsExactlyAddIngredients() {
        assertEquals(
            CoachShoppingList.build(turkey, 6.0),
            CoachShoppingList.build(listOf(turkey to 6.0))
        )
    }

    @Test fun aRecipeWithNoIngredientsAddsNothing() {
        assertEquals(emptyList<ShoppingLine>(), CoachShoppingList.build(bare, 4.0))
        assertEquals(CoachShopping.addAllTexts(listOf(turkey to 8.0)), CoachShopping.addAllTexts(listOf(turkey to 8.0, bare to 4.0)))
    }

    @Test fun addedLinesNeverMergeWithTheList() {
        val texts = CoachShopping.addAllTexts(listOf(turkey to 8.0))
        val once = ShoppingState().add("jordan", texts, 1_000)
        val twice = once.add("jordan", texts, 2_000)
        assertEquals(texts.size * 2, twice.items.count { it.clientId == "jordan" })
        // To one client: nobody else's list changes.
        assertTrue(twice.items.none { it.clientId != "jordan" })
    }

    @Test fun testAddAllNeedsAClient() {
        // With no clients the button is off and says so; the words are Add ingredients' own.
        assertEquals("Add a client first.", CoachShopping.noClientLine(emptyList()))
        val jordan = Client("jordan", "Jordan Reyes", "lb", null, 0, null, emptyList())
        assertEquals(null, CoachShopping.noClientLine(listOf(jordan)))
    }

    @Test fun theHeadingCountsTheRecipesShown() {
        assertEquals("Thanksgiving · 5 recipes", CoachShopping.addAllHeading("Thanksgiving", 5))
        assertEquals("Thanksgiving · 1 recipe", CoachShopping.addAllHeading("Thanksgiving", 1))
        assertEquals("Add all to the list", CoachShopping.ADD_ALL)
        assertEquals("No ingredients", CoachShopping.NO_INGREDIENTS)
    }
}
