package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object GalaxyRenderer {

    private data class Star(
        val radiusNorm: Float,
        val baseAngle: Float,
        val armOffset: Float,
        val spreadX: Float,
        val spreadY: Float,
        val sizeFactor: Float,
        val isOuter: Boolean
    )

    private val stars = ArrayList<Star>()
    private var innerBuffer = FloatArray(1000)
    private var outerBuffer = FloatArray(1000)

    private var tiltAngle = 0.55f
    private var targetTiltAngle = 0.55f
    private var viewPitch = 0.42f
    private var targetViewPitch = 0.42f

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun applyTouch(x: Float, y: Float, width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        val nx = ((x / width) - 0.5f) * 2f
        val ny = ((y / height) - 0.5f) * 2f
        targetTiltAngle = nx * 1.15f
        targetViewPitch = (0.42f + ny * 0.35f).coerceIn(0.18f, 0.85f)
    }

    fun resetView() {
        targetTiltAngle = 0.55f
        targetViewPitch = 0.42f
    }

    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        canvas.drawColor(Color.BLACK)

        val speedPercent = prefs.getInt("speed", 30)
        val distancePercent = prefs.getInt("width", 20).coerceIn(0, 100)
        val densityPercent = prefs.getInt("turns", 40)
        val thickness = prefs.getInt("thickness", 6).toFloat()
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#88CCFF"), Color.parseColor("#88CCFF"))

        val diff = atan2(sin(targetTiltAngle - tiltAngle), cos(targetTiltAngle - tiltAngle))
        if (!diff.isNaN()) {
            tiltAngle += diff * 0.07f
        }
        viewPitch += (targetViewPitch - viewPitch) * 0.07f

        val distNorm = distancePercent / 100f
        val scale = 1.65f - distNorm * 1.25f

        val cx = width * 0.5f
        val cy = height * 0.5f
        val maxRadius = (width * 0.48f) * scale

        val targetStars = (250 + (densityPercent / 100f) * 700).toInt()
        if (stars.isEmpty()) {
            val maxPool = 950
            val arms = 3
            for (i in 0 until maxPool) {
                val arm = i % arms
                val rNorm = sqrt(Random.nextFloat()) * 0.85f + Random.nextFloat() * 0.15f
                val armAngle = (arm.toFloat() / arms) * 6.283185f
                val spiralTwist = rNorm * 5.2f
                val scatter = (Random.nextFloat() + Random.nextFloat() - 1f) * (0.28f + rNorm * 0.55f)
                val finalBaseAngle = armAngle + spiralTwist + scatter
                val radialJitter = (Random.nextFloat() - 0.5f) * 0.14f
                val rFinal = (rNorm + radialJitter).coerceIn(0.03f, 1.05f)
                stars.add(
                    Star(
                        radiusNorm = rFinal,
                        baseAngle = finalBaseAngle,
                        armOffset = armAngle,
                        spreadX = 0f,
                        spreadY = 0f,
                        sizeFactor = 0.55f + Random.nextFloat() * 0.9f,
                        isOuter = rFinal > 0.36f
                    )
                )
            }
        }

        val needed = (targetStars + 60) * 2
        if (innerBuffer.size < needed) innerBuffer = FloatArray(needed)
        if (outerBuffer.size < needed) outerBuffer = FloatArray(needed)

        val primaryColor = applyBrightness(c1, brightness)
        val secondaryColor = applyBrightness(if (useGradient) c2 else adjustAlpha(c1, 0.72f), brightness)

        val coreRadius = (maxRadius * 0.13f).coerceAtLeast(8f)
        corePaint.shader = null

        if (dotMode) {
            // В режиме DOT: матричное звёздное ядро в стиле Nothing Glyph
            val step = 10f
            val rLimit = coreRadius * 1.15f
            var dy = -rLimit
            while (dy <= rLimit) {
                var dx = -rLimit
                while (dx <= rLimit) {
                    val dist = sqrt(dx * dx + dy * dy)
                    if (dist <= rLimit) {
                        val norm = 1f - (dist / rLimit)
                        val dotSize = 1.5f + norm * 3.2f
                        corePaint.color = adjustAlpha(primaryColor, (0.25f + norm * 0.75f).coerceIn(0f, 1f))
                        val gx = kotlin.math.round((cx + dx) / step) * step
                        val gy = kotlin.math.round((cy + dy) / step) * step
                        canvas.drawRect(gx - dotSize * 0.5f, gy - dotSize * 0.5f, gx + dotSize * 0.5f, gy + dotSize * 0.5f, corePaint)
                    }
                    dx += step
                }
                dy += step
            }
        } else {
            // В обычном режиме: бесшовное звёздное ядро из 65 микро-звёзд без резких кругов
            val coreStars = 65
            for (c in 0 until coreStars) {
                val frac = c.toFloat() / coreStars
                val r = coreRadius * 1.25f * (frac * frac)
                val a = c * 2.39996f + phase * (if (speedPercent == 0) 0f else (speedPercent / 22f))
                val sx = cx + cos(a) * r
                val sy = cy + sin(a) * r * viewPitch
                val starR = 1.0f + (1f - frac) * 2.2f
                corePaint.color = adjustAlpha(primaryColor, (0.22f + (1f - frac) * 0.78f).coerceIn(0f, 1f))
                canvas.drawCircle(sx, sy, starR, corePaint)
            }
        }


        val speedFactor = if (speedPercent == 0) 0f else (speedPercent / 28f)
        val baseSpin = phase * speedFactor
        val cosT = cos(tiltAngle)
        val sinT = sin(tiltAngle)
        val gridStep = 14f


        var innerIdx = 0
        var outerIdx = 0

        val limit = targetStars.coerceAtMost(stars.size)
        for (idx in 0 until limit) {
            val s = stars[idx]
            val differentialSpeed = 1.25f - s.radiusNorm * 0.55f
            val angle = s.baseAngle + baseSpin * differentialSpeed
            val r = s.radiusNorm * maxRadius

            val gx = cos(angle) * r + s.spreadX * maxRadius
            val gy = sin(angle) * r + s.spreadY * maxRadius

            val flatY = gy * viewPitch
            val rx = gx * cosT - flatY * sinT
            val ry = gx * sinT + flatY * cosT

            var finalX = cx + rx
            var finalY = cy + ry

            if (dotMode) {
                finalX = kotlin.math.round(finalX / gridStep) * gridStep
                finalY = kotlin.math.round(finalY / gridStep) * gridStep
            }

            if (s.isOuter) {
                if (outerIdx + 1 < outerBuffer.size) {
                    outerBuffer[outerIdx++] = finalX
                    outerBuffer[outerIdx++] = finalY
                }
            } else {
                if (innerIdx + 1 < innerBuffer.size) {
                    innerBuffer[innerIdx++] = finalX
                    innerBuffer[innerIdx++] = finalY
                }
            }
        }

        val dotMult = if (dotMode) 1.5f else 1f
        val innerR = ((thickness * 0.62f * scale * dotMult).coerceAtLeast(2.2f)) * 0.5f
        val outerR = ((thickness * 0.48f * scale * dotMult).coerceAtLeast(1.8f)) * 0.5f

        corePaint.shader = null
        corePaint.color = primaryColor
        var k = 0
        while (k + 1 < innerIdx) {
            val x = innerBuffer[k]
            val y = innerBuffer[k + 1]
            if (dotMode) {
                canvas.drawRect(x - innerR, y - innerR, x + innerR, y + innerR, corePaint)
            } else {
                canvas.drawCircle(x, y, innerR, corePaint)
            }
            k += 2
        }

        corePaint.color = secondaryColor
        k = 0
        while (k + 1 < outerIdx) {
            val x = outerBuffer[k]
            val y = outerBuffer[k + 1]
            if (dotMode) {
                canvas.drawRect(x - outerR, y - outerR, x + outerR, y + outerR, corePaint)
            } else {
                canvas.drawCircle(x, y, outerR, corePaint)
            }
            k += 2
        }
    }

    private fun parseColorSafe(hex: String?, fallback: Int): Int {
        return try {
            Color.parseColor(hex ?: "#FFFFFF")
        } catch (_: Exception) {
            fallback
        }
    }

    private fun applyBrightness(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun adjustAlpha(color: Int, alphaFactor: Float): Int {
        val a = (255 * alphaFactor).toInt().coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
