package com.example.document

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.MarriageRegistration
import com.example.domain.DeclarationFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

class DocxCertificateGenerator(private val context: Context) {

    companion object {
        private const val NS_W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        private const val NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        private const val NS_A = "http://schemas.openxmlformats.org/drawingml/2006/main"
    }

    suspend fun generateDocx(
        record: MarriageRegistration,
        customTemplatePath: String? = null,
        clearYellowHighlight: Boolean = true,
        duplicateSuffix: Boolean = record.isDuplicateCopy
    ): File = withContext(Dispatchers.IO) {
        val certDir = File(context.filesDir, "certificates").apply { mkdirs() }
        val baseReg = DeclarationFormatter.sanitizeFilenamePart(record.registrationNumber)
        val suffix = if (duplicateSuffix) "_Duplicate" else ""
        val outFile = File(certDir, "Marriage_Certificate_${baseReg}${suffix}.docx")

        val templateBytes = openTemplateStream(customTemplatePath).use { it.readBytes() }
        val entries = linkedMapOf<String, ByteArray>()

        ZipInputStream(ByteArrayInputStream(templateBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val docXmlBytes = entries["word/document.xml"]
            ?: throw IllegalStateException("Invalid DOCX template: word/document.xml not found.")

        val doc = parseXml(docXmlBytes)
        val slotValues = buildSlotValues(record)

        // 1) Update bookmarked yellow-highlighted runs (exact template slots)
        val updatedByBookmark = updateBookmarkedRuns(doc, slotValues, clearYellowHighlight)

        // 2) Fallback for externally imported 95.docx without our bookmarks:
        //    locate yellow-highlighted runs in document order and replace them contextually
        if (updatedByBookmark == 0) {
            updateYellowHighlightedRunsFallback(doc, record, clearYellowHighlight)
        }

        entries["word/document.xml"] = serializeXml(doc)

        // 3) Replace passport photo placeholder image if record has a cropped photo
        val photoFile = record.photoPath?.let(::File)?.takeIf { it.exists() && it.isFile }
        if (photoFile != null) {
            val photoMediaPath = resolvePhotoMediaPath(doc, entries["word/_rels/document.xml.rels"])
            if (photoMediaPath != null) {
                entries[photoMediaPath] = convertPhotoForEntry(photoFile, photoMediaPath)
            }
        }

        ZipOutputStream(outFile.outputStream().buffered()).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }

        outFile
    }

    private fun openTemplateStream(customTemplatePath: String?): InputStream {
        if (!customTemplatePath.isNullOrBlank()) {
            val file = File(customTemplatePath)
            if (file.exists() && file.isFile) {
                return file.inputStream()
            }
        }
        return context.assets.open("95.docx")
    }

    private fun buildSlotValues(record: MarriageRegistration): Map<String, String> {
        val regNo = record.registrationNumber.trim()
        val regDate = record.registrationDateDot()
        val marriageOrdinal = record.marriageDateOrdinal()
        val declGroom = DeclarationFormatter.sanitizeGroomNameForDeclaration(record.groomName)
        val declBride = DeclarationFormatter.sanitizeBrideNameForDeclaration(record.brideDeclarationName)

        return mapOf(
            "reg_no_top" to regNo,
            "reg_date_top" to regDate,
            "groom_name" to record.groomName.trim(),
            "groom_father" to record.groomFatherName.trim(),
            "groom_age_dob" to record.groomAgeDisplay(),
            "groom_village" to record.groomVillage.trim(),
            "groom_po" to record.groomPostOffice.trim(),
            "groom_ps" to record.groomPoliceStation.trim(),
            "groom_district" to record.groomDistrict.trim(),
            "bride_father" to record.brideFatherName.trim(),
            "bride_age_dob" to record.brideAgeDisplay(),
            "bride_district" to record.brideDistrict.trim(),
            "marriage_date_center" to marriageOrdinal,
            "decl_groom_name" to declGroom,
            "decl_bride_name" to declBride,
            "decl_marriage_date" to marriageOrdinal,
            "decl_reg_no" to regNo,
            "decl_reg_date" to regDate
        )
    }

    private fun updateBookmarkedRuns(
        doc: Document,
        slotValues: Map<String, String>,
        clearYellowHighlight: Boolean
    ): Int {
        var count = 0
        val starts = doc.getElementsByTagNameNS(NS_W, "bookmarkStart")
        val bookmarkNodes = mutableListOf<Element>()
        for (i in 0 until starts.length) {
            val el = starts.item(i) as? Element ?: continue
            val name = el.getAttributeNS(NS_W, "name").ifEmpty { el.getAttribute("w:name") }
            if (slotValues.containsKey(name)) {
                bookmarkNodes.add(el)
            }
        }

        for (startEl in bookmarkNodes) {
            val bmName = startEl.getAttributeNS(NS_W, "name").ifEmpty { startEl.getAttribute("w:name") }
            val bmId = startEl.getAttributeNS(NS_W, "id").ifEmpty { startEl.getAttribute("w:id") }
            val replacement = slotValues[bmName] ?: continue

            val runsBetween = mutableListOf<Element>()
            var cursor: Node? = startEl.nextSibling
            while (cursor != null) {
                if (cursor is Element) {
                    val local = cursor.localName ?: cursor.nodeName.substringAfter(':')
                    if (local == "bookmarkEnd") {
                        val endId = cursor.getAttributeNS(NS_W, "id").ifEmpty { cursor.getAttribute("w:id") }
                        if (endId == bmId) break
                    }
                    if (local == "r") {
                        runsBetween.add(cursor)
                    }
                }
                cursor = cursor.nextSibling
            }

            if (runsBetween.isNotEmpty()) {
                val firstRun = runsBetween.first()
                setRunText(doc, firstRun, replacement, clearYellowHighlight)
                for (i in 1 until runsBetween.size) {
                    runsBetween[i].parentNode?.removeChild(runsBetween[i])
                }
                count++
            }
        }
        return count
    }

    /**
     * Supports external user-imported Word templates where editable placeholders are marked solely
     * with `<w:highlight w:val="yellow"/>` without custom bookmarks.
     */
    private fun updateYellowHighlightedRunsFallback(
        doc: Document,
        record: MarriageRegistration,
        clearYellowHighlight: Boolean
    ) {
        val runs = doc.getElementsByTagNameNS(NS_W, "r")
        val highlightedGroups = mutableListOf<MutableList<Element>>()

        var currentGroup: MutableList<Element>? = null
        var lastParent: Node? = null

        for (i in 0 until runs.length) {
            val run = runs.item(i) as? Element ?: continue
            if (isYellowHighlightedRun(run)) {
                if (currentGroup != null && lastParent == run.parentNode && areAdjacentRuns(currentGroup.last(), run)) {
                    currentGroup.add(run)
                } else {
                    currentGroup = mutableListOf(run)
                    highlightedGroups.add(currentGroup)
                }
                lastParent = run.parentNode
            } else {
                currentGroup = null
            }
        }

        val orderedValues = listOf(
            record.registrationNumber.trim(),
            record.registrationDateDot(),
            record.groomName.trim(),
            record.groomFatherName.trim(),
            record.groomAgeDisplay(),
            record.groomVillage.trim(),
            record.groomPostOffice.trim(),
            record.groomPoliceStation.trim(),
            record.groomDistrict.trim(),
            record.brideFatherName.trim(),
            record.brideAgeDisplay(),
            record.brideDistrict.trim(),
            record.marriageDateOrdinal(),
            DeclarationFormatter.sanitizeGroomNameForDeclaration(record.groomName),
            DeclarationFormatter.sanitizeBrideNameForDeclaration(record.brideDeclarationName),
            record.marriageDateOrdinal(),
            record.registrationNumber.trim(),
            record.registrationDateDot()
        )

        highlightedGroups.forEachIndexed { idx, group ->
            if (idx < orderedValues.size) {
                setRunText(doc, group.first(), orderedValues[idx], clearYellowHighlight)
                for (j in 1 until group.size) {
                    group[j].parentNode?.removeChild(group[j])
                }
            }
        }
    }

    private fun isYellowHighlightedRun(run: Element): Boolean {
        val highlights = run.getElementsByTagNameNS(NS_W, "highlight")
        for (i in 0 until highlights.length) {
            val hl = highlights.item(i) as? Element ?: continue
            val valAttr = hl.getAttributeNS(NS_W, "val").ifEmpty { hl.getAttribute("w:val") }
            if (valAttr.equals("yellow", ignoreCase = true)) return true
        }
        return false
    }

    private fun areAdjacentRuns(a: Element, b: Element): Boolean {
        var next = a.nextSibling
        while (next != null) {
            if (next === b) return true
            if (next.nodeType == Node.ELEMENT_NODE) return false
            next = next.nextSibling
        }
        return false
    }

    private fun setRunText(
        doc: Document,
        run: Element,
        newText: String,
        clearYellowHighlight: Boolean
    ) {
        if (clearYellowHighlight) {
            val highlights = run.getElementsByTagNameNS(NS_W, "highlight")
            val toRemove = mutableListOf<Node>()
            for (i in 0 until highlights.length) {
                toRemove.add(highlights.item(i))
            }
            toRemove.forEach { it.parentNode?.removeChild(it) }
        }

        val textNodes = run.getElementsByTagNameNS(NS_W, "t")
        if (textNodes.length > 0) {
            val firstT = textNodes.item(0) as Element
            firstT.setAttribute("xml:space", "preserve")
            firstT.textContent = newText
            for (i in textNodes.length - 1 downTo 1) {
                val extra = textNodes.item(i)
                extra.parentNode?.removeChild(extra)
            }
        } else {
            val t = doc.createElementNS(NS_W, "w:t")
            t.setAttribute("xml:space", "preserve")
            t.textContent = newText
            run.appendChild(t)
        }
    }

    private fun resolvePhotoMediaPath(doc: Document, relsBytes: ByteArray?): String? {
        if (relsBytes == null) return null
        val relsDoc = parseXml(relsBytes)
        val relElements = relsDoc.getElementsByTagName("Relationship")
        val imageTargets = linkedMapOf<String, String>()
        for (i in 0 until relElements.length) {
            val rel = relElements.item(i) as? Element ?: continue
            val type = rel.getAttribute("Type")
            if (type.endsWith("/image")) {
                val id = rel.getAttribute("Id")
                val target = rel.getAttribute("Target").removePrefix("/")
                val fullPath = if (target.startsWith("word/")) target else "word/$target"
                imageTargets[id] = fullPath
            }
        }

        // Prefer explicit rIdPhoto if present
        imageTargets["rIdPhoto"]?.let { return it }

        // Otherwise pick the 2nd embedded blip in document.xml (1st = emblem, 2nd = photo box)
        val blips = doc.getElementsByTagNameNS(NS_A, "blip")
        val orderedRIds = mutableListOf<String>()
        for (i in 0 until blips.length) {
            val blip = blips.item(i) as? Element ?: continue
            val rId = blip.getAttributeNS(NS_R, "embed").ifEmpty { blip.getAttribute("r:embed") }
            if (rId.isNotBlank() && imageTargets.containsKey(rId)) {
                orderedRIds.add(rId)
            }
        }
        return when {
            orderedRIds.size >= 2 -> imageTargets[orderedRIds[1]]
            orderedRIds.size == 1 -> imageTargets[orderedRIds[0]]
            else -> imageTargets.values.lastOrNull()
        }
    }

    private fun convertPhotoForEntry(photoFile: File, targetEntryPath: String): ByteArray {
        val rawBitmap = BitmapFactory.decodeFile(photoFile.absolutePath)
            ?: return photoFile.readBytes()
        val format = if (targetEntryPath.endsWith(".jpg", true) ||
            targetEntryPath.endsWith(".jpeg", true)
        ) {
            Bitmap.CompressFormat.JPEG
        } else {
            Bitmap.CompressFormat.PNG
        }
        val baos = ByteArrayOutputStream()
        rawBitmap.compress(format, 95, baos)
        return baos.toByteArray()
    }

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun serializeXml(doc: Document): ByteArray {
        val transformer = TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            setOutputProperty(OutputKeys.STANDALONE, "yes")
        }
        val baos = ByteArrayOutputStream()
        transformer.transform(DOMSource(doc), StreamResult(baos))
        return baos.toByteArray()
    }
}
