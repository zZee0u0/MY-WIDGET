package com.example.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BackgroundStyle
import com.example.model.ColorPaletteStore
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.music.MusicBridge
import com.example.renderer.MusicPlaybackSnapshot
import com.example.ui.components.AdvancedColorPickerSheet
import com.example.ui.components.BackgroundAndGradientSection
import com.example.ui.components.ShapeAndBorderSection
import com.example.ui.components.WidgetPreviewSurface
import com.example.widget.PinLaunchOutcome
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

data class ColorEditTarget(
    val title: String,
    val initialColor: Long,
    val onApply: (WidgetConfig, Long) -> WidgetConfig
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetEditorScreen(
    config: WidgetConfig,
    paletteStore: ColorPaletteStore,
    isConfiguringSystemWidget: Boolean = false,
    onConfigChange: (WidgetConfig) -> Unit,
    onSave: suspend (WidgetConfig) -> WidgetConfig,
    onPinToHomeScreen: suspend (WidgetConfig) -> PinLaunchOutcome,
    onConfirmConfigureWidget: suspend (WidgetConfig) -> Unit = {},
    onToggleFavoriteColor: (Long) -> Unit,
    onSaveCustomColor: (Long) -> Unit,
    onRecordRecentColor: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeColorTarget by remember { mutableStateOf<ColorEditTarget?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showManualPinInstructions by remember { mutableStateOf(false) }
    var selectedTab by remember(config.category) { mutableIntStateOf(0) }

    // Live clock/calendar ticker while editor is open
    var nowDateTime by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            nowDateTime = ZonedDateTime.now()
            delay(15_000L)
        }
    }

    // Live music snapshot when editing Music widget
    val musicSnapshot = remember(config.category, config.musicConfig.source, nowDateTime) {
        if (config.category == WidgetCategory.MUSIC) {
            MusicBridge.refreshExternalSessions(context)
            MusicBridge.snapshotFor(config.musicConfig.source)
        } else {
            MusicPlaybackSnapshot()
        }
    }

    val tabs = remember(config.category) {
        when (config.category) {
            WidgetCategory.PHOTO -> listOf("Photos", "Layout", "Shape & Border", "Background", "Text & Deco")
            WidgetCategory.CLOCK -> listOf("Clock Style", "Layout", "Typography", "Colors", "Background", "Shape & Border")
            WidgetCategory.CALENDAR -> listOf("Layout", "Date Settings", "Typography", "Colors", "Background", "Shape & Border")
            WidgetCategory.MUSIC -> listOf("Music Source", "Layout", "Controls", "Colors", "Background", "Shape & Border")
        }
    }

    fun openColorPicker(title: String, current: Long, apply: (WidgetConfig, Long) -> WidgetConfig) {
        activeColorTarget = ColorEditTarget(title, current, apply)
    }

    fun updateBg(bg: BackgroundStyle) {
        onConfigChange(config.copy(background = bg))
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = config.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(
                            onClick = { showRenameDialog = true },
                            modifier = Modifier.testTag("rename_widget_btn")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Rename widget")
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                onSave(config)
                                snackbarHostState.showSnackbar("Saved \"${config.name}\"")
                            }
                        },
                        modifier = Modifier.testTag("editor_save_icon_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save widget")
                    }
                }
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isConfiguringSystemWidget) {
                    Button(
                        onClick = { scope.launch { onConfirmConfigureWidget(config) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_system_widget_btn")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Apply Widget to Home Screen")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                onSave(config)
                                snackbarHostState.showSnackbar("Design saved to My Collection")
                            }
                        },
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("editor_save_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val outcome = onPinToHomeScreen(config)
                                when (outcome) {
                                    PinLaunchOutcome.REQUESTED_PIN_DIALOG -> {
                                        snackbarHostState.showSnackbar("Confirm placement on your home screen prompt")
                                    }
                                    PinLaunchOutcome.UNSUPPORTED_USE_MANUAL_PICKER -> {
                                        showManualPinInstructions = true
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(0.58f)
                            .testTag("editor_add_home_btn")
                    ) {
                        Icon(Icons.Filled.AddToHomeScreen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add to Home")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                WidgetPreviewSurface(
                    config = config,
                    nowDateTime = nowDateTime,
                    musicSnapshot = musicSnapshot
                )
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                edgePadding = 16.dp
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("editor_tab_$idx")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val safeTab = selectedTab.coerceIn(0, tabs.lastIndex)
                when (config.category) {
                    WidgetCategory.PHOTO -> when (safeTab) {
                        0 -> PhotoImportAndCropSection(config = config, onConfigChange = onConfigChange)
                        1 -> PhotoLayoutSection(config = config, onConfigChange = onConfigChange)
                        2 -> ShapeAndBorderSection(
                            selectedShape = config.shape,
                            sizePreset = config.sizePreset,
                            cornerRadiusDp = config.cornerRadiusDp,
                            border = config.border,
                            onSelectShape = { newShape ->
                                onConfigChange(config.copy(shape = newShape, sizePreset = newShape.recommendedSizePreset()))
                            },
                            onSelectSizePreset = { onConfigChange(config.copy(sizePreset = it)) },
                            onCornerRadiusChange = { onConfigChange(config.copy(cornerRadiusDp = it)) },
                            onBorderChange = { onConfigChange(config.copy(border = it)) },
                            onPickBorderColor = {
                                openColorPicker("Border Color", config.border.color) { cfg, c ->
                                    cfg.copy(border = cfg.border.copy(color = c))
                                }
                            }
                        )
                        3 -> {
                            BackgroundAndGradientSection(
                                background = config.background,
                                onBackgroundChange = ::updateBg,
                                onPickSolidColor = {
                                    openColorPicker("Background Color", config.background.solidColor) { cfg, c ->
                                        cfg.copy(background = cfg.background.copy(solidColor = c))
                                    }
                                },
                                onPickGradientStopColor = { stopIdx ->
                                    val stopColor = config.background.gradientStops.getOrNull(stopIdx)?.color ?: 0xFFA8D8EA
                                    openColorPicker("Gradient Stop ${stopIdx + 1}", stopColor) { cfg, c ->
                                        val stops = cfg.background.gradientStops.toMutableList()
                                        if (stopIdx in stops.indices) {
                                            stops[stopIdx] = stops[stopIdx].copy(color = c)
                                        }
                                        cfg.copy(background = cfg.background.copy(gradientStops = stops))
                                    }
                                }
                            )
                            PhotoOverlaySection(
                                config = config,
                                onConfigChange = onConfigChange,
                                onPickOverlayColor = {
                                    openColorPicker("Overlay Tint", config.photoConfig.overlayColor) { cfg, c ->
                                        cfg.copy(photoConfig = cfg.photoConfig.copy(overlayColor = c))
                                    }
                                }
                            )
                        }
                        4 -> PhotoTextAndDecorationSection(
                            config = config,
                            onConfigChange = onConfigChange,
                            onPickCaptionColor = {
                                openColorPicker("Caption Color", config.photoConfig.captionColor) { cfg, c ->
                                    cfg.copy(photoConfig = cfg.photoConfig.copy(captionColor = c))
                                }
                            },
                            onPickDecorationColor = {
                                openColorPicker("Decoration Color", config.photoConfig.decorationColor) { cfg, c ->
                                    cfg.copy(photoConfig = cfg.photoConfig.copy(decorationColor = c))
                                }
                            }
                        )
                    }

                    WidgetCategory.CLOCK -> when (safeTab) {
                        0 -> ClockStyleSection(config = config, onConfigChange = onConfigChange)
                        1 -> ClockLayoutSection(config = config, onConfigChange = onConfigChange)
                        2 -> ClockTypographySection(config = config, onConfigChange = onConfigChange)
                        3 -> ClockColorsSection(
                            config = config,
                            onPickColor = { title, current, apply -> openColorPicker(title, current, apply) }
                        )
                        4 -> BackgroundAndGradientSection(
                            background = config.background,
                            onBackgroundChange = ::updateBg,
                            onPickSolidColor = {
                                openColorPicker("Background Color", config.background.solidColor) { cfg, c ->
                                    cfg.copy(background = cfg.background.copy(solidColor = c))
                                }
                            },
                            onPickGradientStopColor = { stopIdx ->
                                val stopColor = config.background.gradientStops.getOrNull(stopIdx)?.color ?: 0xFFE9E3FA
                                openColorPicker("Gradient Stop ${stopIdx + 1}", stopColor) { cfg, c ->
                                    val stops = cfg.background.gradientStops.toMutableList()
                                    if (stopIdx in stops.indices) stops[stopIdx] = stops[stopIdx].copy(color = c)
                                    cfg.copy(background = cfg.background.copy(gradientStops = stops))
                                }
                            }
                        )
                        5 -> ShapeAndBorderSection(
                            selectedShape = config.shape,
                            sizePreset = config.sizePreset,
                            cornerRadiusDp = config.cornerRadiusDp,
                            border = config.border,
                            onSelectShape = { onConfigChange(config.copy(shape = it, sizePreset = it.recommendedSizePreset())) },
                            onSelectSizePreset = { onConfigChange(config.copy(sizePreset = it)) },
                            onCornerRadiusChange = { onConfigChange(config.copy(cornerRadiusDp = it)) },
                            onBorderChange = { onConfigChange(config.copy(border = it)) },
                            onPickBorderColor = {
                                openColorPicker("Border Color", config.border.color) { cfg, c ->
                                    cfg.copy(border = cfg.border.copy(color = c))
                                }
                            }
                        )
                    }

                    WidgetCategory.CALENDAR -> when (safeTab) {
                        0 -> CalendarLayoutSection(config = config, onConfigChange = onConfigChange)
                        1 -> CalendarDateSettingsSection(config = config, onConfigChange = onConfigChange)
                        2 -> CalendarTypographySection(config = config, onConfigChange = onConfigChange)
                        3 -> CalendarColorsSection(
                            config = config,
                            onPickColor = { title, current, apply -> openColorPicker(title, current, apply) }
                        )
                        4 -> BackgroundAndGradientSection(
                            background = config.background,
                            onBackgroundChange = ::updateBg,
                            onPickSolidColor = {
                                openColorPicker("Background Color", config.background.solidColor) { cfg, c ->
                                    cfg.copy(background = cfg.background.copy(solidColor = c))
                                }
                            },
                            onPickGradientStopColor = { stopIdx ->
                                val stopColor = config.background.gradientStops.getOrNull(stopIdx)?.color ?: 0xFFA8D8EA
                                openColorPicker("Gradient Stop ${stopIdx + 1}", stopColor) { cfg, c ->
                                    val stops = cfg.background.gradientStops.toMutableList()
                                    if (stopIdx in stops.indices) stops[stopIdx] = stops[stopIdx].copy(color = c)
                                    cfg.copy(background = cfg.background.copy(gradientStops = stops))
                                }
                            }
                        )
                        5 -> ShapeAndBorderSection(
                            selectedShape = config.shape,
                            sizePreset = config.sizePreset,
                            cornerRadiusDp = config.cornerRadiusDp,
                            border = config.border,
                            onSelectShape = { onConfigChange(config.copy(shape = it, sizePreset = it.recommendedSizePreset())) },
                            onSelectSizePreset = { onConfigChange(config.copy(sizePreset = it)) },
                            onCornerRadiusChange = { onConfigChange(config.copy(cornerRadiusDp = it)) },
                            onBorderChange = { onConfigChange(config.copy(border = it)) },
                            onPickBorderColor = {
                                openColorPicker("Border Color", config.border.color) { cfg, c ->
                                    cfg.copy(border = cfg.border.copy(color = c))
                                }
                            }
                        )
                    }

                    WidgetCategory.MUSIC -> when (safeTab) {
                        0 -> MusicSourceSection(config = config, onConfigChange = onConfigChange)
                        1 -> MusicLayoutSection(config = config, onConfigChange = onConfigChange)
                        2 -> MusicControlsSection(config = config, onConfigChange = onConfigChange)
                        3 -> MusicColorsSection(
                            config = config,
                            onPickColor = { title, current, apply -> openColorPicker(title, current, apply) }
                        )
                        4 -> BackgroundAndGradientSection(
                            background = config.background,
                            onBackgroundChange = ::updateBg,
                            onPickSolidColor = {
                                openColorPicker("Background Color", config.background.solidColor) { cfg, c ->
                                    cfg.copy(background = cfg.background.copy(solidColor = c))
                                }
                            },
                            onPickGradientStopColor = { stopIdx ->
                                val stopColor = config.background.gradientStops.getOrNull(stopIdx)?.color ?: 0xFF20222A
                                openColorPicker("Gradient Stop ${stopIdx + 1}", stopColor) { cfg, c ->
                                    val stops = cfg.background.gradientStops.toMutableList()
                                    if (stopIdx in stops.indices) stops[stopIdx] = stops[stopIdx].copy(color = c)
                                    cfg.copy(background = cfg.background.copy(gradientStops = stops))
                                }
                            }
                        )
                        5 -> ShapeAndBorderSection(
                            selectedShape = config.shape,
                            sizePreset = config.sizePreset,
                            cornerRadiusDp = config.cornerRadiusDp,
                            border = config.border,
                            onSelectShape = { onConfigChange(config.copy(shape = it, sizePreset = it.recommendedSizePreset())) },
                            onSelectSizePreset = { onConfigChange(config.copy(sizePreset = it)) },
                            onCornerRadiusChange = { onConfigChange(config.copy(cornerRadiusDp = it)) },
                            onBorderChange = { onConfigChange(config.copy(border = it)) },
                            onPickBorderColor = {
                                openColorPicker("Border Color", config.border.color) { cfg, c ->
                                    cfg.copy(border = cfg.border.copy(color = c))
                                }
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    activeColorTarget?.let { target ->
        AdvancedColorPickerSheet(
            title = target.title,
            initialColor = target.initialColor,
            paletteStore = paletteStore,
            onColorChanged = { newColor ->
                onConfigChange(target.onApply(config, newColor))
            },
            onToggleFavorite = onToggleFavoriteColor,
            onSaveCustomColor = onSaveCustomColor,
            onRecordRecent = onRecordRecentColor,
            onDismiss = { activeColorTarget = null }
        )
    }

    if (showRenameDialog) {
        var nameInput by remember(config.name) { mutableStateOf(config.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Widget") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Widget Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = nameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onConfigChange(config.copy(name = trimmed))
                        }
                        showRenameDialog = false
                    }
                ) { Text("Save Name") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showManualPinInstructions) {
        AlertDialog(
            onDismissRequest = { showManualPinInstructions = false },
            title = { Text("Add via Widget Picker") },
            text = {
                Text(
                    "Your design \"${config.name}\" has been saved!\n\n" +
                        "Your current launcher does not allow direct in-app pinning. To place it on your home screen:\n" +
                        "1. Long-press an empty space on your home screen.\n" +
                        "2. Open Widgets and scroll to MY WIDGET.\n" +
                        "3. Drag \"${config.category.displayName}\" onto your home screen and select \"${config.name}\"."
                )
            },
            confirmButton = {
                TextButton(onClick = { showManualPinInstructions = false }) { Text("Got It") }
            }
        )
    }
}
