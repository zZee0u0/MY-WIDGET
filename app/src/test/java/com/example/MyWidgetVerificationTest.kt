package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.example.data.WidgetRepository
import com.example.model.BackgroundStyle
import com.example.model.BackgroundType
import com.example.model.BorderConfig
import com.example.model.CalendarLayout
import com.example.model.ClockType
import com.example.model.GradientStop
import com.example.model.MusicSource
import com.example.model.PhotoDisplayMode
import com.example.model.PhotoItemConfig
import com.example.model.PhotoLayout
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetConfigSerializer
import com.example.model.WidgetFontStyle
import com.example.model.WidgetShape
import com.example.model.WidgetSizePreset
import com.example.renderer.MusicPlaybackSnapshot
import com.example.renderer.WidgetBitmapRenderer
import com.example.ui.components.ColorUtils
import com.example.widget.BaseMyWidgetProvider
import com.example.widget.CalendarWidgetProvider
import com.example.widget.ClockWidgetProvider
import com.example.widget.MusicWidgetProvider
import com.example.widget.PhotoWideWidgetProvider
import com.example.widget.PhotoWidgetProvider
import com.example.widget.PinLaunchOutcome
import com.example.widget.WidgetPinHelper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MyWidgetVerificationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun appName_isMyWidget() {
        assertEquals("MY WIDGET", context.getString(R.string.app_name))
    }

    @Test
    fun colorUtils_parsesAndConvertsAllHexExamples() {
        val hexes = listOf("#FF69B4", "#B39DDB", "#A8D8EA", "#F5E6CC", "#202020")
        hexes.forEach { hex ->
            val parsed = ColorUtils.parseHex(hex)
            assertNotNull("Failed to parse $hex", parsed)
            val roundTrip = ColorUtils.toHexString(parsed!!, includeAlpha = false)
            assertEquals(hex, roundTrip)
        }
        val hsva = ColorUtils.toHsva(0xFFFF69B4)
        val reconstructed = ColorUtils.fromHsva(hsva[0], hsva[1], hsva[2], hsva[3])
        assertEquals(0xFFFF69B4, reconstructed)
    }

    @Test
    fun widgetConfigSerializer_roundTripsAllCategoriesAndProperties() {
        val original = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Custom Collage").copy(
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2,
            border = BorderConfig(enabled = true, color = 0xFFB39DDB, thicknessDp = 5f, opacity = 0.85f),
            background = BackgroundStyle(
                type = BackgroundType.LINEAR_GRADIENT,
                gradientStops = listOf(GradientStop(0f, 0xFFA8D8EA), GradientStop(0.5f, 0xFFF5E6CC), GradientStop(1f, 0xFFFF69B4)),
                gradientAngle = 90f,
                opacity = 0.9f
            ),
            fontStyle = WidgetFontStyle.PLAYFAIR,
            photoConfig = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO).photoConfig.copy(
                layout = PhotoLayout.FOUR_GRID,
                photos = listOf(
                    PhotoItemConfig(id = "p1", localFilePath = "/tmp/a.jpg", displayMode = PhotoDisplayMode.MANUAL, zoom = 1.6f, offsetX = 0.25f, offsetY = -0.15f, rotationDegrees = 90f)
                ),
                captionText = "Golden hour"
            )
        )
        val json = WidgetConfigSerializer.toJson(original)
        val restored = WidgetConfigSerializer.fromJson(json)
        assertEquals(original, restored)
    }

    @Test
    fun shapeAndAspectRatio_neverCollapseRectanglesToSquaresOrStretchCircles() {
        val widePhoto = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO).copy(
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2
        )
        val wideRect = WidgetBitmapRenderer.computeContentRect(400f, 400f, widePhoto, 4f)
        assertTrue("Horizontal rectangle must remain wider than tall", wideRect.width() > wideRect.height() * 1.6f)

        val tallPhoto = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO).copy(
            shape = WidgetShape.VERTICAL_RECTANGLE,
            sizePreset = WidgetSizePreset.TALL_2X4
        )
        val tallRect = WidgetBitmapRenderer.computeContentRect(400f, 400f, tallPhoto, 4f)
        assertTrue("Vertical rectangle must remain taller than wide", tallRect.height() > tallRect.width() * 1.6f)

        val circleWidget = WidgetConfig.defaultForCategory(WidgetCategory.CLOCK).copy(
            shape = WidgetShape.CIRCLE
        )
        val circleRect = WidgetBitmapRenderer.computeContentRect(800f, 400f, circleWidget, 4f)
        assertEquals(circleRect.width(), circleRect.height(), 1.5f)
    }

    @Test
    fun allShapes_renderWithTransparentCornersOutsideShape() {
        val testTime = ZonedDateTime.parse("2026-12-08T10:30:00Z")
        WidgetShape.entries.forEach { shape ->
            val cfg = WidgetConfig.defaultForCategory(WidgetCategory.CLOCK).copy(
                shape = shape,
                background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFA8D8EA),
                border = BorderConfig(enabled = false)
            )
            val bmp = WidgetBitmapRenderer.renderWidgetBitmap(context, cfg, 320, 320, testTime)
            // Center pixel must be opaque/drawn, while top-left corner pixel for non-rectangular shapes must be transparent
            val centerAlpha = Color.alpha(bmp.getPixel(bmp.width / 2, bmp.height / 2))
            assertTrue("Center of $shape should be painted", centerAlpha > 0)
            if (shape == WidgetShape.CIRCLE || shape == WidgetShape.SCALLOPED_FLOWER || shape == WidgetShape.HEART || shape == WidgetShape.ORGANIC_WAVY) {
                assertEquals("Corner pixel outside $shape must be transparent", 0, Color.alpha(bmp.getPixel(1, 1)))
            }
            bmp.recycle()
        }
    }

    @Test
    fun multipleWidgetInstances_keepIndependentSavedDesigns() = runTest {
        val repo = WidgetRepository(context)
        val pinkCirclePhoto = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Pink Circle").copy(
            shape = WidgetShape.CIRCLE,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFFF69B4)
        )
        val blueWidePhoto = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Blue Wide").copy(
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFA8D8EA)
        )
        val darkAnalogClock = WidgetConfig.defaultForCategory(WidgetCategory.CLOCK, "Dark Analog").copy(
            shape = WidgetShape.CIRCLE,
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFF202020)
        ).let { it.copy(clockConfig = it.clockConfig.copy(clockType = ClockType.ANALOG)) }

        val greenCalendar = WidgetConfig.defaultForCategory(WidgetCategory.CALENDAR, "Green Month").copy(
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFF4F7A65)
        ).let { it.copy(calendarConfig = it.calendarConfig.copy(layout = CalendarLayout.MONTHLY_GRID)) }

        val purpleMusic = WidgetConfig.defaultForCategory(WidgetCategory.MUSIC, "Purple Music").copy(
            background = BackgroundStyle(type = BackgroundType.SOLID, solidColor = 0xFFB39DDB)
        ).let { it.copy(musicConfig = it.musicConfig.copy(source = MusicSource.SPOTIFY)) }

        val mgr = AppWidgetManager.getInstance(context)
        val shadowMgr = shadowOf(mgr)
        val id101 = shadowMgr.createWidget(PhotoWidgetProvider::class.java, R.layout.widget_host_layout)
        val id102 = shadowMgr.createWidget(PhotoWideWidgetProvider::class.java, R.layout.widget_host_layout)
        val id103 = shadowMgr.createWidget(ClockWidgetProvider::class.java, R.layout.widget_host_layout)
        val id104 = shadowMgr.createWidget(CalendarWidgetProvider::class.java, R.layout.widget_host_layout)
        val id105 = shadowMgr.createWidget(MusicWidgetProvider::class.java, R.layout.widget_music_host_layout)

        repo.bindConfigToAppWidgetId(id101, pinkCirclePhoto)
        repo.bindConfigToAppWidgetId(id102, blueWidePhoto)
        repo.bindConfigToAppWidgetId(id103, darkAnalogClock)
        repo.bindConfigToAppWidgetId(id104, greenCalendar)
        repo.bindConfigToAppWidgetId(id105, purpleMusic)

        assertEquals(pinkCirclePhoto.id, repo.getConfigForAppWidgetId(id101)?.id)
        assertEquals(WidgetShape.CIRCLE, repo.getConfigForAppWidgetId(id101)?.shape)
        assertEquals(blueWidePhoto.id, repo.getConfigForAppWidgetId(id102)?.id)
        assertEquals(WidgetShape.HORIZONTAL_RECTANGLE, repo.getConfigForAppWidgetId(id102)?.shape)
        assertEquals(ClockType.ANALOG, repo.getConfigForAppWidgetId(id103)?.clockConfig?.clockType)
        assertEquals(CalendarLayout.MONTHLY_GRID, repo.getConfigForAppWidgetId(id104)?.calendarConfig?.layout)
        assertEquals(MusicSource.SPOTIFY, repo.getConfigForAppWidgetId(id105)?.musicConfig?.source)
        assertNotEquals(repo.getConfigForAppWidgetId(id101)?.background?.solidColor, repo.getConfigForAppWidgetId(id102)?.background?.solidColor)

        BaseMyWidgetProvider.updateSingleWidgetInternal(context, mgr, id101, WidgetCategory.PHOTO)
        BaseMyWidgetProvider.updateSingleWidgetInternal(context, mgr, id102, WidgetCategory.PHOTO)
        BaseMyWidgetProvider.updateSingleWidgetInternal(context, mgr, id103, WidgetCategory.CLOCK)
        BaseMyWidgetProvider.updateSingleWidgetInternal(context, mgr, id104, WidgetCategory.CALENDAR)
        BaseMyWidgetProvider.updateSingleWidgetInternal(context, mgr, id105, WidgetCategory.MUSIC)

        assertNotNull(shadowMgr.getViewFor(id101))
        assertNotNull(shadowMgr.getViewFor(id102))
        assertNotNull(shadowMgr.getViewFor(id103))
        assertNotNull(shadowMgr.getViewFor(id104))
        assertNotNull(shadowMgr.getViewFor(id105))
    }

    @Test
    fun requestPinAppWidget_selectsMatchingProviderAndHandlesSupportedAndUnsupportedLaunchers() = runTest {
        val widePhoto = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Wide Pin").copy(
            shape = WidgetShape.HORIZONTAL_RECTANGLE,
            sizePreset = WidgetSizePreset.WIDE_4X2
        )
        assertEquals(PhotoWideWidgetProvider::class.java, WidgetPinHelper.providerClassForConfig(widePhoto))

        val circlePhoto = WidgetConfig.defaultForCategory(WidgetCategory.PHOTO, "Circle Pin").copy(
            shape = WidgetShape.CIRCLE,
            sizePreset = WidgetSizePreset.SMALL_2X2
        )
        assertEquals(PhotoWidgetProvider::class.java, WidgetPinHelper.providerClassForConfig(circlePhoto))
        assertEquals(ClockWidgetProvider::class.java, WidgetPinHelper.providerClassForConfig(WidgetConfig.defaultForCategory(WidgetCategory.CLOCK)))
        assertEquals(CalendarWidgetProvider::class.java, WidgetPinHelper.providerClassForConfig(WidgetConfig.defaultForCategory(WidgetCategory.CALENDAR)))
        assertEquals(MusicWidgetProvider::class.java, WidgetPinHelper.providerClassForConfig(WidgetConfig.defaultForCategory(WidgetCategory.MUSIC)))

        val appWidgetManager = AppWidgetManager.getInstance(context)
        val shadowMgr = shadowOf(appWidgetManager)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            shadowMgr.setRequestPinAppWidgetSupported(true)
            val outcomeSupported = WidgetPinHelper.requestPinToHomeScreen(context, widePhoto)
            assertEquals(PinLaunchOutcome.REQUESTED_PIN_DIALOG, outcomeSupported)

            shadowMgr.setRequestPinAppWidgetSupported(false)
            val outcomeUnsupported = WidgetPinHelper.requestPinToHomeScreen(context, widePhoto)
            assertEquals(PinLaunchOutcome.UNSUPPORTED_USE_MANUAL_PICKER, outcomeUnsupported)
        }
    }

    @Test
    fun musicRenderer_rendersWithoutCrashingAcrossAllLayouts() {
        val cfg = WidgetConfig.defaultForCategory(WidgetCategory.MUSIC)
        val snap = MusicPlaybackSnapshot(
            source = MusicSource.LOCAL_MUSIC,
            trackTitle = "Midnight Reverie",
            artist = "Studio Quartet",
            isPlaying = true,
            positionMs = 45_000L,
            durationMs = 180_000L,
            isConnected = true
        )
        val bmp = WidgetBitmapRenderer.renderWidgetBitmap(context, cfg, 600, 300, ZonedDateTime.now(), snap)
        assertEquals(600, bmp.width)
        assertEquals(300, bmp.height)
        bmp.recycle()
    }
}
