package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Interactive passport-size (35:45) photo cropper and repositioner.
 * Outputs a crisp 350x450 cropped PNG saved into app internal storage (`filesDir/photos/`).
 */
@Composable
fun PassportPhotoCropDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize(350, 450)) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(sourceUri) {
        sourceBitmap = loadOrientedBitmap(context, sourceUri)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crop Passport Photo",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close cropper")
                    }
                }

                Text(
                    text = "Drag to reposition and pinch or use slider to zoom (35:45 passport frame).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .aspectRatio(35f / 45f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF14181F))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                        .onSizeChanged { boxSize = it }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = newScale
                                val maxX = boxSize.width * (newScale - 1f) / 2f + boxSize.width * 0.35f
                                val maxY = boxSize.height * (newScale - 1f) / 2f + boxSize.height * 0.35f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = sourceBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Photo to crop",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                    } else {
                        Text("Loading photo...", color = Color.White)
                    }

                    // Subtle passport alignment guide overlay
                    ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                        val thirdW = size.width / 3f
                        val thirdH = size.height / 3f
                        val guideColor = Color.White.copy(alpha = 0.35f)
                        drawLine(guideColor, Offset(thirdW, 0f), Offset(thirdW, size.height), 1f)
                        drawLine(guideColor, Offset(thirdW * 2, 0f), Offset(thirdW * 2, size.height), 1f)
                        drawLine(guideColor, Offset(0f, thirdH), Offset(size.width, thirdH), 1f)
                        drawLine(guideColor, Offset(0f, thirdH * 2), Offset(size.width, thirdH * 2), 1f)
                        drawOval(
                            color = Color.White.copy(alpha = 0.55f),
                            topLeft = Offset(size.width * 0.2f, size.height * 0.12f),
                            size = androidx.compose.ui.geometry.Size(size.width * 0.6f, size.height * 0.62f),
                            style = Stroke(width = 2f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Zoom",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Slider(
                        value = scale,
                        onValueChange = { scale = it },
                        valueRange = 1f..4f,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset crop")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        enabled = sourceBitmap != null && !isSaving,
                        onClick = {
                            val bmp = sourceBitmap ?: return@Button
                            isSaving = true
                            scope.launch {
                                val savedPath = cropAndSavePassportPhoto(
                                    context = context,
                                    bitmap = bmp,
                                    viewportWidth = boxSize.width.toFloat(),
                                    viewportHeight = boxSize.height.toFloat(),
                                    scale = scale,
                                    offset = offset
                                )
                                isSaving = false
                                onCropped(savedPath)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apply_crop_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text(if (isSaving) "Saving..." else "Use Photo")
                    }
                }
            }
        }
    }
}

private suspend fun loadOrientedBitmap(context: Context, uri: Uri): Bitmap? =
    withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val bytes = stream.readBytes()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            var sample = 1
            while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 1600) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return@use null

            val exifRotation = runCatching {
                ExifInterface(bytes.inputStream()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val degrees = when (exifRotation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees != 0f) {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            } else {
                decoded
            }
        }
        raw
    }

private suspend fun cropAndSavePassportPhoto(
    context: Context,
    bitmap: Bitmap,
    viewportWidth: Float,
    viewportHeight: Float,
    scale: Float,
    offset: Offset
): String = withContext(Dispatchers.IO) {
    val outW = 350
    val outH = 450
    val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    canvas.drawColor(android.graphics.Color.WHITE)

    val safeVpW = max(1f, viewportWidth)
    val safeVpH = max(1f, viewportHeight)

    // Base ContentScale.Crop scale inside viewport
    val baseScale = max(safeVpW / bitmap.width.toFloat(), safeVpH / bitmap.height.toFloat())
    val totalScaleInViewport = baseScale * scale

    val drawnW = bitmap.width * totalScaleInViewport
    val drawnH = bitmap.height * totalScaleInViewport

    val leftInVp = (safeVpW - drawnW) / 2f + offset.x
    val topInVp = (safeVpH - drawnH) / 2f + offset.y

    val ratioX = outW / safeVpW
    val ratioY = outH / safeVpH

    val dstRect = RectF(
        leftInVp * ratioX,
        topInVp * ratioY,
        (leftInVp + drawnW) * ratioX,
        (topInVp + drawnH) * ratioY
    )
    canvas.drawBitmap(bitmap, null, dstRect, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))

    val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
    val outFile = File(photosDir, "passport_${System.currentTimeMillis()}.png")
    outFile.outputStream().use { output.compress(Bitmap.CompressFormat.PNG, 95, it) }
    outFile.absolutePath
}
