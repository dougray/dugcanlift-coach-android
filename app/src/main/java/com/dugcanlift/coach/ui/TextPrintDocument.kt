package com.dugcanlift.coach.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.dugcanlift.coach.data.TextPrint
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Lays [TextPrint] blocks out on US Letter pages and hands them to the system print dialog, which
 * offers every printer and "Save as PDF". The week ([PlanPrintoutDocument]), a recipe and a dough
 * all print through here, paginated by [TextPrint.paginate].
 *
 * Android's share sheet has no Print or Save to Files unless some app happens to claim a PDF,
 * while its print dialog always has both -- so this is the one place that reaches the same two
 * outcomes on every device. Text only, black on white whatever the app's appearance: it is for
 * paper. Nothing is recorded; a printout is not a send.
 *
 * Measured with `StaticLayout` and drawn with `PdfDocument`, which Robolectric cannot run
 * natively: check a change here on a device. What goes on which page is pure, and pinned.
 */
object TextPrintDocument {

    private val semibold: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private fun paintFor(look: TextPrint.Look): TextPaint = TextPaint().apply {
        isAntiAlias = true
        textSize = look.size
        typeface = when (look.weight) {
            TextPrint.Weight.BOLD -> Typeface.DEFAULT_BOLD
            TextPrint.Weight.SEMIBOLD -> semibold
            TextPrint.Weight.NORMAL -> Typeface.DEFAULT
        }
        color = if (look.gray) Color.DKGRAY else Color.BLACK
    }

    /** Writes the pages to [out]; returns how many there were. */
    fun write(blocks: List<TextPrint.Block>, out: OutputStream): Int {
        val width = TextPrint.PAGE_WIDTH - TextPrint.MARGIN * 2
        val layouts = blocks.map { block ->
            val textWidth = (width - block.look.indent).toInt()
            StaticLayout.Builder.obtain(block.text, 0, block.text.length, paintFor(block.look), textWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
        }
        val pages = TextPrint.paginate(
            heights = layouts.map { it.height.toFloat() },
            before = blocks.map { it.before }
        )

        val document = PdfDocument()
        try {
            pages.forEachIndexed { number, indices ->
                val info = PdfDocument.PageInfo.Builder(
                    TextPrint.PAGE_WIDTH, TextPrint.PAGE_HEIGHT, number + 1
                ).create()
                val page = document.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                var y = TextPrint.MARGIN
                indices.forEachIndexed { position, index ->
                    if (position > 0) y += blocks[index].before
                    canvas.save()
                    canvas.translate(TextPrint.MARGIN + blocks[index].look.indent, y)
                    layouts[index].draw(canvas)
                    canvas.restore()
                    y += layouts[index].height
                }
                document.finishPage(page)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
        return pages.size
    }

    /**
     * A plain text -- a recipe's or a dough's, from the kit's `RecipeText` / `DoughFormula.text` --
     * through the print dialog: its first line the title, each other line its own block.
     */
    fun printText(context: Context, title: String, text: String) =
        print(context, TextPrint.fileName(title), TextPrint.blocks(text))

    /** Opens the system print dialog on [blocks], named for the file "Save as PDF" writes. */
    fun print(context: Context, fileName: String, blocks: List<TextPrint.Block>) {
        val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.NA_LETTER)
            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
            .build()
        manager.print(fileName.removeSuffix(".pdf"), Adapter(fileName, blocks), attributes)
    }

    private class Adapter(
        private val fileName: String,
        private val blocks: List<TextPrint.Block>
    ) : PrintDocumentAdapter() {

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            // The page is always US Letter, laid out once; a different paper
            // size is the print service's to scale to, as it would a PDF file.
            val info = PrintDocumentInfo.Builder(fileName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .build()
            callback.onLayoutFinished(info, oldAttributes != newAttributes)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            try {
                // Not closed here: the descriptor is the print framework's.
                FileOutputStream(destination.fileDescriptor).let { write(blocks, it); it.flush() }
                if (cancellationSignal?.isCanceled == true) callback.onWriteCancelled()
                else callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }
}
