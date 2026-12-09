package com.example.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AnalogClockStyle
import com.example.model.AnalogHandStyle
import com.example.model.ClockType
import com.example.model.DigitalClockLayout
import com.example.model.WidgetConfig
import com.example.model.WidgetDecoration
import com.example.model.WidgetTextAlignment
import com.example.ui.components.ColorSwatchRowButton
import com.example.ui.components.FontStyleSelectorRow
import kotlin.math.roundToInt

@Composable
fun ClockStyleSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val cc = config.clockConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Clock Type", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ClockType.entries.forEachIndexed { idx, type ->
                SegmentedButton(
                    selected = cc.clockType == type,
                    onClick = { onConfigChange(config.copy(clockConfig = cc.copy(clockType = type))) },
                    shape = SegmentedButtonDefaults.itemShape(idx, ClockType.entries.size)
                ) {
                    Text(type.displayName)
                }
            }
        }

        if (cc.clockType == ClockType.DIGITAL) {
            Text("Digital Layout", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DigitalClockLayout.entries.forEach { layout ->
                    FilterChip(
                        selected = cc.digitalLayout == layout,
                        onClick = { onConfigChange(config.copy(clockConfig = cc.copy(digitalLayout = layout))) },
                        label = { Text(layout.displayName) }
                    )
                }
            }

            Text("Time Format", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cc.use24HourFormat == null,
                    onClick = { onConfigChange(config.copy(clockConfig = cc.copy(use24HourFormat = null))) },
                    label = { Text("System") }
                )
                FilterChip(
                    selected = cc.use24HourFormat == false,
                    onClick = { onConfigChange(config.copy(clockConfig = cc.copy(use24HourFormat = false))) },
                    label = { Text("12-Hour") }
                )
                FilterChip(
                    selected = cc.use24HourFormat == true,
                    onClick = { onConfigChange(config.copy(clockConfig = cc.copy(use24HourFormat = true))) },
                    label = { Text("24-Hour") }
                )
            }

            if (cc.use24HourFormat != true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Show AM / PM", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = cc.showAmPm,
                        onCheckedChange = { onConfigChange(config.copy(clockConfig = cc.copy(showAmPm = it))) }
                    )
                }
            }
        } else {
            Text("Clock Face & Markers", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalogClockStyle.entries.forEach { style ->
                    FilterChip(
                        selected = cc.analogStyle == style,
                        onClick = { onConfigChange(config.copy(clockConfig = cc.copy(analogStyle = style))) },
                        label = { Text(style.displayName) }
                    )
                }
            }

            Text("Hand Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalogHandStyle.entries.forEach { hand ->
                    FilterChip(
                        selected = cc.handStyle == hand,
                        onClick = { onConfigChange(config.copy(clockConfig = cc.copy(handStyle = hand))) },
                        label = { Text(hand.displayName) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Show Second Hand", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = cc.showSecondsHandOrColon,
                    onCheckedChange = { onConfigChange(config.copy(clockConfig = cc.copy(showSecondsHandOrColon = it))) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Show Date", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = cc.showDate,
                onCheckedChange = { onConfigChange(config.copy(clockConfig = cc.copy(showDate = it))) }
            )
        }
    }
}

@Composable
fun ClockLayoutSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val cc = config.clockConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Alignment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetTextAlignment.entries.forEach { align ->
                FilterChip(
                    selected = cc.alignment == align,
                    onClick = { onConfigChange(config.copy(clockConfig = cc.copy(alignment = align))) },
                    label = { Text(align.displayName) }
                )
            }
        }
        LabeledSlider("Element Spacing", "${cc.elementSpacingDp.roundToInt()} dp", cc.elementSpacingDp, 0f..24f) {
            onConfigChange(config.copy(clockConfig = cc.copy(elementSpacingDp = it)))
        }
        Text("Decorations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetDecoration.entries.forEach { dec ->
                FilterChip(
                    selected = cc.decoration == dec,
                    onClick = { onConfigChange(config.copy(clockConfig = cc.copy(decoration = dec))) },
                    label = { Text(dec.displayName) }
                )
            }
        }
    }
}

@Composable
fun ClockTypographySection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val cc = config.clockConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FontStyleSelectorRow(
            selectedFont = config.fontStyle,
            onSelectFont = { onConfigChange(config.copy(fontStyle = it)) }
        )
        LabeledSlider("Digit / Marker Size", "${cc.digitSizeSp.roundToInt()} sp", cc.digitSizeSp, 24f..68f) {
            onConfigChange(config.copy(clockConfig = cc.copy(digitSizeSp = it)))
        }
        Text("Font Weight", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(400 to "Regular", 600 to "SemiBold", 700 to "Bold").forEach { (weight, label) ->
                FilterChip(
                    selected = cc.fontWeightLevel == weight,
                    onClick = { onConfigChange(config.copy(clockConfig = cc.copy(fontWeightLevel = weight))) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
fun ClockColorsSection(
    config: WidgetConfig,
    onPickColor: (String, Long, (WidgetConfig, Long) -> WidgetConfig) -> Unit
) {
    val cc = config.clockConfig
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Clock Element Colors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (cc.clockType == com.example.model.ClockType.DIGITAL) {
            ColorSwatchRowButton("Digits Color", cc.digitColor) {
                onPickColor("Digits Color", cc.digitColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(digitColor = c)) }
            }
        } else {
            ColorSwatchRowButton("Clock Face", cc.clockFaceColor) {
                onPickColor("Clock Face", cc.clockFaceColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(clockFaceColor = c)) }
            }
            ColorSwatchRowButton("Hour Markers", cc.markerColor) {
                onPickColor("Hour Markers", cc.markerColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(markerColor = c)) }
            }
            ColorSwatchRowButton("Hour Hand", cc.hourHandColor) {
                onPickColor("Hour Hand", cc.hourHandColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(hourHandColor = c)) }
            }
            ColorSwatchRowButton("Minute Hand", cc.minuteHandColor) {
                onPickColor("Minute Hand", cc.minuteHandColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(minuteHandColor = c)) }
            }
            ColorSwatchRowButton("Second Hand", cc.secondHandColor) {
                onPickColor("Second Hand", cc.secondHandColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(secondHandColor = c)) }
            }
        }
        ColorSwatchRowButton("Date Label Color", cc.dateColor) {
            onPickColor("Date Color", cc.dateColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(dateColor = c)) }
        }
        if (cc.decoration != WidgetDecoration.NONE) {
            ColorSwatchRowButton("Decoration Color", cc.decorationColor) {
                onPickColor("Decoration Color", cc.decorationColor) { cfg, c -> cfg.copy(clockConfig = cfg.clockConfig.copy(decorationColor = c)) }
            }
        }
    }
}
