package com.example.renderer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.text.format.DateFormat
import androidx.core.content.res.ResourcesCompat
import com.example.model.AnalogClockStyle
import com.example.model.AnalogHandStyle
import com.example.model.ArtworkPosition
import com.example.model.BackgroundStyle
import com.example.model.BackgroundType
import com.example.model.BorderConfig
import com.example.model.BorderStyle
import com.example.model.CalendarHighlightStyle
import com.example.model.CalendarLayout
import com.example.model.CaptionPosition
import com.example.model.ClockType
import com.example.model.DigitalClockLayout
import com.example.model.MusicButtonStyle
import com.example.model.MusicLayout
import com.example.model.MusicSource
import com.example.model.PhotoDisplayMode
import com.example.model.PhotoItemConfig
import com.example.model.PhotoLayout
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetDecoration
import com.example.model.WidgetFontStyle
import com.example.model.WidgetShape
import com.example.model.WidgetTextAlignment
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class MusicPlaybackSnapshot(
    val source: MusicSource = MusicSource.LOCAL_MUSIC,
    val trackTitle: String = "Select a track",
    val artist: String = "Ready to play",
    val album: String = "",
    val albumArtBitmap: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 180_000L,
    val isConnected: Boolean = false,
    val statusMessage: String = ""
)

object WidgetBitmapRenderer {

    /**
     * Computes the exact aspect-preserving content rectangle inside a target canvas so that
     * shapes (Circle, Horizontal Rectangle, Vertical Rectangle, Pill, Scalloped Flower, etc.)
     * are NEVER stretched or squashed into squares.
     */
    fun computeContentRect(
        canvasWidth: Float,
        canvasHeight: Float,
        config: WidgetConfig,
        outerPadPx: Float
    ): RectF {
        val availW = max(16f, canvasWidth - outerPadPx * 2f)
        val availH = max(16f, canvasHeight - outerPadPx * 2f)
        val targetAspect = config.effectiveAspectRatio().coerceIn(0.35f, 3.0f)
        val availAspect = availW / availH

        val drawW: Float
        val drawH: Float
        if (availAspect > targetAspect) {
            drawH = availH
            drawW = availH * targetAspect
        } else {
            drawW = availW
            drawH = availW / targetAspect
        }

        val left = (canvasWidth - drawW) / 2f
        val top = (canvasHeight - drawH) / 2f
        return RectF(left, top, left + drawW, top + drawH)
    }

    fun renderWidgetBitmap(
        context: Context,
        config: WidgetConfig,
        widthPx: Int,
        heightPx: Int,
        nowDateTime: ZonedDateTime = ZonedDateTime.now(),
        musicSnapshot: MusicPlaybackSnapshot = MusicPlaybackSnapshot(source = config.musicConfig.source)
    ): Bitmap {
        val safeW = widthPx.coerceIn(120, 960)
        val safeH = heightPx.coerceIn(120, 960)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)

        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        // Scale factor normalized relative to a ~240dp widget baseline so preview and home screen match
        val scale = min(safeW, safeH) / (210f * density) * density

        val borderInset = if (config.border.enabled) {
            (config.border.thicknessDp * scale * 0.65f).coerceAtLeast(2f)
        } else {
            2f
        }

        val contentRect = computeContentRect(
            canvasWidth = safeW.toFloat(),
            canvasHeight = safeH.toFloat(),
            config = config,
            outerPadPx = borderInset
        )

        val minDim = min(contentRect.width(), contentRect.height())
        val resolvedCornerPx = resolveCornerRadiusPx(config, minDim, scale)
        val shapePath = WidgetShapePathBuilder.buildPath(config.shape, contentRect, resolvedCornerPx)

        // 1. Clip to exact shape path and paint background
        canvas.save()
        canvas.clipPath(shapePath)

        drawBackground(canvas, contentRect, config.background)

        // 2. Render category content inside clipped shape
        val typeface = loadTypeface(context, config.fontStyle)
        when (config.category) {
            WidgetCategory.PHOTO -> drawPhotoContent(canvas, contentRect, config, scale, typeface)
            WidgetCategory.CLOCK -> drawClockContent(context, canvas, contentRect, config, scale, typeface, nowDateTime)
            WidgetCategory.CALENDAR -> drawCalendarContent(canvas, contentRect, config, scale, typeface, nowDateTime.toLocalDate())
            WidgetCategory.MUSIC -> drawMusicContent(canvas, contentRect, config, scale, typeface, musicSnapshot)
        }

        // 3. Optional decorative overlay inside shape
        val deco = when (config.category) {
            WidgetCategory.PHOTO -> config.photoConfig.decoration to config.photoConfig.decorationColor
            WidgetCategory.CLOCK -> config.clockConfig.decoration to config.clockConfig.decorationColor
            WidgetCategory.MUSIC -> config.musicConfig.decoration to config.musicConfig.decorationColor
            WidgetCategory.CALENDAR -> WidgetDecoration.NONE to 0xFFFFFFFF
        }
        if (deco.first != WidgetDecoration.NONE) {
            drawDecoration(canvas, contentRect, deco.first, deco.second.toInt(), scale)
        }

        canvas.restore()

        // 4. Draw border precisely following the selected shape
        if (config.border.enabled) {
            drawBorder(canvas, config.shape, contentRect, resolvedCornerPx, config.border, scale)
        }

