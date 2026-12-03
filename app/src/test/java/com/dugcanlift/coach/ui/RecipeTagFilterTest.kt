package com.dugcanlift.coach.ui

import com.dugcanlift.coach.data.Recipe
import com.dugcanlift.kit.RecipeTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The recipe list's chips and search together (spec section 4, "Chips and search compose"). */
class RecipeTagFilterTest {
    private val chili = Recipe(id = "1", name = "Chili", rawIngredients = listOf("600 g beef"), tags = listOf("Dinner"))
    private val oats = Recipe(id = "2", name = "Oats", rawIngredients = listOf("100 g oats"), tags = listOf("breakfast", "quick"))
    private val soup = Recipe(id = "3", name = "Beef soup", rawIngredients = listOf("1 l stock"), tags = listOf("dinner", "quick"))
    private val all = listOf(chili, oats, soup)

    @Test fun chipsAndSearchCompose() {
        assertEquals(listOf(chili, soup), recipesShown(all, "", "dinner"))
        assertEquals(listOf(chili, soup), recipesShown(all, "beef", null))
        assertEquals(listOf(soup), recipesShown(all, "beef", "quick"))
        assertEquals(all, recipesShown(all, "", null))
    }

    @Test fun searchDoesNotReadTags() {
        assertEquals(emptyList<Recipe>(), recipesShown(all, "breakfast", null))
    }

    @Test fun aVanishedTagFallsBackToAll() {
        val chips = RecipeTags.chips(all.map { it.tags })
        assertEquals("dinner", RecipeTags.selection("Dinner", chips)?.lowercase())
        // The last recipe tagged breakfast is deleted: the chip goes, and the list shows All.
        val after = RecipeTags.chips(listOf(chili, soup).map { it.tags })
        assertNull(RecipeTags.selection("breakfast", after))
        assertEquals(listOf(chili, soup), recipesShown(listOf(chili, soup), "", RecipeTags.selection("breakfast", after)))
    }
}
