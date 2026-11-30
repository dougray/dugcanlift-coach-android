package com.dugcanlift.coach.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cook's recipe search (spec section 3): title or ingredient text, a substring, any case. */
class RecipeSearchTest {

    private val chili = Recipe(name = "Turkey Chili", rawIngredients = listOf("500 g turkey mince", "2 tins Kidney Beans"))
    private val oats = Recipe(name = "Overnight oats", rawIngredients = listOf("50 g rolled oats", "150 g Greek yogurt"))
    private val dough = Recipe(name = "Neapolitan dough, 6 × 425 g", rawIngredients = listOf("1545 g bread flour"))
    private val all = listOf(chili, oats, dough)

    @Test fun `matches the title and any ingredient line`() {
        assertEquals(listOf(chili), RecipeSearch.filter(all, "chili"))
        assertEquals(listOf(oats), RecipeSearch.filter(all, "yogurt"))
        assertEquals(listOf(dough), RecipeSearch.filter(all, "bread flour"))
        assertEquals(listOf(chili, oats), RecipeSearch.filter(all, "MINCE").plus(RecipeSearch.filter(all, "greek")))
    }

    @Test fun `is case-insensitive`() {
        assertTrue(RecipeSearch.matches(chili, "TURKEY"))
        assertTrue(RecipeSearch.matches(chili, "kidney beans"))
        assertTrue(RecipeSearch.matches(oats, "OVERNIGHT Oats"))
    }

    @Test fun `an empty or blank query matches every recipe`() {
        assertEquals(all, RecipeSearch.filter(all, ""))
        assertEquals(all, RecipeSearch.filter(all, "   "))
    }

    @Test fun `the query is trimmed and nothing else is matched`() {
        assertTrue(RecipeSearch.matches(oats, "  oats "))
        assertFalse(RecipeSearch.matches(oats, "chili"))
        // Steps are not searched: the spec searches the title and the ingredients.
        assertFalse(RecipeSearch.matches(oats.copy(steps = listOf("Stir in the honey")), "honey"))
    }
}
