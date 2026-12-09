package com.example.model

import androidx.annotation.FontRes
import com.example.R
import com.squareup.moshi.JsonClass
import java.util.UUID

enum class WidgetCategory(val displayName: String, val shortDesc: String) {
    PHOTO("Photo Widget", "Single, grid & collage memories"),
    CLOCK("Clock Widget", "Digital & analog live timepieces"),
    CALENDAR("Calendar Widget", "Monthly, weekly & date cards"),
    MUSIC("Music Widget", "Local audio, Spotify & YT Music")
}

enum class WidgetShape(
    val displayName: String,
    val aspectRatio: Float,
    val isRectangular: Boolean,
    val defaultCornerFraction: Float
) {
    SQUARE("Square", 1.0f, true, 0.04f),
    ROUNDED_SQUARE("Rounded Square", 1.0f, true, 0.22f),
    ROUNDED_RECTANGLE("Rounded Rect", 1.5f, true, 0.18f),
    HORIZONTAL_RECTANGLE("Horizontal Rect", 2.0f, true, 0.14f),
    VERTICAL_RECTANGLE("Vertical Rect", 0.54f, true, 0.14f),
    CIRCLE("Circle", 1.0f, false, 0.5f),
    PILL("Pill / Capsule", 2.2f, false, 0.5f),
    ORGANIC_WAVY("Organic Wavy", 1.0f, false, 0.25f),
    SCALLOPED_FLOWER("Scalloped Flower", 1.0f, false, 0.25f),
    ARCH("Soft Arch", 0.78f, false, 0.25f),
    HEART("Heart", 1.0f, false, 0.25f),
    STAR_BADGE("Cloud Badge", 1.0f, false, 0.25f);

    fun recommendedSizePreset(): WidgetSizePreset = when (this) {
        HORIZONTAL_RECTANGLE, PILL, ROUNDED_RECTANGLE -> WidgetSizePreset.WIDE_4X2
        VERTICAL_RECTANGLE, ARCH -> WidgetSizePreset.TALL_2X4
        else -> WidgetSizePreset.SMALL_2X2
    }
}

enum class WidgetSizePreset(
    val displayName: String,
    val cols: Int,
    val rows: Int
) {
    SMALL_2X2("2 × 2 Compact", 2, 2),
    WIDE_4X2("4 × 2 Wide", 4, 2),
    TALL_2X4("2 × 4 Tall", 2, 4),
    LARGE_4X4("4 × 4 Large", 4, 4)
}

enum class BackgroundType(val displayName: String) {
    SOLID("Solid"),
    LINEAR_GRADIENT("Linear"),
    RADIAL_GRADIENT("Radial"),
    TRANSPARENT("Clear")
}

@JsonClass(generateAdapter = true)
data class GradientStop(
    val position: Float = 0f,
    val color: Long = 0xFFA8D8EA
)

@JsonClass(generateAdapter = true)
data class BackgroundStyle(
    val type: BackgroundType = BackgroundType.SOLID,
    val solidColor: Long = 0xFFF5E6CC,
    val gradientStops: List<GradientStop> = listOf(
        GradientStop(0f, 0xFFA8D8EA),
        GradientStop(1f, 0xFFB39DDB)
    ),
    val gradientAngle: Float = 135f,
    val opacity: Float = 1.0f
)

enum class BorderStyle(val displayName: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    DOUBLE("Double")
}

@JsonClass(generateAdapter = true)
data class BorderConfig(
    val enabled: Boolean = false,
    val color: Long = 0xFF202020,
    val thicknessDp: Float = 3f,
    val opacity: Float = 1.0f,
    val style: BorderStyle = BorderStyle.SOLID,
    val cornerRadiusOverrideDp: Float? = null
)

enum class WidgetFontStyle(
    val displayName: String,
    @FontRes val fontRes: Int?
) {
    PLUS_JAKARTA("Jakarta", R.font.plus_jakarta_sans),
    OUTFIT("Outfit", R.font.outfit),
    PLAYFAIR("Playfair", R.font.playfair_display),
    SPACE_GROTESK("Grotesk", R.font.space_grotesk),
    JETBRAINS_MONO("Mono", R.font.jetbrains_mono),
    QUICKSAND("Quicksand", R.font.quicksand),
    PACIFICO("Pacifico", R.font.pacifico),
    SYSTEM_DEFAULT("System", null)
}

