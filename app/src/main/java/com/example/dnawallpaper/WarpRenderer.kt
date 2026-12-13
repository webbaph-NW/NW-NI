package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

object WarpRenderer {

    private var touchX = -1000f
    private var touchY = -1000f
    private var touchStrength = 0f
    private var targetTouchStrength = 0f

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun applyTouch(x: Float, y: Float, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        touchX = x
        touchY = y
        targetTouchStrength = 1f
    }

    fun resetView() {
        targetTouchStrength = 0f
    }

    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        canvas.drawColor(Color.BLACK)

        val speedPercent = prefs.getInt("speed", 30)
        val waveAmpPercent = prefs.getInt("width", 45).coerceIn(0, 100)
        val densityPercent = prefs.getInt("turns", 45).coerceIn(0, 100)
        val pixelBoost = if (prefs.getBoolean("pixel_mode", false)) 2.4f else 1f
        val thickness = prefs.getInt("thickness", 6).toFloat() * pixelBoost
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#D71921"), Color.parseColor("#D71921"))
        val endColor = if (useGradient) c2 else c1

        touchStrength += (targetTouchStrength - touchStrength) * 0.1f
        targetTouchStrength *= 0.96f

        val ampFactor = waveAmpPercent / 100f
        val speedScale = 1f / (1f + ampFactor * 0.75f)
        val t = phase * (0.55f + speedPercent / 35f) * speedScale
        val cols = (9 + (densityPercent / 100f) * 14).toInt()
        val cellSize = width / cols.coerceAtLeast(6)
        val rows = (height / cellSize).toInt().coerceAtLeast(10)

        val stepX = width / cols
        val stepY = height / rows
        val maxDisp = cellSize * (0.12f + (waveAmpPercent / 100f) * 0.42f)

        val gridX = Array(rows + 1) { FloatArray(cols + 1) }
        val gridY = Array(rows + 1) { FloatArray(cols + 1) }

        val centerX = width * 0.5f
        val centerY = height * 0.5f
        val maxDist = hypot(centerX, centerY).coerceAtLeast(1f)
        val touchRadius = width * 0.34f

        // 1. Вычисляем координаты всех деформированных узлов сетки
        for (r in 0..rows) {
            val baseY = r * stepY
            val ny = r.toFloat() / rows
            for (c in 0..cols) {
                val baseX = c * stepX
                val nx = c.toFloat() / cols

                val wave1X = sin(ny * 7.5f + t * 1.1f) * cos(nx * 4.2f - t * 0.7f)
                val wave2X = sin((nx + ny) * 6.0f - t * 0.9f) * 0.45f
                var dx = (wave1X + wave2X) * maxDisp

                val wave1Y = cos(nx * 7.2f + t * 1.0f) * sin(ny * 4.5f + t * 0.8f)
                val wave2Y = cos((nx - ny) * 5.8f + t * 0.85f) * 0.45f
                var dy = (wave1Y + wave2Y) * maxDisp

                // Упругое отталкивание/растяжение от пальца
                if (touchStrength > 0.01f && touchX > -500f) {
                    val distX = baseX - touchX
                    val distY = baseY - touchY
                    val dist = hypot(distX, distY)
                    if (dist < touchRadius && dist > 0.1f) {
                        val falloff = exp(-(dist * dist) / (2f * (touchRadius * 0.45f) * (touchRadius * 0.45f)))
                        val push = falloff * cellSize * 0.85f * touchStrength
                        dx += (distX / dist) * push
                        dy += (distY / dist) * push
                    }
                }

                gridX[r][c] = baseX + dx
                gridY[r][c] = baseY + dy
            }
        }

        if (dotMode) {
            val baseDotR = (thickness * 0.42f).coerceAtLeast(2f)
            for (r in 0..rows) {
                val ny = r.toFloat() / rows
                val rowColor = blendColors(c1, endColor, ny)
                for (c in 0..cols) {
                    val px = gridX[r][c]
                    val py = gridY[r][c]
                    val vignette = computeVignette(px, py, centerX, centerY, maxDist)
                    dotPaint.color = applyBrightness(rowColor, vignette * brightness)
                    canvas.drawCircle(px, py, baseDotR * (0.65f + 0.35f * vignette), dotPaint)
                }
            }
        } else {
            linePaint.strokeWidth = (thickness * 0.45f).coerceAtLeast(1.5f)

            // 2. Горизонтальные волновые линии
            for (r in 0..rows) {
                val ny = r.toFloat() / rows
                val rowColor = blendColors(c1, endColor, ny)
                for (c in 0 until cols) {
                    val x1 = gridX[r][c]
                    val y1 = gridY[r][c]
                    val x2 = gridX[r][c + 1]
                    val y2 = gridY[r][c + 1]
                    val vignette = computeVignette((x1 + x2) * 0.5f, (y1 + y2) * 0.5f, centerX, centerY, maxDist)
                    linePaint.color = applyBrightness(rowColor, vignette * brightness)
                    canvas.drawLine(x1, y1, x2, y2, linePaint)
                }
            }

            // 3. Вертикальные волновые линии
            for (c in 0..cols) {
                for (r in 0 until rows) {
                    val ny = (r + 0.5f) / rows
                    val segColor = blendColors(c1, endColor, ny)
                    val x1 = gridX[r][c]
                    val y1 = gridY[r][c]
                    val x2 = gridX[r + 1][c]
                    val y2 = gridY[r + 1][c]
                    val vignette = computeVignette((x1 + x2) * 0.5f, (y1 + y2) * 0.5f, centerX, centerY, maxDist)
                    linePaint.color = applyBrightness(segColor, vignette * brightness)
                    canvas.drawLine(x1, y1, x2, y2, linePaint)
                }
            }
        }
    }

    private fun computeVignette(x: Float, y: Float, cx: Float, cy: Float, maxDist: Float): Float {
        val ratio = (hypot(x - cx, y - cy) / maxDist).coerceIn(0f, 1f)
        // Мягкое затухание к краям как на референсе Pinterest
        return (1f - ratio * ratio * 0.82f).coerceIn(0.12f, 1f)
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

    private fun applyBrightness(color: Int, factor: Float): Int {
        val f = factor.coerceIn(0f, 1f)
        val r = (Color.red(color) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * f).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * f).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
