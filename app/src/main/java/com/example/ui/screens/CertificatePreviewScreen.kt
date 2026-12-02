package com.example.ui.screens

import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MarriageRegistration
import com.example.ui.components.CertificateCanvasPreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CertificatePreviewScreen(
    record: MarriageRegistration?,
    isBusy: Boolean,
    onEdit: (Long) -> Unit,
    onGenerateWord: (MarriageRegistration) -> Unit,
    onGeneratePdf: (MarriageRegistration) -> Unit,
    onPrint: (MarriageRegistration) -> Unit,
    onCreateDuplicate: (MarriageRegistration) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showHighlights by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = record?.let { "Regd. No. ${it.registrationNumber}" } ?: "Certificate Preview",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (record != null) {
                        Text(
                            text = if (record.isDuplicateCopy) "Duplicate Copy • Single Page A4" else "Official Single Page A4",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (record != null) {
                    IconButton(onClick = { onEdit(record.id) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit registration")
                    }
                    IconButton(onClick = { onCreateDuplicate(record) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate copy")
                    }
                }
            }
        )

        if (record == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Column
        }

        // Controls strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = showHighlights,
                onClick = { showHighlights = !showHighlights },
                label = { Text("Show Editable Fields") },
                leadingIcon = {
                    Icon(Icons.Default.Highlight, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    zoom = (zoom - 0.25f).coerceAtLeast(1f)
                    if (zoom == 1f) pan = Offset.Zero
                }) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out")
                }
                Text(
                    text = "${(zoom * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium
                )
                IconButton(onClick = { zoom = (zoom + 0.25f).coerceAtMost(2.5f) }) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in")
                }
            }
        }

        // Certificate Canvas Container
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .pointerInput(Unit) {
                    detectTransformGestures { _, drag, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 2.5f)
                        zoom = nextZoom
                        pan = if (nextZoom <= 1.01f) {
                            Offset.Zero
                        } else {
                            Offset(
                                (pan.x + drag.x).coerceIn(-350f, 350f),
                                (pan.y + drag.y).coerceIn(-450f, 450f)
                            )
                        }
                    }
                },
            contentAlignment = Alignment.TopCenter
        ) {
            CertificateCanvasPreview(
                record = record,
                showTemplateHighlights = showHighlights,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .graphicsLayer(
                        scaleX = zoom,
                        scaleY = zoom,
                        translationX = pan.x,
                        translationY = pan.y
                    )
            )
        }

        // Export & Print Action Bar
        Surface(
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = { onGenerateWord(record) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_generate_word_button")
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Word (.docx)")
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = { onGeneratePdf(record) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_generate_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF (.pdf)")
                    }
                }
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = { onPrint(record) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_print_button")
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print Official Certificate")
                }
            }
        }
    }
}
