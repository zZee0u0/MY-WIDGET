package com.example

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UserSettings
import com.example.data.WidgetRepository
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.ui.components.WidgetThumbnailBitmap
import com.example.ui.editor.WidgetEditorScreen
import com.example.ui.theme.MyWidgetTheme
import com.example.widget.BaseMyWidgetProvider
import com.example.widget.CalendarWidgetProvider
import com.example.widget.ClockWidgetProvider
import com.example.widget.MusicWidgetProvider
import com.example.widget.PhotoTallWidgetProvider
import com.example.widget.PhotoWideWidgetProvider
import com.example.widget.PinLaunchOutcome
import com.example.widget.WidgetUpdateScheduler
import kotlinx.coroutines.launch

class WidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val repo = WidgetRepository(this)
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val providerInfo = appWidgetManager.getAppWidgetInfo(appWidgetId)
        val initialCategory = when (providerInfo?.provider?.className) {
            ClockWidgetProvider::class.java.name -> WidgetCategory.CLOCK
            CalendarWidgetProvider::class.java.name -> WidgetCategory.CALENDAR
            MusicWidgetProvider::class.java.name -> WidgetCategory.MUSIC
            else -> WidgetCategory.PHOTO
        }

        setContent {
            val settings by repo.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
            val savedWidgets by repo.savedWidgetsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
            val scope = rememberCoroutineScope()

            var customEditing by remember { mutableStateOf<WidgetConfig?>(null) }

            suspend fun applyAndFinish(config: WidgetConfig) {
                val saved = repo.saveWidgetDesign(config)
                repo.bindConfigToAppWidgetId(appWidgetId, saved)
                BaseMyWidgetProvider.updateSingleWidgetInternal(
                    context = this@WidgetConfigureActivity,
                    appWidgetManager = appWidgetManager,
                    appWidgetId = appWidgetId,
                    fallbackCategory = saved.category
                )
                WidgetUpdateScheduler.syncSchedules(this@WidgetConfigureActivity)
                val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                setResult(RESULT_OK, resultValue)
                finish()
            }

            MyWidgetTheme(themeMode = settings.themeMode, accentOption = settings.accentOption) {
                val editorCfg = customEditing
                if (editorCfg != null) {
                    BackHandler { customEditing = null }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        WidgetEditorScreen(
                            config = editorCfg,
                            paletteStore = settings.colorPalette,
                            isConfiguringSystemWidget = true,
                            onConfigChange = { customEditing = it },
                            onSave = { repo.saveWidgetDesign(it) },
                            onPinToHomeScreen = { PinLaunchOutcome.REQUESTED_PIN_DIALOG },
                            onConfirmConfigureWidget = { applyAndFinish(it) },
                            onToggleFavoriteColor = { c -> scope.launch { repo.toggleFavoriteColor(c) } },
                            onSaveCustomColor = { c -> scope.launch { repo.saveCustomColor(c) } },
                            onRecordRecentColor = { c -> scope.launch { repo.recordRecentColor(c) } },
                            onBack = { customEditing = null }
                        )
                    }
                } else {
                    ConfigurePickerContent(
                        category = initialCategory,
                        savedWidgets = savedWidgets,
                        onSelectSaved = { selected -> scope.launch { applyAndFinish(selected) } },
                        onCreateNew = {
                            val defaultCfg = WidgetConfig.defaultForCategory(initialCategory)
                            val shaped = when (providerInfo?.provider?.className) {
                                PhotoWideWidgetProvider::class.java.name -> defaultCfg.copy(
                                    shape = com.example.model.WidgetShape.HORIZONTAL_RECTANGLE,
                                    sizePreset = com.example.model.WidgetSizePreset.WIDE_4X2
                                )
                                PhotoTallWidgetProvider::class.java.name -> defaultCfg.copy(
                                    shape = com.example.model.WidgetShape.VERTICAL_RECTANGLE,
                                    sizePreset = com.example.model.WidgetSizePreset.TALL_2X4
                                )
                                else -> defaultCfg
                            }
                            customEditing = shaped
                        },
                        onCancel = { finish() }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigurePickerContent(
    category: WidgetCategory,
    savedWidgets: List<WidgetConfig>,
    onSelectSaved: (WidgetConfig) -> Unit,
    onCreateNew: () -> Unit,
    onCancel: () -> Unit
) {
    val matching = savedWidgets.filter { it.category == category }
    val others = savedWidgets.filter { it.category != category }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Choose ${category.displayName}") },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(
                    onClick = onCreateNew,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Design New ${category.displayName}")
                }
            }

            if (matching.isNotEmpty()) {
                item {
                    Text("Saved ${category.displayName}s", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(matching, key = { it.id }) { cfg ->
                    ConfigureSavedRow(cfg = cfg, onClick = { onSelectSaved(cfg) })
                }
            }

            if (others.isNotEmpty()) {
                item {
                    Text("Other Saved Widgets", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(others, key = { it.id }) { cfg ->
                    ConfigureSavedRow(cfg = cfg, onClick = { onSelectSaved(cfg) })
                }
            }
        }
    }
}

@Composable
private fun ConfigureSavedRow(cfg: WidgetConfig, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WidgetThumbnailBitmap(config = cfg, modifier = Modifier.size(64.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(cfg.name, style = MaterialTheme.typography.titleMedium)
                Text("${cfg.category.displayName} · ${cfg.shape.displayName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
