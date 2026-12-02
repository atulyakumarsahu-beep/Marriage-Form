package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val recordCount: Int,
    val photoCount: Int,
    val fileSizeBytes: Long = 0L
)

class BackupManager(
    private val context: Context,
    private val dao: MarriageRegistrationDao
) {

    suspend fun exportBackupToStream(outputStream: OutputStream): BackupSummary =
        withContext(Dispatchers.IO) {
            val records = dao.getAllRegistrationsSync()
            val jsonArray = JSONArray()
            var photoCount = 0
            val writtenPhotoEntries = mutableSetOf<String>()

            ZipOutputStream(outputStream.buffered()).use { zos ->
                records.forEach { rec ->
                    val photoEntryName = rec.photoPath?.let { path ->
                        val file = File(path)
                        if (file.exists() && file.isFile) {
                            val entryName = "photos/${file.name}"
                            if (writtenPhotoEntries.add(entryName)) {
                                zos.putNextEntry(ZipEntry(entryName))
                                file.inputStream().use { it.copyTo(zos) }
                                zos.closeEntry()
                                photoCount++
                            }
                            entryName
                        } else null
                    }

                    val obj = JSONObject().apply {
                        put("registrationNumber", rec.registrationNumber)
                        put("registrationDateIso", rec.registrationDateIso)
                        put("marriageDateIso", rec.marriageDateIso)
                        put("groomName", rec.groomName)
                        put("groomDobIso", rec.groomDobIso)
                        put("groomAgeOnMarriage", rec.groomAgeOnMarriage)
                        put("groomFatherName", rec.groomFatherName)
                        put("groomVillage", rec.groomVillage)
                        put("groomPostOffice", rec.groomPostOffice)
                        put("groomPoliceStation", rec.groomPoliceStation)
                        put("groomDistrict", rec.groomDistrict)
                        put("brideDeclarationName", rec.brideDeclarationName)
                        put("brideDobIso", rec.brideDobIso)
                        put("brideAgeOnMarriage", rec.brideAgeOnMarriage)
                        put("brideFatherName", rec.brideFatherName)
                        put("brideDistrict", rec.brideDistrict)
                        put("photoEntry", photoEntryName ?: JSONObject.NULL)
                        put("isDuplicateCopy", rec.isDuplicateCopy)
                        put("createdAtMillis", rec.createdAtMillis)
                        put("updatedAtMillis", rec.updatedAtMillis)
                    }
                    jsonArray.put(obj)
                }

                val root = JSONObject().apply {
                    put("version", 1)
                    put("exportedAtMillis", System.currentTimeMillis())
                    put("office", "Panchayat Samiti Office, Dunguripali")
                    put("records", jsonArray)
                }

                zos.putNextEntry(ZipEntry("registrations.json"))
                zos.write(root.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            BackupSummary(recordCount = records.size, photoCount = photoCount)
        }

    suspend fun restoreBackupFromStream(
        inputStream: InputStream,
        replaceExisting: Boolean = false
    ): BackupSummary = withContext(Dispatchers.IO) {
        val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
        var jsonContent: String? = null
        val restoredPhotoMap = mutableMapOf<String, String>()

        ZipInputStream(inputStream.buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val safeName = entry.name.replace("\\", "/")
                    when {
                        safeName == "registrations.json" -> {
                            jsonContent = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        safeName.startsWith("photos/") -> {
                            val fileName = File(safeName).name
                            if (fileName.isNotBlank() && !fileName.contains("..")) {
                                val outFile = File(photosDir, fileName)
                                outFile.outputStream().use { zis.copyTo(it) }
                                restoredPhotoMap[safeName] = outFile.absolutePath
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val jsonText = jsonContent
            ?: throw IllegalArgumentException("Invalid backup archive: registrations.json missing.")
        val root = JSONObject(jsonText)
        val arr = root.getJSONArray("records")

        if (replaceExisting) {
            dao.deleteAll()
        }

        val imported = mutableListOf<MarriageRegistration>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val photoEntry = if (obj.isNull("photoEntry")) null else obj.optString("photoEntry", "")
            val resolvedPhoto = if (!photoEntry.isNullOrBlank()) restoredPhotoMap[photoEntry] else null

            val regNo = obj.getString("registrationNumber")
            val existing = if (!replaceExisting) dao.getByRegistrationNumber(regNo) else null

            val record = MarriageRegistration(
                id = existing?.id ?: 0L,
                registrationNumber = regNo,
                registrationDateIso = obj.getString("registrationDateIso"),
                marriageDateIso = obj.getString("marriageDateIso"),
                groomName = obj.getString("groomName"),
                groomDobIso = obj.getString("groomDobIso"),
                groomAgeOnMarriage = obj.getInt("groomAgeOnMarriage"),
                groomFatherName = obj.getString("groomFatherName"),
                groomVillage = obj.getString("groomVillage"),
                groomPostOffice = obj.getString("groomPostOffice"),
                groomPoliceStation = obj.getString("groomPoliceStation"),
                groomDistrict = obj.getString("groomDistrict"),
                brideDeclarationName = obj.getString("brideDeclarationName"),
                brideDobIso = obj.getString("brideDobIso"),
                brideAgeOnMarriage = obj.getInt("brideAgeOnMarriage"),
                brideFatherName = obj.getString("brideFatherName"),
                brideDistrict = obj.getString("brideDistrict"),
                photoPath = resolvedPhoto ?: existing?.photoPath,
                docxPath = null,
                pdfPath = null,
                isDuplicateCopy = obj.optBoolean("isDuplicateCopy", false),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                updatedAtMillis = System.currentTimeMillis()
            )
            imported.add(record)
        }

        dao.insertAll(imported)
        BackupSummary(recordCount = imported.size, photoCount = restoredPhotoMap.size)
    }
}
