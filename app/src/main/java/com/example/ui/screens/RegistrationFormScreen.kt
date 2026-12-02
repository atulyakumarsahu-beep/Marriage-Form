package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.rememberAsyncImagePainter
import com.example.domain.DateAgeUtils
import com.example.domain.DeclarationFormatter
import com.example.ui.RegistrationFormState
import com.example.ui.components.CameraCaptureDialog
import com.example.ui.components.CertificateCanvasPreview
import com.example.ui.components.PassportPhotoCropDialog
import com.example.ui.theme.AntiqueGoldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.theme.OnAntiqueGoldContainer
import java.io.File
import java.time.LocalDate

private enum class ActiveDateField(val title: String, val disallowFuture: Boolean) {
    REGISTRATION_DATE("Select Registration Date", false),
    MARRIAGE_DATE("Select Date of Marriage", true),
    GROOM_DOB("Select Groom's Date of Birth", true),
    BRIDE_DOB("Select Bride's Date of Birth", true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationFormScreen(
    formState: RegistrationFormState,
    onUpdateField: ((RegistrationFormState) -> RegistrationFormState) -> Unit,
    onLoadSample95: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onNotifyError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeDatePicker by remember { mutableStateOf<ActiveDateField?>(null) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var showCameraDialog by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                pendingCropUri = uri
            }
        }
    )

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                showCameraDialog = true
            } else {
                onNotifyError("Camera permission is required to capture a passport photo.")
            }
        }
    )

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = if (formState.editingId == 0L) "New Registration" else "Edit Registration",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    onClick = onLoadSample95,
                    modifier = Modifier.testTag("fill_sample_95_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sample 95")
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (formState.warnings.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AntiqueGoldContainer),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            formState.warnings.forEach { warn ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = OnAntiqueGoldContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = warn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnAntiqueGoldContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // SECTION 1: Registration Information
                FormSectionCard(stepNumber = "1", title = "Registration Information") {
                    OutlinedTextField(
                        value = formState.registrationNumber,
                        onValueChange = { v -> onUpdateField { it.copy(registrationNumber = v, fieldErrors = it.fieldErrors - "registrationNumber") } },
                        label = { Text("Registration Number (e.g. 95/2026) *") },
                        isError = formState.fieldErrors.containsKey("registrationNumber"),
                        supportingText = formState.fieldErrors["registrationNumber"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_reg_number")
                    )

                    DatePickerField(
                        label = "Registration Date *",
                        displayValue = DateAgeUtils.formatDotDate(formState.registrationDate),
                        error = formState.fieldErrors["registrationDate"],
                        testTag = "input_reg_date",
                        onClick = { activeDatePicker = ActiveDateField.REGISTRATION_DATE }
                    )
                }

                // SECTION 2: Marriage Information
                FormSectionCard(stepNumber = "2", title = "Marriage Information") {
                    DatePickerField(
                        label = "Date of Marriage *",
                        displayValue = formState.marriageDate?.let {
                            "${DateAgeUtils.formatOrdinalDate(it)} (${DateAgeUtils.formatDotDate(it)})"
                        } ?: "",
                        placeholder = "Tap to select Date of Marriage",
                        error = formState.fieldErrors["marriageDate"],
                        testTag = "input_marriage_date",
                        onClick = { activeDatePicker = ActiveDateField.MARRIAGE_DATE }
                    )
                }

                // SECTION 3: Groom Information
                FormSectionCard(stepNumber = "3", title = "Groom Information") {
                    OutlinedTextField(
                        value = formState.groomName,
                        onValueChange = { v -> onUpdateField { it.copy(groomName = v, fieldErrors = it.fieldErrors - "groomName") } },
                        label = { Text("Groom's Full Name (e.g. SRI BIKASH PRUSTI) *") },
                        isError = formState.fieldErrors.containsKey("groomName"),
                        supportingText = formState.fieldErrors["groomName"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_groom_name")
                    )

                    DatePickerField(
                        label = "Groom's Date of Birth *",
                        displayValue = formState.groomDob?.let(DateAgeUtils::formatDotDate) ?: "",
                        placeholder = "Tap to select Groom's DOB",
                        error = formState.fieldErrors["groomDob"],
                        testTag = "input_groom_dob",
                        onClick = { activeDatePicker = ActiveDateField.GROOM_DOB }
                    )

                    LockedAgeBanner(
                        title = "Groom's Age on Date of Marriage (Auto-Calculated)",
                        value = formState.groomAgeDisplay,
                        isCalculated = formState.groomAgeYears != null,
                        testTag = "groom_age_display"
                    )

                    OutlinedTextField(
                        value = formState.groomFatherName,
                        onValueChange = { v -> onUpdateField { it.copy(groomFatherName = v, fieldErrors = it.fieldErrors - "groomFatherName") } },
                        label = { Text("Father's Name *") },
                        isError = formState.fieldErrors.containsKey("groomFatherName"),
                        supportingText = formState.fieldErrors["groomFatherName"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_groom_father")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = formState.groomVillage,
                            onValueChange = { v -> onUpdateField { it.copy(groomVillage = v, fieldErrors = it.fieldErrors - "groomVillage") } },
                            label = { Text("Village *") },
                            isError = formState.fieldErrors.containsKey("groomVillage"),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_groom_village")
                        )
                        OutlinedTextField(
                            value = formState.groomPostOffice,
                            onValueChange = { v -> onUpdateField { it.copy(groomPostOffice = v, fieldErrors = it.fieldErrors - "groomPostOffice") } },
                            label = { Text("Post Office *") },
                            isError = formState.fieldErrors.containsKey("groomPostOffice"),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_groom_po")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = formState.groomPoliceStation,
                            onValueChange = { v -> onUpdateField { it.copy(groomPoliceStation = v, fieldErrors = it.fieldErrors - "groomPoliceStation") } },
                            label = { Text("Police Station *") },
                            isError = formState.fieldErrors.containsKey("groomPoliceStation"),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_groom_ps")
                        )
                        OutlinedTextField(
                            value = formState.groomDistrict,
                            onValueChange = { v -> onUpdateField { it.copy(groomDistrict = v, fieldErrors = it.fieldErrors - "groomDistrict") } },
                            label = { Text("District *") },
                            isError = formState.fieldErrors.containsKey("groomDistrict"),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_groom_district")
                        )
                    }
                }

                // SECTION 4: Bride Information
                FormSectionCard(stepNumber = "4", title = "Bride Information") {
                    OutlinedTextField(
                        value = formState.brideDeclarationName,
                        onValueChange = { v -> onUpdateField { it.copy(brideDeclarationName = v, fieldErrors = it.fieldErrors - "brideDeclarationName") } },
                        label = { Text("Bride's Name (For Declaration) *") },
                        isError = formState.fieldErrors.containsKey("brideDeclarationName"),
                        supportingText = {
                            Text(
                                formState.fieldErrors["brideDeclarationName"]
                                    ?: "Editable in Declaration only; Bride block name remains fixed per 95.docx"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_bride_decl_name")
                    )

                    DatePickerField(
                        label = "Bride's Date of Birth *",
                        displayValue = formState.brideDob?.let(DateAgeUtils::formatDotDate) ?: "",
                        placeholder = "Tap to select Bride's DOB",
                        error = formState.fieldErrors["brideDob"],
                        testTag = "input_bride_dob",
                        onClick = { activeDatePicker = ActiveDateField.BRIDE_DOB }
                    )

                    LockedAgeBanner(
                        title = "Bride's Age on Date of Marriage (Auto-Calculated)",
                        value = formState.brideAgeDisplay,
                        isCalculated = formState.brideAgeYears != null,
                        testTag = "bride_age_display"
                    )

                    OutlinedTextField(
                        value = formState.brideFatherName,
                        onValueChange = { v -> onUpdateField { it.copy(brideFatherName = v, fieldErrors = it.fieldErrors - "brideFatherName") } },
                        label = { Text("Father's Name *") },
                        isError = formState.fieldErrors.containsKey("brideFatherName"),
                        supportingText = formState.fieldErrors["brideFatherName"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_bride_father")
                    )

                    OutlinedTextField(
                        value = formState.brideDistrict,
                        onValueChange = { v -> onUpdateField { it.copy(brideDistrict = v, fieldErrors = it.fieldErrors - "brideDistrict") } },
                        label = { Text("District (e.g. Subarnapur) *") },
                        isError = formState.fieldErrors.containsKey("brideDistrict"),
                        supportingText = formState.fieldErrors["brideDistrict"]?.let { err -> { Text(err) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_bride_district")
                    )

                    // Fixed non-highlighted fields notice
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Preserved Master Template Fields (Non-Highlighted): " +
                                    "Block Name: ${DeclarationFormatter.FIXED_BRIDE_BLOCK_NAME}, " +
                                    "Village: ${DeclarationFormatter.FIXED_BRIDE_VILLAGE}, " +
                                    "PO: ${DeclarationFormatter.FIXED_BRIDE_POST_OFFICE}, " +
                                    "PS: ${DeclarationFormatter.FIXED_BRIDE_POLICE_STATION}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // SECTION 5: Passport Photo Upload
                FormSectionCard(stepNumber = "5", title = "Passport Photo Upload") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val photoFile = formState.photoPath?.let(::File)?.takeIf { it.exists() }
                        Box(
                            modifier = Modifier
                                .size(width = 98.dp, height = 126.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    1.5.dp,
                                    MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(8.dp)
                                )
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (photoFile != null) {
                                Image(
                                    painter = rememberAsyncImagePainter(photoFile),
                                    contentDescription = "Selected Passport Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "35 x 45 mm",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("select_photo_gallery_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("SELECT PHOTO FROM GALLERY", style = MaterialTheme.typography.labelMedium)
                            }

                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        showCameraDialog = true
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("capture_photo_camera_button")
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CAPTURE PHOTO FROM CAMERA", style = MaterialTheme.typography.labelMedium)
                            }

                            if (photoFile != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { pendingCropUri = Uri.fromFile(photoFile) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Crop", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { onUpdateField { it.copy(photoPath = null) } },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Remove", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 6: Certificate Preview & Save
                FormSectionCard(stepNumber = "6", title = "Certificate Preview") {
                    CertificateCanvasPreview(
                        record = formState.toPreviewRecord(),
                        showTemplateHighlights = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        enabled = !formState.isSaving,
                        onClick = onSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_registration_button")
                    ) {
                        if (formState.isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Saving & Generating...")
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Registration")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Material 3 DatePicker Dialog
    activeDatePicker?.let { field ->
        val initialDate = when (field) {
            ActiveDateField.REGISTRATION_DATE -> formState.registrationDate
            ActiveDateField.MARRIAGE_DATE -> formState.marriageDate ?: LocalDate.now()
            ActiveDateField.GROOM_DOB -> formState.groomDob ?: LocalDate.of(1995, 1, 1)
            ActiveDateField.BRIDE_DOB -> formState.brideDob ?: LocalDate.of(2002, 1, 1)
        }
        val todayMillis = DateAgeUtils.localDateToUtcMillis(LocalDate.now())
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateAgeUtils.localDateToUtcMillis(initialDate),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return if (field.disallowFuture) utcTimeMillis <= todayMillis else true
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { activeDatePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = pickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val selected = DateAgeUtils.utcMillisToLocalDate(selectedMillis)
                            onUpdateField { state ->
                                when (field) {
                                    ActiveDateField.REGISTRATION_DATE -> state.copy(registrationDate = selected)
                                    ActiveDateField.MARRIAGE_DATE -> state.copy(marriageDate = selected)
                                    ActiveDateField.GROOM_DOB -> state.copy(groomDob = selected)
                                    ActiveDateField.BRIDE_DOB -> state.copy(brideDob = selected)
                                }
                            }
                        }
                        activeDatePicker = null
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePicker = null }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                title = {
                    Text(
                        text = field.title,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                }
            )
        }
    }

    // CameraX Capture Modal
    if (showCameraDialog) {
        CameraCaptureDialog(
            onDismiss = { showCameraDialog = false },
            onCaptured = { capturedUri ->
                showCameraDialog = false
                pendingCropUri = capturedUri
            },
            onError = { err ->
                showCameraDialog = false
                onNotifyError(err)
            }
        )
    }

    // Interactive Passport Photo Cropper
    pendingCropUri?.let { uri ->
        PassportPhotoCropDialog(
            sourceUri = uri,
            onDismiss = { pendingCropUri = null },
            onCropped = { savedPath ->
                pendingCropUri = null
                onUpdateField { it.copy(photoPath = savedPath) }
            }
        )
    }
}

@Composable
private fun FormSectionCard(
    stepNumber: String,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stepNumber,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            content()
        }
    }
}

@Composable
private fun DatePickerField(
    label: String,
    displayValue: String,
    placeholder: String = "Tap to pick date",
    error: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable(onClick = onClick)
        ) {
            OutlinedTextField(
                value = displayValue,
                onValueChange = {},
                readOnly = true,
                enabled = false,
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                trailingIcon = {
                    Icon(Icons.Default.CalendarMonth, contentDescription = label)
                },
                isError = error != null,
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    disabledTextColor = MaterialTheme.colorScheme.onSurface,
                    disabledBorderColor = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                    disabledLabelColor = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledTrailingIconColor = MaterialTheme.colorScheme.primary,
                    disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 14.dp, top = 4.dp)
            )
        }
    }
}

@Composable
private fun LockedAgeBanner(
    title: String,
    value: String,
    isCalculated: Boolean,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isCalculated) EmeraldSuccessContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            1.dp,
            if (isCalculated) EmeraldSuccess.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "Auto-calculated locked field",
                tint = if (isCalculated) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCalculated) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCalculated) Color(0xFF0E3D26) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(testTag)
                )
            }
        }
    }
}
