package com.example.document

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Locale

/**
 * Lightweight pure-JVM PDF 1.4 stream builder used as a fallback ONLY when Android's native
 * Skia `PdfDocument` JNI is unavailable (for example, inside Robolectric JVM unit tests).
 */
internal class PureJvmPdfCanvas(
    private val pageWidthPt: Float,
    private val pageHeightPt: Float
) {
    private val commands = StringBuilder()
    private val images = mutableListOf<EmbeddedImage>()

    private data class EmbeddedImage(
        val name: String,
        val widthPx: Int,
        val heightPx: Int,
        val rgbHex: ByteArray
    )

    private fun flipY(y: Float): Float = pageHeightPt - y

    fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        val w = right - left
        val h = bottom - top
        val pdfY = flipY(bottom)
        val r = Color.red(paint.color) / 255f
        val g = Color.green(paint.color) / 255f
        val b = Color.blue(paint.color) / 255f

        commands.append("q\n")
        if (paint.style == Paint.Style.FILL) {
            commands.append(String.format(Locale.ENGLISH, "%.3f %.3f %.3f rg\n", r, g, b))
            commands.append(String.format(Locale.ENGLISH, "%.2f %.2f %.2f %.2f re f\n", left, pdfY, w, h))
        } else {
            commands.append(String.format(Locale.ENGLISH, "%.2f w\n", paint.strokeWidth))
            commands.append(String.format(Locale.ENGLISH, "%.3f %.3f %.3f RG\n", r, g, b))
            commands.append(String.format(Locale.ENGLISH, "%.2f %.2f %.2f %.2f re S\n", left, pdfY, w, h))
        }
        commands.append("Q\n")
    }

    fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {
        val r = Color.red(paint.color) / 255f
        val g = Color.green(paint.color) / 255f
        val b = Color.blue(paint.color) / 255f
        commands.append("q\n")
        commands.append(String.format(Locale.ENGLISH, "%.2f w\n", paint.strokeWidth))
        commands.append(String.format(Locale.ENGLISH, "%.3f %.3f %.3f RG\n", r, g, b))
        commands.append(
            String.format(
                Locale.ENGLISH,
                "%.2f %.2f m %.2f %.2f l S\n",
                startX, flipY(startY), stopX, flipY(stopY)
            )
        )
        commands.append("Q\n")
    }

    fun drawText(text: String, x: Float, baselineY: Float, paint: Paint) {
        if (text.isEmpty()) return
        val fontKey = if (paint.typeface?.isBold == true) "/F2" else "/F1"
        val r = Color.red(paint.color) / 255f
        val g = Color.green(paint.color) / 255f
        val b = Color.blue(paint.color) / 255f
        val escaped = text
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .replace("\r", "")
            .replace("\n", "")
        commands.append("BT\n")
        commands.append(String.format(Locale.ENGLISH, "%s %.2f Tf\n", fontKey, paint.textSize))
        commands.append(String.format(Locale.ENGLISH, "%.3f %.3f %.3f rg\n", r, g, b))
        commands.append(String.format(Locale.ENGLISH, "1 0 0 1 %.2f %.2f Tm\n", x, flipY(baselineY)))
        commands.append("($escaped) Tj\n")
        commands.append("ET\n")
    }

    fun drawBitmap(bmp: Bitmap, dst: RectF) {
        val scaledW = bmp.width.coerceAtMost(80)
        val scaledH = bmp.height.coerceAtMost(80)
        val scaled = if (bmp.width != scaledW || bmp.height != scaledH) {
            Bitmap.createScaledBitmap(bmp, scaledW, scaledH, true)
        } else {
            bmp
        }
        val rgb = ByteArray(scaled.width * scaled.height * 3)
        var idx = 0
        for (py in 0 until scaled.height) {
            for (px in 0 until scaled.width) {
                val pixel = scaled.getPixel(px, py)
                rgb[idx++] = Color.red(pixel).toByte()
                rgb[idx++] = Color.green(pixel).toByte()
                rgb[idx++] = Color.blue(pixel).toByte()
            }
        }
        val name = "/Im${images.size + 1}"
        images.add(EmbeddedImage(name, scaled.width, scaled.height, rgb))
        val w = dst.width()
        val h = dst.height()
        val pdfY = flipY(dst.bottom)
        commands.append("q\n")
        commands.append(String.format(Locale.ENGLISH, "%.2f 0 0 %.2f %.2f %.2f cm\n", w, h, dst.left, pdfY))
        commands.append("$name Do\n")
        commands.append("Q\n")
    }

    fun writeTo(out: OutputStream) {
        val objects = mutableListOf<ByteArray>()
        val imgObjIds = mutableListOf<Int>()
        // Object 1: Catalog, Object 2: Pages, Object 3: Page, Object 4: F1, Object 5: F2, Object 6: Contents
        val firstImgId = 7
        images.forEachIndexed { idx, _ -> imgObjIds.add(firstImgId + idx) }

        val xObjectDict = if (images.isEmpty()) "" else {
            "/XObject << " + images.mapIndexed { idx, im -> "${im.name} ${imgObjIds[idx]} 0 R" }.joinToString(" ") + " >>"
        }

        objects.add("<< /Type /Catalog /Pages 2 0 R >>".toByteArray(Charsets.US_ASCII))
        objects.add("<< /Type /Pages /Kids [3 0 R] /Count 1 >>".toByteArray(Charsets.US_ASCII))
        objects.add(
            String.format(
                Locale.ENGLISH,
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> %s >> /Contents 6 0 R >>",
                pageWidthPt, pageHeightPt, xObjectDict
            ).toByteArray(Charsets.US_ASCII)
        )
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman >>".toByteArray(Charsets.US_ASCII))
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Times-Bold >>".toByteArray(Charsets.US_ASCII))

        val contentBytes = commands.toString().toByteArray(Charsets.ISO_8859_1)
        val contentObj = ByteArrayOutputStream().apply {
            write("<< /Length ${contentBytes.size} >>\nstream\n".toByteArray(Charsets.US_ASCII))
            write(contentBytes)
            write("\nendstream".toByteArray(Charsets.US_ASCII))
        }.toByteArray()
        objects.add(contentObj)

        images.forEach { im ->
            val imgObj = ByteArrayOutputStream().apply {
                val hdr = "<< /Type /XObject /Subtype /Image /Width ${im.widthPx} /Height ${im.heightPx} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Length ${im.rgbHex.size} >>\nstream\n"
                write(hdr.toByteArray(Charsets.US_ASCII))
                write(im.rgbHex)
                write("\nendstream".toByteArray(Charsets.US_ASCII))
            }.toByteArray()
            objects.add(imgObj)
        }

        val pdf = ByteArrayOutputStream()
        pdf.write("%PDF-1.4\n".toByteArray(Charsets.US_ASCII))
        val offsets = mutableListOf<Int>()
        objects.forEachIndexed { idx, objBytes ->
            offsets.add(pdf.size())
            pdf.write("${idx + 1} 0 obj\n".toByteArray(Charsets.US_ASCII))
            pdf.write(objBytes)
            pdf.write("\nendobj\n".toByteArray(Charsets.US_ASCII))
        }
        val xrefOffset = pdf.size()
        pdf.write("xref\n0 ${objects.size + 1}\n".toByteArray(Charsets.US_ASCII))
        pdf.write("0000000000 65535 f \n".toByteArray(Charsets.US_ASCII))
        offsets.forEach { off ->
            pdf.write(String.format(Locale.ENGLISH, "%010d 00000 n \n", off).toByteArray(Charsets.US_ASCII))
        }
        pdf.write("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n".toByteArray(Charsets.US_ASCII))
        out.write(pdf.toByteArray())
    }
}
