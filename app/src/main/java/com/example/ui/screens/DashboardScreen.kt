package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MarriageRegistration
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavyPrimaryLight

enum class RecordActionType(val label: String) {
    EDIT("Select Registration to Edit"),
    PREVIEW("Select Registration to Preview"),
    WORD("Select Registration for Word (.docx)"),
    PDF("Select Registration for PDF (.pdf)"),
    PRINT("Select Registration to Print")
}

private data class DashboardModuleItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    totalCount: Int,
    registrations: List<MarriageRegistration>,
    onNewRegistration: () -> Unit,
    onOpenList: () -> Unit,
    onOpenSearch: () -> Unit,
    onEditRecord: (Long) -> Unit,
    onPreviewRecord: (Long) -> Unit,
    onGenerateWord: (MarriageRegistration) -> Unit,
    onGeneratePdf: (MarriageRegistration) -> Unit,
    onPrintRecord: (MarriageRegistration) -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingAction by remember { mutableStateOf<RecordActionType?>(null) }

    fun handleRecordAction(type: RecordActionType) {
        if (registrations.isEmpty()) {
            onNewRegistration()
        } else {
            pendingAction = type
        }
    }

    val modules = listOf(
        DashboardModuleItem(
            title = "New Registration",
            subtitle = "Register marriage & photo",
            icon = Icons.Default.AddCircle,
            accentColor = MaterialTheme.colorScheme.primary,
            testTag = "dash_new_registration",
            onClick = onNewRegistration
        ),
        DashboardModuleItem(
            title = "Registered List",
            subtitle = "$totalCount saved records",
            icon = Icons.AutoMirrored.Filled.FormatListBulleted,
            accentColor = Color(0xFF215E55),
            testTag = "dash_registered_list",
            onClick = onOpenList
        ),
        DashboardModuleItem(
            title = "Search Registration",
            subtitle = "Find by Reg No or Name",
            icon = Icons.Default.Search,
            accentColor = Color(0xFF3949AB),
            testTag = "dash_search",
            onClick = onOpenSearch
        ),
        DashboardModuleItem(
            title = "Edit Registration",
            subtitle = "Update saved details",
            icon = Icons.Default.EditNote,
            accentColor = AntiqueGold,
            testTag = "dash_edit",
            onClick = { handleRecordAction(RecordActionType.EDIT) }
        ),
        DashboardModuleItem(
            title = "Certificate Preview",
            subtitle = "Exact 95.docx layout",
            icon = Icons.Default.Visibility,
            accentColor = Color(0xFF5D4037),
            testTag = "dash_preview",
            onClick = { handleRecordAction(RecordActionType.PREVIEW) }
        ),
        DashboardModuleItem(
            title = "Generate Word",
            subtitle = "Export editable .docx",
            icon = Icons.Default.Description,
            accentColor = Color(0xFF1B5E8A),
            testTag = "dash_word",
            onClick = { handleRecordAction(RecordActionType.WORD) }
        ),
        DashboardModuleItem(
            title = "Generate PDF",
            subtitle = "Official single-page PDF",
            icon = Icons.Default.PictureAsPdf,
            accentColor = Color(0xFF8C2424),
            testTag = "dash_pdf",
            onClick = { handleRecordAction(RecordActionType.PDF) }
        ),
        DashboardModuleItem(
            title = "Print Certificate",
            subtitle = "Direct A4 print output",
            icon = Icons.Default.Print,
            accentColor = Color(0xFF37474F),
            testTag = "dash_print",
            onClick = { handleRecordAction(RecordActionType.PRINT) }
        ),
        DashboardModuleItem(
            title = "Backup & Restore",
            subtitle = "Export & import ZIP",
            icon = Icons.Default.Backup,
            accentColor = Color(0xFF2E6B47),
            testTag = "dash_backup",
            onClick = onOpenBackupRestore
        ),
        DashboardModuleItem(
            title = "Settings",
            subtitle = "95.docx template & export",
            icon = Icons.Default.Settings,
            accentColor = Color(0xFF546E7A),
            testTag = "dash_settings",
            onClick = onOpenSettings
        )
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
        ) {
            // Official Panchayat Samiti Hero Header
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(NavyPrimary, NavyPrimaryLight)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier.size(58.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_govt_emblem),
                                    contentDescription = "Government Emblem",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PANCHAYAT SAMITI OFFICE",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFEBD39E),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Dunguripali, Subarnapur",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "Hindu Marriage Act-1955 • Odisha Rules 1960",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        tint = Color(0xFFEBD39E),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "$totalCount",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = Color.White,
                                            modifier = Modifier.testTag("total_registration_count")
                                        )
                                        Text(
                                            text = "Total Registrations",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                            }

                            val latest = registrations.firstOrNull()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = latest != null) {
                                        latest?.let { onPreviewRecord(it.id) }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = latest?.registrationNumber ?: "None yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (latest != null) "Tap to preview latest" else "Add first record",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Registry Operations",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 600.dp) 3 else 2
                val rows = modules.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { item ->
                                DashboardModuleCard(
                                    item = item,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Record picker sheet for Edit / Preview / Word / PDF / Print from Dashboard
    pendingAction?.let { actionType ->
        ModalBottomSheet(
            onDismissRequest = { pendingAction = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = actionType.label,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(registrations, key = { it.id }) { rec ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    pendingAction = null
                                    when (actionType) {
                                        RecordActionType.EDIT -> onEditRecord(rec.id)
                                        RecordActionType.PREVIEW -> onPreviewRecord(rec.id)
                                        RecordActionType.WORD -> onGenerateWord(rec)
                                        RecordActionType.PDF -> onGeneratePdf(rec)
                                        RecordActionType.PRINT -> onPrintRecord(rec)
                                    }
                                },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Regd. No. ${rec.registrationNumber}" +
                                            if (rec.isDuplicateCopy) " (Duplicate)" else "",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${rec.groomName} & ${rec.brideDeclarationName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Marriage: ${rec.marriageDateOrdinal()} • Reg: ${rec.registrationDateDot()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardModuleCard(
    item: DashboardModuleItem,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(item.testTag)
            .clickable(onClick = item.onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = item.accentColor.copy(alpha = 0.13f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = item.accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
