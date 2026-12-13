package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

object EyeRenderer {

    private var blinkProgress = 0f // 0f = открыт, 1f = полностью закрыт
    private var isBlinking = false
    private var blinkClosing = true
    private var nextBlinkTime = SystemClock.elapsedRealtime() + 3500L
    private var lastFrameMs = 0L

    private var lookTargetX = 0f
    private var lookTargetY = 0f
    private var currentLookX = 0f
    private var currentLookY = 0f
    private var lastTouchTime = 0L

    fun applyTouch(touchX: Float, touchY: Float, screenW: Float, screenH: Float) {
        if (screenW <= 0f || screenH <= 0f) return
        val nx = ((touchX / screenW) - 0.5f) * 2f
        val ny = ((touchY / screenH) - 0.5f) * 2f
        val dist = hypot(nx, ny).coerceAtLeast(1f)
        lookTargetX = (nx / dist).coerceIn(-1f, 1f)
        lookTargetY = (ny / dist).coerceIn(-1f, 1f)
        lastTouchTime = SystemClock.elapsedRealtime()
    }

    private fun parseSafeColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
        } catch (_: Exception) {
            fallback
        }
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        phase: Float,
        speedMult: Float,
        prefs: SharedPreferences
    ) {
        val speedPercent = prefs.getInt("speed", 30)
        val sizePercent = prefs.getInt("width", 28)       // Размер глаза (0..45)
        val opennessPercent = prefs.getInt("turns", 75)   // Раскрытие века (0..100%)
        val thickness = prefs.getInt("thickness", 6).coerceAtLeast(2).toFloat()
        val brightness = prefs.getInt("brightness", 100)
        val gradientEnabled = prefs.getBoolean("gradient_enabled", false)
        val dotsMode = prefs.getBoolean("dots_mode", false)

        val mainColor = parseSafeColor(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val pupilColor = if (gradientEnabled) {
            parseSafeColor(prefs.getString("color_hex_2", "#D71921"), Color.parseColor("#D71921"))
        } else {
            mainColor
        }

        val alpha = ((brightness / 100f) * 255).toInt().coerceIn(20, 255)
        val now = SystemClock.elapsedRealtime()
        val dtSec = if (lastFrameMs == 0L) 0f else ((now - lastFrameMs) / 1000f).coerceIn(0f, 0.05f)
        lastFrameMs = now

        // Логика моргания каждые 3–5 секунд (привязана к реальному времени, без ускорения на жесте Назад)
        if (speedPercent > 0) {
            if (!isBlinking && now >= nextBlinkTime) {
                isBlinking = true
                blinkClosing = true
            }
            if (isBlinking) {
                val blinkSpeedPerSec = 5.5f * (0.65f + (speedPercent / 100f) * 0.75f)
                val blinkStep = blinkSpeedPerSec * dtSec
                if (blinkClosing) {
                    blinkProgress += blinkStep
                    if (blinkProgress >= 1f) {
                        blinkProgress = 1f
                        blinkClosing = false
                    }
                } else {
                    blinkProgress -= blinkStep
                    if (blinkProgress <= 0f) {
                        blinkProgress = 0f
                        isBlinking = false
                        nextBlinkTime = now + Random.nextLong(3000L, 5200L)
                    }
                }
            }
        }

        // Возврат взгляда в центр через 2.5 сек после касания (плавно по dtSec)
        if (now - lastTouchTime > 2500L) {
            lookTargetX = sin(phase * 0.4f) * 0.12f
            lookTargetY = 0f
        }
        val lerpFactor = (7.5f * dtSec).coerceIn(0f, 1f)
        currentLookX += (lookTargetX - currentLookX) * lerpFactor
        currentLookY += (lookTargetY - currentLookY) * lerpFactor

        canvas.drawColor(Color.BLACK)

        val cx = width * 0.5f
        val cy = height * 0.5f
        val eyeHalfW = width * (0.20f + (sizePercent / 45f) * 0.24f)
        val maxOpenH = eyeHalfW * (0.35f + (opennessPercent / 100f) * 0.45f)
        val currentOpenH = maxOpenH * (1f - blinkProgress)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = thickness * 1.15f
            color = mainColor
            this.alpha = alpha
        }

        if (dotsMode) {
            val dotRadius = (thickness * 0.55f).coerceAtLeast(2f)
            val dotStamp = Path().apply {
                addCircle(0f, 0f, dotRadius, Path.Direction.CW)
            }
            val spacing = (thickness * 2.6f).coerceAtLeast(10f)
            paint.pathEffect = android.graphics.PathDashPathEffect(
                dotStamp,
                spacing,
                0f,
                android.graphics.PathDashPathEffect.Style.TRANSLATE
            )
        }

        val eyePath = Path().apply {
            moveTo(cx - eyeHalfW, cy)
            quadTo(cx, cy - currentOpenH * 1.35f, cx + eyeHalfW, cy)
            quadTo(cx, cy + currentOpenH * 1.35f, cx - eyeHalfW, cy)
            close()
        }
        canvas.drawPath(eyePath, paint)

        if (currentOpenH > 3f) {
            canvas.save()
            canvas.clipPath(eyePath)

            val irisRadius = maxOpenH * 0.62f
            val maxOffsetX = eyeHalfW * 0.35f
            val maxOffsetY = maxOpenH * 0.25f
            val irisX = cx + currentLookX * maxOffsetX
            val irisY = cy + currentLookY * maxOffsetY

            paint.color = mainColor
            paint.strokeWidth = thickness
            val irisPath = Path().apply {
                addCircle(irisX, irisY, irisRadius, Path.Direction.CW)
            }
            canvas.drawPath(irisPath, paint)

            paint.pathEffect = null
            paint.color = pupilColor
            paint.style = Paint.Style.FILL
            val pupilRadius = if (dotsMode) {
                (thickness * 1.1f).coerceAtLeast(4f)
            } else {
                irisRadius * 0.28f
            }
            canvas.drawCircle(irisX, irisY, pupilRadius, paint)

            canvas.restore()
        }
    }
}
