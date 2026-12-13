package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object MagneticRenderer {

    private var smoothTouchX = -1000f
    private var smoothTouchY = -1000f
    private var targetTouchX = -1000f
    private var targetTouchY = -1000f
    private var touchForce = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val path = Path()
    private var pointBuffer = FloatArray(0)

    fun applyTouch(x: Float, y: Float) {
        if (touchForce < 0.05f) {
            smoothTouchX = x
            smoothTouchY = y
        }
        targetTouchX = x
        targetTouchY = y
        touchForce = 1f
    }

    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        canvas.drawColor(Color.BLACK)

        val widthPercent = prefs.getInt("width", 16)
        val densityPercent = prefs.getInt("turns", 30)
        val pixelBoost = if (prefs.getBoolean("pixel_mode", false)) 3.8f else 1f
        val thickness = prefs.getInt("thickness", 6).toFloat() * pixelBoost
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#D71921"), Color.RED)

        // Плавная инерция координат пальца
        smoothTouchX += (targetTouchX - smoothTouchX) * 0.18f
        smoothTouchY += (targetTouchY - smoothTouchY) * 0.18f
        touchForce *= 0.96f

        val linesCount = (10 + (densityPercent / 100f) * 20).toInt().coerceAtLeast(8)
        val segments = 56
        val spacing = width / (linesCount + 1)
        val waveAmp = width * (0.015f + (widthPercent / 45f) * 0.045f)
        val magnetRadius = width * 0.42f

        if (pointBuffer.size < linesCount * segments * 2) {
            pointBuffer = FloatArray(linesCount * segments * 2)
        }
        var ptIdx = 0

        val baseColor = if (useGradient) blendColors(c1, c2, 0.5f + 0.5f * sin(phase)) else c1
        paint.color = applyBrightness(baseColor, brightness)
        paint.strokeWidth = (thickness * 0.55f).coerceAtLeast(2f)

        for (i in 1..linesCount) {
            val baseX = i * spacing
            path.reset()

            for (s in 0..segments) {
                val progress = s.toFloat() / segments
                val y = progress * height

                // Мягкая фоновая магнитная волна
                val wave = sin(progress * 6.28f * 1.5f + phase * 1.6f + i * 0.35f) * waveAmp
                var x = baseX + wave

                // Притяжение струны к магниту (пальцу)
                if (touchForce > 0.01f) {
                    val dx = smoothTouchX - x
                    val dy = smoothTouchY - y
                    val dist = hypot(dx, dy)
                    if (dist < magnetRadius) {
                        val pull = cos((dist / magnetRadius) * (Math.PI.toFloat() * 0.5f))
                        x += dx * pull * pull * 0.65f * touchForce
                    }
                }

                if (dotMode) {
                    if (s < segments) {
                        pointBuffer[ptIdx++] = x
                        pointBuffer[ptIdx++] = y
                    }
                } else {
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
            }

            if (!dotMode) {
                canvas.drawPath(path, paint)
            }
        }

        if (dotMode) {
            paint.strokeWidth = (thickness * 1.15f).coerceAtLeast(3f)
            canvas.drawPoints(pointBuffer, 0, ptIdx, paint)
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
