package com.dugcanlift.coach.data

/**
 * Text on US Letter pages, with no Android in it: what goes on which page. The week printout
 * ([PlanPrintout]) and every plain-text printout (a recipe, a dough) are laid out by this one
 * [paginate], so a long recipe runs onto page 2 by the rule a long week does.
 * [com.dugcanlift.coach.ui.TextPrintDocument] only measures each block and draws it.
 *
 * Printing is not a send: nothing is recorded.
 */
object TextPrint {

    /** US Letter, in points, which A4 printers also take without cropping a margin this wide. */
    const val PAGE_WIDTH = 612
    const val PAGE_HEIGHT = 792
    const val MARGIN = 54f

    /** How a block is set: a size in points, a weight, gray or black, and an indent. */
    enum class Weight { NORMAL, SEMIBOLD, BOLD }

    data class Look(val size: Float, val weight: Weight = Weight.NORMAL, val gray: Boolean = false, val indent: Float = 0f)

    /** One block on the page, with the space above it in points. */
    data class Block(val text: String, val look: Look, val before: Float = 0f)

    /** A plain text's first line. */
    val TITLE = Look(20f, Weight.BOLD)

    /** Every other line of a plain text. */
    val BODY = Look(11f)

    /**
     * A plain text as blocks: the first line is the title and each other line is one block, so a
     * page break never falls inside a line and never loses one. A blank line is not printed; it
     * becomes the space above the line after it.
     */
    fun blocks(text: String): List<Block> {
        val out = mutableListOf<Block>()
        var gap = false
        text.lines().forEachIndexed { index, line ->
            when {
                index == 0 -> out += Block(line, TITLE)
                line.isBlank() -> gap = true
                else -> {
                    out += Block(line, BODY, before = if (gap) 12f else if (out.size == 1) 6f else 2f)
                    gap = false
                }
            }
        }
        return out
    }

    /**
     * Which blocks go on which page: a block that does not fit below the last one starts a new
     * page, and the space above a block is dropped at the top of a page. A block taller than a
     * whole page still gets a page of its own rather than an empty one before it.
     *
     * @param heights each block's measured text height, without its space above.
     * @param before each block's space above it.
     * @return the indices of the blocks on each page, in order; one empty page when there are no
     *   blocks.
     */
    fun paginate(
        heights: List<Float>,
        before: List<Float>,
        pageHeight: Float = PAGE_HEIGHT.toFloat(),
        margin: Float = MARGIN
    ): List<List<Int>> {
        val pages = mutableListOf(mutableListOf<Int>())
        var y = margin
        heights.forEachIndexed { index, height ->
            val space = if (pages.last().isEmpty()) 0f else before.getOrElse(index) { 0f }
            if (pages.last().isNotEmpty() && y + space + height > pageHeight - margin) {
                pages += mutableListOf<Int>()
                y = margin
                pages.last() += index
                y += height
            } else {
                pages.last() += index
                y += space + height
            }
        }
        return pages
    }

    /** "Neapolitan dough, 6 × 425 g.pdf", with what a file name cannot hold taken out. */
    fun fileName(title: String): String {
        val safe = title.filterNot { it in "/\\:?*\"<>|" }.trim()
        return "${safe.ifEmpty { "Printout" }}.pdf"
    }
}
