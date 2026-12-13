package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object QuasarRenderer {

    private class Particle(
        val baseAngle: Float,
        val baseDist: Float,
        val speed: Float,
        val spreadOffset: Float,
        val isJet: Boolean,
        val jetDir: Float
    )

    private val particles = mutableListOf<Particle>()
    private var tiltAngle = -0.35f
    private var targetTiltAngle = -0.35f

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val jetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
    }

    private var pointBuffer = FloatArray(0)
    private var cachedShader: RadialGradient? = null
    private var lastGlowRadius = -1f
    private var lastColor1 = 0
    private var lastColor2 = 0

    fun applyTouch(x: Float, y: Float, width: Float, height: Float) {
        val dx = x - width * 0.5f
        val dy = y - height * 0.5f
        targetTiltAngle = atan2(dy, dx) + (Math.PI.toFloat() * 0.5f)
    }

    fun resetView() {
        targetTiltAngle = -0.35f
    }

    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        canvas.drawColor(Color.BLACK)

        val speedPercent = prefs.getInt("speed", 30)
        val distancePercent = prefs.getInt("width", 16).coerceIn(0, 100)
        val densityPercent = prefs.getInt("turns", 30)
        val thickness = prefs.getInt("thickness", 6).toFloat()
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val reverse = prefs.getBoolean("reverse", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#66D9FF"), Color.parseColor("#66D9FF"))

        val diff = atan2(sin(targetTiltAngle - tiltAngle), cos(targetTiltAngle - tiltAngle))
        if (!diff.isNaN()) {
            tiltAngle += diff * 0.08f
        }

        val distNorm = distancePercent / 100f
        val scale = 1.8f - distNorm * 1.45f

        val cx = width * 0.5f
        val cy = height * 0.5f
        val baseRadius = (width * 0.14f) * scale
        val pulse = if (speedPercent == 0) 1f else (1f + 0.04f * sin(phase * 3f))
        val coreRadius = baseRadius * pulse

        val targetParticles = (90 + (densityPercent / 100f) * 220).toInt()
        if (particles.size != targetParticles) {
            particles.clear()
            for (i in 0 until targetParticles) {
                val isJet = i % 3 == 0
                particles.add(
                    Particle(
                        baseAngle = Random.nextFloat() * 6.283185f,
                        baseDist = Random.nextFloat(),
                        speed = 0.45f + Random.nextFloat() * 0.85f,
                        spreadOffset = (Random.nextFloat() - 0.5f),
                        isJet = isJet,
                        jetDir = if (Random.nextBoolean()) 1f else -1f
                    )
                )
            }
        }

        if (pointBuffer.size < (targetParticles + 400) * 2) {
            pointBuffer = FloatArray((targetParticles + 400) * 2)
        }
        var ptIdx = 0

        val primaryColor = applyBrightness(c1, brightness)
        val secondaryColor = applyBrightness(if (useGradient) c2 else Color.parseColor("#88E5FF"), brightness)

        // 1. Кэшированное свечение ядра (без пересоздания RadialGradient каждый кадр)
        val glowRadius = (coreRadius * 3.2f).coerceAtLeast(10f)
        if (cachedShader == null || lastGlowRadius != glowRadius || lastColor1 != primaryColor || lastColor2 != secondaryColor) {
            cachedShader = RadialGradient(
                0f, 0f, glowRadius,
                intArrayOf(
                    adjustAlpha(primaryColor, 0.55f),
                    adjustAlpha(secondaryColor, 0.18f),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
            lastGlowRadius = glowRadius
            lastColor1 = primaryColor
            lastColor2 = secondaryColor
        }
        canvas.save()
        canvas.translate(cx, cy)
        glowPaint.shader = cachedShader
        canvas.drawCircle(0f, 0f, glowRadius, glowPaint)
        canvas.restore()

        // 2. Два световых джета (луча) из полюсов
        val jetLength = height * 0.55f * scale
        val dirX = sin(tiltAngle)
        val dirY = -cos(tiltAngle)

        if (!dotMode) {
            jetPaint.color = adjustAlpha(secondaryColor, 0.35f)
            jetPaint.strokeWidth = (thickness * 2.8f * scale).coerceAtLeast(4f)
            canvas.drawLine(
                cx - dirX * jetLength, cy - dirY * jetLength,
                cx + dirX * jetLength, cy + dirY * jetLength,
                jetPaint
            )
            jetPaint.color = primaryColor
            jetPaint.strokeWidth = (thickness * 0.9f * scale).coerceAtLeast(2f)
            canvas.drawLine(
                cx - dirX * jetLength * 0.85f, cy - dirY * jetLength * 0.85f,
                cx + dirX * jetLength * 0.85f, cy + dirY * jetLength * 0.85f,
                jetPaint
            )
        } else {
            val jetDots = 60
            for (j in -jetDots..jetDots) {
                val frac = j.toFloat() / jetDots
                pointBuffer[ptIdx++] = cx + dirX * jetLength * frac
                pointBuffer[ptIdx++] = cy + dirY * jetLength * frac
            }
        }

        // 3. Яркое кольцо горизонта событий
        if (!dotMode) {
            ringPaint.color = primaryColor
            ringPaint.strokeWidth = (thickness * 1.1f * scale).coerceAtLeast(2.5f)
            canvas.drawCircle(cx, cy, coreRadius, ringPaint)

            ringPaint.color = adjustAlpha(secondaryColor, 0.65f)
            ringPaint.strokeWidth = (thickness * 0.5f * scale).coerceAtLeast(1.5f)
            canvas.drawCircle(cx, cy, coreRadius * 1.28f, ringPaint)
        } else {
            val ringDots = 72
            for (r in 0 until ringDots) {
                val a = (r.toFloat() / ringDots) * 6.283185f + phase
                pointBuffer[ptIdx++] = cx + cos(a) * coreRadius
                pointBuffer[ptIdx++] = cy + sin(a) * coreRadius
            }
        }

        // 4. Частицы со стабильной привязкой к phase (120 FPS без ускорения при жесте Назад)
        val speedMult = if (speedPercent == 0) 0f else (speedPercent / 30f) * (if (reverse) -1f else 1f)
        val cosT = cos(tiltAngle)
        val sinT = sin(tiltAngle)

        for (p in particles) {
            if (p.isJet) {
                var d = (p.baseDist + phase * p.speed * 0.85f * speedMult) % 1f
                if (d < 0f) d += 1f
                val dist = 0.05f + d * 0.95f

                val spread = p.spreadOffset * (coreRadius * 0.35f) * dist
                val along = dist * jetLength * p.jetDir
                val px = cx + dirX * along + cosT * spread
                val py = cy + dirY * along + sinT * spread

                pointBuffer[ptIdx++] = px
                pointBuffer[ptIdx++] = py
            } else {
                val angle = p.baseAngle + phase * p.speed * 1.35f * speedMult
                val orbitR = coreRadius * (1.1f + p.baseDist * 2.4f)
                val localX = cos(angle) * orbitR
                val localY = sin(angle) * orbitR * 0.32f

                val px = cx + localX * cosT - localY * sinT
                val py = cy + localX * sinT + localY * cosT

                pointBuffer[ptIdx++] = px
                pointBuffer[ptIdx++] = py
            }
        }

        particlePaint.color = secondaryColor
        particlePaint.strokeWidth = (thickness * 0.65f * scale).coerceAtLeast(2.5f)
        canvas.drawPoints(pointBuffer, 0, ptIdx, particlePaint)
    }

    private fun parseColorSafe(hex: String?, fallback: Int): Int {
        return try { Color.parseColor(hex ?: "#FFFFFF") } catch (_: Exception) { fallback }
    }

    private fun applyBrightness(color: Int, factor: Float): Int {
        return Color.rgb(
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }

    private fun adjustAlpha(color: Int, alphaFactor: Float): Int {
        return Color.argb((255 * alphaFactor).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }
}
