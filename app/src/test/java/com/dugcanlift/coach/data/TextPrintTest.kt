package com.dugcanlift.coach.data

import com.dugcanlift.kit.RecipeNutrition
import com.dugcanlift.kit.RecipeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page every printout shares: a recipe or a dough as plain text, and the week. What is on which
 * page is pure, so it is pinned here; `TextPrintDocument` only measures and draws, which
 * Robolectric cannot run natively.
 */
class TextPrintTest {

    /** 13 pt a line, about what an 11 pt line measures. */
    private fun pages(blocks: List<TextPrint.Block>) = TextPrint.paginate(blocks.map { 13f }, blocks.map { it.before })

    @Test fun `a long recipe runs onto page 2 with no line lost`() {
        val ingredients = (1..80).map { "$it g ingredient number $it" }
        val steps = (1..30).map { "Step $it of the method." }
        val text = RecipeText.text("A very long recipe", 4.0, ingredients, steps, RecipeNutrition(520.0, 38.0, 45.0, 18.0))
        val blocks = TextPrint.blocks(text)
        val pages = pages(blocks)

        assertTrue("expected more than one page, got ${pages.size}", pages.size >= 2)
        // Every block once, in order, across the pages.
        assertEquals(blocks.indices.toList(), pages.flatten())
        // And every non-blank line of the text is a block, in order.
        assertEquals(text.lines().filter { it.isNotBlank() }, blocks.map { it.text })
        assertTrue(pages[1].isNotEmpty())
    }

    @Test fun `a short recipe is one page`() {
        val text = RecipeText.text("Oats", 1.0, listOf("50 g oats"), listOf("Soak."), null)
        assertEquals(1, pages(TextPrint.blocks(text)).size)
    }

    @Test fun `the first line is the title and a blank line becomes space`() {
        val blocks = TextPrint.blocks("Oats\n1 serving\n\nIngredients\n- 50 g oats")
        assertEquals(listOf("Oats", "1 serving", "Ingredients", "- 50 g oats"), blocks.map { it.text })
        assertEquals(TextPrint.TITLE, blocks[0].look)
        assertEquals(listOf(TextPrint.BODY, TextPrint.BODY, TextPrint.BODY), blocks.drop(1).map { it.look })
        assertEquals(12f, blocks[2].before)
        assertEquals(2f, blocks[3].before)
    }

    @Test fun `the week is laid out by the same rule`() {
        val heights = listOf(24f, 12f, 13f)
        val before = listOf(0f, 0f, 16f)
        assertEquals(TextPrint.paginate(heights, before), PlanPrintout.paginate(heights, before))
        assertEquals(TextPrint.Look(10f, gray = true, indent = 24f), PlanPrintout.look(PlanPrintout.Style.NOTE))
    }

    @Test fun `a file name holds nothing a file system refuses`() {
        assertEquals("Neapolitan dough, 6 × 425 g.pdf", TextPrint.fileName("Neapolitan dough, 6 × 425 g"))
        assertEquals("ab.pdf", TextPrint.fileName("a/b"))
        assertEquals("Printout.pdf", TextPrint.fileName("  "))
    }
}
