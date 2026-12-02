package com.example.domain

object DeclarationFormatter {

    // Fixed non-highlighted template text preserved verbatim from 95.docx
    const val OFFICE_HEADER = "PANCHAYAT SAMITI OFFICE, DUNGURIPALI"
    const val ACT_SUBTITLE = "REGISTRATION UNDER HINDU MARRIAGE ACT-1955"
    const val DISTRICT_STATE_HEADER = "Dist: SUBARNAPUR, State: ODISHA"
    const val CERTIFICATE_HEADING = "CERTIFICATE OF MARRIAGE"

    const val FIXED_BRIDE_BLOCK_NAME = "SMT. PUJA SAHU"
    const val FIXED_BRIDE_VILLAGE = "Dunguripali"
    const val FIXED_BRIDE_POST_OFFICE = "Dunguripali"
    const val FIXED_BRIDE_POLICE_STATION = "Dunguripali"

    const val REGISTRAR_DESIGNATION = "Registrar of Hindu Marriages"
    const val REGISTRAR_OFFICE = "Panchayat Samiti Office, Dunguripali"
    const val REGISTRAR_DISTRICT = "Dist: Subarnapur, Odisha"

    fun sanitizeGroomNameForDeclaration(groomName: String): String {
        val trimmed = groomName.trim()
        return trimmed
            .replace(Regex("^(SRI\\.?|SHRI\\.?|MR\\.?)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { trimmed }
    }

    fun sanitizeBrideNameForDeclaration(brideName: String): String {
        val trimmed = brideName.trim()
        return trimmed
            .replace(Regex("^(SMT\\.?|MRS\\.?|MS\\.?)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { trimmed }
    }

    /**
     * Produces the exact declaration wording required by Section 6:
     * "Certified that, Sri. [Groom Name] has duly been married with all rites, rituals, custom & usages
     * under Hindu Marriage system to Smt. [Bride Name] on dt.[Date of Marriage] provision/s- 8 of Hindu
     * Marriage Act- 1955/ Orissa Hindu Marriage registration Rules 1960& registered in this Office
     * vide Regd. No.[Registration Number] on dt.[Registration Date]"
     */
    fun buildDeclarationText(
        groomName: String,
        brideDeclarationName: String,
        marriageDateOrdinal: String,
        registrationNumber: String,
        registrationDateDot: String
    ): String {
        val cleanGroom = sanitizeGroomNameForDeclaration(groomName)
        val cleanBride = sanitizeBrideNameForDeclaration(brideDeclarationName)
        return "Certified that, Sri. $cleanGroom has duly been married with all rites, rituals, " +
            "custom & usages under Hindu Marriage system to Smt. $cleanBride on dt.$marriageDateOrdinal " +
            "provision/s- 8 of Hindu Marriage Act- 1955/ Orissa Hindu Marriage registration Rules 1960& " +
            "registered in this Office vide Regd. No.${registrationNumber.trim()} on dt.$registrationDateDot"
    }

    fun sanitizeFilenamePart(registrationNumber: String): String {
        return registrationNumber.trim()
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "Certificate" }
    }
}
