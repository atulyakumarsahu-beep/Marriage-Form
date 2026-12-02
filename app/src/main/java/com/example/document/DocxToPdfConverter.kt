package com.example.document

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.MarriageRegistration
import com.example.domain.DeclarationFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.max
import kotlin.math.min

/**
 * Converts a completed `.docx` Marriage Certificate directly into a single-page A4 PDF
 * by parsing `word/document.xml`, `word/_rels/document.xml.rels`, and `word/media/` from the `.docx` archive.
 */
class DocxToPdfConverter(private val context: Context) {

    companion object {
        private const val NS_W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        private const val NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        private const val NS_WP = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
        private const val NS_A = "http://schemas.openxmlformats.org/drawingml/2006/main"
        private const val EMU_PER_POINT = 12700f
        private const val TWIPS_PER_POINT = 20f
    }

    private data class DocRun(
        val text: String,
        val fontSizePt: Float,
        val bold: Boolean,
        val underline: Boolean,
        val colorInt: Int,
        val highlightYellow: Boolean,
        val imageRelId: String? = null,
        val imageWidthPt: Float = 0f,
        val imageHeightPt: Float = 0f
    )

    private data class DocParagraph(
        val alignment: String, // left, center, right, both
        val spaceBeforePt: Float,
        val spaceAfterPt: Float,
        val lineMultiplier: Float,
        val runs: List<DocRun>
    )

    private data class DocTable(
        val colWidthsPt: List<Float>,
        val alignment: String,
        val hasInsideVBorder: Boolean,
        val hasBoxBorder: Boolean,
        val cellPadTopPt: Float,
        val cellPadBottomPt: Float,
        val cellPadLeftPt: Float,
        val cellPadRightPt: Float,
        val cells: List<List<DocParagraph>>
    )

