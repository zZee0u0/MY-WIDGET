package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StorageStats
import com.example.data.UserSettings
import com.example.data.WidgetRepository
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.ui.theme.AppAccentOption
import com.example.ui.theme.ThemeMode
import com.example.widget.BaseMyWidgetProvider
import com.example.widget.PinLaunchOutcome
import com.example.widget.WidgetPinHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    val repository = WidgetRepository(appContext)

    val savedWidgets: StateFlow<List<WidgetConfig>> = repository.savedWidgetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installedInstances: StateFlow<List<Pair<Int, WidgetConfig>>> = repository.installedInstancesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userSettings: StateFlow<UserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    private val _editingConfig = MutableStateFlow<WidgetConfig?>(null)
    val editingConfig: StateFlow<WidgetConfig?> = _editingConfig.asStateFlow()

    private val _editingAppWidgetId = MutableStateFlow<Int?>(null)
    val editingAppWidgetId: StateFlow<Int?> = _editingAppWidgetId.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0L, 0L))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    init {
        refreshStorageStats()
    }

    fun startNewWidget(category: WidgetCategory, template: WidgetConfig? = null) {
        _editingAppWidgetId.value = null
        _editingConfig.value = template ?: WidgetConfig.defaultForCategory(category)
    }

    fun openExistingWidget(config: WidgetConfig, appWidgetId: Int? = null) {
        _editingAppWidgetId.value = appWidgetId
        _editingConfig.value = config
    }

    fun openByDesignOrWidgetId(designId: String?, appWidgetId: Int?) {
        viewModelScope.launch {
            val fromInstance = if (appWidgetId != null && appWidgetId > 0) {
                repository.getConfigForAppWidgetId(appWidgetId)
            } else null
            val target = fromInstance ?: designId?.let { repository.getSavedWidget(it) }
            if (target != null) {
                _editingAppWidgetId.value = appWidgetId?.takeIf { it > 0 }
                _editingConfig.value = target
            }
        }
    }

    fun updateEditingConfig(updated: WidgetConfig) {
        _editingConfig.value = updated
    }

    fun closeEditor() {
        _editingConfig.value = null
        _editingAppWidgetId.value = null
    }

    suspend fun saveConfig(config: WidgetConfig): WidgetConfig {
        val saved = repository.saveWidgetDesign(config)
        val instanceId = _editingAppWidgetId.value
        if (instanceId != null && instanceId > 0) {
            repository.bindConfigToAppWidgetId(instanceId, saved)
            BaseMyWidgetProvider.updateWidgetImmediate(appContext, instanceId, saved.category)
        } else {
            BaseMyWidgetProvider.refreshAllWidgets(appContext, saved.category)
        }
        _editingConfig.value = saved
        refreshStorageStats()
        return saved
    }

    suspend fun pinToHomeScreen(config: WidgetConfig): PinLaunchOutcome {
        val saved = saveConfig(config)
        return WidgetPinHelper.requestPinToHomeScreen(appContext, saved)
    }

    fun renameSavedWidget(config: WidgetConfig, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            saveConfig(config.copy(name = trimmed))
        }
    }

    fun duplicateSavedWidget(id: String) {
        viewModelScope.launch {
            repository.duplicateSavedWidget(id)
            refreshStorageStats()
        }
    }

    fun deleteSavedWidget(id: String) {
        viewModelScope.launch {
            repository.deleteSavedWidget(id)
            refreshStorageStats()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setAccentOption(option: AppAccentOption) {
        viewModelScope.launch { repository.setAccentOption(option) }
    }

    fun toggleFavoriteColor(color: Long) {
        viewModelScope.launch { repository.toggleFavoriteColor(color) }
    }

    fun saveCustomColor(color: Long) {
        viewModelScope.launch { repository.saveCustomColor(color) }
    }

    fun recordRecentColor(color: Long) {
        viewModelScope.launch { repository.recordRecentColor(color) }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.calculateStorageStats()
        }
    }

    fun clearCache(onCleared: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val freed = repository.clearRenderCache()
            refreshStorageStats()
            onCleared(freed)
        }
    }
}
