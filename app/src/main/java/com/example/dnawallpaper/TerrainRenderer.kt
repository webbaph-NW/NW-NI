package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.ColorUtils
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object TerrainRenderer {

    private var rippleX = -1f
    private var rippleY = -1f
    private var rippleStrength = 0f

    private fun parseSafeColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
        } catch (e: Exception) {
            fallback
        }
    }

    fun applyTouch(touchX: Float, touchY: Float, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        rippleX = (touchX / width).coerceIn(0f, 1f)
        rippleY = (touchY / height).coerceIn(0f, 1f)
        rippleStrength = 1.0f
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        phase: Float,
        prefs: SharedPreferences
    ) {
        val heightPercent = prefs.getInt("width", 16)
        val densityPercent = prefs.getInt("turns", 30)
        val thickness = prefs.getInt("thickness", 6).coerceAtLeast(1).toFloat() * (if (prefs.getBoolean("pixel_mode", false)) 2.4f else 1f)
        val brightness = prefs.getInt("brightness", 100)
        val gradientEnabled = prefs.getBoolean("gradient_enabled", false)

        val color1 = parseSafeColor(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val color2 = if (gradientEnabled) {
            parseSafeColor(prefs.getString("color_hex_2", "#D71921"), Color.RED)
        } else {
            color1
        }

        val maxAlpha = ((brightness / 100f) * 255).toInt().coerceIn(20, 255)

        val cols = 16 + ((densityPercent / 100f) * 18).toInt()
        val rows = 22 + ((densityPercent / 100f) * 24).toInt()
        val waveAmplitude = height * (0.03f + (heightPercent / 45f) * 0.14f)

        canvas.drawColor(Color.BLACK)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        if (rippleStrength > 0.01f) {
            rippleStrength *= 0.94f
        } else {
            rippleStrength = 0f
        }

        for (r in 0 until rows) {
            val v = r.toFloat() / (rows - 1) // 0.0 (вдали) .. 1.0 (вблизи)
            val perspective = 0.72f + v * 0.45f
            val baseScreenY = height * (0.14f + v * 0.88f)

            for (c in 0 until cols) {
                val u = c.toFloat() / (cols - 1) // 0.0 (лево) .. 1.0 (право)
                val centeredU = (u - 0.5f) * 2f
                val screenX = width * 0.5f + centeredU * (width * 0.82f) * perspective

                val w1 = sin(u * 6.5f + phase * 1.4f) * cos(v * 5.0f - phase * 0.9f)
                val w2 = sin((u + v) * 8.0f - phase * 1.1f) * 0.45f
                var elevation = (w1 + w2) / 1.45f // примерно от -1 до +1

                if (rippleStrength > 0f && rippleX >= 0f) {
                    val dist = hypot((u - rippleX).toDouble(), (v - rippleY).toDouble()).toFloat()
                    if (dist < 0.45f) {
                        val rippleWave = cos(dist * 24f - (1f - rippleStrength) * 12f)
                        elevation += rippleWave * (1f - dist / 0.45f) * rippleStrength * 1.3f
                    }
                }

                val screenY = baseScreenY - elevation * waveAmplitude * perspective

                if (screenX < -20f || screenX > width + 20f || screenY < -20f || screenY > height + 20f) {
                    continue
                }

                val normHeight = ((elevation + 1f) * 0.5f).coerceIn(0f, 1f)
                dotPaint.color = ColorUtils.blendARGB(color1, color2, normHeight)

                val depthAlpha = (0.25f + v * 0.75f) * (0.55f + normHeight * 0.45f)
                dotPaint.alpha = (depthAlpha * maxAlpha).toInt().coerceIn(15, 255)

                val dotRadius = (thickness * 0.42f * perspective * (0.75f + normHeight * 0.45f)).coerceAtLeast(1.3f)
                canvas.drawCircle(screenX, screenY, dotRadius, dotPaint)
            }
        }
    }
}
