package com.example.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.data.WidgetRepository
import com.example.model.CaptionPosition
import com.example.model.PhotoDisplayMode
import com.example.model.PhotoItemConfig
import com.example.model.PhotoLayout
import com.example.model.WidgetConfig
import com.example.model.WidgetDecoration
import com.example.ui.components.ColorSwatchRowButton
import com.example.ui.components.FontStyleSelectorRow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun PhotoImportAndCropSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { WidgetRepository(context) }
    val photos = config.photoConfig.photos
    var selectedPhotoIndex by remember(photos.size) { mutableIntStateOf(0) }

    val multiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 9)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val imported = uris.mapNotNull { uri ->
                    val path = repository.importPhotoToInternalStorage(uri)
                    if (path != null) {
                        PhotoItemConfig(
                            id = UUID.randomUUID().toString(),
                            localFilePath = path,
                            originalUriString = uri.toString()
                        )
                    } else null
                }
                if (imported.isNotEmpty()) {
                    val combined = (photos + imported).take(9)
                    onConfigChange(config.copy(photoConfig = config.photoConfig.copy(photos = combined)))
                    selectedPhotoIndex = (combined.size - 1).coerceAtLeast(0)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Button(
            onClick = {
                multiPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pick_photos_btn")
        ) {
            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (photos.isEmpty()) "Import Photos from Device" else "Add More Photos (${photos.size}/9)")
        }

        if (photos.isNotEmpty()) {
            Text("Selected Photos (tap to crop & position)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                photos.forEachIndexed { idx, item ->
                    val isSel = idx == selectedPhotoIndex.coerceIn(0, photos.lastIndex)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSel) 2.5.dp else 1.dp,
                                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedPhotoIndex = idx }
                        ) {
                            Image(
                                painter = rememberAsyncImagePainter(File(item.localFilePath)),
                                contentDescription = "Photo ${idx + 1}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val list = photos.toMutableList()
                                        val moved = list.removeAt(idx)
                                        list.add(idx - 1, moved)
                                        onConfigChange(config.copy(photoConfig = config.photoConfig.copy(photos = list)))
                                        selectedPhotoIndex = idx - 1
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Move left", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    val list = photos.toMutableList().apply { removeAt(idx) }
                                    onConfigChange(config.copy(photoConfig = config.photoConfig.copy(photos = list)))
                                    selectedPhotoIndex = selectedPhotoIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove photo", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (idx < photos.lastIndex) {
                                        val list = photos.toMutableList()
                                        val moved = list.removeAt(idx)
                                        list.add(idx + 1, moved)
                                        onConfigChange(config.copy(photoConfig = config.photoConfig.copy(photos = list)))
                                        selectedPhotoIndex = idx + 1
                                    }
                                },
                                enabled = idx < photos.lastIndex,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Move right", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            val activeIdx = selectedPhotoIndex.coerceIn(0, photos.lastIndex)
            val activePhoto = photos[activeIdx]

            fun updateActive(transform: (PhotoItemConfig) -> PhotoItemConfig) {
                val updated = photos.toMutableList()
                updated[activeIdx] = transform(activePhoto)
                onConfigChange(config.copy(photoConfig = config.photoConfig.copy(photos = updated)))
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Photo #${activeIdx + 1} Framing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row {
                            IconButton(
                                onClick = { updateActive { it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f) } }
                            ) {
                                Icon(Icons.Filled.RotateRight, contentDescription = "Rotate 90 degrees")
                            }
                            OutlinedButton(
                                onClick = {
                                    updateActive {
                                        it.copy(
                                            displayMode = PhotoDisplayMode.CENTER_CROP,
                                            zoom = 1.0f,
                                            offsetX = 0f,
                                            offsetY = 0f,
                                            rotationDegrees = 0f
                                        )
                                    }
                                }
                            ) { Text("Reset") }
                        }
                    }

                    Text("Display Mode", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PhotoDisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = activePhoto.displayMode == mode,
                                onClick = { updateActive { it.copy(displayMode = mode) } },
                                label = { Text(mode.displayName) }
                            )
                        }
                    }

                    LabeledSlider("Zoom / Scale", "${(activePhoto.zoom * 100).roundToInt()}%", activePhoto.zoom, 0.5f..4.0f) { v ->
                        updateActive { it.copy(zoom = v) }
                    }
                    LabeledSlider("Horizontal Position", "${(activePhoto.offsetX * 100).roundToInt()}%", activePhoto.offsetX, -1f..1f) { v ->
                        updateActive { it.copy(offsetX = v) }
                    }
                    LabeledSlider("Vertical Position", "${(activePhoto.offsetY * 100).roundToInt()}%", activePhoto.offsetY, -1f..1f) { v ->
                        updateActive { it.copy(offsetY = v) }
                    }
                    LabeledSlider("Rotation", "${activePhoto.rotationDegrees.roundToInt()}°", activePhoto.rotationDegrees, 0f..360f) { v ->
                        updateActive { it.copy(rotationDegrees = v) }
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoLayoutSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val pc = config.photoConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Photo Grid & Collage Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PhotoLayout.entries.forEach { layout ->
                FilterChip(
                    selected = pc.layout == layout,
                    onClick = { onConfigChange(config.copy(photoConfig = pc.copy(layout = layout))) },
                    label = { Text(layout.displayName) }
                )
            }
        }

        LabeledSlider("Grid Spacing", "${pc.spacingDp.roundToInt()} dp", pc.spacingDp, 0f..24f) {
            onConfigChange(config.copy(photoConfig = pc.copy(spacingDp = it)))
        }
        LabeledSlider("Outer Margin", "${pc.marginDp.roundToInt()} dp", pc.marginDp, 0f..28f) {
            onConfigChange(config.copy(photoConfig = pc.copy(marginDp = it)))
        }
        LabeledSlider("Photo Corner Radius", "${pc.innerCornerRadiusDp.roundToInt()} dp", pc.innerCornerRadiusDp, 0f..32f) {
            onConfigChange(config.copy(photoConfig = pc.copy(innerCornerRadiusDp = it)))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Photo Drop Shadow", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = pc.photoShadowEnabled,
                onCheckedChange = { onConfigChange(config.copy(photoConfig = pc.copy(photoShadowEnabled = it))) }
            )
        }
        if (pc.photoShadowEnabled) {
            LabeledSlider("Shadow Softness", "${pc.photoShadowRadiusDp.roundToInt()} dp", pc.photoShadowRadiusDp, 2f..16f) {
                onConfigChange(config.copy(photoConfig = pc.copy(photoShadowRadiusDp = it)))
            }
        }
    }
}

