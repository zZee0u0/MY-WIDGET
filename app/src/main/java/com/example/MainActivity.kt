package com.example

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.editor.WidgetEditorScreen
import com.example.ui.screens.CollectionScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.MyWidgetTheme
import com.example.viewmodel.MainViewModel
import com.example.widget.BaseMyWidgetProvider
import com.example.widget.WidgetPinHelper
import kotlinx.coroutines.launch

object NavRoutes {
    const val HOME = "home"
    const val STUDIO = "studio"
    const val COLLECTION = "collection"
    const val SETTINGS = "settings"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    NavTab(NavRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(NavRoutes.STUDIO, "Studio", Icons.Filled.Brush, Icons.Outlined.Brush),
    NavTab(NavRoutes.COLLECTION, "Collection", Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark),
    NavTab(NavRoutes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWidgetLaunchIntent(intent)

        setContent {
            val settings by viewModel.userSettings.collectAsStateWithLifecycle()
            MyWidgetTheme(
                themeMode = settings.themeMode,
                accentOption = settings.accentOption
            ) {
                MyWidgetAppShell(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetLaunchIntent(intent)
    }

    private fun handleWidgetLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val designId = intent.getStringExtra(BaseMyWidgetProvider.EXTRA_WIDGET_DESIGN_ID)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (designId != null || appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            viewModel.openByDesignOrWidgetId(designId, appWidgetId.takeIf { it != AppWidgetManager.INVALID_APPWIDGET_ID })
        }
    }
}

@Composable
fun MyWidgetAppShell(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavRoutes.HOME

    val savedWidgets by viewModel.savedWidgets.collectAsStateWithLifecycle()
    val installedInstances by viewModel.installedInstances.collectAsStateWithLifecycle()
    val settings by viewModel.userSettings.collectAsStateWithLifecycle()
    val editingConfig by viewModel.editingConfig.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        WidgetPinHelper.pinEvents.collect { (_, name) ->
            snackbarHostState.showSnackbar("\"$name\" added to your home screen!")
            viewModel.refreshStorageStats()
        }
    }

    val activeEditorConfig = editingConfig
    if (activeEditorConfig != null) {
        BackHandler { viewModel.closeEditor() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            WidgetEditorScreen(
                config = activeEditorConfig,
                paletteStore = settings.colorPalette,
                onConfigChange = viewModel::updateEditingConfig,
                onSave = viewModel::saveConfig,
                onPinToHomeScreen = viewModel::pinToHomeScreen,
                onToggleFavoriteColor = viewModel::toggleFavoriteColor,
                onSaveCustomColor = viewModel::saveCustomColor,
                onRecordRecentColor = viewModel::recordRecentColor,
                onBack = viewModel::closeEditor
            )
        }
        return
    }

    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(NavRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (!isWideScreen) {
                NavigationBar {
                    mainTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isWideScreen) {
                NavigationRail {
                    mainTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }

            NavHost(
                navController = navController,
                startDestination = NavRoutes.HOME,
                modifier = Modifier.weight(1f)
            ) {
                composable(NavRoutes.HOME) {
                    HomeScreen(
                        savedWidgets = savedWidgets,
                        installedCount = installedInstances.size,
                        onCreateCategory = { cat, tpl -> viewModel.startNewWidget(cat, tpl) },
                        onOpenSavedWidget = { viewModel.openExistingWidget(it) },
                        onNavigateToStudio = { navigateTab(NavRoutes.STUDIO) },
                        onNavigateToCollection = { navigateTab(NavRoutes.COLLECTION) }
                    )
                }
                composable(NavRoutes.STUDIO) {
                    StudioScreen(
                        onStartCategory = { cat, tpl -> viewModel.startNewWidget(cat, tpl) }
                    )
                }
                composable(NavRoutes.COLLECTION) {
                    CollectionScreen(
                        savedWidgets = savedWidgets,
                        installedInstances = installedInstances,
                        onEditWidget = { viewModel.openExistingWidget(it) },
                        onRenameWidget = viewModel::renameSavedWidget,
                        onDuplicateWidget = viewModel::duplicateSavedWidget,
                        onDeleteWidget = viewModel::deleteSavedWidget,
                        onPinWidget = viewModel::pinToHomeScreen,
                        onNavigateToStudio = { navigateTab(NavRoutes.STUDIO) },
                        onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                    )
                }
                composable(NavRoutes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        storageStats = storageStats,
                        onRefreshStorage = viewModel::refreshStorageStats,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetAccentOption = viewModel::setAccentOption,
                        onClearCache = {
                            viewModel.clearCache {
                                scope.launch { snackbarHostState.showSnackbar("Cache cleared") }
                            }
                        }
                    )
                }
            }
        }
    }
}
