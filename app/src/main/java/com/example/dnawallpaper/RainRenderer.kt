package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

object RainRenderer {

    private class Drop(
        var x: Float,
        var y: Float,
        var speed: Float,
        var length: Float,
        var layer: Int
    )

    private val drops = mutableListOf<Drop>()
    private var initializedW = 0f
    private var initializedH = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }

    private var lineBuffer = FloatArray(0)
    private var pointBuffer = FloatArray(0)


    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        canvas.drawColor(Color.BLACK)

        val speedPercent = prefs.getInt("speed", 30)
        val widthPercent = prefs.getInt("width", 16)
        val densityPercent = prefs.getInt("turns", 30)
        val thickness = prefs.getInt("thickness", 6).toFloat()
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val reverse = prefs.getBoolean("reverse", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#00FFCC"), Color.CYAN)

        val targetCount = (45 + (densityPercent / 100f) * 160).toInt()
        if (drops.size != targetCount) {
            drops.clear()
            for (i in 0 until targetCount) {
                val layer = i % 3
                drops.add(
                    Drop(
                        x = Random.nextFloat(),
                        y = Random.nextFloat(),
                        speed = 0.004f + layer * 0.003f + Random.nextFloat() * 0.002f,
                        length = 18f + layer * 16f,
                        layer = layer
                    )
                )
            }
        }


        if (lineBuffer.size < targetCount * 4) lineBuffer = FloatArray(targetCount * 4)
        if (pointBuffer.size < targetCount * 2) pointBuffer = FloatArray(targetCount * 2)
        if (pointBuffer.size < targetCount * 10) pointBuffer = FloatArray(targetCount * 10)

        val baseFlow = if (speedPercent == 0) 0f else (speedPercent / 28f)
        val lenMult = 0.5f + (widthPercent / 20f)

        var lineIdx = 0
        var ptIdx = 0

        val slant = 0.36f
        val safeW = width.coerceAtLeast(1f)
        val safeH = height.coerceAtLeast(1f)

        for (d in drops) {
            val heightScale = (2000f / safeH).coerceIn(0.8f, 3.2f)
            val travel = phase * (d.speed * 36f) * baseFlow * heightScale
            val rawY = (d.y + travel) % 1f
            val rawX = (d.x + (travel * safeH * slant) / safeW) % 1f

            val normX = if (rawX < 0f) rawX + 1f else rawX
            val normY = if (rawY < 0f) rawY + 1f else rawY

            val px = normX * safeW
            val py = normY * safeH
            val dropLen = d.length * lenMult
            val dxTail = dropLen * slant

            if (dotMode) {
                val dotsPerDrop = 4
                for (k in 0 until dotsPerDrop) {
                    val frac = k.toFloat() / (dotsPerDrop - 1)
                    pointBuffer[ptIdx++] = px - dxTail * frac
                    pointBuffer[ptIdx++] = py - dropLen * frac
                }
            } else {
                lineBuffer[lineIdx++] = px - dxTail
                lineBuffer[lineIdx++] = py - dropLen
                lineBuffer[lineIdx++] = px
                lineBuffer[lineIdx++] = py
            }
        }


        val baseColor = if (useGradient) blendColors(c1, c2, 0.5f + 0.5f * sin(phase)) else c1
        paint.color = applyBrightness(baseColor, brightness)

        if (dotMode) {
            paint.strokeWidth = (thickness * 1.2f).coerceAtLeast(3f)
            canvas.drawPoints(pointBuffer, 0, ptIdx, paint)
        } else {
            paint.strokeWidth = (thickness * 0.5f).coerceAtLeast(2f)
            canvas.drawLines(lineBuffer, 0, lineIdx, paint)
        }
    }

    private fun parseColorSafe(hex: String?, fallback: Int): Int {
        return try {
            Color.parseColor(hex ?: "#FFFFFF")
        } catch (e: Exception) {
            fallback
        }
    }

    private fun applyBrightness(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt()
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt()
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt()
        return Color.rgb(r, g, b)
    }
}
