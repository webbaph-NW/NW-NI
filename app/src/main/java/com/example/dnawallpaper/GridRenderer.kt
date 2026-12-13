package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.pow

object GridRenderer {

    private var vanishOffsetX = 0f
    private var vanishOffsetY = 0f
    private var targetOffsetX = 0f
    private var targetOffsetY = 0f

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
    }

    fun applyTouch(x: Float, y: Float, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        val nx = ((x / width) - 0.5f) * 2f
        val ny = ((y / height) - 0.5f) * 2f
        targetOffsetX = (nx * width * 0.22f).coerceIn(-width * 0.25f, width * 0.25f)
        targetOffsetY = (ny * height * 0.22f).coerceIn(-height * 0.25f, height * 0.25f)
    }

    fun resetView() {
        targetOffsetX = 0f
        targetOffsetY = 0f
    }


    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        val invT = ThemeColorHelper.updateAndGetProgress(prefs)
        val bgColor = ThemeColorHelper.getBackgroundColor(invT)
        canvas.drawColor(bgColor)


        val speedPercent = prefs.getInt("speed", 30)
        val fovPercent = prefs.getInt("width", 40).coerceIn(0, 100)
        val densityPercent = prefs.getInt("turns", 45).coerceIn(0, 100)
        val thickness = prefs.getInt("thickness", 6).toFloat()
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val reverse = prefs.getBoolean("reverse", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)


        val c1 = ThemeColorHelper.resolvePrimaryColor(parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE), invT)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#88CCFF"), Color.parseColor("#88CCFF"))

        vanishOffsetX += (targetOffsetX - vanishOffsetX) * 0.08f
        vanishOffsetY += (targetOffsetY - vanishOffsetY) * 0.08f

        val cx = width * 0.5f + vanishOffsetX.coerceIn(-width * 0.25f, width * 0.25f)
        val cy = height * 0.5f + vanishOffsetY.coerceIn(-height * 0.25f, height * 0.25f)

        val ringCount = (6 + (densityPercent / 100f) * 14).toInt()
        val raysPerSide = (2 + (densityPercent / 100f) * 4).toInt()

        val dirSign = if (reverse) -1f else 1f
        val travel = (phase * (0.35f + speedPercent / 35f)) % 1f
        val progressShift = if (travel < 0f) travel + 1f else travel

        val baseHalfW = width * (0.55f + (fovPercent / 100f) * 0.35f)
        val baseHalfH = height * (0.55f + (fovPercent / 100f) * 0.35f)

        val maxLeft = cx - baseHalfW
        val maxRight = cx + baseHalfW
        val maxTop = cy - baseHalfH
        val maxBottom = cy + baseHalfH

        val farColor = if (useGradient) c2 else c1

        // Продольные направляющие лучи из точки схода к краям
        val steps = raysPerSide
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val topX = maxLeft + (maxRight - maxLeft) * t
            val sideY = maxTop + (maxBottom - maxTop) * t

            drawTunnelRay(canvas, cx, cy, topX, maxTop, c1, farColor, thickness, brightness, dotMode, ringCount, bgColor)
            drawTunnelRay(canvas, cx, cy, topX, maxBottom, c1, farColor, thickness, brightness, dotMode, ringCount, bgColor)
            if (i in 1 until steps) {
                drawTunnelRay(canvas, cx, cy, maxLeft, sideY, c1, farColor, thickness, brightness, dotMode, ringCount, bgColor)
                drawTunnelRay(canvas, cx, cy, maxRight, sideY, c1, farColor, thickness, brightness, dotMode, ringCount, bgColor)
            }

        }

        // Поперечные 3D-рамки сетки, летящие в перспективу
        for (i in 0 until ringCount) {
            val rawT = (i + progressShift) / ringCount
            // Экспоненциальная перспектива: вдали рамки чаще, ближе к экрану быстрее расширяются
            val z = rawT.pow(2.35f)
            if (z < 0.015f) continue

            val left = cx + (maxLeft - cx) * z
            val right = cx + (maxRight - cx) * z
            val top = cy + (maxTop - cy) * z
            val bottom = cy + (maxBottom - cy) * z

            val alphaFactor = (z * 1.15f).coerceIn(0.08f, 1f) * brightness
            val ringColor = blendColors(farColor, c1, z)
            val finalColor = ThemeColorHelper.fadeToBg(ringColor, bgColor, alphaFactor)

            if (dotMode) {
                dotPaint.color = finalColor
                val dotRadius = (thickness * (0.35f + z * 0.75f)).coerceAtLeast(2f)
                for (s in 0..steps) {
                    val f = s.toFloat() / steps
                    val rx = left + (right - left) * f
                    val ry = top + (bottom - top) * f
                    canvas.drawCircle(rx, top, dotRadius, dotPaint)
                    canvas.drawCircle(rx, bottom, dotRadius, dotPaint)
                    if (s in 1 until steps) {
                        canvas.drawCircle(left, ry, dotRadius, dotPaint)
                        canvas.drawCircle(right, ry, dotRadius, dotPaint)
                    }
                }
            } else {
                linePaint.color = finalColor
                linePaint.strokeWidth = (thickness * (0.3f + z * 0.85f)).coerceAtLeast(1.5f)
                canvas.drawRect(left, top, right, bottom, linePaint)
            }
        }
    }

    private fun drawTunnelRay(
        canvas: Canvas,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        nearColor: Int,
        farColor: Int,
        thickness: Float,
        brightness: Float,
        dotMode: Boolean,
        segments: Int,
        bgColor: Int
    ) {
        if (dotMode) return
        val midX = x0 + (x1 - x0) * 0.15f
        val midY = y0 + (y1 - y0) * 0.15f
        linePaint.strokeWidth = (thickness * 0.55f).coerceAtLeast(1.5f)
        linePaint.color = ThemeColorHelper.fadeToBg(blendColors(farColor, nearColor, 0.5f), bgColor, 0.45f * brightness)
        canvas.drawLine(midX, midY, x1, y1, linePaint)
    }

    private fun parseColorSafe(hex: String?, fallback: Int): Int {
        return try {
            Color.parseColor(hex ?: "#FFFFFF")
        } catch (_: Exception) {
            fallback
        }
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
        return Color.rgb(r, g, b)
    }

    private fun applyAlphaAndBrightness(color: Int, factor: Float): Int {
        val f = factor.coerceIn(0f, 1f)
        val r = (Color.red(color) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * f).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * f).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