enum class WidgetTextAlignment(val displayName: String) {
    START("Left"),
    CENTER("Center"),
    END("Right")
}

enum class WidgetDecoration(val displayName: String) {
    NONE("None"),
    SPARKLES("Sparkles"),
    HEARTS("Hearts"),
    STARS("Stars"),
    MINIMAL_FRAME("Inner Frame"),
    DOTS("Confetti Dots")
}

enum class PhotoDisplayMode(val displayName: String) {
    CENTER_CROP("Center Crop"),
    FIT_CENTER("Fit Center"),
    CONTAIN("Contain"),
    FILL_ASPECT("Fill Aspect"),
    MANUAL("Manual")
}

enum class PhotoLayout(val displayName: String, val slotCount: Int) {
    SINGLE("Single", 1),
    TWO_HORIZONTAL("2 Split H", 2),
    TWO_VERTICAL("2 Split V", 2),
    FOUR_GRID("4 Grid", 4),
    FOUR_FEATURED("4 Featured", 4),
    SIX_GRID("6 Grid", 6),
    SIX_COLLAGE("6 Collage", 6),
    NINE_GRID("9 Grid", 9),
    COLLAGE_SCATTER("Polaroid Trio", 3)
}

enum class CaptionPosition(val displayName: String) {
    BOTTOM("Bottom"),
    TOP("Top"),
    CENTER("Center")
}

@JsonClass(generateAdapter = true)
data class PhotoItemConfig(
    val id: String = UUID.randomUUID().toString(),
    val localFilePath: String = "",
    val originalUriString: String = "",
    val displayMode: PhotoDisplayMode = PhotoDisplayMode.CENTER_CROP,
    val zoom: Float = 1.0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDegrees: Float = 0f
)

@JsonClass(generateAdapter = true)
data class PhotoWidgetConfig(
    val photos: List<PhotoItemConfig> = emptyList(),
    val layout: PhotoLayout = PhotoLayout.SINGLE,
    val spacingDp: Float = 6f,
    val marginDp: Float = 8f,
    val innerCornerRadiusDp: Float = 12f,
    val photoShadowEnabled: Boolean = false,
    val photoShadowRadiusDp: Float = 6f,
    val overlayColor: Long = 0xFF000000,
    val overlayOpacity: Float = 0f,
    val captionText: String = "",
    val captionColor: Long = 0xFFFFFFFF,
    val captionSizeSp: Float = 15f,
    val captionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val decoration: WidgetDecoration = WidgetDecoration.NONE,
    val decorationColor: Long = 0xFFFFFFFF
)

enum class ClockType(val displayName: String) {
    DIGITAL("Digital"),
    ANALOG("Analog")
}

enum class DigitalClockLayout(val displayName: String) {
    HORIZONTAL("Horizontal"),
    VERTICAL_STACKED("Stacked"),
    SPLIT_PILL("Split Card"),
    MINIMAL_EDITORIAL("Editorial"),
    BOLD_POSTER("Bold Poster")
}

enum class AnalogClockStyle(val displayName: String) {
    CLASSIC_TICKS("Classic Ticks"),
    MINIMAL_DOTS("Minimal Dots"),
    ROMAN_MARKERS("Roman"),
    NUMBERS_MODERN("Numbers"),
    BOHO_SUN("Sunburst")
}

enum class AnalogHandStyle(val displayName: String) {
    SLEEK("Sleek"),
    ROUNDED("Rounded"),
    NEEDLE("Needle"),
    BOLD_MODERN("Bold")
}

