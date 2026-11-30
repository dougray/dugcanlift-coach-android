package com.dugcanlift.coach.ui

import android.content.Context
import com.dugcanlift.coach.data.PlanPrintout

/**
 * A client's week on US Letter pages, through the system print dialog, which offers every printer
 * and "Save as PDF". The lines are [PlanPrintout]'s; the page is [TextPrintDocument]'s, the one
 * every Coach printout shares.
 *
 * Coach iOS writes the same PDF and opens the share sheet, whose Print and Save to Files are always
 * there. Android's share sheet has neither unless some app happens to claim a PDF, while its print
 * dialog always has both -- so this is the one place that reaches the same two outcomes on every
 * device. Nothing is recorded; a printout is not a send.
 */
object PlanPrintoutDocument {

    /** Opens the system print dialog on this week, named for the file "Save as PDF" writes. */
    fun print(context: Context, fileName: String, lines: List<PlanPrintout.Line>) =
        TextPrintDocument.print(context, fileName, PlanPrintout.blocks(lines))
}
