package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BackgroundStyle
import com.example.model.BackgroundType
import com.example.model.BorderConfig
import com.example.model.BorderStyle
import com.example.model.GradientStop
import com.example.model.WidgetConfig
import com.example.model.WidgetFontStyle
import com.example.model.WidgetShape
import com.example.model.WidgetSizePreset
import com.example.renderer.MusicPlaybackSnapshot
import com.example.renderer.WidgetBitmapRenderer
import com.example.renderer.WidgetShapePathBuilder
import java.time.ZonedDateTime
import kotlin.math.roundToInt

/**
 * Unified Live Preview Surface backed directly by WidgetBitmapRenderer so editor previews
 * and real home-screen widgets use the exact same rendering engine.
 */
@Composable
fun WidgetPreviewSurface(
    config: WidgetConfig,
    nowDateTime: ZonedDateTime,
    musicSnapshot: MusicPlaybackSnapshot,
    showTransparencyGrid: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewBitmap: Bitmap = remember(config, nowDateTime.minute, nowDateTime.hour, nowDateTime.dayOfMonth, musicSnapshot) {
        val aspect = config.effectiveAspectRatio().coerceIn(0.45f, 2.3f)
        val base = 520
        val w = if (aspect >= 1f) base else (base * aspect).roundToInt().coerceAtLeast(240)
        val h = if (aspect >= 1f) (base / aspect).roundToInt().coerceAtLeast(240) else base
        WidgetBitmapRenderer.renderWidgetBitmap(
            context = context,
            config = config,
            widthPx = w,
            heightPx = h,
            nowDateTime = nowDateTime,
            musicSnapshot = musicSnapshot
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (showTransparencyGrid) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val step = 16.dp.toPx()
                val cols = (size.width / step).toInt() + 1
                val rows = (size.height / step).toInt() + 1
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        if ((r + c) % 2 == 0) {
                            drawRect(
                                color = Color.Gray.copy(alpha = 0.08f),
                                topLeft = Offset(c * step, r * step),
                                size = androidx.compose.ui.geometry.Size(step, step)
                            )
                        }
                    }
                }
            }
        }
        Image(
            bitmap = previewBitmap.asImageBitmap(),
            contentDescription = "${config.name} widget preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        )
    }
}

@Composable
fun WidgetThumbnailBitmap(
    config: WidgetConfig,
    nowDateTime: ZonedDateTime = ZonedDateTime.now(),
    musicSnapshot: MusicPlaybackSnapshot = MusicPlaybackSnapshot(source = config.musicConfig.source),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bmp = remember(config, nowDateTime.dayOfMonth, nowDateTime.minute, musicSnapshot) {
        val aspect = config.effectiveAspectRatio().coerceIn(0.5f, 2.2f)
        val base = 300
        val w = if (aspect >= 1f) base else (base * aspect).roundToInt().coerceAtLeast(150)
        val h = if (aspect >= 1f) (base / aspect).roundToInt().coerceAtLeast(150) else base
        WidgetBitmapRenderer.renderWidgetBitmap(
            context = context,
            config = config,
            widthPx = w,
            heightPx = h,
            nowDateTime = nowDateTime,
            musicSnapshot = musicSnapshot
        )
    }
    Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription = "${config.name} thumbnail",
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShapeAndBorderSection(
    selectedShape: WidgetShape,
    sizePreset: WidgetSizePreset,
    cornerRadiusDp: Float,
    border: BorderConfig,
    onSelectShape: (WidgetShape) -> Unit,
    onSelectSizePreset: (WidgetSizePreset) -> Unit,
    onCornerRadiusChange: (Float) -> Unit,
    onBorderChange: (BorderConfig) -> Unit,
    onPickBorderColor: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Widget Shape", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            maxItemsInEachRow = 3
        ) {
            WidgetShape.entries.forEach { shape ->
                val isSelected = shape == selectedShape
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.31f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectShape(shape) }
                        .testTag("shape_option_${shape.name.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ShapeGlyphPreview(
                            shape = shape,
                            fillColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            strokeColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = shape.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (selectedShape.isRectangular) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Corner Radius", style = MaterialTheme.typography.titleSmall)
                    Text("${cornerRadiusDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = cornerRadiusDp,
                    onValueChange = onCornerRadiusChange,
                    valueRange = 0f..48f
                )
            }
        }

        Text("Home Screen Grid Size", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetSizePreset.entries.forEach { preset ->
                FilterChip(
                    selected = preset == sizePreset,
                    onClick = { onSelectSizePreset(preset) },
                    label = { Text(preset.displayName) }
                )
            }
        }

        Text("Border", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(if (border.enabled) "Border Enabled" else "No Border", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = border.enabled,
                onCheckedChange = { onBorderChange(border.copy(enabled = it)) },
                modifier = Modifier.testTag("border_enable_switch")
            )
        }

        if (border.enabled) {
            ColorSwatchRowButton(
                label = "Border Color",
                colorLong = border.color,
                onClick = onPickBorderColor
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BorderStyle.entries.forEach { style ->
                    FilterChip(
                        selected = border.style == style,
                        onClick = { onBorderChange(border.copy(style = style)) },
                        label = { Text(style.displayName) }
                    )
                }
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Thickness", style = MaterialTheme.typography.titleSmall)
                    Text("${border.thicknessDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = border.thicknessDp,
                    onValueChange = { onBorderChange(border.copy(thicknessDp = it)) },
                    valueRange = 1f..14f
                )
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Border Opacity", style = MaterialTheme.typography.titleSmall)
                    Text("${(border.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = border.opacity,
                    onValueChange = { onBorderChange(border.copy(opacity = it)) },
                    valueRange = 0.05f..1f
                )
            }
        }
    }
}

