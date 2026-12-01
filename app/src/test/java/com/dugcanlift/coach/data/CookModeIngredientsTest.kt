package com.dugcanlift.coach.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cook mode as this app feeds it (ReciMe plan 2 Task 8): a [Recipe] mapped into the kit's
 * `CookMode`, and the screen hold. The paging and scaling rules themselves are the kit's, tested
 * there; these pin the mapping and that the screen is let go.
 */
class CookModeIngredientsTest {

    private val rice = Recipe(
        name = "Rice bowl", servings = 4.0,
        rawIngredients = listOf("4 cups rice", "2 eggs", "Salt to taste"),
        steps = listOf("Rinse the rice.", "  ", "Cook 2 cups of water for 20 minutes.")
    )

    @Test fun zeroServingsRecipeScalesAsOne() {
        val mode = cookModeFor(rice.copy(servings = 0.0))
        assertEquals(1.0, mode.servings, 0.0)
        assertEquals(listOf("4 cups rice", "2 eggs", "Salt to taste"), cookIngredientLines(rice, mode))
        assertEquals(listOf("8 cups rice", "4 eggs", "Salt to taste"), cookIngredientLines(rice, mode.stepServings(1.0)))
    }

    @Test fun ingredientsScaleWithTheStepperAndUnparsedLinesDoNot() {
        val mode = cookModeFor(rice)
        assertEquals(4.0, mode.servings, 0.0)
        assertEquals(listOf("4 cups rice", "2 eggs", "Salt to taste"), cookIngredientLines(rice, mode))
        val two = mode.stepServings(-1.0).stepServings(-1.0)
        assertEquals(listOf("2 cups rice", "1 eggs", "Salt to taste"), cookIngredientLines(rice, two))
        // Never below one serving.
        assertEquals(1.0, two.stepServings(-1.0).stepServings(-1.0).stepServings(-1.0).servings, 0.0)
    }

    @Test fun stepTextNeverScalesAndBlankStepsAreDropped() {
        val mode = cookModeFor(rice).stepServings(4.0)
        assertEquals("Step 1 of 2", mode.stepLabel)
        assertEquals("Cook 2 cups of water for 20 minutes.", mode.next().currentStep)
        assertFalse("Next stops at the last step", mode.next().canGoNext)
        assertEquals(1, mode.next().next().index)
    }

    @Test fun aRecipeWithNoStepsSaysSo() {
        assertFalse(cookModeFor(rice.copy(steps = listOf(" "))).hasSteps)
    }

    @Test fun theScreenIsHeldOnlyWhileOpenAndInFront() {
        val writes = mutableListOf<Boolean>()
        val hold = CookModeHold { writes += it }
        hold.resumed()
        assertEquals(listOf(true), writes)
        hold.paused() // the app leaves the foreground
        hold.resumed() // and comes back with Cook mode still open
        assertEquals(listOf(true, false, true), writes)
        hold.closed()
        assertEquals(false, writes.last())
        hold.resumed() // a late resume after close holds nothing
        assertTrue(writes.last() == false)
    }
}
