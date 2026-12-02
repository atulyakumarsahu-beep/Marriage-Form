package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.BackupManager
import com.example.data.MarriageRegistration
import com.example.document.DocxCertificateGenerator
import com.example.document.DocxToPdfConverter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MarriageCertificateEngineTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var docxGenerator: DocxCertificateGenerator
    private lateinit var pdfConverter: DocxToPdfConverter

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        docxGenerator = DocxCertificateGenerator(context)
        pdfConverter = DocxToPdfConverter(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun readDocxDocumentXml(docxFile: File): Pair<String, ByteArray?> {
        var xmlText = ""
        var photoBytes: ByteArray? = null
        ZipInputStream(docxFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "word/document.xml" -> xmlText = zis.readBytes().toString(Charsets.UTF_8)
                    "word/media/photo_placeholder.png" -> photoBytes = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return xmlText to photoBytes
    }

    private fun createTestPassportPhoto(): File {
        val file = File(context.cacheDir, "test_passport_photo.png")
        val bmp = Bitmap.createBitmap(350, 450, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(25, 95, 165))
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        return file
    }

    @Test
    fun `sample 95_2026 generates valid single-page docx and pdf preserving template structure`() = runTest {
        val photoFile = createTestPassportPhoto()
        val sample = MarriageRegistration.sampleRecord95().copy(photoPath = photoFile.absolutePath)

        val docxFile = docxGenerator.generateDocx(sample)
        assertTrue(docxFile.exists())
        assertEquals("Marriage_Certificate_95_2026.docx", docxFile.name)

        val (xml, embeddedPhoto) = readDocxDocumentXml(docxFile)
        assertTrue(xml.contains("PANCHAYAT SAMITI OFFICE, DUNGURIPALI"))
        assertTrue(xml.contains("REGISTRATION UNDER HINDU MARRIAGE ACT-1955"))
        assertTrue(xml.contains("Dist: SUBARNAPUR, State: ODISHA"))
        assertTrue(xml.contains("CERTIFICATE OF MARRIAGE"))
        assertTrue(xml.contains("95/2026"))
        assertTrue(xml.contains("01.09.2026"))
        assertTrue(xml.contains("06th July 2026"))
        assertTrue(xml.contains("SRI BIKASH PRUSTI"))
        assertTrue(xml.contains("Aged on Date of Marriage - 32 yrs (02.04.1994)"))
        assertTrue(xml.contains("Aged on Date of Marriage - 19 yrs (05.02.2007)"))
        assertTrue(xml.contains("SMT. PUJA SAHU"))
        assertTrue(xml.contains("Registrar of Hindu Marriages"))
        assertTrue(xml.contains("Orissa Hindu Marriage registration Rules 1960&amp;"))
        assertTrue(embeddedPhoto != null && embeddedPhoto.isNotEmpty())

        val pdfFile = pdfConverter.convertDocxToPdf(docxFile, sample)
        assertTrue(pdfFile.exists())
        assertTrue(pdfFile.length() > 1000L)
        assertEquals("Marriage_Certificate_95_2026.pdf", pdfFile.name)
        val pdfText = pdfFile.readBytes().toString(Charsets.ISO_8859_1)
        assertTrue(pdfText.startsWith("%PDF-"))
        assertTrue(pdfText.contains("/Count 1") || pdfText.contains("/Type /Page"))
    }

    @Test
    fun `second distinct registration updates highlighted slots and preserves fixed bride block text`() = runTest {
        val photoFile = createTestPassportPhoto()
        val sample95 = MarriageRegistration.sampleRecord95()
        val baselineDocx = docxGenerator.generateDocx(sample95)
        val (_, baselinePhotoBytes) = readDocxDocumentXml(baselineDocx)

        val secondRecord = MarriageRegistration(
            registrationNumber = "142/2026",
            registrationDateIso = "2026-10-15",
            marriageDateIso = "2026-08-21",
            groomName = "SRI SUBHAM MEHER",
            groomDobIso = "1996-03-10",
            groomAgeOnMarriage = 30,
            groomFatherName = "Kishore Meher",
            groomVillage = "Rampur",
            groomPostOffice = "Rampur",
            groomPoliceStation = "Dunguripali",
            groomDistrict = "Subarnapur",
            brideDeclarationName = "ANANYA DASH",
            brideDobIso = "2001-06-14",
            brideAgeOnMarriage = 25,
            brideFatherName = "Prakash Dash",
            brideDistrict = "Balangir",
            photoPath = photoFile.absolutePath
        )

        val secondDocx = docxGenerator.generateDocx(secondRecord)
        assertEquals("Marriage_Certificate_142_2026.docx", secondDocx.name)

        val (xml, replacedPhotoBytes) = readDocxDocumentXml(secondDocx)

        // Editable fields updated in all places
        assertTrue(xml.contains("142/2026"))
        assertTrue(xml.contains("15.10.2026"))
        assertTrue(xml.contains("21st August 2026"))
        assertTrue(xml.contains("SRI SUBHAM MEHER"))
        assertTrue(xml.contains("SUBHAM MEHER"))
        assertTrue(xml.contains("Aged on Date of Marriage - 30 yrs (10.03.1996)"))
        assertTrue(xml.contains("Kishore Meher"))
        assertTrue(xml.contains("Aged on Date of Marriage - 25 yrs (14.06.2001)"))
        assertTrue(xml.contains("Prakash Dash"))
        assertTrue(xml.contains("Balangir"))
        assertTrue(xml.contains("ANANYA DASH"))

        // Non-highlighted fixed Bride block text preserved untouched
        assertTrue(xml.contains("SMT. PUJA SAHU"))
        assertTrue(xml.contains(">Dunguripali<"))

        // Photo bytes replaced placeholder
        assertTrue(replacedPhotoBytes != null && replacedPhotoBytes.isNotEmpty())
        assertNotEquals(baselinePhotoBytes?.toList(), replacedPhotoBytes?.toList())

        val secondPdf = pdfConverter.convertDocxToPdf(secondDocx, secondRecord)
        assertTrue(secondPdf.exists())
        assertTrue(secondPdf.length() > 1000L)
    }

    @Test
    fun `room dao search and zip backup restore work end to end`() = runTest {
        val dao = db.marriageRegistrationDao()
        val photo = createTestPassportPhoto()
        val rec1 = MarriageRegistration.sampleRecord95().copy(photoPath = photo.absolutePath)
        val rec2 = rec1.copy(
            registrationNumber = "208/2026",
            groomName = "SRI RAJESH PATEL",
            brideDeclarationName = "MADHURI NAIK"
        )
        dao.insert(rec1)
        dao.insert(rec2)

        assertEquals(2, dao.getTotalCountSync())
        val searchByReg = dao.searchRegistrations("208").first()
        assertEquals(1, searchByReg.size)
        assertEquals("SRI RAJESH PATEL", searchByReg.first().groomName)

        val backupManager = BackupManager(context, dao)
        val baos = ByteArrayOutputStream()
        val exportSummary = backupManager.exportBackupToStream(baos)
        assertEquals(2, exportSummary.recordCount)
        assertEquals(1, exportSummary.photoCount)

        dao.deleteAll()
        assertEquals(0, dao.getTotalCountSync())

        val restoreSummary = backupManager.restoreBackupFromStream(
            ByteArrayInputStream(baos.toByteArray()),
            replaceExisting = true
        )
        assertEquals(2, restoreSummary.recordCount)
        assertEquals(2, dao.getTotalCountSync())
        val restoredAll = dao.getAllRegistrationsSync()
        assertTrue(restoredAll.all { !it.photoPath.isNullOrBlank() && File(it.photoPath).exists() })
    }
}