        return bitmap
    }

    private fun resolveCornerRadiusPx(config: WidgetConfig, minDim: Float, scale: Float): Float {
        val overrideDp = if (config.border.enabled) config.border.cornerRadiusOverrideDp else null
        val dp = overrideDp ?: config.cornerRadiusDp
        return when (config.shape) {
            WidgetShape.SQUARE -> min(dp * scale * 0.25f, minDim * 0.08f)
            WidgetShape.CIRCLE, WidgetShape.PILL -> minDim / 2f
            else -> (dp * scale).coerceIn(0f, minDim / 2f)
        }
    }

    private fun drawBackground(canvas: Canvas, rect: RectF, bg: BackgroundStyle) {
        if (bg.type == BackgroundType.TRANSPARENT || bg.opacity <= 0.01f) return
        val alphaInt = (bg.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (bg.type) {
            BackgroundType.SOLID -> {
                paint.color = applyAlpha(bg.solidColor.toInt(), alphaInt)
                canvas.drawRect(rect, paint)
            }

            BackgroundType.LINEAR_GRADIENT -> {
                val stops = bg.gradientStops.sortedBy { it.position }
                if (stops.size < 2) {
                    paint.color = applyAlpha(bg.solidColor.toInt(), alphaInt)
                } else {
                    val colors = stops.map { applyAlpha(it.color.toInt(), alphaInt) }.toIntArray()
                    val positions = stops.map { it.position.coerceIn(0f, 1f) }.toFloatArray()
                    val rad = Math.toRadians(bg.gradientAngle.toDouble())
                    val dx = cos(rad).toFloat() * rect.width() * 0.5f
                    val dy = sin(rad).toFloat() * rect.height() * 0.5f
                    paint.shader = LinearGradient(
                        rect.centerX() - dx,
                        rect.centerY() - dy,
                        rect.centerX() + dx,
                        rect.centerY() + dy,
                        colors,
                        positions,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, paint)
            }

            BackgroundType.RADIAL_GRADIENT -> {
                val stops = bg.gradientStops.sortedBy { it.position }
                if (stops.size < 2) {
                    paint.color = applyAlpha(bg.solidColor.toInt(), alphaInt)
                } else {
                    val colors = stops.map { applyAlpha(it.color.toInt(), alphaInt) }.toIntArray()
                    val positions = stops.map { it.position.coerceIn(0f, 1f) }.toFloatArray()
                    paint.shader = RadialGradient(
                        rect.centerX(),
                        rect.centerY(),
                        max(rect.width(), rect.height()) * 0.65f,
                        colors,
                        positions,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, paint)
            }

            BackgroundType.TRANSPARENT -> Unit
        }
    }

    private fun drawBorder(
        canvas: Canvas,
        shape: WidgetShape,
        rect: RectF,
        cornerRadiusPx: Float,
        border: BorderConfig,
        scale: Float
    ) {
        val strokePx = (border.thicknessDp * scale).coerceAtLeast(1.5f)
        val alphaInt = (border.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            color = applyAlpha(border.color.toInt(), alphaInt)
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            if (border.style == BorderStyle.DASHED) {
                pathEffect = DashPathEffect(floatArrayOf(strokePx * 3f, strokePx * 2.2f), 0f)
            }
        }

        val insetRect = RectF(
            rect.left + strokePx / 2f,
            rect.top + strokePx / 2f,
            rect.right - strokePx / 2f,
            rect.bottom - strokePx / 2f
        )
        val outerPath = WidgetShapePathBuilder.buildPath(
            shape,
            insetRect,
            (cornerRadiusPx - strokePx / 2f).coerceAtLeast(0f)
        )
        canvas.drawPath(outerPath, paint)

        if (border.style == BorderStyle.DOUBLE) {
            val secondInset = strokePx * 1.6f
            val innerRect = RectF(
                insetRect.left + secondInset,
                insetRect.top + secondInset,
                insetRect.right - secondInset,
                insetRect.bottom - secondInset
            )
            if (innerRect.width() > 8f && innerRect.height() > 8f) {
                paint.strokeWidth = (strokePx * 0.5f).coerceAtLeast(1f)
                val innerPath = WidgetShapePathBuilder.buildPath(
                    shape,
                    innerRect,
                    (cornerRadiusPx - strokePx * 2f).coerceAtLeast(0f)
                )
                canvas.drawPath(innerPath, paint)
            }
        }
    }

    // ==================== PHOTO RENDERING ====================

    private fun drawPhotoContent(
        canvas: Canvas,
        rect: RectF,
        config: WidgetConfig,
        scale: Float,
        typeface: Typeface
    ) {
        val pc = config.photoConfig
        val margin = pc.marginDp * scale
        val spacing = pc.spacingDp * scale
        val innerCorner = pc.innerCornerRadiusDp * scale

        // Shape-safe inset so non-rectangular shapes (circle, flower, heart) frame photos cleanly
        val shapeExtraPad = when (config.shape) {
            WidgetShape.CIRCLE, WidgetShape.ORGANIC_WAVY, WidgetShape.SCALLOPED_FLOWER,
            WidgetShape.HEART, WidgetShape.STAR_BADGE -> min(rect.width(), rect.height()) * 0.04f
            else -> 0f
        }
        val area = RectF(
            rect.left + margin + shapeExtraPad,
            rect.top + margin + shapeExtraPad,
            rect.right - margin - shapeExtraPad,
            rect.bottom - margin - shapeExtraPad
        )
        if (area.width() <= 4f || area.height() <= 4f) return

        val slots = computePhotoSlots(pc.layout, area, spacing)
        slots.forEachIndexed { index, slotRect ->
            val photoItem = pc.photos.getOrNull(index)
            drawPhotoSlot(canvas, slotRect, photoItem, innerCorner, pc.photoShadowEnabled, pc.photoShadowRadiusDp * scale, scale)
        }

        // Optional color overlay
        if (pc.overlayOpacity > 0.01f) {
            val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(pc.overlayColor.toInt(), (pc.overlayOpacity * 255f).roundToInt())
            }
            canvas.drawRect(rect, overlayPaint)
        }

        // Optional caption
        if (pc.captionText.isNotBlank()) {
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pc.captionColor.toInt()
                textSize = pc.captionSizeSp * scale
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
                setShadowLayer(4f * scale, 0f, 1.5f * scale, 0x55000000)
            }
            val textY = when (pc.captionPosition) {
                CaptionPosition.TOP -> area.top + textPaint.textSize + 6f * scale
                CaptionPosition.CENTER -> rect.centerY() + textPaint.textSize * 0.35f
                CaptionPosition.BOTTOM -> area.bottom - 10f * scale
            }
            val maxTextW = area.width() - 16f * scale
            val ellipsized = TextUtils.ellipsize(pc.captionText, textPaint, maxTextW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(ellipsized, rect.centerX(), textY, textPaint)
        }
    }

    private fun computePhotoSlots(layout: PhotoLayout, area: RectF, spacing: Float): List<RectF> {
        val w = area.width()
        val h = area.height()
        val l = area.left
        val t = area.top

        fun grid(cols: Int, rows: Int): List<RectF> {
            val cellW = (w - spacing * (cols - 1)) / cols
            val cellH = (h - spacing * (rows - 1)) / rows
            val result = mutableListOf<RectF>()
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val left = l + c * (cellW + spacing)
                    val top = t + r * (cellH + spacing)
                    result.add(RectF(left, top, left + cellW, top + cellH))
                }
            }
            return result
        }

        return when (layout) {
            PhotoLayout.SINGLE -> listOf(area)
            PhotoLayout.TWO_HORIZONTAL -> grid(2, 1)
            PhotoLayout.TWO_VERTICAL -> grid(1, 2)
            PhotoLayout.FOUR_GRID -> grid(2, 2)
            PhotoLayout.FOUR_FEATURED -> {
                val topH = (h - spacing) * 0.58f
                val botH = (h - spacing) - topH
                val cellW = (w - spacing * 2) / 3f
                listOf(
                    RectF(l, t, l + w, t + topH),
                    RectF(l, t + topH + spacing, l + cellW, t + h),
                    RectF(l + cellW + spacing, t + topH + spacing, l + cellW * 2 + spacing, t + h),
                    RectF(l + cellW * 2 + spacing * 2, t + topH + spacing, l + w, t + h)
                )
            }
            PhotoLayout.SIX_GRID -> if (w >= h) grid(3, 2) else grid(2, 3)
            PhotoLayout.SIX_COLLAGE -> {
                val leftW = (w - spacing) * 0.56f
                val rightW = (w - spacing) - leftW
                val bigH = (h - spacing) * 0.62f
                val smallLeftW = (leftW - spacing) / 2f
                val smallLeftH = h - bigH - spacing
                val rightH = (h - spacing * 2) / 3f
                listOf(
                    RectF(l, t, l + leftW, t + bigH),
                    RectF(l, t + bigH + spacing, l + smallLeftW, t + h),
                    RectF(l + smallLeftW + spacing, t + bigH + spacing, l + leftW, t + h),
                    RectF(l + leftW + spacing, t, l + w, t + rightH),
                    RectF(l + leftW + spacing, t + rightH + spacing, l + w, t + rightH * 2 + spacing),
                    RectF(l + leftW + spacing, t + rightH * 2 + spacing * 2, l + w, t + h)
                )
            }
            PhotoLayout.NINE_GRID -> grid(3, 3)
            PhotoLayout.COLLAGE_SCATTER -> {
                val leftW = (w - spacing) * 0.52f
                val rightW = (w - spacing) - leftW
                val rightH = (h - spacing) / 2f
                listOf(
                    RectF(l, t, l + leftW, t + h),
                    RectF(l + leftW + spacing, t, l + w, t + rightH),
                    RectF(l + leftW + spacing, t + rightH + spacing, l + w, t + h)
                )
            }
        }
    }

    private fun drawPhotoSlot(
        canvas: Canvas,
        slot: RectF,
        photoItem: PhotoItemConfig?,
        cornerPx: Float,
        shadowEnabled: Boolean,
        shadowRadiusPx: Float,
        scale: Float
    ) {
        val radius = min(cornerPx, min(slot.width(), slot.height()) * 0.45f)
        if (shadowEnabled && shadowRadiusPx > 0f) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x22000000
                setShadowLayer(shadowRadiusPx, 0f, 2f * scale, 0x3A000000)
            }
            canvas.drawRoundRect(slot, radius, radius, shadowPaint)
        }

        val slotPath = Path().apply {
            addRoundRect(slot, radius, radius, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipPath(slotPath)

        val bmp = photoItem?.localFilePath?.takeIf { it.isNotBlank() }?.let { loadScaledPhoto(it, slot.width().roundToInt(), slot.height().roundToInt()) }

        if (bmp != null) {
            val matrix = computePhotoMatrix(
                bmpW = bmp.width.toFloat(),
                bmpH = bmp.height.toFloat(),
                slot = slot,
                item = photoItem
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bmp, matrix, paint)
            bmp.recycle()
        } else {
            // Clean neutral placeholder slot when no photo is added yet
            val phBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26888894 }
            canvas.drawRect(slot, phBg)
            val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x665A5D68
                style = Paint.Style.STROKE
                strokeWidth = 2f * scale
            }
            val iconSize = min(slot.width(), slot.height()) * 0.28f
            val iconRect = RectF(
                slot.centerX() - iconSize / 2f,
                slot.centerY() - iconSize / 2f,
                slot.centerX() + iconSize / 2f,
                slot.centerY() + iconSize / 2f
            )
            canvas.drawRoundRect(iconRect, 4f * scale, 4f * scale, iconPaint)
            canvas.drawCircle(iconRect.centerX() - iconSize * 0.16f, iconRect.centerY() - iconSize * 0.14f, iconSize * 0.1f, iconPaint)
        }

        canvas.restore()
    }

    private fun computePhotoMatrix(
        bmpW: Float,
        bmpH: Float,
        slot: RectF,
        item: PhotoItemConfig
    ): Matrix {
        val slotW = slot.width()
        val slotH = slot.height()
        val baseScale = when (item.displayMode) {
            PhotoDisplayMode.CENTER_CROP, PhotoDisplayMode.FILL_ASPECT, PhotoDisplayMode.MANUAL ->
                max(slotW / bmpW, slotH / bmpH)
            PhotoDisplayMode.FIT_CENTER, PhotoDisplayMode.CONTAIN ->
                min(slotW / bmpW, slotH / bmpH)
        }
        val effectiveScale = baseScale * item.zoom.coerceIn(0.4f, 4.5f)
        val matrix = Matrix()
        matrix.postTranslate(-bmpW / 2f, -bmpH / 2f)
        matrix.postScale(effectiveScale, effectiveScale)
        if (item.rotationDegrees != 0f) {
            matrix.postRotate(item.rotationDegrees)
        }
        val panX = item.offsetX.coerceIn(-1.5f, 1.5f) * slotW * 0.5f
        val panY = item.offsetY.coerceIn(-1.5f, 1.5f) * slotH * 0.5f
        matrix.postTranslate(slot.centerX() + panX, slot.centerY() + panY)
        return matrix
    }

    private fun loadScaledPhoto(path: String, reqW: Int, reqH: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            val targetW = reqW.coerceAtLeast(180)
            val targetH = reqH.coerceAtLeast(180)
            while (opts.outWidth / (sample * 2) >= targetW && opts.outHeight / (sample * 2) >= targetH) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        }.getOrNull()
    }

    // ==================== CLOCK RENDERING ====================

    private fun drawClockContent(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: WidgetConfig,
        scale: Float,
        typeface: Typeface,
        now: ZonedDateTime
    ) {
        val cc = config.clockConfig
        if (cc.clockType == ClockType.ANALOG) {
            drawAnalogClock(canvas, rect, config, scale, typeface, now)
        } else {
            drawDigitalClock(context, canvas, rect, config, scale, typeface, now)
        }
    }

    private fun drawDigitalClock(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        config: WidgetConfig,
        scale: Float,
        typeface: Typeface,
        now: ZonedDateTime
    ) {
        val cc = config.clockConfig
        val is24 = cc.use24HourFormat ?: runCatching { DateFormat.is24HourFormat(context) }.getOrDefault(false)
        val hourInt = if (is24) now.hour else {
            val h = now.hour % 12
            if (h == 0) 12 else h
        }
        val hourStr = if (is24) "%02d".format(hourInt) else hourInt.toString()
        val minStr = "%02d".format(now.minute)
        val amPmStr = if (!is24 && cc.showAmPm) if (now.hour < 12) "AM" else "PM" else ""
        val dateStr = now.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))

        val weightTypeface = Typeface.create(typeface, if (cc.fontWeightLevel >= 650) Typeface.BOLD else Typeface.NORMAL)

        val pad = min(rect.width(), rect.height()) * 0.11f
        val availW = rect.width() - pad * 2f

        val textAlign = when (cc.alignment) {
            WidgetTextAlignment.START -> Paint.Align.LEFT
            WidgetTextAlignment.CENTER -> Paint.Align.CENTER
            WidgetTextAlignment.END -> Paint.Align.RIGHT
        }
        val anchorX = when (cc.alignment) {
            WidgetTextAlignment.START -> rect.left + pad
            WidgetTextAlignment.CENTER -> rect.centerX()
            WidgetTextAlignment.END -> rect.right - pad
        }

        // Fit digit size cleanly within available space
        val rawDigitSize = cc.digitSizeSp * scale
        val maxDigitByH = rect.height() * if (cc.digitalLayout == DigitalClockLayout.VERTICAL_STACKED) 0.34f else 0.44f
        val digitSize = min(rawDigitSize, maxDigitByH)

        val digitPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.digitColor.toInt()
            textSize = digitSize
            this.typeface = weightTypeface
            this.textAlign = textAlign
        }

        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.dateColor.toInt()
            textSize = (digitSize * 0.30f).coerceIn(10f * scale, 18f * scale)
            this.typeface = typeface
            this.textAlign = textAlign
        }

        val spacing = cc.elementSpacingDp * scale

        when (cc.digitalLayout) {
            DigitalClockLayout.VERTICAL_STACKED -> {
                val totalH = digitSize * 1.85f + (if (cc.showDate) datePaint.textSize + spacing * 1.5f else 0f)
                var y = rect.centerY() - totalH / 2f + digitSize * 0.85f
                canvas.drawText(hourStr, anchorX, y, digitPaint)
                y += digitSize * 0.92f + spacing * 0.4f
                canvas.drawText(minStr, anchorX, y, digitPaint)
                if (cc.showDate) {
                    y += datePaint.textSize + spacing
                    val fullDate = if (amPmStr.isNotEmpty()) "$amPmStr · $dateStr" else dateStr
                    canvas.drawText(fullDate, anchorX, y, datePaint)
                }
            }

            DigitalClockLayout.SPLIT_PILL -> {
                val pillW = min(availW * 0.44f, rect.height() * 0.56f)
                val pillH = min(rect.height() * 0.56f, pillW * 1.05f)
                val gap = spacing * 1.4f
                val startX = rect.centerX() - pillW - gap / 2f
                val pillTop = rect.centerY() - pillH / 2f - (if (cc.showDate) datePaint.textSize * 0.6f else 0f)
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(cc.digitColor.toInt(), 24)
                }
                val leftPill = RectF(startX, pillTop, startX + pillW, pillTop + pillH)
                val rightPill = RectF(startX + pillW + gap, pillTop, startX + pillW * 2 + gap, pillTop + pillH)
                canvas.drawRoundRect(leftPill, 14f * scale, 14f * scale, cardPaint)
                canvas.drawRoundRect(rightPill, 14f * scale, 14f * scale, cardPaint)

                val centerDigitPaint = TextPaint(digitPaint).apply {
                    this.textAlign = Paint.Align.CENTER
                    textSize = min(digitSize, pillH * 0.62f)
                }
                val baselineOffset = centerDigitPaint.textSize * 0.35f
                canvas.drawText(hourStr, leftPill.centerX(), leftPill.centerY() + baselineOffset, centerDigitPaint)
                canvas.drawText(minStr, rightPill.centerX(), rightPill.centerY() + baselineOffset, centerDigitPaint)

                if (cc.showDate) {
                    val centerDatePaint = TextPaint(datePaint).apply { this.textAlign = Paint.Align.CENTER }
                    val label = if (amPmStr.isNotEmpty()) "$dateStr · $amPmStr" else dateStr
                    canvas.drawText(label, rect.centerX(), leftPill.bottom + datePaint.textSize + spacing, centerDatePaint)
                }
            }

            DigitalClockLayout.MINIMAL_EDITORIAL -> {
                val sep = if (cc.showSecondsHandOrColon) ":" else " "
                val timeText = "$hourStr$sep$minStr"
                val timeWidth = digitPaint.measureText(timeText)
                val fitScale = if (timeWidth > availW * 0.92f) (availW * 0.92f) / timeWidth else 1f
                digitPaint.textSize *= fitScale

                val timeY = rect.centerY() + (if (cc.showDate) -datePaint.textSize * 0.3f else digitPaint.textSize * 0.32f)
                canvas.drawText(timeText, anchorX, timeY, digitPaint)
                if (cc.showDate || amPmStr.isNotEmpty()) {
                    val sub = buildString {
                        if (cc.showDate) append(dateStr.uppercase(Locale.getDefault()))
                        if (cc.showDate && amPmStr.isNotEmpty()) append("  ·  ")
                        if (amPmStr.isNotEmpty()) append(amPmStr)
                    }
                    datePaint.letterSpacing = 0.08f
                    canvas.drawText(sub, anchorX, timeY + datePaint.textSize + spacing * 1.2f, datePaint)
                }
            }

            DigitalClockLayout.BOLD_POSTER -> {
                val timeText = "$hourStr:$minStr"
                digitPaint.textSize = min(rect.height() * 0.50f, availW * 0.34f)
                val wMeasure = digitPaint.measureText(timeText)
                if (wMeasure > availW * 0.94f) {
                    digitPaint.textSize *= (availW * 0.94f) / wMeasure
                }
                val baseY = rect.centerY() + digitPaint.textSize * 0.22f
                canvas.drawText(timeText, anchorX, baseY, digitPaint)
                if (cc.showDate) {
                    canvas.drawText(
                        now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())),
                        anchorX,
                        baseY - digitPaint.textSize * 0.92f - spacing,
                        datePaint
                    )
                }
                if (amPmStr.isNotEmpty()) {
                    canvas.drawText(amPmStr, anchorX, baseY + datePaint.textSize + spacing, datePaint)
                }
            }

            DigitalClockLayout.HORIZONTAL -> {
                val sep = if (cc.showSecondsHandOrColon) ":" else " "
                val timeText = "$hourStr$sep$minStr"
                val wMeasure = digitPaint.measureText(timeText)
                if (wMeasure > availW * 0.88f) {
                    digitPaint.textSize *= (availW * 0.88f) / wMeasure
                }
                val yOffset = if (cc.showDate) -(datePaint.textSize + spacing) * 0.45f else 0f
                val timeY = rect.centerY() + digitPaint.textSize * 0.34f + yOffset
                canvas.drawText(timeText, anchorX, timeY, digitPaint)

                if (amPmStr.isNotEmpty()) {
                    val amPaint = TextPaint(datePaint).apply {
                        textSize = digitPaint.textSize * 0.28f
                        this.textAlign = Paint.Align.LEFT
                    }
                    val timeRight = when (cc.alignment) {
                        WidgetTextAlignment.CENTER -> rect.centerX() + digitPaint.measureText(timeText) / 2f + 6f * scale
                        WidgetTextAlignment.START -> anchorX + digitPaint.measureText(timeText) + 6f * scale
                        WidgetTextAlignment.END -> anchorX + 4f * scale
                    }
                    if (cc.alignment != WidgetTextAlignment.END) {
                        canvas.drawText(amPmStr, timeRight, timeY - digitPaint.textSize * 0.42f, amPaint)
                    }
                }
                if (cc.showDate) {
                    canvas.drawText(dateStr, anchorX, timeY + datePaint.textSize + spacing, datePaint)
                }
            }
        }
    }

    private fun drawAnalogClock(
        canvas: Canvas,
        rect: RectF,
        config: WidgetConfig,
        scale: Float,
        typeface: Typeface,
        now: ZonedDateTime
    ) {
        val cc = config.clockConfig
        val radius = min(rect.width(), rect.height()) * 0.40f
        val cx = rect.centerX()
        val cy = rect.centerY()

        // Clock dial face
        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.clockFaceColor.toInt()
        }
        canvas.drawCircle(cx, cy, radius, facePaint)

        // Subtle dial ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = applyAlpha(cc.markerColor.toInt(), 60)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * scale
        }
        canvas.drawCircle(cx, cy, radius, ringPaint)

        // Markers
        val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.markerColor.toInt()
            strokeCap = Paint.Cap.ROUND
        }
        val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.markerColor.toInt()
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
            textSize = (radius * 0.17f).coerceAtLeast(8f * scale)
        }
        val romans = listOf("XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI")

        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30.0) - 90.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            when (cc.analogStyle) {
                AnalogClockStyle.CLASSIC_TICKS -> {
                    val innerR = radius * if (i % 3 == 0) 0.78f else 0.85f
                    val outerR = radius * 0.93f
                    markerPaint.strokeWidth = (if (i % 3 == 0) 2.8f else 1.6f) * scale
                    canvas.drawLine(cx + innerR * cosA, cy + innerR * sinA, cx + outerR * cosA, cy + outerR * sinA, markerPaint)
                }
                AnalogClockStyle.MINIMAL_DOTS -> {
                    val dotR = radius * 0.86f
                    val size = (if (i % 3 == 0) 3.2f else 1.8f) * scale
                    canvas.drawCircle(cx + dotR * cosA, cy + dotR * sinA, size, markerPaint)
                }
                AnalogClockStyle.ROMAN_MARKERS -> {
                    val textR = radius * 0.79f
                    canvas.drawText(romans[i], cx + textR * cosA, cy + textR * sinA + numPaint.textSize * 0.35f, numPaint)
                }
                AnalogClockStyle.NUMBERS_MODERN -> {
                    val textR = radius * 0.79f
                    val label = if (i == 0) "12" else i.toString()
                    canvas.drawText(label, cx + textR * cosA, cy + textR * sinA + numPaint.textSize * 0.35f, numPaint)
                }
                AnalogClockStyle.BOHO_SUN -> {
                    val innerR = radius * 0.76f
                    val outerR = radius * if (i % 2 == 0) 0.95f else 0.87f
                    markerPaint.strokeWidth = 2.2f * scale
                    canvas.drawLine(cx + innerR * cosA, cy + innerR * sinA, cx + outerR * cosA, cy + outerR * sinA, markerPaint)
                }
            }
        }

        // Optional date badge on dial
        if (cc.showDate) {
            val dateText = now.format(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()))
            val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cc.dateColor.toInt()
                textSize = (radius * 0.15f).coerceAtLeast(8f * scale)
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(dateText, cx, cy + radius * 0.44f, datePaint)
        }

        // Hands
        val hourAngle = ((now.hour % 12) + now.minute / 60f) * 30f - 90f
        val minAngle = (now.minute + now.second / 60f) * 6f - 90f
        val secAngle = now.second * 6f - 90f

        val cap = when (cc.handStyle) {
            AnalogHandStyle.ROUNDED, AnalogHandStyle.BOLD_MODERN -> Paint.Cap.ROUND
            AnalogHandStyle.SLEEK, AnalogHandStyle.NEEDLE -> Paint.Cap.BUTT
        }
        val widthMult = when (cc.handStyle) {
            AnalogHandStyle.NEEDLE -> 0.65f
            AnalogHandStyle.SLEEK -> 0.85f
            AnalogHandStyle.ROUNDED -> 1.0f
            AnalogHandStyle.BOLD_MODERN -> 1.45f
        }

        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.hourHandColor.toInt()
            strokeWidth = 4.6f * scale * widthMult
            strokeCap = cap
        }
        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.minuteHandColor.toInt()
            strokeWidth = 3.2f * scale * widthMult
            strokeCap = cap
        }
        drawHand(canvas, cx, cy, radius * 0.52f, hourAngle, hourPaint)
        drawHand(canvas, cx, cy, radius * 0.74f, minAngle, minPaint)

        if (cc.showSecondsHandOrColon) {
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cc.secondHandColor.toInt()
                strokeWidth = 1.6f * scale
                strokeCap = Paint.Cap.ROUND
            }
            drawHand(canvas, cx, cy, radius * 0.80f, secAngle, secPaint)
        }

        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cc.hourHandColor.toInt()
        }
        canvas.drawCircle(cx, cy, 4.2f * scale, centerPaint)
    }

    private fun drawHand(canvas: Canvas, cx: Float, cy: Float, length: Float, angleDeg: Float, paint: Paint) {
        val rad = Math.toRadians(angleDeg.toDouble())
        canvas.drawLine(
            cx,
            cy,
            cx + length * cos(rad).toFloat(),
            cy + length * sin(rad).toFloat(),
            paint
        )
    }

    // ==================== CALENDAR RENDERING ====================

    private fun drawCalendarContent(
        canvas: Canvas,
        rect: RectF,
        config: WidgetConfig,
        scale: Float,
        typeface: Typeface,
        today: LocalDate
    ) {
        val cal = config.calendarConfig
        val pad = min(rect.width(), rect.height()) * 0.10f
        val area = RectF(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad)
        if (area.width() <= 8f || area.height() <= 8f) return

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cal.monthTitleColor.toInt()
            textSize = min(cal.monthTitleSizeSp * scale, area.height() * 0.14f)
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textAlign = when (cal.alignment) {
                WidgetTextAlignment.START -> Paint.Align.LEFT
                WidgetTextAlignment.CENTER -> Paint.Align.CENTER
                WidgetTextAlignment.END -> Paint.Align.RIGHT
            }
        }
        val titleX = when (cal.alignment) {
            WidgetTextAlignment.START -> area.left
            WidgetTextAlignment.CENTER -> area.centerX()
            WidgetTextAlignment.END -> area.right
        }

        when (cal.layout) {
            CalendarLayout.DATE_FOCUSED -> {
                val monthLabel = today.month.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase(Locale.getDefault())
                val weekdayLabel = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                val dayNum = today.dayOfMonth.toString()

                val bigPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cal.todayHighlightBgColor.toInt()
                    textSize = min(area.height() * 0.50f, area.width() * 0.45f)
                    this.typeface = Typeface.create(typeface, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cal.weekdayLabelColor.toInt()
                    textSize = min(cal.dateSizeSp * scale * 1.15f, area.height() * 0.12f)
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }

                if (cal.showMonthTitle) {
                    val mPaint = TextPaint(titlePaint).apply { textAlign = Paint.Align.CENTER }
                    canvas.drawText("$monthLabel ${today.year}", area.centerX(), area.top + mPaint.textSize, mPaint)
                }
                canvas.drawText(dayNum, area.centerX(), area.centerY() + bigPaint.textSize * 0.34f, bigPaint)
                if (cal.showWeekdayLabels) {
                    canvas.drawText(weekdayLabel, area.centerX(), area.bottom - 4f * scale, subPaint)
                }
            }

            CalendarLayout.COMPACT_AGENDA -> {
                val leftW = area.width() * 0.38f
                val pillRect = RectF(area.left, area.top + area.height() * 0.08f, area.left + leftW, area.bottom - area.height() * 0.08f)
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cal.todayHighlightBgColor.toInt() }
                canvas.drawRoundRect(pillRect, 14f * scale, 14f * scale, pillPaint)

                val dayPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cal.todayHighlightTextColor.toInt()
                    textSize = min(pillRect.height() * 0.48f, pillRect.width() * 0.6f)
                    this.typeface = Typeface.create(typeface, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val wkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = applyAlpha(cal.todayHighlightTextColor.toInt(), 215)
                    textSize = (dayPaint.textSize * 0.32f).coerceAtLeast(9f * scale)
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(today.dayOfMonth.toString(), pillRect.centerX(), pillRect.centerY() + dayPaint.textSize * 0.25f, dayPaint)
                canvas.drawText(today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(), pillRect.centerX(), pillRect.top + wkPaint.textSize + 8f * scale, wkPaint)

                val rightX = pillRect.right + 14f * scale
                val rightTitle = TextPaint(titlePaint).apply { textAlign = Paint.Align.LEFT }
                val rightSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cal.dateNumberColor.toInt()
                    textSize = (cal.dateSizeSp * scale).coerceAtMost(area.height() * 0.13f)
                    this.typeface = typeface
                }
                val monthName = today.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
                canvas.drawText("$monthName ${today.year}", rightX, area.centerY() - 4f * scale, rightTitle)
                val daysLeft = today.lengthOfMonth() - today.dayOfMonth
                canvas.drawText("Day ${today.dayOfYear} · $daysLeft days left in month", rightX, area.centerY() + rightSub.textSize + 6f * scale, rightSub)
            }

            CalendarLayout.WEEKLY_STRIP -> {
                var topY = area.top
                if (cal.showMonthTitle) {
                    canvas.drawText(
                        today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                        titleX,
                        topY + titlePaint.textSize,
                        titlePaint
                    )
                    topY += titlePaint.textSize + 10f * scale
                }
                val startOfWeek = findWeekStart(today, cal.firstDayOfWeek)
                val colW = area.width() / 7f
                val wkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cal.weekdayLabelColor.toInt()
                    textSize = (cal.dateSizeSp * 0.85f * scale).coerceAtLeast(8f * scale)
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }
                val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = (cal.dateSizeSp * 1.1f * scale).coerceAtLeast(10f * scale)
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }

                val centerY = (topY + area.bottom) / 2f
                for (i in 0 until 7) {
                    val date = startOfWeek.plusDays(i.toLong())
                    val cx = area.left + colW * (i + 0.5f)
                    if (cal.showWeekdayLabels) {
                        val wk = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
                        canvas.drawText(wk, cx, centerY - numPaint.textSize * 0.85f, wkPaint)
                    }
                    val isToday = date == today
                    val isSelected = cal.selectedDayOfMonth == date.dayOfMonth && date.month == today.month
                    drawDayBadge(canvas, cx, centerY + numPaint.textSize * 0.7f, min(colW * 0.42f, 18f * scale), date.dayOfMonth.toString(), isToday, isSelected, cal, numPaint)
                }
            }

            CalendarLayout.MINIMAL_CARD,
            CalendarLayout.MONTHLY_GRID -> {
                var cursorY = area.top
                if (cal.showMonthTitle) {
                    val fmt = if (cal.layout == CalendarLayout.MINIMAL_CARD) "MMM yyyy" else "MMMM yyyy"
                    canvas.drawText(
                        today.format(DateTimeFormatter.ofPattern(fmt, Locale.getDefault())),
                        titleX,
                        cursorY + titlePaint.textSize,
                        titlePaint
                    )
                    cursorY += titlePaint.textSize + 8f * scale
                }

                val colW = area.width() / 7f
                val firstDayEnum = DayOfWeek.of(cal.firstDayOfWeek.coerceIn(1, 7))

                if (cal.showWeekdayLabels) {
                    val wkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = cal.weekdayLabelColor.toInt()
                        textSize = min(cal.dateSizeSp * 0.88f * scale, colW * 0.48f)
                        this.typeface = typeface
                        textAlign = Paint.Align.CENTER
                    }
                    for (i in 0 until 7) {
                        val dow = firstDayEnum.plus(i.toLong())
                        val label = dow.getDisplayName(TextStyle.NARROW, Locale.getDefault())
                        canvas.drawText(label, area.left + colW * (i + 0.5f), cursorY + wkPaint.textSize, wkPaint)
                    }
                    cursorY += wkPaint.textSize + 6f * scale
                }

                val ym = YearMonth.from(today)
                val firstOfMonth = ym.atDay(1)
                val leadingEmpty = ((firstOfMonth.dayOfWeek.value - firstDayEnum.value) + 7) % 7
                val daysInMonth = ym.lengthOfMonth()
                val totalCells = leadingEmpty + daysInMonth
                val rows = ((totalCells + 6) / 7).coerceIn(4, 6)

                val availH = (area.bottom - cursorY).coerceAtLeast(24f)
                val rowH = availH / rows
                val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = min(cal.dateSizeSp * scale, min(colW * 0.52f, rowH * 0.58f))
                    this.typeface = typeface
                    textAlign = Paint.Align.CENTER
                }
                val badgeRadius = min(colW, rowH) * 0.40f

                for (day in 1..daysInMonth) {
                    val cellIdx = leadingEmpty + day - 1
                    val col = cellIdx % 7
                    val row = cellIdx / 7
                    val cx = area.left + colW * (col + 0.5f)
                    val cy = cursorY + rowH * (row + 0.5f)
                    val isToday = day == today.dayOfMonth
                    val isSelected = cal.selectedDayOfMonth == day
                    drawDayBadge(canvas, cx, cy, badgeRadius, day.toString(), isToday, isSelected, cal, numPaint)
                }
            }
        }
    }

    private fun drawDayBadge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        text: String,
        isToday: Boolean,
        isSelected: Boolean,
        cal: com.example.model.CalendarWidgetConfig,
        paint: TextPaint
    ) {
        if (isToday || isSelected) {
            val bgColor = if (isToday) cal.todayHighlightBgColor.toInt() else cal.selectedDateBgColor.toInt()
            val fgColor = if (isToday) cal.todayHighlightTextColor.toInt() else cal.selectedDateTextColor.toInt()
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
            when (cal.highlightStyle) {
                CalendarHighlightStyle.CIRCLE -> canvas.drawCircle(cx, cy, radius, bgPaint)
                CalendarHighlightStyle.PILL -> canvas.drawRoundRect(
                    RectF(cx - radius * 1.1f, cy - radius * 0.85f, cx + radius * 1.1f, cy + radius * 0.85f),
                    radius * 0.5f,
                    radius * 0.5f,
                    bgPaint
                )
                CalendarHighlightStyle.OUTLINE -> {
                    bgPaint.style = Paint.Style.STROKE
                    bgPaint.strokeWidth = (radius * 0.18f).coerceAtLeast(2f)
                    canvas.drawCircle(cx, cy, radius * 0.9f, bgPaint)
                }
            }
            paint.color = if (cal.highlightStyle == CalendarHighlightStyle.OUTLINE) bgColor else fgColor
        } else {
            paint.color = cal.dateNumberColor.toInt()
        }
        canvas.drawText(text, cx, cy + paint.textSize * 0.35f, paint)
    }

    private fun findWeekStart(date: LocalDate, firstDayValue: Int): LocalDate {
        val target = DayOfWeek.of(firstDayValue.coerceIn(1, 7))
        var cursor = date
        while (cursor.dayOfWeek != target) {
            cursor = cursor.minusDays(1)
        }
        return cursor
    }

    // ==================== MUSIC RENDERING ====================

    private fun drawMusicContent(
        canvas: Canvas,
        rect: RectF,
        config: WidgetConfig,
        scale: Float,
        typeface: Typeface,
        snapshot: MusicPlaybackSnapshot
    ) {
        val mc = config.musicConfig
        val pad = min(rect.width(), rect.height()) * 0.09f
        val area = RectF(rect.left + pad, rect.top + pad, rect.right - pad, rect.bottom - pad)
        if (area.width() <= 12f || area.height() <= 12f) return

        // Optional blurred/tinted backdrop artwork
        if (mc.artworkPosition == ArtworkPosition.BACKGROUND_TINT && snapshot.albumArtBitmap != null) {
            val bmp = snapshot.albumArtBitmap
            val m = Matrix()
            val s = max(rect.width() / bmp.width, rect.height() / bmp.height)
            m.postScale(s, s)
            m.postTranslate(rect.centerX() - (bmp.width * s) / 2f, rect.centerY() - (bmp.height * s) / 2f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 75 }
            canvas.drawBitmap(bmp, m, p)
        }

        val isWide = rect.width() > rect.height() * 1.35f
        val artSide = when {
            mc.layout == MusicLayout.COMPACT_PILL -> min(area.height() * 0.72f, 52f * scale)
            isWide -> min(area.height() * 0.78f, mc.artworkSizeDp * scale)
            else -> min(area.width() * 0.44f, min(area.height() * 0.40f, mc.artworkSizeDp * scale))
        }

        val artRect = if (mc.artworkPosition == ArtworkPosition.TOP || (!isWide && mc.layout == MusicLayout.MINIMAL_ARTWORK)) {
            RectF(area.centerX() - artSide / 2f, area.top, area.centerX() + artSide / 2f, area.top + artSide)
        } else {
            RectF(area.left, area.centerY() - artSide / 2f, area.left + artSide, area.centerY() + artSide / 2f)
        }

        if (mc.artworkPosition != ArtworkPosition.BACKGROUND_TINT) {
            drawAlbumArt(canvas, artRect, mc.layout == MusicLayout.VINYL_DISC, mc.artworkCornerRadiusDp * scale, mc.artworkBgColor.toInt(), snapshot.albumArtBitmap, scale)
        }

        // Info & controls area
        val infoLeft = if (mc.artworkPosition == ArtworkPosition.LEFT && mc.layout != MusicLayout.MINIMAL_ARTWORK) {
            artRect.right + 12f * scale
        } else {
            area.left
        }
        val infoTop = if (mc.artworkPosition == ArtworkPosition.TOP) artRect.bottom + 8f * scale else area.top
        val infoRect = RectF(infoLeft, infoTop, area.right, area.bottom)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mc.titleColor.toInt()
            textSize = (mc.fontSizeSp * scale).coerceAtMost(infoRect.height() * 0.22f)
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mc.artistColor.toInt()
            textSize = (titlePaint.textSize * 0.80f).coerceAtLeast(9f * scale)
            this.typeface = typeface
            textAlign = Paint.Align.LEFT
        }

        val titleY = infoRect.top + titlePaint.textSize + 2f * scale
        val maxTextW = (infoRect.width() - 4f * scale).coerceAtLeast(24f)
        val titleStr = TextUtils.ellipsize(snapshot.trackTitle, titlePaint, maxTextW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(titleStr, infoRect.left, titleY, titlePaint)

        val artistY = titleY + artistPaint.textSize + 4f * scale
        val artistStr = TextUtils.ellipsize(snapshot.artist, artistPaint, maxTextW, TextUtils.TruncateAt.END).toString()
        canvas.drawText(artistStr, infoRect.left, artistY, artistPaint)

        if (mc.showSourceBadge) {
            val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = applyAlpha(mc.artistColor.toInt(), 180)
                textSize = (artistPaint.textSize * 0.78f).coerceAtLeast(8f * scale)
                this.typeface = typeface
            }
            canvas.drawText(snapshot.source.displayName, infoRect.left, artistY + badgePaint.textSize + 3f * scale, badgePaint)
        }

        // Progress bar
        val controlsBottom = infoRect.bottom
        val btnRadius = min(18f * scale, infoRect.height() * 0.19f)
        val controlsCenterY = controlsBottom - btnRadius - 2f * scale

        if (mc.showProgressBar && infoRect.height() > 64f * scale) {
            val barY = controlsCenterY - btnRadius - 8f * scale
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mc.progressTrackColor.toInt()
                strokeWidth = 3.2f * scale
                strokeCap = Paint.Cap.ROUND
            }
            val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mc.progressActiveColor.toInt()
                strokeWidth = 3.2f * scale
                strokeCap = Paint.Cap.ROUND
            }
            val progress = if (snapshot.durationMs > 0L) {
                (snapshot.positionMs.toFloat() / snapshot.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0.35f
            canvas.drawLine(infoRect.left, barY, infoRect.right, barY, trackPaint)
            canvas.drawLine(infoRect.left, barY, infoRect.left + infoRect.width() * progress, barY, activePaint)
        }

        // Transport controls (Prev / Play-Pause / Next)
        val centerX = infoRect.centerX()
        val btnGap = min(38f * scale, infoRect.width() * 0.28f)
        drawMusicButton(canvas, centerX - btnGap, controlsCenterY, btnRadius * 0.82f, mc.buttonStyle, mc.buttonBgColor.toInt(), mc.buttonIconColor.toInt(), MusicGlyph.PREV, scale)
        drawMusicButton(
            canvas,
            centerX,
            controlsCenterY,
            btnRadius,
            mc.buttonStyle,
            mc.buttonBgColor.toInt(),
            mc.buttonIconColor.toInt(),
            if (snapshot.isPlaying) MusicGlyph.PAUSE else MusicGlyph.PLAY,
            scale
        )
        drawMusicButton(canvas, centerX + btnGap, controlsCenterY, btnRadius * 0.82f, mc.buttonStyle, mc.buttonBgColor.toInt(), mc.buttonIconColor.toInt(), MusicGlyph.NEXT, scale)
    }

    private enum class MusicGlyph { PREV, PLAY, PAUSE, NEXT }

    private fun drawAlbumArt(
        canvas: Canvas,
        rect: RectF,
        isVinyl: Boolean,
        cornerPx: Float,
        bgColor: Int,
        bitmap: Bitmap?,
        scale: Float
    ) {
        val radius = if (isVinyl) min(rect.width(), rect.height()) / 2f else min(cornerPx, min(rect.width(), rect.height()) * 0.45f)
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRect(rect, bgPaint)

        if (bitmap != null) {
            val s = max(rect.width() / bitmap.width, rect.height() / bitmap.height)
            val m = Matrix().apply {
                postScale(s, s)
                postTranslate(rect.centerX() - (bitmap.width * s) / 2f, rect.centerY() - (bitmap.height * s) / 2f)
            }
            canvas.drawBitmap(bitmap, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x55FFFFFF
                style = Paint.Style.STROKE
                strokeWidth = 2.4f * scale
            }
            canvas.drawCircle(rect.centerX(), rect.centerY(), min(rect.width(), rect.height()) * 0.22f, notePaint)
        }

        if (isVinyl) {
            val spindlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC16161A.toInt() }
            canvas.drawCircle(rect.centerX(), rect.centerY(), min(rect.width(), rect.height()) * 0.14f, spindlePaint)
            val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
            canvas.drawCircle(rect.centerX(), rect.centerY(), min(rect.width(), rect.height()) * 0.05f, holePaint)
        }

        canvas.restore()
    }

    private fun drawMusicButton(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        style: MusicButtonStyle,
        bgColor: Int,
        iconColor: Int,
        glyph: MusicGlyph,
        scale: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (style) {
            MusicButtonStyle.FILLED_CIRCLE -> {
                bgPaint.color = bgColor
                canvas.drawCircle(cx, cy, radius, bgPaint)
            }
            MusicButtonStyle.SOFT_PILL -> {
                bgPaint.color = applyAlpha(bgColor, 55)
                canvas.drawRoundRect(RectF(cx - radius * 1.15f, cy - radius * 0.9f, cx + radius * 1.15f, cy + radius * 0.9f), radius, radius, bgPaint)
            }
            MusicButtonStyle.OUTLINE -> {
                bgPaint.color = bgColor
                bgPaint.style = Paint.Style.STROKE
                bgPaint.strokeWidth = 1.6f * scale
                canvas.drawCircle(cx, cy, radius, bgPaint)
            }
            MusicButtonStyle.MINIMAL_ICON -> Unit
        }

        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (style == MusicButtonStyle.FILLED_CIRCLE) iconColor else bgColor
            this.style = Paint.Style.FILL
        }
        val g = radius * 0.44f
        when (glyph) {
            MusicGlyph.PLAY -> {
                val p = Path().apply {
                    moveTo(cx - g * 0.55f, cy - g * 0.85f)
                    lineTo(cx + g * 0.95f, cy)
                    lineTo(cx - g * 0.55f, cy + g * 0.85f)
                    close()
                }
                canvas.drawPath(p, fgPaint)
            }
            MusicGlyph.PAUSE -> {
                val barW = g * 0.42f
                canvas.drawRoundRect(RectF(cx - g * 0.68f, cy - g * 0.78f, cx - g * 0.68f + barW, cy + g * 0.78f), 2f, 2f, fgPaint)
                canvas.drawRoundRect(RectF(cx + g * 0.68f - barW, cy - g * 0.78f, cx + g * 0.68f, cy + g * 0.78f), 2f, 2f, fgPaint)
            }
            MusicGlyph.NEXT -> {
                val p = Path().apply {
                    moveTo(cx - g * 0.75f, cy - g * 0.72f)
                    lineTo(cx + g * 0.35f, cy)
                    lineTo(cx - g * 0.75f, cy + g * 0.72f)
                    close()
                }
                canvas.drawPath(p, fgPaint)
                canvas.drawRect(RectF(cx + g * 0.48f, cy - g * 0.72f, cx + g * 0.78f, cy + g * 0.72f), fgPaint)
            }
            MusicGlyph.PREV -> {
                val p = Path().apply {
                    moveTo(cx + g * 0.75f, cy - g * 0.72f)
                    lineTo(cx - g * 0.35f, cy)
                    lineTo(cx + g * 0.75f, cy + g * 0.72f)
                    close()
                }
                canvas.drawPath(p, fgPaint)
                canvas.drawRect(RectF(cx - g * 0.78f, cy - g * 0.72f, cx - g * 0.48f, cy + g * 0.72f), fgPaint)
            }
        }
    }

    // ==================== DECORATIONS & UTILITIES ====================

    private fun drawDecoration(
        canvas: Canvas,
        rect: RectF,
        decoration: WidgetDecoration,
        color: Int,
        scale: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = applyAlpha(color, 185)
        }
        val pts = listOf(
            rect.left + rect.width() * 0.14f to rect.top + rect.height() * 0.15f,
            rect.right - rect.width() * 0.14f to rect.top + rect.height() * 0.17f,
            rect.right - rect.width() * 0.16f to rect.bottom - rect.height() * 0.15f
        )
        when (decoration) {
            WidgetDecoration.NONE -> Unit
            WidgetDecoration.MINIMAL_FRAME -> {
                val inset = min(rect.width(), rect.height()) * 0.06f
                val inner = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.4f * scale
                canvas.drawRoundRect(inner, 14f * scale, 14f * scale, paint)
            }
            WidgetDecoration.DOTS -> {
                pts.forEachIndexed { idx, (x, y) ->
                    canvas.drawCircle(x, y, (4f + idx) * scale, paint)
                }
            }
            WidgetDecoration.SPARKLES -> {
                pts.forEach { (x, y) -> drawFourPointStar(canvas, x, y, 7f * scale, paint) }
            }
            WidgetDecoration.STARS -> {
                pts.forEach { (x, y) -> drawFivePointStar(canvas, x, y, 7.5f * scale, paint) }
            }
            WidgetDecoration.HEARTS -> {
                pts.forEach { (x, y) -> drawMiniHeart(canvas, x, y, 7.5f * scale, paint) }
            }
        }
    }

    private fun drawFourPointStar(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadTo(cx, cy, cx + r, cy)
            quadTo(cx, cy, cx, cy + r)
            quadTo(cx, cy, cx - r, cy)
            quadTo(cx, cy, cx, cy - r)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawFivePointStar(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path()
        val inner = r * 0.45f
        for (i in 0 until 10) {
            val rad = Math.toRadians((i * 36.0) - 90.0)
            val radLen = if (i % 2 == 0) r else inner
            val x = cx + radLen * cos(rad).toFloat()
            val y = cy + radLen * sin(rad).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawMiniHeart(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - r * 0.25f)
            cubicTo(cx - r * 0.1f, cy - r * 0.85f, cx - r, cy - r * 0.85f, cx - r, cy - r * 0.15f)
            cubicTo(cx - r, cy + r * 0.45f, cx - r * 0.35f, cy + r * 0.72f, cx, cy + r)
            cubicTo(cx + r * 0.35f, cy + r * 0.72f, cx + r, cy + r * 0.45f, cx + r, cy - r * 0.15f)
            cubicTo(cx + r, cy - r * 0.85f, cx + r * 0.1f, cy - r * 0.85f, cx, cy - r * 0.25f)
            close()
        }
        canvas.drawPath(path, paint)
    }

    fun loadTypeface(context: Context, style: WidgetFontStyle): Typeface {
        val resId = style.fontRes ?: return Typeface.DEFAULT
        return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT
    }

    private fun applyAlpha(color: Int, alpha: Int): Int {
        val a = ((Color.alpha(color) / 255f) * alpha).roundToInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