@Composable
fun PhotoOverlaySection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit,
    onPickOverlayColor: () -> Unit
) {
    val pc = config.photoConfig
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Photo Tint Overlay", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        ColorSwatchRowButton("Overlay Color", pc.overlayColor, onClick = onPickOverlayColor)
        LabeledSlider("Overlay Opacity", "${(pc.overlayOpacity * 100).roundToInt()}%", pc.overlayOpacity, 0f..0.75f) {
            onConfigChange(config.copy(photoConfig = pc.copy(overlayOpacity = it)))
        }
    }
}

@Composable
fun PhotoTextAndDecorationSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit,
    onPickCaptionColor: () -> Unit,
    onPickDecorationColor: () -> Unit
) {
    val pc = config.photoConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Optional Caption", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = pc.captionText,
            onValueChange = { onConfigChange(config.copy(photoConfig = pc.copy(captionText = it))) },
            label = { Text("Caption Text") },
            placeholder = { Text("e.g., Sunday morning") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FontStyleSelectorRow(
            selectedFont = config.fontStyle,
            onSelectFont = { onConfigChange(config.copy(fontStyle = it)) }
        )
        ColorSwatchRowButton("Caption Color", pc.captionColor, onClick = onPickCaptionColor)
        LabeledSlider("Caption Size", "${pc.captionSizeSp.roundToInt()} sp", pc.captionSizeSp, 11f..28f) {
            onConfigChange(config.copy(photoConfig = pc.copy(captionSizeSp = it)))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptionPosition.entries.forEach { pos ->
                FilterChip(
                    selected = pc.captionPosition == pos,
                    onClick = { onConfigChange(config.copy(photoConfig = pc.copy(captionPosition = pos))) },
                    label = { Text(pos.displayName) }
                )
            }
        }

        Text("Decorative Accents", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetDecoration.entries.forEach { dec ->
                FilterChip(
                    selected = pc.decoration == dec,
                    onClick = { onConfigChange(config.copy(photoConfig = pc.copy(decoration = dec))) },
                    label = { Text(dec.displayName) }
                )
            }
        }
        if (pc.decoration != WidgetDecoration.NONE) {
            ColorSwatchRowButton("Decoration Color", pc.decorationColor, onClick = onPickDecorationColor)
        }
    }
}

@Composable
internal fun LabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValueChange, valueRange = range)
    }
}
