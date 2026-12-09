package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.edit
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ColorPaletteStore
import com.example.model.WidgetConfig
import com.example.model.WidgetConfigSerializer
import com.example.ui.theme.AppAccentOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "my_widget_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentOption: AppAccentOption = AppAccentOption.SAGE,
    val colorPalette: ColorPaletteStore = ColorPaletteStore()
)

class WidgetRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val db = WidgetDatabase.getInstance(appContext)
    private val savedDao = db.savedWidgetDao()
    private val instanceDao = db.installedWidgetInstanceDao()

    // Fast synchronous mirror per appWidgetId so AppWidgetProvider never falls back to defaults
    private val instancePrefs: SharedPreferences =
        appContext.getSharedPreferences("widget_instance_mirror", Context.MODE_PRIVATE)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_ID = stringPreferencesKey("accent_id")
        val COLOR_PALETTE = stringPreferencesKey("color_palette_json")
        val PENDING_PIN_CONFIG = "pending_pin_config_json"
    }

    val savedWidgetsFlow: Flow<List<WidgetConfig>> = savedDao.observeAll().map { entities ->
        entities.mapNotNull { WidgetConfigSerializer.fromJson(it.configJson) }
    }

    val installedInstancesFlow: Flow<List<Pair<Int, WidgetConfig>>> =
        instanceDao.observeAll().map { list ->
            list.mapNotNull { entity ->
                WidgetConfigSerializer.fromJson(entity.configJson)?.let { entity.appWidgetId to it }
            }
        }

    val settingsFlow: Flow<UserSettings> = appContext.settingsDataStore.data.map { prefs ->
        UserSettings(
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.id),
            accentOption = AppAccentOption.fromId(prefs[Keys.ACCENT_ID] ?: AppAccentOption.SAGE.id),
            colorPalette = WidgetConfigSerializer.paletteFromJson(prefs[Keys.COLOR_PALETTE])
        )
    }

    suspend fun saveWidgetDesign(config: WidgetConfig): WidgetConfig = withContext(Dispatchers.IO) {
        val updated = config.copy(updatedAt = System.currentTimeMillis())
        val json = WidgetConfigSerializer.toJson(updated)
        savedDao.upsert(
            SavedWidgetEntity(
                id = updated.id,
                name = updated.name,
                category = updated.category.name,
                configJson = json,
                createdAt = updated.createdAt,
                updatedAt = updated.updatedAt
            )
        )
        // Propagate design edits to any installed widget instances linked to this designId
        val linked = instanceDao.getByDesignId(updated.id)
        linked.forEach { instance ->
            bindConfigToAppWidgetId(instance.appWidgetId, updated)
        }
        updated
    }

    suspend fun getSavedWidget(id: String): WidgetConfig? = withContext(Dispatchers.IO) {
        savedDao.getById(id)?.let { WidgetConfigSerializer.fromJson(it.configJson) }
    }

    suspend fun deleteSavedWidget(id: String) = withContext(Dispatchers.IO) {
        savedDao.deleteById(id)
    }

    suspend fun duplicateSavedWidget(id: String): WidgetConfig? = withContext(Dispatchers.IO) {
        val original = getSavedWidget(id) ?: return@withContext null
        val now = System.currentTimeMillis()
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            name = "${original.name} Copy",
            createdAt = now,
            updatedAt = now
        )
        saveWidgetDesign(copy)
        copy
    }

    suspend fun bindConfigToAppWidgetId(appWidgetId: Int, config: WidgetConfig) = withContext(Dispatchers.IO) {
        val json = WidgetConfigSerializer.toJson(config)
        instancePrefs.edit(commit = true) {
            putString(instanceKey(appWidgetId), json)
        }
        instanceDao.upsert(
            InstalledWidgetInstanceEntity(
                appWidgetId = appWidgetId,
                designId = config.id,
                category = config.category.name,
                configJson = json,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun getConfigForAppWidgetIdSync(appWidgetId: Int): WidgetConfig? {
        val mirrorJson = instancePrefs.getString(instanceKey(appWidgetId), null)
        return WidgetConfigSerializer.fromJson(mirrorJson)
    }

    suspend fun getConfigForAppWidgetId(appWidgetId: Int): WidgetConfig? = withContext(Dispatchers.IO) {
        getConfigForAppWidgetIdSync(appWidgetId)
            ?: instanceDao.getByAppWidgetId(appWidgetId)?.let { entity ->
                WidgetConfigSerializer.fromJson(entity.configJson)?.also { config ->
                    instancePrefs.edit(commit = true) {
                        putString(instanceKey(appWidgetId), entity.configJson)
                    }
                }
            }
    }

    suspend fun getAllInstalledAppWidgetIds(): List<Pair<Int, WidgetConfig>> = withContext(Dispatchers.IO) {
        instanceDao.getAllOnce().mapNotNull { entity ->
            WidgetConfigSerializer.fromJson(entity.configJson)?.let { entity.appWidgetId to it }
        }
    }

    suspend fun removeAppWidgetIds(appWidgetIds: IntArray) = withContext(Dispatchers.IO) {
        instancePrefs.edit(commit = true) {
            appWidgetIds.forEach { remove(instanceKey(it)) }
        }
        appWidgetIds.forEach { instanceDao.deleteByAppWidgetId(it) }
    }

    fun setPendingPinConfig(config: WidgetConfig) {
        instancePrefs.edit(commit = true) {
            putString(Keys.PENDING_PIN_CONFIG, WidgetConfigSerializer.toJson(config))
        }
    }

    fun consumePendingPinConfig(): WidgetConfig? {
        val json = instancePrefs.getString(Keys.PENDING_PIN_CONFIG, null)
        if (json != null) {
            instancePrefs.edit(commit = true) { remove(Keys.PENDING_PIN_CONFIG) }
        }
        return WidgetConfigSerializer.fromJson(json)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setAccentOption(option: AppAccentOption) {
        appContext.settingsDataStore.edit { it[Keys.ACCENT_ID] = option.id }
    }

    suspend fun updateColorPalette(transform: (ColorPaletteStore) -> ColorPaletteStore) {
        appContext.settingsDataStore.edit { prefs ->
            val current = WidgetConfigSerializer.paletteFromJson(prefs[Keys.COLOR_PALETTE])
            val updated = transform(current)
            prefs[Keys.COLOR_PALETTE] = WidgetConfigSerializer.paletteToJson(updated)
        }
    }

    suspend fun recordRecentColor(color: Long) {
        updateColorPalette { store ->
            val updatedRecent = (listOf(color) + store.recentColors.filter { it != color }).take(16)
            store.copy(recentColors = updatedRecent)
        }
    }

    suspend fun toggleFavoriteColor(color: Long) {
        updateColorPalette { store ->
            val exists = store.favoriteColors.contains(color)
            val updatedFavs = if (exists) {
                store.favoriteColors.filter { it != color }
            } else {
                (listOf(color) + store.favoriteColors).take(24)
            }
            store.copy(favoriteColors = updatedFavs)
        }
    }

    suspend fun saveCustomColor(color: Long) {
        updateColorPalette { store ->
            val updatedCustom = (listOf(color) + store.customColors.filter { it != color }).take(24)
            store.copy(customColors = updatedCustom)
        }
    }

    /**
     * Copies a picked image URI into app-internal private storage with safe downscaling and
     * EXIF rotation normalization so home screen widgets never lose read access across reboots.
     */
    suspend fun importPhotoToInternalStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val photoDir = File(appContext.filesDir, "widget_photos").apply { mkdirs() }
            val outFile = File(photoDir, "photo_${UUID.randomUUID()}.jpg")

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxDim = 1400
            var sampleSize = 1
            while ((boundsOpts.outWidth / sampleSize) > maxDim || (boundsOpts.outHeight / sampleSize) > maxDim) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotationDegrees = readExifRotation(uri)
            val finalBitmap = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            finalBitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    private fun readExifRotation(uri: Uri): Float {
        return runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = android.media.ExifInterface(stream)
                when (
                    exif.getAttributeInt(
                        android.media.ExifInterface.TAG_ORIENTATION,
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    )
                ) {
                    android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    suspend fun calculateStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val photosDir = File(appContext.filesDir, "widget_photos")
        val cacheDir = appContext.cacheDir
        val photoBytes = photosDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val cacheBytes = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val savedCount = savedDao.getAllOnce().size
        val installedCount = instanceDao.getAllOnce().size
        StorageStats(
            savedWidgetCount = savedCount,
            installedWidgetCount = installedCount,
            photoStorageBytes = photoBytes,
            cacheStorageBytes = cacheBytes
        )
    }

    suspend fun clearRenderCache(): Long = withContext(Dispatchers.IO) {
        val cacheDir = appContext.cacheDir
        val freed = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        freed
    }

    private fun instanceKey(appWidgetId: Int) = "widget_$appWidgetId"
}

data class StorageStats(
    val savedWidgetCount: Int,
    val installedWidgetCount: Int,
    val photoStorageBytes: Long,
    val cacheStorageBytes: Long
)
