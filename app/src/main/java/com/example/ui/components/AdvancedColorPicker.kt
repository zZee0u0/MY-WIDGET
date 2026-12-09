package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ColorPaletteStore
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ColorSwatchRowButton(
    label: String,
    colorLong: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ColorUtils.toHexString(colorLong),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CheckerboardSwatch(colorLong = colorLong, modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
fun CheckerboardSwatch(
    colorLong: Long,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cell = 6.dp.toPx()
            val cols = (size.width / cell).toInt() + 1
            val rows = (size.height / cell).toInt() + 1
            for (r in 0..rows) {
                for (c in 0..cols) {
                    val light = (r + c) % 2 == 0
                    drawRect(
                        color = if (light) Color(0xFFEEEEEE) else Color(0xFFCCCCCC),
                        topLeft = Offset(c * cell, r * cell),
                        size = androidx.compose.ui.geometry.Size(cell, cell)
                    )
                }
            }
            drawRect(color = Color(colorLong))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvancedColorPickerSheet(
    title: String,
    initialColor: Long,
    paletteStore: ColorPaletteStore,
    onColorChanged: (Long) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onSaveCustomColor: (Long) -> Unit,
    onRecordRecent: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current

    val initialHsva = remember(initialColor) { ColorUtils.toHsva(initialColor) }
    var hue by remember { mutableFloatStateOf(initialHsva[0]) }
    var sat by remember { mutableFloatStateOf(initialHsva[1]) }
    var value by remember { mutableFloatStateOf(initialHsva[2]) }
    var alpha by remember { mutableFloatStateOf(initialHsva[3]) }

    val currentColor = remember(hue, sat, value, alpha) {
        ColorUtils.fromHsva(hue, sat, value, alpha)
    }

    var hexInput by remember { mutableStateOf(ColorUtils.toHexString(initialColor)) }
    var hexError by remember { mutableStateOf(false) }
    var pickerTab by remember { mutableIntStateOf(0) } // 0 = Wheel, 1 = Sliders (RGB/HSV), 2 = Swatches

    fun applyNewColor(newColor: Long, updateHexField: Boolean = true) {
        val hsva = ColorUtils.toHsva(newColor)
        hue = hsva[0]
        sat = hsva[1]
        value = hsva[2]
        alpha = hsva[3]
        if (updateHexField) {
            hexInput = ColorUtils.toHexString(newColor)
            hexError = false
        }
        onColorChanged(newColor)
    }

    LaunchedEffect(hue, sat, value, alpha) {
        val c = ColorUtils.fromHsva(hue, sat, value, alpha)
        onColorChanged(c)
        if (!hexError) {
            val formatted = ColorUtils.toHexString(c)
            if (ColorUtils.parseHex(hexInput) != c) {
                hexInput = formatted
            }
        }
    }

    val isFavorite = paletteStore.favoriteColors.contains(currentColor)

    ModalBottomSheet(
        onDismissRequest = {
            onRecordRecent(currentColor)
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Old -> New split preview and Favorite/Save/Reset actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = ColorUtils.toHexString(currentColor),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onToggleFavorite(currentColor) },
                        modifier = Modifier.testTag("color_favorite_btn")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite color",
                            tint = if (isFavorite) Color(0xFFE0A82E) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onSaveCustomColor(currentColor) },
                        modifier = Modifier.testTag("color_save_custom_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Save custom swatch"
                        )
                    }
                    IconButton(
                        onClick = { applyNewColor(initialColor) },
                        modifier = Modifier.testTag("color_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reset color"
                        )
                    }
                }
            }

            // Old vs New Color Comparison Bar + HEX Copy/Paste
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .width(104.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(Color(initialColor))
                            .clickable { applyNewColor(initialColor) }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(Color(currentColor))
                    )
                }

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.uppercase()
                        val parsed = ColorUtils.parseHex(raw)
                        if (parsed != null) {
                            hexError = false
                            applyNewColor(parsed, updateHexField = false)
                        } else {
                            hexError = true
                        }
                    },
                    label = { Text("HEX") },
                    singleLine = true,
                    isError = hexError,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hex_color_input"),
                    trailingIcon = {
                        Row {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(ColorUtils.toHexString(currentColor)))
                                }
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy HEX", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    val pasted = clipboard.getText()?.text
                                    if (!pasted.isNullOrBlank()) {
                                        val parsed = ColorUtils.parseHex(pasted)
                                        if (parsed != null) applyNewColor(parsed)
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "Paste HEX", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                )
            }

            // Tab Switcher: Wheel / Sliders (RGB & HSV) / Swatches
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Wheel", "RGB & HSV", "Swatches").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = pickerTab == idx,
                        onClick = { pickerTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                        modifier = Modifier.testTag("color_tab_$idx")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            when (pickerTab) {
                0 -> {
                    // ibis Paint X inspired HSV Color Wheel (Hue Ring + SV Square)
                    IbisHsvColorWheel(
                        hue = hue,
                        saturation = sat,
                        value = value,
                        onHueChanged = { hue = it },
                        onSatValueChanged = { s, v ->
                            sat = s
                            value = v
                        },
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .aspectRatio(1f)
                            .align(Alignment.CenterHorizontally)
                    )

                    LabeledColorSlider(
                        label = "Opacity",
                        valueText = "${(alpha * 100).roundToInt()}%",
                        value = alpha,
                        onValueChange = { alpha = it },
                        trackBrush = Brush.horizontalGradient(
                            listOf(
                                Color(ColorUtils.fromHsva(hue, sat, value, 0f)),
                                Color(ColorUtils.fromHsva(hue, sat, value, 1f))
                            )
                        )
                    )
                }

                1 -> {
                    // Full HSV + Opacity + RGB Controls
                    Text("HSV & Opacity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    LabeledColorSlider(
                        label = "Hue",
                        valueText = "${hue.roundToInt()}°",
                        value = hue / 360f,
                        onValueChange = { hue = (it * 360f).coerceIn(0f, 360f) },
                        trackBrush = Brush.horizontalGradient(
                            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                        )
                    )
                    LabeledColorSlider(
                        label = "Saturation",
                        valueText = "${(sat * 100).roundToInt()}%",
                        value = sat,
                        onValueChange = { sat = it },
                        trackBrush = Brush.horizontalGradient(
                            listOf(
                                Color(ColorUtils.fromHsva(hue, 0f, value, 1f)),
                                Color(ColorUtils.fromHsva(hue, 1f, value, 1f))
                            )
                        )
                    )
                    LabeledColorSlider(
                        label = "Brightness",
                        valueText = "${(value * 100).roundToInt()}%",
                        value = value,
                        onValueChange = { value = it },
                        trackBrush = Brush.horizontalGradient(
                            listOf(Color.Black, Color(ColorUtils.fromHsva(hue, sat, 1f, 1f)))
                        )
                    )
                    LabeledColorSlider(
                        label = "Opacity",
                        valueText = "${(alpha * 100).roundToInt()}%",
                        value = alpha,
                        onValueChange = { alpha = it },
                        trackBrush = Brush.horizontalGradient(
                            listOf(
                                Color(ColorUtils.fromHsva(hue, sat, value, 0f)),
                                Color(ColorUtils.fromHsva(hue, sat, value, 1f))
                            )
                        )
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("RGB Channels", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val intColor = currentColor.toInt()
                    val r = AndroidColor.red(intColor)
                    val g = AndroidColor.green(intColor)
                    val b = AndroidColor.blue(intColor)
                    val a = AndroidColor.alpha(intColor)

                    LabeledColorSlider(
                        label = "Red",
                        valueText = r.toString(),
                        value = r / 255f,
                        onValueChange = { applyNewColor(ColorUtils.fromRgba((it * 255).roundToInt(), g, b, a)) },
                        trackBrush = Brush.horizontalGradient(listOf(Color(0, g, b), Color(255, g, b)))
                    )
                    LabeledColorSlider(
                        label = "Green",
                        valueText = g.toString(),
                        value = g / 255f,
                        onValueChange = { applyNewColor(ColorUtils.fromRgba(r, (it * 255).roundToInt(), b, a)) },
                        trackBrush = Brush.horizontalGradient(listOf(Color(r, 0, b), Color(r, 255, b)))
                    )
                    LabeledColorSlider(
                        label = "Blue",
                        valueText = b.toString(),
                        value = b / 255f,
                        onValueChange = { applyNewColor(ColorUtils.fromRgba(r, g, (it * 255).roundToInt(), a)) },
                        trackBrush = Brush.horizontalGradient(listOf(Color(r, g, 0), Color(r, g, 255)))
                    )
                }

                2 -> {
                    if (paletteStore.recentColors.isNotEmpty()) {
                        SwatchGroupSection("Recent Colors", paletteStore.recentColors, currentColor) { applyNewColor(it) }
                    }
                    if (paletteStore.favoriteColors.isNotEmpty()) {
                        SwatchGroupSection("Favorites", paletteStore.favoriteColors, currentColor) { applyNewColor(it) }
                    }
                    if (paletteStore.customColors.isNotEmpty()) {
                        SwatchGroupSection("Saved Custom Colors", paletteStore.customColors, currentColor) { applyNewColor(it) }
                    }
                    Text(
                        text = "Quick Shortcuts (or use Wheel/HEX for any color)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ColorUtils.moodPresets.forEach { group ->
                        SwatchGroupSection(group.name, group.colors, currentColor) { applyNewColor(it) }
                    }
                }
            }

            Button(
                onClick = {
                    onRecordRecent(currentColor)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_color_button")
            ) {
                Text("Use Color")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SwatchGroupSection(
    title: String,
    colors: List<Long>,
    selected: Long,
    onPick: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            colors.forEach { color ->
                val isSelected = color == selected
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onPick(color) }
                ) {
                    CheckerboardSwatch(colorLong = color, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun LabeledColorSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    trackBrush: Brush
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(trackBrush)
                    .border(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
            )
            Slider(
                value = value.coerceIn(0f, 1f),
                onValueChange = onValueChange,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.surface,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun IbisHsvColorWheel(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueChanged: (Float) -> Unit,
    onSatValueChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var draggingRing by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = min(size.width, size.height) / 2f
                        val ringWidth = outerR * 0.17f
                        val innerR = outerR - ringWidth - 8.dp.toPx()
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        val dist = hypot(dx, dy)
                        if (dist >= innerR) {
                            val angle = ((atan2(dy, dx) * 180.0 / PI) + 360.0) % 360.0
                            onHueChanged(angle.toFloat())
                        } else {
                            val sqHalf = innerR * 0.68f
                            val s = ((pos.x - (cx - sqHalf)) / (sqHalf * 2f)).coerceIn(0f, 1f)
                            val v = 1f - ((pos.y - (cy - sqHalf)) / (sqHalf * 2f)).coerceIn(0f, 1f)
                            onSatValueChanged(s, v)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outerR = min(size.width, size.height) / 2f
                            val ringWidth = outerR * 0.17f
                            val innerR = outerR - ringWidth - 6.dp.toPx()
                            draggingRing = hypot(pos.x - cx, pos.y - cy) >= innerR
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pos = change.position
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outerR = min(size.width, size.height) / 2f
                            val ringWidth = outerR * 0.17f
                            val innerR = outerR - ringWidth - 8.dp.toPx()
                            if (draggingRing) {
                                val angle = ((atan2(pos.y - cy, pos.x - cx) * 180.0 / PI) + 360.0) % 360.0
                                onHueChanged(angle.toFloat())
                            } else {
                                val sqHalf = innerR * 0.68f
                                val s = ((pos.x - (cx - sqHalf)) / (sqHalf * 2f)).coerceIn(0f, 1f)
                                val v = 1f - ((pos.y - (cy - sqHalf)) / (sqHalf * 2f)).coerceIn(0f, 1f)
                                onSatValueChanged(s, v)
                            }
                        }
                    )
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = min(size.width, size.height) / 2f
            val ringWidth = outerR * 0.17f
            val ringMidR = outerR - ringWidth / 2f
            val innerR = outerR - ringWidth - 8.dp.toPx()

            // Sweep gradient Hue Ring
            val hueColors = listOf(
                Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
            )
            drawCircle(
                brush = Brush.sweepGradient(hueColors, center = Offset(cx, cy)),
                radius = ringMidR,
                center = Offset(cx, cy),
                style = Stroke(width = ringWidth, cap = StrokeCap.Round)
            )

            // Hue Thumb
            val rad = Math.toRadians(hue.toDouble())
            val hueThumb = Offset(cx + ringMidR * cos(rad).toFloat(), cy + ringMidR * sin(rad).toFloat())
            drawCircle(color = Color.White, radius = ringWidth * 0.44f, center = hueThumb)
            drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = ringWidth * 0.44f, center = hueThumb, style = Stroke(2.dp.toPx()))

            // Inner Saturation/Value Square (ibis Paint X style)
            val sqHalf = innerR * 0.68f
            val sqTopLeft = Offset(cx - sqHalf, cy - sqHalf)
            val sqSize = androidx.compose.ui.geometry.Size(sqHalf * 2f, sqHalf * 2f)
            val pureHueColor = Color(ColorUtils.fromHsva(hue, 1f, 1f, 1f))

            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHueColor),
                    startX = sqTopLeft.x,
                    endX = sqTopLeft.x + sqSize.width
                ),
                topLeft = sqTopLeft,
                size = sqSize
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = sqTopLeft.y,
                    endY = sqTopLeft.y + sqSize.height
                ),
                topLeft = sqTopLeft,
                size = sqSize
            )
            drawRect(
                color = Color.Black.copy(alpha = 0.16f),
                topLeft = sqTopLeft,
                size = sqSize,
                style = Stroke(1.dp.toPx())
            )

            // SV Thumb
            val svX = sqTopLeft.x + saturation * sqSize.width
            val svY = sqTopLeft.y + (1f - value) * sqSize.height
            drawCircle(color = Color.White, radius = 8.dp.toPx(), center = Offset(svX, svY), style = Stroke(2.5.dp.toPx()))
            drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 10.dp.toPx(), center = Offset(svX, svY), style = Stroke(1.dp.toPx()))
        }
    }
}
