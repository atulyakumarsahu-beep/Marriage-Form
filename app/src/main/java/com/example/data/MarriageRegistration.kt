package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.DateAgeUtils
import com.example.domain.DeclarationFormatter

@Entity(
    tableName = "marriage_registrations",
    indices = [
        Index(value = ["registrationNumber"]),
        Index(value = ["groomName"]),
        Index(value = ["brideDeclarationName"])
    ]
)
data class MarriageRegistration(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val registrationNumber: String,
    val registrationDateIso: String,
    val marriageDateIso: String,
    val groomName: String,
    val groomDobIso: String,
    val groomAgeOnMarriage: Int,
    val groomFatherName: String,
    val groomVillage: String,
    val groomPostOffice: String,
    val groomPoliceStation: String,
    val groomDistrict: String,
    val brideDeclarationName: String,
    val brideDobIso: String,
    val brideAgeOnMarriage: Int,
    val brideFatherName: String,
    val brideDistrict: String,
    val photoPath: String? = null,
    val docxPath: String? = null,
    val pdfPath: String? = null,
    val isDuplicateCopy: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun registrationDateDot(): String = DateAgeUtils.formatDotDateFromIso(registrationDateIso)

    fun marriageDateOrdinal(): String = DateAgeUtils.formatOrdinalDateFromIso(marriageDateIso)

    fun groomDobDot(): String = DateAgeUtils.formatDotDateFromIso(groomDobIso)

    fun brideDobDot(): String = DateAgeUtils.formatDotDateFromIso(brideDobIso)

    fun groomAgeDisplay(): String =
        "Aged on Date of Marriage - $groomAgeOnMarriage yrs (${groomDobDot()})"

    fun brideAgeDisplay(): String =
        "Aged on Date of Marriage - $brideAgeOnMarriage yrs (${brideDobDot()})"

    fun declarationText(): String = DeclarationFormatter.buildDeclarationText(
        groomName = groomName,
        brideDeclarationName = brideDeclarationName,
        marriageDateOrdinal = marriageDateOrdinal(),
        registrationNumber = registrationNumber,
        registrationDateDot = registrationDateDot()
    )

    companion object {
        fun sampleRecord95(): MarriageRegistration {
            val now = System.currentTimeMillis()
            return MarriageRegistration(
                id = 0L,
                registrationNumber = "95/2026",
                registrationDateIso = "2026-09-01",
                marriageDateIso = "2026-07-06",
                groomName = "SRI BIKASH PRUSTI",
                groomDobIso = "1994-04-02",
                groomAgeOnMarriage = 32,
                groomFatherName = "Mahajan Prusti",
                groomVillage = "Sahupada",
                groomPostOffice = "Baunsuni",
                groomPoliceStation = "Boudh",
                groomDistrict = "Boudh",
                brideDeclarationName = "PUJA SAHU",
                brideDobIso = "2007-02-05",
                brideAgeOnMarriage = 19,
                brideFatherName = "Balgopal Sahu",
                brideDistrict = "Subarnapur",
                photoPath = null,
                docxPath = null,
                pdfPath = null,
                isDuplicateCopy = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        }
    }
}
