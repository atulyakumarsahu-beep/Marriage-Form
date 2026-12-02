package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.BackupManager
import com.example.data.BackupSummary
import com.example.data.MarriageRegistration
import com.example.data.MarriageRepository
import com.example.data.SettingsDataStore
import com.example.document.DocxCertificateGenerator
import com.example.document.DocxToPdfConverter
import com.example.domain.DateAgeUtils
import com.example.domain.DeclarationFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

data class RegistrationFormState(
    val editingId: Long = 0L,
    val isDuplicateCopy: Boolean = false,
    val registrationNumber: String = "",
    val registrationDate: LocalDate = LocalDate.now(),
    val marriageDate: LocalDate? = null,
    val groomName: String = "",
    val groomDob: LocalDate? = null,
    val groomFatherName: String = "",
    val groomVillage: String = "",
    val groomPostOffice: String = "",
    val groomPoliceStation: String = "",
    val groomDistrict: String = "",
    val brideDeclarationName: String = "",
    val brideDob: LocalDate? = null,
    val brideFatherName: String = "",
    val brideDistrict: String = "",
    val photoPath: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    val warnings: List<String> = emptyList(),
    val isSaving: Boolean = false
) {
    val groomAgeYears: Int?
        get() = if (groomDob != null && marriageDate != null) {
            DateAgeUtils.calculateCompletedYears(groomDob, marriageDate)
        } else null

    val brideAgeYears: Int?
        get() = if (brideDob != null && marriageDate != null) {
            DateAgeUtils.calculateCompletedYears(brideDob, marriageDate)
        } else null

    val groomAgeDisplay: String
        get() = if (groomDob != null && marriageDate != null) {
            DateAgeUtils.formatAgeOnMarriageDisplay(groomDob, marriageDate)
                ?: "Invalid DOB / Marriage Date"
        } else {
            "Select Groom DOB & Marriage Date"
        }

    val brideAgeDisplay: String
        get() = if (brideDob != null && marriageDate != null) {
            DateAgeUtils.formatAgeOnMarriageDisplay(brideDob, marriageDate)
                ?: "Invalid DOB / Marriage Date"
        } else {
            "Select Bride DOB & Marriage Date"
        }

    fun toPreviewRecord(): MarriageRegistration {
        return MarriageRegistration(
            id = editingId,
            registrationNumber = registrationNumber.ifBlank { "95/2026" },
            registrationDateIso = DateAgeUtils.formatIsoDate(registrationDate),
            marriageDateIso = marriageDate?.let(DateAgeUtils::formatIsoDate) ?: "",
            groomName = groomName.ifBlank { "GROOM NAME" },
            groomDobIso = groomDob?.let(DateAgeUtils::formatIsoDate) ?: "",
            groomAgeOnMarriage = groomAgeYears ?: 0,
            groomFatherName = groomFatherName.ifBlank { "Father's Name" },
            groomVillage = groomVillage.ifBlank { "Village" },
            groomPostOffice = groomPostOffice.ifBlank { "Post Office" },
            groomPoliceStation = groomPoliceStation.ifBlank { "Police Station" },
            groomDistrict = groomDistrict.ifBlank { "District" },
            brideDeclarationName = brideDeclarationName.ifBlank { "PUJA SAHU" },
            brideDobIso = brideDob?.let(DateAgeUtils::formatIsoDate) ?: "",
            brideAgeOnMarriage = brideAgeYears ?: 0,
            brideFatherName = brideFatherName.ifBlank { "Father's Name" },
            brideDistrict = brideDistrict.ifBlank { "Subarnapur" },
            photoPath = photoPath,
            isDuplicateCopy = isDuplicateCopy
        )
    }
}