    suspend fun convertDocxToPdf(
        docxFile: File,
        record: MarriageRegistration,
        duplicateSuffix: Boolean = record.isDuplicateCopy
    ): File = withContext(Dispatchers.IO) {
        val certDir = File(context.filesDir, "certificates").apply { mkdirs() }
        val baseReg = DeclarationFormatter.sanitizeFilenamePart(record.registrationNumber)
        val suffix = if (duplicateSuffix) "_Duplicate" else ""
        val pdfOut = File(certDir, "Marriage_Certificate_${baseReg}${suffix}.pdf")

        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(docxFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val docXml = entries["word/document.xml"]
            ?: throw IllegalStateException("Missing word/document.xml in ${docxFile.name}")
        val doc = parseXml(docXml)
        val imageMap = loadImageMap(entries)

        val body = doc.getElementsByTagNameNS(NS_W, "body").item(0) as Element
        val sectPr = findDirectChild(body, "sectPr")

        // Page dimensions in points (A4 default: 595 x 842)
        val pgSzEl = sectPr?.let { findDirectChild(it, "pgSz") }
        val pageWidthPt = attrInt(pgSzEl, "w", 11906) / TWIPS_PER_POINT
        val pageHeightPt = attrInt(pgSzEl, "h", 16838) / TWIPS_PER_POINT

        val pgMarEl = sectPr?.let { findDirectChild(it, "pgMar") }
        val marginTop = attrInt(pgMarEl, "top", 720) / TWIPS_PER_POINT
        val marginRight = attrInt(pgMarEl, "right", 720) / TWIPS_PER_POINT
        val marginBottom = attrInt(pgMarEl, "bottom", 720) / TWIPS_PER_POINT
        val marginLeft = attrInt(pgMarEl, "left", 720) / TWIPS_PER_POINT

        val hasDoublePageBorder = sectPr?.let { findDirectChild(it, "pgBorders") } != null

        val baseTypeface = loadSerifTypeface()
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(
            pageWidthPt.toInt(),
            pageHeightPt.toInt(),
            1
        ).create()

        var androidPage: PdfDocument.Page? = null
        var jvmCanvas: PureJvmPdfCanvas? = null

        val target: PdfDrawTarget = try {
            val page = pdfDocument.startPage(pageInfo)
            androidPage = page
            val c = page.canvas
            c.drawColor(Color.WHITE)
            AndroidCanvasTarget(c)
        } catch (_: Throwable) {
            // Native Skia PdfDocument is unavailable in Robolectric JVM; close safely and use pure JVM PDF fallback
            runCatching { pdfDocument.close() }
            val fallback = PureJvmPdfCanvas(pageWidthPt, pageHeightPt)
            jvmCanvas = fallback
            JvmCanvasTarget(fallback)
        }

        // Draw exact double-line certificate border if present in DOCX sectPr
        if (hasDoublePageBorder) {
            drawDoublePageBorder(target, pageWidthPt, pageHeightPt)
        }

        val contentLeft = marginLeft + 10f
        val contentRight = pageWidthPt - marginRight - 10f
        val contentWidth = contentRight - contentLeft
        var cursorY = marginTop + 8f
        val maxY = pageHeightPt - marginBottom - 6f

        val childNodes = body.childNodes
        for (i in 0 until childNodes.length) {
            val node = childNodes.item(i) as? Element ?: continue
            val local = node.localName ?: node.nodeName.substringAfter(':')
            if (cursorY >= maxY) break
            when (local) {
                "p" -> {
                    val p = parseParagraph(node)
                    cursorY = drawParagraph(
                        canvas = target,
                        paragraph = p,
                        left = contentLeft,
                        width = contentWidth,
                        startY = cursorY,
                        imageMap = imageMap,
                        regularTf = baseTypeface,
                        boldTf = boldTypeface
                    )
                }
                "tbl" -> {
                    val tbl = parseTable(node, contentWidth)
                    cursorY = drawTable(
                        canvas = target,
                        table = tbl,
                        contentLeft = contentLeft,
                        contentWidth = contentWidth,
                        startY = cursorY,
                        imageMap = imageMap,
                        regularTf = baseTypeface,
                        boldTf = boldTypeface
                    )
                }
            }
        }

        if (androidPage != null) {
            pdfDocument.finishPage(androidPage)
            pdfOut.outputStream().use { pdfDocument.writeTo(it) }
            pdfDocument.close()
        } else {
            pdfOut.outputStream().use { jvmCanvas!!.writeTo(it) }
        }

        pdfOut
    }

    private interface PdfDrawTarget {
        fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint)
        fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint)
        fun drawText(text: String, x: Float, baselineY: Float, paint: Paint)
        fun drawBitmap(bmp: Bitmap, dst: RectF)
    }

    private class AndroidCanvasTarget(private val canvas: Canvas) : PdfDrawTarget {
        override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) =
            canvas.drawRect(left, top, right, bottom, paint)
        override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) =
            canvas.drawLine(startX, startY, stopX, stopY, paint)
        override fun drawText(text: String, x: Float, baselineY: Float, paint: Paint) =
            canvas.drawText(text, x, baselineY, paint)
        override fun drawBitmap(bmp: Bitmap, dst: RectF) {
            val src = Rect(0, 0, bmp.width, bmp.height)
            canvas.drawBitmap(bmp, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }

    private class JvmCanvasTarget(private val jvm: PureJvmPdfCanvas) : PdfDrawTarget {
        override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) =
            jvm.drawRect(left, top, right, bottom, paint)
        override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) =
            jvm.drawLine(startX, startY, stopX, stopY, paint)
        override fun drawText(text: String, x: Float, baselineY: Float, paint: Paint) =
            jvm.drawText(text, x, baselineY, paint)
        override fun drawBitmap(bmp: Bitmap, dst: RectF) =
            jvm.drawBitmap(bmp, dst)
    }

    private fun loadSerifTypeface(): Typeface {
        return runCatching {
            ResourcesCompat.getFont(context, R.font.tinos) ?: Typeface.SERIF
        }.getOrElse { Typeface.SERIF }
    }

    private fun drawDoublePageBorder(canvas: PdfDrawTarget, widthPt: Float, heightPt: Float) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1A1A")
            style = Paint.Style.STROKE
        }
        val outerInset = 18f
        borderPaint.strokeWidth = 2.0f
        canvas.drawRect(outerInset, outerInset, widthPt - outerInset, heightPt - outerInset, borderPaint)

        val innerInset = 23f
        borderPaint.strokeWidth = 0.9f
        canvas.drawRect(innerInset, innerInset, widthPt - innerInset, heightPt - innerInset, borderPaint)
    }

    private fun loadImageMap(entries: Map<String, ByteArray>): Map<String, Bitmap> {
        val relsBytes = entries["word/_rels/document.xml.rels"] ?: return emptyMap()
        val relsDoc = parseXml(relsBytes)
        val rels = relsDoc.getElementsByTagName("Relationship")
        val result = mutableMapOf<String, Bitmap>()
        for (i in 0 until rels.length) {
            val rel = rels.item(i) as? Element ?: continue
            val type = rel.getAttribute("Type")
            if (type.endsWith("/image")) {
                val id = rel.getAttribute("Id")
                val target = rel.getAttribute("Target").removePrefix("/")
                val fullPath = if (target.startsWith("word/")) target else "word/$target"
                val imgBytes = entries[fullPath] ?: continue
                val bmp = BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size)
                if (bmp != null) {
                    result[id] = bmp
                }
            }
        }
        return result
    }

    private fun parseParagraph(pEl: Element): DocParagraph {
        val pPr = findDirectChild(pEl, "pPr")
        val jcEl = pPr?.let { findDirectChild(it, "jc") }
        val alignment = attrStr(jcEl, "val", "left")
        val spacingEl = pPr?.let { findDirectChild(it, "spacing") }
        val beforePt = attrInt(spacingEl, "before", 0) / TWIPS_PER_POINT
        val afterPt = attrInt(spacingEl, "after", 60) / TWIPS_PER_POINT
        val lineVal = attrInt(spacingEl, "line", 260)
        val lineMultiplier = max(1.0f, lineVal / 240f)

        val runs = mutableListOf<DocRun>()
        collectRunsRecursive(pEl, runs)
        return DocParagraph(
            alignment = alignment,
            spaceBeforePt = beforePt,
            spaceAfterPt = afterPt,
            lineMultiplier = lineMultiplier,
            runs = runs
        )
    }

    private fun collectRunsRecursive(parent: Element, out: MutableList<DocRun>) {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i) as? Element ?: continue
            val local = child.localName ?: child.nodeName.substringAfter(':')
            when (local) {
                "r" -> out.add(parseRun(child))
                "hyperlink", "sdtContent" -> collectRunsRecursive(child, out)
            }
        }
    }

    private fun parseRun(rEl: Element): DocRun {
        val rPr = findDirectChild(rEl, "rPr")
        val bold = rPr?.let { findDirectChild(it, "b") != null } ?: false
        val underline = rPr?.let { findDirectChild(it, "u") != null } ?: false
        val szHalfPt = rPr?.let { findDirectChild(it, "sz") }?.let { attrInt(it, "val", 22) } ?: 22
        val colorHex = rPr?.let { findDirectChild(it, "color") }?.let { attrStr(it, "val", "1A1A1A") } ?: "1A1A1A"
        val hlVal = rPr?.let { findDirectChild(it, "highlight") }?.let { attrStr(it, "val", "") } ?: ""
        val highlightYellow = hlVal.equals("yellow", ignoreCase = true)

        val colorInt = runCatching {
            val clean = colorHex.removePrefix("#")
            if (clean.equals("auto", true)) Color.parseColor("#1A1A1A") else Color.parseColor("#$clean")
        }.getOrElse { Color.parseColor("#1A1A1A") }

        // Check for embedded drawing image
        val drawing = findDirectChild(rEl, "drawing")
        if (drawing != null) {
            val inline = drawing.getElementsByTagNameNS(NS_WP, "inline").item(0) as? Element
                ?: drawing.getElementsByTagNameNS(NS_WP, "anchor").item(0) as? Element
            val extent = inline?.let { findDirectChild(it, "extent") }
            val cx = attrLong(extent, "cx", 762000L)
            val cy = attrLong(extent, "cy", 762000L)
            val blip = drawing.getElementsByTagNameNS(NS_A, "blip").item(0) as? Element
            val rId = blip?.getAttributeNS(NS_R, "embed")?.ifEmpty { blip.getAttribute("r:embed") }
            return DocRun(
                text = "",
                fontSizePt = szHalfPt / 2f,
                bold = bold,
                underline = underline,
                colorInt = colorInt,
                highlightYellow = false,
                imageRelId = rId,
                imageWidthPt = cx / EMU_PER_POINT,
                imageHeightPt = cy / EMU_PER_POINT
            )
        }

        val sb = StringBuilder()
        val children = rEl.childNodes
        for (i in 0 until children.length) {
            val c = children.item(i) as? Element ?: continue
            val local = c.localName ?: c.nodeName.substringAfter(':')
            when (local) {
                "t" -> sb.append(c.textContent ?: "")
                "tab" -> sb.append("    ")
                "br" -> sb.append("\n")
            }
        }
        return DocRun(
            text = sb.toString(),
            fontSizePt = szHalfPt / 2f,
            bold = bold,
            underline = underline,
            colorInt = colorInt,
            highlightYellow = highlightYellow
        )
    }

    private fun parseTable(tblEl: Element, fallbackWidthPt: Float): DocTable {
        val tblPr = findDirectChild(tblEl, "tblPr")
        val jcEl = tblPr?.let { findDirectChild(it, "jc") }
        val alignment = attrStr(jcEl, "val", "left")

        val bordersEl = tblPr?.let { findDirectChild(it, "tblBorders") }
        val insideV = bordersEl?.let { findDirectChild(it, "insideV") }
        val topB = bordersEl?.let { findDirectChild(it, "top") }
        val hasInsideV = insideV != null && attrStr(insideV, "val", "none") != "none"
        val hasBoxBorder = topB != null && attrStr(topB, "val", "none") != "none"

        val cellMarEl = tblPr?.let { findDirectChild(it, "tblCellMar") }
        val padTop = cellMarEl?.let { findDirectChild(it, "top") }?.let { attrInt(it, "w", 40) }?.div(TWIPS_PER_POINT) ?: 2f
        val padBottom = cellMarEl?.let { findDirectChild(it, "bottom") }?.let { attrInt(it, "w", 40) }?.div(TWIPS_PER_POINT) ?: 2f
        val padLeft = cellMarEl?.let { findDirectChild(it, "left") }?.let { attrInt(it, "w", 80) }?.div(TWIPS_PER_POINT) ?: 4f
        val padRight = cellMarEl?.let { findDirectChild(it, "right") }?.let { attrInt(it, "w", 80) }?.div(TWIPS_PER_POINT) ?: 4f

        val gridCols = mutableListOf<Float>()
        val tblGrid = findDirectChild(tblEl, "tblGrid")
        if (tblGrid != null) {
            val cols = tblGrid.childNodes
            for (i in 0 until cols.length) {
                val c = cols.item(i) as? Element ?: continue
                if ((c.localName ?: c.nodeName.substringAfter(':')) == "gridCol") {
                    gridCols.add(attrInt(c, "w", 5000) / TWIPS_PER_POINT)
                }
            }
        }

        val cells = mutableListOf<List<DocParagraph>>()
        val tr = findDirectChild(tblEl, "tr")
        if (tr != null) {
            val trChildren = tr.childNodes
            for (i in 0 until trChildren.length) {
                val tc = trChildren.item(i) as? Element ?: continue
                if ((tc.localName ?: tc.nodeName.substringAfter(':')) == "tc") {
                    val ps = mutableListOf<DocParagraph>()
                    val tcChildren = tc.childNodes
                    for (j in 0 until tcChildren.length) {
                        val p = tcChildren.item(j) as? Element ?: continue
                        if ((p.localName ?: p.nodeName.substringAfter(':')) == "p") {
                            ps.add(parseParagraph(p))
                        }
                    }
                    cells.add(ps)
                }
            }
        }

        val rawSum = gridCols.sum()
        val normalizedCols = if (gridCols.isEmpty() && cells.isNotEmpty()) {
            List(cells.size) { fallbackWidthPt / cells.size }
        } else if (rawSum > fallbackWidthPt) {
            val scale = fallbackWidthPt / rawSum
            gridCols.map { it * scale }
        } else {
            gridCols
        }

        return DocTable(
            colWidthsPt = normalizedCols,
            alignment = alignment,
            hasInsideVBorder = hasInsideV,
            hasBoxBorder = hasBoxBorder,
            cellPadTopPt = padTop,
            cellPadBottomPt = padBottom,
            cellPadLeftPt = padLeft,
            cellPadRightPt = padRight,
            cells = cells
        )
    }

    private fun drawTable(
        canvas: PdfDrawTarget,
        table: DocTable,
        contentLeft: Float,
        contentWidth: Float,
        startY: Float,
        imageMap: Map<String, Bitmap>,
        regularTf: Typeface,
        boldTf: Typeface
    ): Float {
        if (table.cells.isEmpty() || table.colWidthsPt.isEmpty()) return startY

        val totalWidth = table.colWidthsPt.sum()
        val tableLeft = when (table.alignment) {
            "center" -> contentLeft + max(0f, (contentWidth - totalWidth) / 2f)
            "right" -> contentLeft + max(0f, contentWidth - totalWidth)
            else -> contentLeft
        }

        // Measure each column height first using dry-run
        val colHeights = mutableListOf<Float>()
        var colX = tableLeft
        table.cells.forEachIndexed { idx, cellParas ->
            val colW = table.colWidthsPt.getOrElse(idx) { totalWidth / table.cells.size }
            val innerLeft = colX + table.cellPadLeftPt
            val innerWidth = max(10f, colW - table.cellPadLeftPt - table.cellPadRightPt)
            var y = startY + table.cellPadTopPt
            for (p in cellParas) {
                y = drawParagraph(
                    canvas = null,
                    paragraph = p,
                    left = innerLeft,
                    width = innerWidth,
                    startY = y,
                    imageMap = imageMap,
                    regularTf = regularTf,
                    boldTf = boldTf
                )
            }
            colHeights.add(y - startY + table.cellPadBottomPt)
            colX += colW
        }

        val rowHeight = colHeights.maxOrNull() ?: 0f

        // Render actual cells
        colX = tableLeft
        table.cells.forEachIndexed { idx, cellParas ->
            val colW = table.colWidthsPt.getOrElse(idx) { totalWidth / table.cells.size }
            val innerLeft = colX + table.cellPadLeftPt
            val innerWidth = max(10f, colW - table.cellPadLeftPt - table.cellPadRightPt)
            var y = startY + table.cellPadTopPt
            for (p in cellParas) {
                y = drawParagraph(
                    canvas = canvas,
                    paragraph = p,
                    left = innerLeft,
                    width = innerWidth,
                    startY = y,
                    imageMap = imageMap,
                    regularTf = regularTf,
                    boldTf = boldTf
                )
            }
            colX += colW
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1A1A")
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }

        if (table.hasInsideVBorder && table.colWidthsPt.size >= 2) {
            var dividerX = tableLeft
            for (i in 0 until table.colWidthsPt.size - 1) {
                dividerX += table.colWidthsPt[i]
                canvas.drawLine(dividerX, startY, dividerX, startY + rowHeight, linePaint)
            }
        }

        if (table.hasBoxBorder) {
            canvas.drawRect(tableLeft, startY, tableLeft + totalWidth, startY + rowHeight, linePaint)
        }

        return startY + rowHeight
    }

    private data class WordPiece(
        val word: String,
        val run: DocRun,
        val width: Float,
        val paint: Paint
    )

    private fun drawParagraph(
        canvas: PdfDrawTarget?,
        paragraph: DocParagraph,
        left: Float,
        width: Float,
        startY: Float,
        imageMap: Map<String, Bitmap>,
        regularTf: Typeface,
        boldTf: Typeface
    ): Float {
        var y = startY + paragraph.spaceBeforePt

        // Handle image-only or image-containing paragraph
        val imageRun = paragraph.runs.firstOrNull { it.imageRelId != null }
        if (imageRun != null) {
            val bmp = imageMap[imageRun.imageRelId]
            val drawW = imageRun.imageWidthPt
            val drawH = imageRun.imageHeightPt
            val imgLeft = when (paragraph.alignment) {
                "center" -> left + max(0f, (width - drawW) / 2f)
                "right" -> left + max(0f, width - drawW)
                else -> left
            }
            if (canvas != null && bmp != null) {
                val dstRect = RectF(imgLeft, y, imgLeft + drawW, y + drawH)
                canvas.drawBitmap(bmp, dstRect)
            }
            return y + drawH + paragraph.spaceAfterPt
        }

        if (paragraph.runs.isEmpty() || paragraph.runs.all { it.text.isEmpty() }) {
            return y + 6f + paragraph.spaceAfterPt
        }

        // Tokenize runs into words/spaces for wrapping
        val tokens = mutableListOf<WordPiece>()
        for (run in paragraph.runs) {
            if (run.text.isEmpty()) continue
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = if (run.bold) boldTf else regularTf
                textSize = run.fontSizePt
                color = run.colorInt
                isUnderlineText = run.underline
            }
            val splitParts = splitKeepingSpaces(run.text)
            for (part in splitParts) {
                tokens.add(WordPiece(part, run, paint.measureText(part), paint))
            }
        }

        val lines = mutableListOf<List<WordPiece>>()
        var currentLine = mutableListOf<WordPiece>()
        var currentLineWidth = 0f

        for (piece in tokens) {
            if (piece.word == "\n") {
                lines.add(currentLine)
                currentLine = mutableListOf()
                currentLineWidth = 0f
                continue
            }
            val isWhitespace = piece.word.isBlank()
            if (currentLine.isEmpty() && isWhitespace) continue
            if (!isWhitespace && currentLineWidth + piece.width > width && currentLine.isNotEmpty()) {
                // trim trailing spaces
                while (currentLine.isNotEmpty() && currentLine.last().word.isBlank()) {
                    currentLine.removeAt(currentLine.lastIndex)
                }
                lines.add(currentLine)
                currentLine = mutableListOf(piece)
                currentLineWidth = piece.width
            } else {
                currentLine.add(piece)
                currentLineWidth += piece.width
            }
        }
        if (currentLine.isNotEmpty()) {
            while (currentLine.isNotEmpty() && currentLine.last().word.isBlank()) {
                currentLine.removeAt(currentLine.lastIndex)
            }
            if (currentLine.isNotEmpty()) lines.add(currentLine)
        }

        val hlPaint = Paint().apply {
            color = Color.parseColor("#FFF59D")
            style = Paint.Style.FILL
        }

        lines.forEachIndexed { lineIdx, line ->
            val maxFontPt = line.maxOfOrNull { it.run.fontSizePt } ?: 11f
            val lineHeight = maxFontPt * paragraph.lineMultiplier * 1.12f
            val baselineOffset = maxFontPt * 0.92f
            val lineTextWidth = line.sumOf { it.width.toDouble() }.toFloat()

            val isLastLine = lineIdx == lines.lastIndex
            val spaceIndices = line.indices.filter { line[it].word.isBlank() }
            val extraPerSpace = if (paragraph.alignment == "both" && !isLastLine && spaceIndices.isNotEmpty()) {
                max(0f, (width - lineTextWidth) / spaceIndices.size)
            } else {
                0f
            }

            var x = when (paragraph.alignment) {
                "center" -> left + max(0f, (width - lineTextWidth) / 2f)
                "right" -> left + max(0f, width - lineTextWidth)
                else -> left
            }

            for (piece in line) {
                if (canvas != null) {
                    if (piece.run.highlightYellow && piece.word.isNotBlank()) {
                        canvas.drawRect(
                            x,
                            y + baselineOffset - maxFontPt * 0.85f,
                            x + piece.width,
                            y + baselineOffset + maxFontPt * 0.2f,
                            hlPaint
                        )
                    }
                    canvas.drawText(piece.word, x, y + baselineOffset, piece.paint)
                }
                x += piece.width + if (piece.word.isBlank()) extraPerSpace else 0f
            }
            y += lineHeight
        }

        return y + paragraph.spaceAfterPt
    }

    private fun splitKeepingSpaces(text: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inSpace: Boolean? = null
        for (ch in text) {
            if (ch == '\n') {
                if (sb.isNotEmpty()) {
                    result.add(sb.toString())
                    sb.clear()
                }
                result.add("\n")
                inSpace = null
                continue
            }
            val isSp = ch == ' ' || ch == '\t'
            if (inSpace == null || inSpace == isSp) {
                sb.append(ch)
                inSpace = isSp
            } else {
                result.add(sb.toString())
                sb.clear()
                sb.append(ch)
                inSpace = isSp
            }
        }
        if (sb.isNotEmpty()) result.add(sb.toString())
        return result
    }

    private fun findDirectChild(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i) as? Element ?: continue
            val name = child.localName ?: child.nodeName.substringAfter(':')
            if (name == localName) return child
        }
        return null
    }

    private fun attrStr(el: Element?, attrName: String, defaultVal: String): String {
        if (el == null) return defaultVal
        val v = el.getAttributeNS(NS_W, attrName).ifEmpty { el.getAttribute("w:$attrName") }
        return v.ifEmpty { el.getAttribute(attrName) }.ifEmpty { defaultVal }
    }

    private fun attrInt(el: Element?, attrName: String, defaultVal: Int): Int {
        return attrStr(el, attrName, "").toIntOrNull() ?: defaultVal
    }

    private fun attrLong(el: Element?, attrName: String, defaultVal: Long): Long {
        if (el == null) return defaultVal
        val v = el.getAttribute(attrName).ifEmpty { el.getAttributeNS(NS_W, attrName) }
        return v.toLongOrNull() ?: defaultVal
    }

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }
}
