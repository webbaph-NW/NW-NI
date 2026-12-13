package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

object TornadoRenderer {

    private data class Debris(
        var heightNorm: Float,
        var angle: Float,
        var orbitMult: Float,
        var speedMult: Float,
        var sizeMult: Float
    )

    private val debrisList = List(85) {
        Debris(
            heightNorm = Random.nextFloat(),
            angle = Random.nextFloat() * 6.283185f,
            orbitMult = 0.82f + Random.nextFloat() * 0.55f,
            speedMult = 0.75f + Random.nextFloat() * 0.7f,
            sizeMult = 0.55f + Random.nextFloat() * 0.75f
        )
    }

    private var bendX = 0f
    private var bendY = 0f
    private var targetBendX = 0f
    private var targetBendY = 0f

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ovalRect = RectF()

    fun applyTouch(x: Float, y: Float, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        val nx = ((x / width) - 0.5f) * 2f
        val ny = ((y / height) - 0.5f) * 2f
        val scale = min(width, height * 0.65f)
        targetBendX = (nx * scale * 0.35f).coerceIn(-scale * 0.4f, scale * 0.4f)
        targetBendY = (ny * scale * 0.14f).coerceIn(-scale * 0.18f, scale * 0.18f)
    }

    fun resetView() {
        targetBendX = 0f
        targetBendY = 0f
    }

    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        canvas.drawColor(Color.BLACK)

        val speedPercent = prefs.getInt("speed", 30).coerceIn(0, 100)
        val widthPercent = prefs.getInt("width", 45).coerceIn(0, 100)
        val densityPercent = prefs.getInt("turns", 50).coerceIn(0, 100)
        val pixelBoost = if (prefs.getBoolean("pixel_mode", false)) 2.2f else 1f
        val thickness = prefs.getInt("thickness", 6).toFloat() * pixelBoost
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val reverse = prefs.getBoolean("reverse", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#D71921"), Color.parseColor("#D71921"))
        val topColor = if (useGradient) c2 else c1

        bendX += (targetBendX - bendX) * 0.08f
        bendY += (targetBendY - bendY) * 0.08f

        // 1. Строгая остановка при speed == 0 (без двойного минуса от reverse!)
        val speedFactor = if (speedPercent == 0) 0f else (speedPercent / 22f)
        val spin = phase * speedFactor
        val debrisPhase = phase * (if (speedPercent == 0) 0f else (speedPercent / 180f))

        // 2. Единые пропорции воронки и в превью, и на полном экране
        val funnelHeight = (height * 0.74f).coerceAtLeast(80f)
        val centerY = height * 0.52f + bendY * 0.25f
        val bottomY = centerY + funnelHeight * 0.5f

        // Ширина воронки пропорциональна её высоте, чтобы в широком превью её не плющило!
        val refScale = min(width * 0.85f, funnelHeight * 0.62f)
        val maxTopRadiusX = refScale * (0.34f + (widthPercent / 100f) * 0.34f)
        val minBottomRadiusX = refScale * 0.035f
        val ringCount = (18 + (densityPercent / 100f) * 28).toInt()

        // 3. Отрисовка цельных 3D-колец вихря снизу вверх
        for (i in 0 until ringCount) {
            val hNorm = i.toFloat() / (ringCount - 1).coerceAtLeast(1)
            val curve = hNorm * hNorm * 0.75f + hNorm * 0.25f
            val rx = minBottomRadiusX + (maxTopRadiusX - minBottomRadiusX) * curve
            val ry = rx * 0.30f

            val sway = sin(spin * 0.85f + hNorm * 4.2f) * (refScale * 0.09f) * (0.25f + hNorm * 0.75f)
            val touchPull = bendX * sin(hNorm * 3.14159f)
            val cx = width * 0.5f + sway + touchPull
            val cy = bottomY - funnelHeight * hNorm

            val ringColor = blendColors(c1, topColor, hNorm)
            val edgeFade = sin(hNorm * 3.14159f).coerceIn(0.18f, 1f)
            val alphaFactor = (0.22f + 0.78f * edgeFade) * brightness
            val finalColor = applyBrightness(ringColor, alphaFactor)

            if (dotMode) {
                particlePaint.color = finalColor
                val dotsInRing = (10 + curve * 22).toInt()
                val dotR = (thickness * (0.28f + curve * 0.42f)).coerceAtLeast(1.5f)
                val ringTwist = spin * (1.6f - hNorm * 0.5f) + hNorm * 3.14f
                for (d in 0 until dotsInRing) {
                    val a = ringTwist + (d.toFloat() / dotsInRing) * 6.283185f
                    val px = cx + cos(a) * rx
                    val py = cy + sin(a) * ry
                    canvas.drawCircle(px, py, dotR, particlePaint)
                }
            } else {
                ringPaint.color = finalColor
                ringPaint.strokeWidth = (thickness * (0.28f + curve * 0.48f)).coerceAtLeast(1.2f)
                ovalRect.set(cx - rx, cy - ry, cx + rx, cy + ry)
                canvas.drawOval(ovalRect, ringPaint)
            }
        }

        // 4. Орбитальные частицы вокруг воронки
        val activeDebris = (20 + (densityPercent / 100f) * (debrisList.size - 20)).toInt()
        for (i in 0 until activeDebris) {
            val d = debrisList[i]
            val hNorm = (d.heightNorm + debrisPhase * d.speedMult).let {
                val mod = it % 1f
                if (mod < 0f) mod + 1f else mod
            }
            val curve = hNorm * hNorm * 0.75f + hNorm * 0.25f
            val rx = (minBottomRadiusX + (maxTopRadiusX - minBottomRadiusX) * curve) * d.orbitMult
            val ry = rx * 0.30f

            val sway = sin(spin * 0.85f + hNorm * 4.2f) * (refScale * 0.09f) * (0.25f + hNorm * 0.75f)
            val touchPull = bendX * sin(hNorm * 3.14159f)
            val cx = width * 0.5f + sway + touchPull
            val cy = bottomY - funnelHeight * hNorm

            val a = d.angle + spin * (2.2f - hNorm * 0.8f) * d.speedMult
            val px = cx + cos(a) * rx
            val py = cy + sin(a) * ry

            val pColor = blendColors(c1, topColor, hNorm)
            particlePaint.color = applyBrightness(pColor, 0.85f * brightness)
            val pRadius = (thickness * 0.32f * d.sizeMult * (0.5f + curve * 0.55f)).coerceAtLeast(1.5f)
            canvas.drawCircle(px, py, pRadius, particlePaint)
        }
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