@JsonClass(generateAdapter = true)
data class ClockWidgetConfig(
    val clockType: ClockType = ClockType.DIGITAL,
    val digitalLayout: DigitalClockLayout = DigitalClockLayout.HORIZONTAL,
    val analogStyle: AnalogClockStyle = AnalogClockStyle.CLASSIC_TICKS,
    val handStyle: AnalogHandStyle = AnalogHandStyle.ROUNDED,
    val use24HourFormat: Boolean? = null,
    val showAmPm: Boolean = true,
    val showDate: Boolean = true,
    val showSecondsHandOrColon: Boolean = true,
    val digitSizeSp: Float = 44f,
    val fontWeightLevel: Int = 700,
    val alignment: WidgetTextAlignment = WidgetTextAlignment.CENTER,
    val elementSpacingDp: Float = 6f,
    val digitColor: Long = 0xFF202020,
    val dateColor: Long = 0xFF5A5A60,
    val clockFaceColor: Long = 0xFFFFFFFF,
    val markerColor: Long = 0xFF8C8C94,
    val hourHandColor: Long = 0xFF202020,
    val minuteHandColor: Long = 0xFF4F7A65,
    val secondHandColor: Long = 0xFFD97B66,
    val decoration: WidgetDecoration = WidgetDecoration.NONE,
    val decorationColor: Long = 0xFF8C8C94
)

enum class CalendarLayout(val displayName: String) {
    MONTHLY_GRID("Monthly Grid"),
    MINIMAL_CARD("Minimal Card"),
    DATE_FOCUSED("Date Hero"),
    WEEKLY_STRIP("Weekly Strip"),
    COMPACT_AGENDA("Compact Badge")
}

enum class CalendarHighlightStyle(val displayName: String) {
    CIRCLE("Circle"),
    PILL("Rounded Pill"),
    OUTLINE("Outline Ring")
}

@JsonClass(generateAdapter = true)
data class CalendarWidgetConfig(
    val layout: CalendarLayout = CalendarLayout.MONTHLY_GRID,
    val firstDayOfWeek: Int = 7, // 7 = Sunday, 1 = Monday, 6 = Saturday
    val showMonthTitle: Boolean = true,
    val showWeekdayLabels: Boolean = true,
    val selectedDayOfMonth: Int? = null,
    val monthTitleSizeSp: Float = 16f,
    val dateSizeSp: Float = 12f,
    val alignment: WidgetTextAlignment = WidgetTextAlignment.CENTER,
    val cellSpacingDp: Float = 4f,
    val monthTitleColor: Long = 0xFF1E2923,
    val weekdayLabelColor: Long = 0xFF63766B,
    val dateNumberColor: Long = 0xFF232B26,
    val todayHighlightBgColor: Long = 0xFF4F7A65,
    val todayHighlightTextColor: Long = 0xFFFFFFFF,
    val selectedDateBgColor: Long = 0xFFA8D8EA,
    val selectedDateTextColor: Long = 0xFF162229,
    val highlightStyle: CalendarHighlightStyle = CalendarHighlightStyle.CIRCLE
)

enum class MusicSource(val displayName: String, val packageName: String?) {
    LOCAL_MUSIC("Local Music", null),
    YOUTUBE_MUSIC("YouTube Music", "com.google.android.apps.youtube.music"),
    SPOTIFY("Spotify", "com.spotify.music")
}

enum class MusicLayout(val displayName: String) {
    CLASSIC_CARD("Classic Card"),
    COMPACT_PILL("Compact Pill"),
    VINYL_DISC("Vinyl Disc"),
    MINIMAL_ARTWORK("Art Focus")
}

enum class ArtworkPosition(val displayName: String) {
    LEFT("Left"),
    TOP("Top"),
    BACKGROUND_TINT("Backdrop")
}

enum class MusicButtonStyle(val displayName: String) {
    FILLED_CIRCLE("Circle"),
    SOFT_PILL("Soft Pill"),
    OUTLINE("Outline"),
    MINIMAL_ICON("Minimal")
}

