package com.example.renderer

import android.graphics.Path
import android.graphics.RectF
import com.example.model.WidgetShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object WidgetShapePathBuilder {

    fun buildPath(
        shape: WidgetShape,
        bounds: RectF,
        cornerRadiusPx: Float
    ): Path {
        val path = Path()
        val w = bounds.width()
        val h = bounds.height()
        val minDim = min(w, h)
        if (minDim <= 0f) return path

        when (shape) {
            WidgetShape.SQUARE -> {
                val r = min(cornerRadiusPx, minDim * 0.08f)
                path.addRoundRect(bounds, r, r, Path.Direction.CW)
            }

            WidgetShape.ROUNDED_SQUARE,
            WidgetShape.ROUNDED_RECTANGLE,
            WidgetShape.HORIZONTAL_RECTANGLE,
            WidgetShape.VERTICAL_RECTANGLE -> {
                val r = cornerRadiusPx.coerceIn(0f, minDim / 2f)
                path.addRoundRect(bounds, r, r, Path.Direction.CW)
            }

            WidgetShape.CIRCLE -> {
                val diameter = minDim
                val left = bounds.centerX() - diameter / 2f
                val top = bounds.centerY() - diameter / 2f
                val squareRect = RectF(left, top, left + diameter, top + diameter)
                path.addOval(squareRect, Path.Direction.CW)
            }

            WidgetShape.PILL -> {
                val r = minDim / 2f
                path.addRoundRect(bounds, r, r, Path.Direction.CW)
            }

            WidgetShape.ORGANIC_WAVY -> {
                val cx = bounds.centerX()
                val cy = bounds.centerY()
                val rx = w / 2f
                val ry = h / 2f
                val steps = 120
                for (i in 0 until steps) {
                    val theta = (2.0 * PI * i / steps).toFloat()
                    val mod = 1f + 0.055f * sin(4f * theta) + 0.035f * cos(3f * theta) - 0.025f * cos(5f * theta)
                    val norm = mod / 1.115f
                    val x = cx + rx * norm * cos(theta)
                    val y = cy + ry * norm * sin(theta)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            WidgetShape.SCALLOPED_FLOWER -> {
                val cx = bounds.centerX()
                val cy = bounds.centerY()
                val rx = w / 2f
                val ry = h / 2f
                val steps = 180
                val petals = 8
                for (i in 0 until steps) {
                    val theta = (2.0 * PI * i / steps).toFloat()
                    val wave = abs(sin((petals / 2f) * theta))
                    val norm = 0.83f + 0.17f * wave
                    val x = cx + rx * norm * cos(theta)
                    val y = cy + ry * norm * sin(theta)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            WidgetShape.STAR_BADGE -> {
                val cx = bounds.centerX()
                val cy = bounds.centerY()
                val rx = w / 2f
                val ry = h / 2f
                val steps = 160
                for (i in 0 until steps) {
                    val theta = (2.0 * PI * i / steps).toFloat()
                    val norm = 0.87f + 0.13f * cos(6f * theta)
                    val x = cx + rx * norm * cos(theta)
                    val y = cy + ry * norm * sin(theta)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }

            WidgetShape.ARCH -> {
                val topRadius = w / 2f
                val bottomRadius = min(cornerRadiusPx, w * 0.14f)
                val radii = floatArrayOf(
                    topRadius, topRadius,
                    topRadius, topRadius,
                    bottomRadius, bottomRadius,
                    bottomRadius, bottomRadius
                )
                path.addRoundRect(bounds, radii, Path.Direction.CW)
            }

            WidgetShape.HEART -> {
                val cx = bounds.centerX()
                val top = bounds.top + h * 0.12f
                val bottom = bounds.bottom - h * 0.08f
                val left = bounds.left + w * 0.06f
                val right = bounds.right - w * 0.06f
                val hw = (right - left) / 2f
                val hh = bottom - top

                path.moveTo(cx, top + hh * 0.24f)
                path.cubicTo(
                    cx - hw * 0.06f, top,
                    left, top,
                    left, top + hh * 0.34f
                )
                path.cubicTo(
                    left, top + hh * 0.64f,
                    cx - hw * 0.35f, top + hh * 0.80f,
                    cx, bottom
                )
                path.cubicTo(
                    cx + hw * 0.35f, top + hh * 0.80f,
                    right, top + hh * 0.64f,
                    right, top + hh * 0.34f
                )
                path.cubicTo(
                    right, top,
                    cx + hw * 0.06f, top,
                    cx, top + hh * 0.24f
                )
                path.close()
            }
        }
        return path
    }
}
