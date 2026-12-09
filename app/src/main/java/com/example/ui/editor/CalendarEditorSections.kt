package com.example.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CalendarHighlightStyle
import com.example.model.CalendarLayout
import com.example.model.WidgetConfig
import com.example.model.WidgetTextAlignment
import com.example.ui.components.ColorSwatchRowButton
import com.example.ui.components.FontStyleSelectorRow
import kotlin.math.roundToInt

@Composable
fun CalendarLayoutSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val cal = config.calendarConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Calendar Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CalendarLayout.entries.forEach { layout ->
                FilterChip(
                    selected = cal.layout == layout,
                    onClick = { onConfigChange(config.copy(calendarConfig = cal.copy(layout = layout))) },
                    label = { Text(layout.displayName) }
                )
            }
        }

        Text("Today Highlight Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CalendarHighlightStyle.entries.forEach { style ->
                FilterChip(
                    selected = cal.highlightStyle == style,
                    onClick = { onConfigChange(config.copy(calendarConfig = cal.copy(highlightStyle = style))) },
                    label = { Text(style.displayName) }
                )
            }
        }

        Text("Header Alignment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WidgetTextAlignment.entries.forEach { align ->
                FilterChip(
                    selected = cal.alignment == align,
                    onClick = { onConfigChange(config.copy(calendarConfig = cal.copy(alignment = align))) },
                    label = { Text(align.displayName) }
                )
            }
        }

        LabeledSlider("Grid Spacing", "${cal.cellSpacingDp.roundToInt()} dp", cal.cellSpacingDp, 0f..14f) {
            onConfigChange(config.copy(calendarConfig = cal.copy(cellSpacingDp = it)))
        }
    }
}

@Composable
fun CalendarDateSettingsSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val cal = config.calendarConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("First Day of Week", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7 to "Sunday", 1 to "Monday", 6 to "Saturday").forEach { (dayVal, label) ->
                FilterChip(
                    selected = cal.firstDayOfWeek == dayVal,
                    onClick = { onConfigChange(config.copy(calendarConfig = cal.copy(firstDayOfWeek = dayVal))) },
                    label = { Text(label) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Show Month Title", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = cal.showMonthTitle,
                onCheckedChange = { onConfigChange(config.copy(calendarConfig = cal.copy(showMonthTitle = it))) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Show Weekday Labels", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = cal.showWeekdayLabels,
                onCheckedChange = { onConfigChange(config.copy(calendarConfig = cal.copy(showWeekdayLabels = it))) }
            )
        }

        Text("Highlight a Marked Day (optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = cal.selectedDayOfMonth == null,
                onClick = { onConfigChange(config.copy(calendarConfig = cal.copy(selectedDayOfMonth = null))) },
                label = { Text("None") }
            )
            (1..31).forEach { day ->
                FilterChip(
                    selected = cal.selectedDayOfMonth == day,
                    onClick = { onConfigChange(config.copy(calendarConfig = cal.copy(selectedDayOfMonth = day))) },
                    label = { Text(day.toString()) }
                )
            }
        }
    }
}

@Composable
fun CalendarTypographySection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val cal = config.calendarConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FontStyleSelectorRow(
            selectedFont = config.fontStyle,
            onSelectFont = { onConfigChange(config.copy(fontStyle = it)) }
        )
        LabeledSlider("Month Title Size", "${cal.monthTitleSizeSp.roundToInt()} sp", cal.monthTitleSizeSp, 12f..28f) {
            onConfigChange(config.copy(calendarConfig = cal.copy(monthTitleSizeSp = it)))
        }
        LabeledSlider("Date Number Size", "${cal.dateSizeSp.roundToInt()} sp", cal.dateSizeSp, 9f..20f) {
            onConfigChange(config.copy(calendarConfig = cal.copy(dateSizeSp = it)))
        }
    }
}

@Composable
fun CalendarColorsSection(
    config: WidgetConfig,
    onPickColor: (String, Long, (WidgetConfig, Long) -> WidgetConfig) -> Unit
) {
    val cal = config.calendarConfig
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Calendar Element Colors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        ColorSwatchRowButton("Month Title", cal.monthTitleColor) {
            onPickColor("Month Title", cal.monthTitleColor) { cfg, c -> cfg.copy(calendarConfig = cfg.calendarConfig.copy(monthTitleColor = c)) }
        }
        ColorSwatchRowButton("Weekday Labels", cal.weekdayLabelColor) {
            onPickColor("Weekday Labels", cal.weekdayLabelColor) { cfg, c -> cfg.copy(calendarConfig = cfg.calendarConfig.copy(weekdayLabelColor = c)) }
        }
        ColorSwatchRowButton("Date Numbers", cal.dateNumberColor) {
            onPickColor("Date Numbers", cal.dateNumberColor) { cfg, c -> cfg.copy(calendarConfig = cfg.calendarConfig.copy(dateNumberColor = c)) }
        }
        ColorSwatchRowButton("Today Highlight Fill", cal.todayHighlightBgColor) {
            onPickColor("Today Highlight Fill", cal.todayHighlightBgColor) { cfg, c -> cfg.copy(calendarConfig = cfg.calendarConfig.copy(todayHighlightBgColor = c)) }
        }
        ColorSwatchRowButton("Today Highlight Text", cal.todayHighlightTextColor) {
            onPickColor("Today Highlight Text", cal.todayHighlightTextColor) { cfg, c -> cfg.copy(calendarConfig = cfg.calendarConfig.copy(todayHighlightTextColor = c)) }
        }
        ColorSwatchRowButton("Marked Date Fill", cal.selectedDateBgColor) {
            onPickColor("Marked Date Fill", cal.selectedDateBgColor) { cfg, c -> cfg.copy(calendarConfig = cfg.calendarConfig.copy(selectedDateBgColor = c)) }
        }
        ColorSwatchRowButton("Marked Date Text", cal.selectedDateTextColor) {
            onPickColor("Marked Date Text", cal.selectedDateTextColor) { cfg, c -> cfg.copy(calendarConfig = cfg.calendarConfig.copy(selectedDateTextColor = c)) }
        }
    }
}