@JsonClass(generateAdapter = true)
data class MusicWidgetConfig(
    val source: MusicSource = MusicSource.LOCAL_MUSIC,
    val layout: MusicLayout = MusicLayout.CLASSIC_CARD,
    val artworkPosition: ArtworkPosition = ArtworkPosition.LEFT,
    val artworkSizeDp: Float = 68f,
    val artworkCornerRadiusDp: Float = 14f,
    val artworkBgColor: Long = 0xFFD9ECF8,
    val titleColor: Long = 0xFF1F2229,
    val artistColor: Long = 0xFF5D6270,
    val buttonBgColor: Long = 0xFF202020,
    val buttonIconColor: Long = 0xFFFFFFFF,
    val buttonStyle: MusicButtonStyle = MusicButtonStyle.FILLED_CIRCLE,
    val progressActiveColor: Long = 0xFF6E5FA8,
    val progressTrackColor: Long = 0xFFD8D5E2,
    val decoration: WidgetDecoration = WidgetDecoration.NONE,
    val decorationColor: Long = 0xFF6E5FA8,
    val fontSizeSp: Float = 15f,
    val elementSpacingDp: Float = 8f,
    val alignment: WidgetTextAlignment = WidgetTextAlignment.START,
    val showProgressBar: Boolean = true,
    val showSourceBadge: Boolean = true
)