@Composable
private fun ShapeGlyphPreview(
    shape: WidgetShape,
    fillColor: Color,
    strokeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val ratio = shape.aspectRatio.coerceIn(0.5f, 2.0f)
        val avail = size.minDimension * 0.86f
        val w = if (ratio >= 1f) avail else avail * ratio
        val h = if (ratio >= 1f) avail / ratio else avail
        val left = (size.width - w) / 2f
        val top = (size.height - h) / 2f
        val rect = RectF(left, top, left + w, top + h)
        val corner = minOf(w, h) * shape.defaultCornerFraction
        val androidPath = WidgetShapePathBuilder.buildPath(shape, rect, corner)
        val composePath = androidPath.asComposePath()
        drawPath(composePath, color = fillColor.copy(alpha = 0.25f), style = Fill)
        drawPath(composePath, color = strokeColor, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun BackgroundAndGradientSection(
    background: BackgroundStyle,
    onBackgroundChange: (BackgroundStyle) -> Unit,
    onPickSolidColor: () -> Unit,
    onPickGradientStopColor: (Int) -> Unit
) {
    var selectedStopIndex by remember { mutableIntStateOf(0) }
    val stops = background.gradientStops

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Background Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BackgroundType.entries.forEach { type ->
                FilterChip(
                    selected = background.type == type,
                    onClick = { onBackgroundChange(background.copy(type = type)) },
                    label = { Text(type.displayName) }
                )
            }
        }

        when (background.type) {
            BackgroundType.SOLID -> {
                ColorSwatchRowButton(
                    label = "Background Color",
                    colorLong = background.solidColor,
                    onClick = onPickSolidColor
                )
            }

            BackgroundType.LINEAR_GRADIENT,
            BackgroundType.RADIAL_GRADIENT -> {
                val sorted = stops.sortedBy { it.position }
                val brushColors = if (sorted.size >= 2) sorted.map { Color(it.color) } else listOf(Color(background.solidColor), Color(background.solidColor))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(brushColors))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Gradient Stops (${stops.size}/5)", style = MaterialTheme.typography.titleSmall)
                    if (stops.size < 5) {
                        IconButton(
                            onClick = {
                                val nextStop = GradientStop(
                                    position = 0.5f,
                                    color = stops.lastOrNull()?.color ?: 0xFFA8D8EA
                                )
                                val updated = (stops + nextStop).sortedBy { it.position }
                                onBackgroundChange(background.copy(gradientStops = updated))
                                selectedStopIndex = updated.indexOf(nextStop).coerceAtLeast(0)
                            }
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add gradient stop")
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stops.forEachIndexed { idx, stop ->
                        val isSel = idx == selectedStopIndex
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedStopIndex = idx },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(stop.color))
                                        .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                                )
                            },
                            label = { Text("Stop ${idx + 1} (${(stop.position * 100).roundToInt()}%)") }
                        )
                    }
                }

                val safeIdx = selectedStopIndex.coerceIn(0, stops.lastIndex.coerceAtLeast(0))
                val activeStop = stops.getOrNull(safeIdx)
                if (activeStop != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ColorSwatchRowButton(
                            label = "Edit Stop ${safeIdx + 1} Color",
                            colorLong = activeStop.color,
                            onClick = { onPickGradientStopColor(safeIdx) },
                            modifier = Modifier.weight(1f)
                        )
                        if (stops.size > 2) {
                            IconButton(
                                onClick = {
                                    val updated = stops.toMutableList().apply { removeAt(safeIdx) }
                                    selectedStopIndex = (safeIdx - 1).coerceAtLeast(0)
                                    onBackgroundChange(background.copy(gradientStops = updated))
                                }
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove stop")
                            }
                        }
                    }
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Stop Position", style = MaterialTheme.typography.titleSmall)
                            Text("${(activeStop.position * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        }
                        Slider(
                            value = activeStop.position,
                            onValueChange = { pos ->
                                val updated = stops.toMutableList()
                                updated[safeIdx] = activeStop.copy(position = pos)
                                onBackgroundChange(background.copy(gradientStops = updated))
                            }
                        )
                    }
                }

                if (background.type == BackgroundType.LINEAR_GRADIENT) {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Gradient Angle", style = MaterialTheme.typography.titleSmall)
                            Text("${background.gradientAngle.roundToInt()}°", style = MaterialTheme.typography.labelSmall)
                        }
                        Slider(
                            value = background.gradientAngle,
                            onValueChange = { onBackgroundChange(background.copy(gradientAngle = it)) },
                            valueRange = 0f..360f
                        )
                    }
                }
            }

            BackgroundType.TRANSPARENT -> {
                Text(
                    text = "Widget background is transparent so your wallpaper shows through.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (background.type != BackgroundType.TRANSPARENT) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Background Opacity", style = MaterialTheme.typography.titleSmall)
                    Text("${(background.opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = background.opacity,
                    onValueChange = { onBackgroundChange(background.copy(opacity = it)) },
                    valueRange = 0.05f..1f
                )
            }
        }
    }
}

@Composable
fun FontStyleSelectorRow(
    selectedFont: WidgetFontStyle,
    onSelectFont: (WidgetFontStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Font Family", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetFontStyle.entries.forEach { font ->
                FilterChip(
                    selected = font == selectedFont,
                    onClick = { onSelectFont(font) },
                    label = { Text(font.displayName) }
                )
            }
        }
    }
}