sealed class UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent()
    data class OpenSavedRecord(val recordId: Long) : UiEvent()
    data class ShareFile(val file: File, val mimeType: String, val title: String) : UiEvent()
    data class PrintPdf(val pdfFile: File, val jobName: String) : UiEvent()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
    private val repository: MarriageRepository
) : AndroidViewModel(application) {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val allRegistrations: StateFlow<List<MarriageRegistration>> =
        repository.allRegistrations.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val filteredRegistrations: StateFlow<List<MarriageRegistration>> =
        _searchQuery.flatMapLatest { q ->
            repository.searchRegistrations(q)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalCount: StateFlow<Int> =
        repository.totalCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val settings: StateFlow<AppSettings> =
        repository.settingsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _formState = MutableStateFlow(RegistrationFormState())
    val formState: StateFlow<RegistrationFormState> = _formState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeedSampleRecord()
        }
    }

    fun observeRecord(id: Long) = repository.observeById(id)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun startNewRegistration() {
        _formState.value = RegistrationFormState(
            registrationDate = LocalDate.now()
        )
    }

    fun loadSampleIntoForm() {
        val sample = MarriageRegistration.sampleRecord95()
        loadRecordIntoForm(sample.copy(id = 0L))
    }

    fun loadRecordIntoFormById(id: Long) {
        viewModelScope.launch {
            val rec = repository.getById(id)
            if (rec != null) {
                loadRecordIntoForm(rec)
            } else {
                _events.emit(UiEvent.ShowMessage("Registration record not found.", isError = true))
            }
        }
    }

    fun loadRecordIntoForm(rec: MarriageRegistration) {
        val regDate = DateAgeUtils.parseIsoDate(rec.registrationDateIso) ?: LocalDate.now()
        val mDate = DateAgeUtils.parseIsoDate(rec.marriageDateIso)
        val gDob = DateAgeUtils.parseIsoDate(rec.groomDobIso)
        val bDob = DateAgeUtils.parseIsoDate(rec.brideDobIso)
        _formState.value = RegistrationFormState(
            editingId = rec.id,
            isDuplicateCopy = rec.isDuplicateCopy,
            registrationNumber = rec.registrationNumber,
            registrationDate = regDate,
            marriageDate = mDate,
            groomName = rec.groomName,
            groomDob = gDob,
            groomFatherName = rec.groomFatherName,
            groomVillage = rec.groomVillage,
            groomPostOffice = rec.groomPostOffice,
            groomPoliceStation = rec.groomPoliceStation,
            groomDistrict = rec.groomDistrict,
            brideDeclarationName = rec.brideDeclarationName,
            brideDob = bDob,
            brideFatherName = rec.brideFatherName,
            brideDistrict = rec.brideDistrict,
            photoPath = rec.photoPath
        )
        recomputeDateValidation()
    }

    fun updateFormField(transform: (RegistrationFormState) -> RegistrationFormState) {
        _formState.update { current ->
            transform(current)
        }
        recomputeDateValidation()
    }

    private fun recomputeDateValidation() {
        _formState.update { s ->
            val dateVal = DateAgeUtils.validateRegistrationDates(
                regDate = s.registrationDate,
                marriageDate = s.marriageDate,
                groomDob = s.groomDob,
                brideDob = s.brideDob
            )
            // Keep non-date field errors cleared only if field is now non-blank
            val cleaned = s.fieldErrors.toMutableMap()
            cleaned.remove("registrationDate")
            cleaned.remove("marriageDate")
            cleaned.remove("groomDob")
            cleaned.remove("brideDob")
            cleaned.putAll(dateVal.fieldErrors)
            s.copy(
                fieldErrors = cleaned,
                warnings = dateVal.warnings
            )
        }
    }

    fun saveRegistration() {
        val s = _formState.value
        val errors = mutableMapOf<String, String>()

        if (s.registrationNumber.isBlank()) errors["registrationNumber"] = "Registration number is required."
        if (s.groomName.isBlank()) errors["groomName"] = "Groom's name is required."
        if (s.groomFatherName.isBlank()) errors["groomFatherName"] = "Groom's father name is required."
        if (s.groomVillage.isBlank()) errors["groomVillage"] = "Village is required."
        if (s.groomPostOffice.isBlank()) errors["groomPostOffice"] = "Post office is required."
        if (s.groomPoliceStation.isBlank()) errors["groomPoliceStation"] = "Police station is required."
        if (s.groomDistrict.isBlank()) errors["groomDistrict"] = "Groom's district is required."
        if (s.brideDeclarationName.isBlank()) errors["brideDeclarationName"] = "Bride's name (for declaration) is required."
        if (s.brideFatherName.isBlank()) errors["brideFatherName"] = "Bride's father name is required."
        if (s.brideDistrict.isBlank()) errors["brideDistrict"] = "Bride's district is required."

        val dateResult = DateAgeUtils.validateRegistrationDates(
            regDate = s.registrationDate,
            marriageDate = s.marriageDate,
            groomDob = s.groomDob,
            brideDob = s.brideDob
        )
        errors.putAll(dateResult.fieldErrors)

        if (errors.isNotEmpty()) {
            _formState.update { it.copy(fieldErrors = errors, warnings = dateResult.warnings) }
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Please fix highlighted validation errors before saving.", isError = true))
            }
            return
        }

        val mDate = s.marriageDate!!
        val gDob = s.groomDob!!
        val bDob = s.brideDob!!
        val gAge = DateAgeUtils.calculateCompletedYears(gDob, mDate)!!
        val bAge = DateAgeUtils.calculateCompletedYears(bDob, mDate)!!

        viewModelScope.launch {
            _formState.update { it.copy(isSaving = true) }
            try {
                val existing = if (s.editingId != 0L) repository.getById(s.editingId) else null
                val entity = MarriageRegistration(
                    id = s.editingId,
                    registrationNumber = s.registrationNumber.trim(),
                    registrationDateIso = DateAgeUtils.formatIsoDate(s.registrationDate),
                    marriageDateIso = DateAgeUtils.formatIsoDate(mDate),
                    groomName = s.groomName.trim(),
                    groomDobIso = DateAgeUtils.formatIsoDate(gDob),
                    groomAgeOnMarriage = gAge,
                    groomFatherName = s.groomFatherName.trim(),
                    groomVillage = s.groomVillage.trim(),
                    groomPostOffice = s.groomPostOffice.trim(),
                    groomPoliceStation = s.groomPoliceStation.trim(),
                    groomDistrict = s.groomDistrict.trim(),
                    brideDeclarationName = s.brideDeclarationName.trim(),
                    brideDobIso = DateAgeUtils.formatIsoDate(bDob),
                    brideAgeOnMarriage = bAge,
                    brideFatherName = s.brideFatherName.trim(),
                    brideDistrict = s.brideDistrict.trim(),
                    photoPath = s.photoPath,
                    docxPath = existing?.docxPath,
                    pdfPath = existing?.pdfPath,
                    isDuplicateCopy = s.isDuplicateCopy,
                    createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis()
                )
                val autoGen = settings.value.autoGenerateDocumentsOnSave
                val saved = repository.saveRegistration(entity, generateDocs = autoGen)
                _formState.update { it.copy(editingId = saved.id, isSaving = false) }
                _events.emit(UiEvent.ShowMessage("Registration ${saved.registrationNumber} saved."))
                _events.emit(UiEvent.OpenSavedRecord(saved.id))
            } catch (e: Exception) {
                _formState.update { it.copy(isSaving = false) }
                _events.emit(UiEvent.ShowMessage("Failed to save: ${e.message}", isError = true))
            }
        }
    }

    fun generateAndShareWord(record: MarriageRegistration) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val (_, file) = repository.generateWord(record)
                _events.emit(UiEvent.ShowMessage("Word certificate generated: ${file.name}"))
                _events.emit(
                    UiEvent.ShareFile(
                        file = file,
                        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        title = "Share Marriage Certificate (Word)"
                    )
                )
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Word generation failed: ${e.message}", isError = true))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun generateAndSharePdf(record: MarriageRegistration) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val (_, pdfFile) = repository.generatePdf(record)
                _events.emit(UiEvent.ShowMessage("PDF certificate generated: ${pdfFile.name}"))
                _events.emit(
                    UiEvent.ShareFile(
                        file = pdfFile,
                        mimeType = "application/pdf",
                        title = "Share Marriage Certificate (PDF)"
                    )
                )
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("PDF generation failed: ${e.message}", isError = true))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun generateAndPrint(record: MarriageRegistration) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val (_, pdfFile) = repository.generatePdf(record)
                val baseName = DeclarationFormatter.sanitizeFilenamePart(record.registrationNumber)
                _events.emit(UiEvent.PrintPdf(pdfFile, "Marriage_Certificate_$baseName"))
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Print preparation failed: ${e.message}", isError = true))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createDuplicateCopy(record: MarriageRegistration) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val dup = repository.createDuplicateCopy(record)
                _events.emit(UiEvent.ShowMessage("Duplicate copy created for Regd. No. ${dup.registrationNumber}"))
                _events.emit(UiEvent.OpenSavedRecord(dup.id))
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Duplicate creation failed: ${e.message}", isError = true))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteRegistration(id: Long) {
        viewModelScope.launch {
            repository.deleteRegistration(id)
            _events.emit(UiEvent.ShowMessage("Registration deleted."))
        }
    }

    fun seedOrReloadSample95() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val sample = repository.loadSampleRecord95()
                _events.emit(UiEvent.ShowMessage("Sample record 95/2026 ready."))
                _events.emit(UiEvent.OpenSavedRecord(sample.id))
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Sample load failed: ${e.message}", isError = true))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importCustomTemplate(uri: Uri, displayName: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.importCustomTemplate(uri, displayName)
                _events.emit(UiEvent.ShowMessage("Custom master template imported successfully."))
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Template import failed: ${e.message}", isError = true))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun resetTemplateToBundled() {
        viewModelScope.launch {
            repository.resetCustomTemplate()
            _events.emit(UiEvent.ShowMessage("Master template reset to bundled 95.docx."))
        }
    }

    fun setClearYellowHighlight(enabled: Boolean) {
        viewModelScope.launch { repository.setClearYellowHighlight(enabled) }
    }

    fun setAutoGenerateDocs(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoGenerateDocs(enabled) }
    }

    fun exportBackup(outputStream: OutputStream, onDone: (BackupSummary?) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val summary = repository.exportBackup(outputStream)
                _events.emit(
                    UiEvent.ShowMessage("Backup exported: ${summary.recordCount} records, ${summary.photoCount} photos.")
                )
                onDone(summary)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Backup export failed: ${e.message}", isError = true))
                onDone(null)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreBackup(inputStream: InputStream, replaceExisting: Boolean, onDone: (BackupSummary?) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val summary = repository.restoreBackup(inputStream, replaceExisting)
                _events.emit(
                    UiEvent.ShowMessage("Backup restored: ${summary.recordCount} records, ${summary.photoCount} photos.")
                )
                onDone(summary)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage("Backup restore failed: ${e.message}", isError = true))
                onDone(null)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun notifyMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(message, isError))
        }
    }
}

class MainViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val db = AppDatabase.getInstance(application)
        val settings = SettingsDataStore(application)
        val docxGen = DocxCertificateGenerator(application)
        val pdfConv = DocxToPdfConverter(application)
        val backupMgr = BackupManager(application, db.marriageRegistrationDao())
        val repo = MarriageRepository(
            context = application,
            dao = db.marriageRegistrationDao(),
            settingsStore = settings,
            docxGenerator = docxGen,
            pdfConverter = pdfConv,
            backupManager = backupMgr
        )
        return MainViewModel(application, repo) as T
    }
}
