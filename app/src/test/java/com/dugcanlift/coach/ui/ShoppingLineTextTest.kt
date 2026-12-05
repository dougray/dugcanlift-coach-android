package com.dugcanlift.coach.ui

import com.dugcanlift.coach.data.ShownShoppingLine
import com.dugcanlift.kit.IngredientParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * A line as the screen prints it, through the kit's `ShoppingAmountFormat` (plan Phase B, "Coach
 * Android moves its list amounts to the kit's"): two decimals, units sorted, and a line that never
 * parsed in its own words where this list used to say "as needed".
 */
class ShoppingLineTextTest {
    private fun line(name: String, amounts: Map<String, Double>, unparsed: List<String> = emptyList()) =
        ShownShoppingLine(name.lowercase(), name, amounts, unparsed).text

    @Test fun `a counted item shows its number and no sentinel`() {
        val text = line("peppers", mapOf(IngredientParser.COUNT_UNIT to 3.0))
        assertEquals("peppers, 3", text)
        assertFalse(text.contains(IngredientParser.COUNT_UNIT.first()))
    }

    @Test fun `real units, mixed units and unparsed lines read as the kit prints them`() {
        assertEquals("lean beef mince, 450 g", line("lean beef mince", mapOf("g" to 450.0)))
        // Units sorted, the count's sentinel first.
        assertEquals("eggs, 2 + 100 g", line("eggs", linkedMapOf("g" to 100.0, IngredientParser.COUNT_UNIT to 2.0)))
        assertEquals("salt, salt to taste", line("salt", emptyMap(), listOf("salt to taste")))
        assertEquals("oil, 1.5 tbsp + a glug of oil", line("oil", mapOf("tbsp" to 1.5), listOf("a glug of oil")))
        // Two decimals, where trimZeros printed six significant figures ("416.667 g").
        assertEquals("flour, 416.67 g", line("flour", mapOf("g" to 1250.0 / 3)))
        assertEquals("a bare added line is its text", "Birthday candles", line("Birthday candles", emptyMap()))
    }
}