@JsonClass(generateAdapter = true)
data class WidgetConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "My Widget",
    val category: WidgetCategory = WidgetCategory.PHOTO,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val shape: WidgetShape = WidgetShape.ROUNDED_SQUARE,
    val sizePreset: WidgetSizePreset = WidgetSizePreset.SMALL_2X2,
    val cornerRadiusDp: Float = 24f,
    val background: BackgroundStyle = BackgroundStyle(),
    val border: BorderConfig = BorderConfig(),
    val fontStyle: WidgetFontStyle = WidgetFontStyle.OUTFIT,
    val photoConfig: PhotoWidgetConfig = PhotoWidgetConfig(),
    val clockConfig: ClockWidgetConfig = ClockWidgetConfig(),
    val calendarConfig: CalendarWidgetConfig = CalendarWidgetConfig(),
    val musicConfig: MusicWidgetConfig = MusicWidgetConfig()
) {
    fun effectiveAspectRatio(): Float {
        return when (shape) {
            WidgetShape.HORIZONTAL_RECTANGLE,
            WidgetShape.VERTICAL_RECTANGLE,
            WidgetShape.ROUNDED_RECTANGLE,
            WidgetShape.PILL,
            WidgetShape.ARCH -> shape.aspectRatio
            WidgetShape.CIRCLE,
            WidgetShape.SQUARE,
            WidgetShape.ROUNDED_SQUARE,
            WidgetShape.ORGANIC_WAVY,
            WidgetShape.SCALLOPED_FLOWER,
            WidgetShape.HEART,
            WidgetShape.STAR_BADGE -> {
                if (shape == WidgetShape.ROUNDED_SQUARE || shape == WidgetShape.SQUARE) {
                    when (sizePreset) {
                        WidgetSizePreset.WIDE_4X2 -> 1.85f
                        WidgetSizePreset.TALL_2X4 -> 0.56f
                        else -> 1.0f
                    }
                } else {
                    // Preserve geometric 1:1 proportions for circular/organic/scalloped/heart/badge
                    1.0f
                }
            }
        }
    }

    companion object {
        fun defaultForCategory(category: WidgetCategory, nameOverride: String? = null): WidgetConfig {
            val now = System.currentTimeMillis()
            return when (category) {
                WidgetCategory.PHOTO -> WidgetConfig(
                    id = UUID.randomUUID().toString(),
                    name = nameOverride ?: "Memory Frame",
                    category = WidgetCategory.PHOTO,
                    createdAt = now,
                    updatedAt = now,
                    shape = WidgetShape.ROUNDED_SQUARE,
                    sizePreset = WidgetSizePreset.SMALL_2X2,
                    cornerRadiusDp = 24f,
                    background = BackgroundStyle(
                        type = BackgroundType.SOLID,
                        solidColor = 0xFFF5E6CC
                    ),
                    border = BorderConfig(enabled = false, color = 0xFF202020, thicknessDp = 3f),
                    fontStyle = WidgetFontStyle.PLAYFAIR,
                    photoConfig = PhotoWidgetConfig(
                        layout = PhotoLayout.SINGLE,
                        spacingDp = 6f,
                        marginDp = 10f,
                        innerCornerRadiusDp = 16f
                    )
                )

                WidgetCategory.CLOCK -> WidgetConfig(
                    id = UUID.randomUUID().toString(),
                    name = nameOverride ?: "Studio Clock",
                    category = WidgetCategory.CLOCK,
                    createdAt = now,
                    updatedAt = now,
                    shape = WidgetShape.ROUNDED_RECTANGLE,
                    sizePreset = WidgetSizePreset.WIDE_4X2,
                    cornerRadiusDp = 26f,
                    background = BackgroundStyle(
                        type = BackgroundType.LINEAR_GRADIENT,
                        solidColor = 0xFFE9E3FA,
                        gradientStops = listOf(
                            GradientStop(0f, 0xFFE9E3FA),
                            GradientStop(1f, 0xFFD9ECF8)
                        ),
                        gradientAngle = 135f
                    ),
                    fontStyle = WidgetFontStyle.SPACE_GROTESK,
                    clockConfig = ClockWidgetConfig(
                        clockType = ClockType.DIGITAL,
                        digitalLayout = DigitalClockLayout.HORIZONTAL,
                        digitColor = 0xFF1F2330,
                        dateColor = 0xFF5A6275
                    )
                )

                WidgetCategory.CALENDAR -> WidgetConfig(
                    id = UUID.randomUUID().toString(),
                    name = nameOverride ?: "Sage Month",
                    category = WidgetCategory.CALENDAR,
                    createdAt = now,
                    updatedAt = now,
                    shape = WidgetShape.ROUNDED_SQUARE,
                    sizePreset = WidgetSizePreset.LARGE_4X4,
                    cornerRadiusDp = 26f,
                    background = BackgroundStyle(
                        type = BackgroundType.SOLID,
                        solidColor = 0xFFF2F6F3
                    ),
                    border = BorderConfig(enabled = true, color = 0xFFD0DED5, thicknessDp = 2f),
                    fontStyle = WidgetFontStyle.PLUS_JAKARTA,
                    calendarConfig = CalendarWidgetConfig(
                        layout = CalendarLayout.MONTHLY_GRID,
                        todayHighlightBgColor = 0xFF4F7A65,
                        todayHighlightTextColor = 0xFFFFFFFF
                    )
                )

                WidgetCategory.MUSIC -> WidgetConfig(
                    id = UUID.randomUUID().toString(),
                    name = nameOverride ?: "Vinyl Player",
                    category = WidgetCategory.MUSIC,
                    createdAt = now,
                    updatedAt = now,
                    shape = WidgetShape.HORIZONTAL_RECTANGLE,
                    sizePreset = WidgetSizePreset.WIDE_4X2,
                    cornerRadiusDp = 24f,
                    background = BackgroundStyle(
                        type = BackgroundType.LINEAR_GRADIENT,
                        solidColor = 0xFF20222A,
                        gradientStops = listOf(
                            GradientStop(0f, 0xFF20222A),
                            GradientStop(1f, 0xFF333647)
                        ),
                        gradientAngle = 120f
                    ),
                    fontStyle = WidgetFontStyle.OUTFIT,
                    musicConfig = MusicWidgetConfig(
                        source = MusicSource.LOCAL_MUSIC,
                        layout = MusicLayout.CLASSIC_CARD,
                        artworkBgColor = 0xFF44485E,
                        titleColor = 0xFFF7F7FA,
                        artistColor = 0xFFB8BCCB,
                        buttonBgColor = 0xFFA8D8EA,
                        buttonIconColor = 0xFF151A22,
                        progressActiveColor = 0xFFA8D8EA,
                        progressTrackColor = 0xFF45495C
                    )
                )
            }
        }
    }
}

@JsonClass(generateAdapter = true)
data class ColorPaletteStore(
    val recentColors: List<Long> = listOf(
        0xFF202020, 0xFFF5E6CC, 0xFFA8D8EA, 0xFFB39DDB, 0xFF4F7A65, 0xFFFF69B4
    ),
    val favoriteColors: List<Long> = listOf(
        0xFFFF69B4, 0xFFB39DDB, 0xFFA8D8EA, 0xFFF5E6CC, 0xFF202020
    ),
    val customColors: List<Long> = emptyList()
)
