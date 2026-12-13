package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

object TopoRenderer {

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
        strokeCap = Paint.Cap.ROUND
    }

    private var field = FloatArray(0)
    private var segBuf = FloatArray(8192)
    private var dotBuf = FloatArray(4096)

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
        val reliefPercent = prefs.getInt("width", 50).coerceIn(0, 100)
        val levelsPercent = prefs.getInt("turns", 50).coerceIn(0, 100)
        val pixelBoost = if (prefs.getBoolean("pixel_mode", false)) 2.4f else 1f
        val thickness = prefs.getInt("thickness", 6).toFloat() * pixelBoost
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#D71921"), Color.parseColor("#D71921"))
        val topColor = if (useGradient) c2 else c1

        touchStrength += (targetTouchStrength - touchStrength) * 0.09f
        targetTouchStrength *= 0.965f

        val t = phase * (0.45f + speedPercent / 38f)

        val cols = 50
        val safeW = width.coerceAtLeast(1f)
        val step = safeW / cols
        val rows = (height / step).toInt().coerceAtLeast(20)
        val stride = cols + 1
        val neededSize = (rows + 1) * stride

        if (field.size < neededSize) {
            field = FloatArray(neededSize)
        }

        val freqScale = 0.8f + (reliefPercent / 100f) * 3.4f
        val touchRadius = safeW * 0.28f
        val touchRadiusSq = touchRadius * touchRadius
        val invTwoSigmaSq = 1f / (2f * (touchRadius * 0.42f) * (touchRadius * 0.42f))
        val hasTouch = touchStrength > 0.01f && touchX > -500f

        for (r in 0..rows) {
            val baseNy = (r.toFloat() / rows) * freqScale * (height / safeW)
            val py = r * step
            val rowOff = r * stride
            val dy = py - touchY
            val dySq = dy * dy

            for (c in 0..cols) {
                val baseNx = (c.toFloat() / cols) * freqScale
                val px = c * step

                val warpX = baseNx + 0.55f * sin(baseNy * 1.4f + t * 0.7f) + 0.25f * cos(baseNx * 1.9f - t * 0.5f)
                val warpY = baseNy + 0.55f * cos(baseNx * 1.3f - t * 0.65f) + 0.25f * sin(baseNy * 1.8f + t * 0.55f)

                var h = sin(warpX * 1.8f + t * 0.6f)
                h += 0.75f * cos(warpY * 1.6f - t * 0.5f)
                h += 0.55f * sin((warpX + warpY) * 1.3f + t * 0.8f)
                h += 0.35f * cos((warpX - warpY) * 2.4f - t * 0.7f)

                if (hasTouch) {
                    val dx = px - touchX
                    val distSq = dx * dx + dySq
                    if (distSq < touchRadiusSq) {
                        h += exp(-distSq * invTwoSigmaSq) * 1.35f * touchStrength
                    }
                }
                field[rowOff + c] = h
            }
        }

        val levelCount = (9 + (levelsPercent / 100f) * 14).toInt()
        val minH = -1.85f
        val maxH = 1.85f
        val baseStroke = (thickness * 0.36f).coerceAtLeast(1.3f)
        dotPaint.strokeWidth = (baseStroke * 1.1f).coerceAtLeast(2.5f)

        for (lvlIdx in 0 until levelCount) {
            val ratio = lvlIdx.toFloat() / (levelCount - 1).coerceAtLeast(1)
            val threshold = minH + (maxH - minH) * ratio
            val lvlColor = blendColors(c1, topColor, ratio)

            val isMajor = (lvlIdx % 4 == 0)
            val lvlAlpha = (if (isMajor) 0.85f else 0.48f) * brightness
            val finalColor = applyBrightness(lvlColor, lvlAlpha)

            var segIdx = 0
            var dotIdx = 0

            for (r in 0 until rows) {
                val y0 = r * step
                val y1 = y0 + step
                val row0 = r * stride
                val row1 = row0 + stride

                for (c in 0 until cols) {
                    val v0 = field[row0 + c]
                    val v1 = field[row0 + c + 1]
                    val v2 = field[row1 + c + 1]
                    val v3 = field[row1 + c]

                    var mask = 0
                    if (v0 >= threshold) mask = mask or 1
                    if (v1 >= threshold) mask = mask or 2
                    if (v2 >= threshold) mask = mask or 4
                    if (v3 >= threshold) mask = mask or 8

                    if (mask == 0 || mask == 15) continue

                    val x0 = c * step
                    val x1 = x0 + step

                    val topX = interp(x0, x1, v0, v1, threshold)
                    val rightY = interp(y0, y1, v1, v2, threshold)
                    val bottomX = interp(x0, x1, v3, v2, threshold)
                    val leftY = interp(y0, y1, v0, v3, threshold)

                    if (!dotMode) {
                        if (segIdx + 8 >= segBuf.size) segBuf = segBuf.copyOf(segBuf.size * 2)
                        segIdx = emitLine(mask, segBuf, segIdx, x0, y0, x1, y1, topX, rightY, bottomX, leftY)
                    } else {
                        if (dotIdx + 4 >= dotBuf.size) dotBuf = dotBuf.copyOf(dotBuf.size * 2)
                        dotIdx = emitDot(mask, dotBuf, dotIdx, x0, y0, x1, y1, topX, rightY, bottomX, leftY)
                    }
                }
            }

            if (!dotMode && segIdx > 0) {
                linePaint.color = finalColor
                linePaint.strokeWidth = if (isMajor) baseStroke * 1.35f else baseStroke
                canvas.drawLines(segBuf, 0, segIdx, linePaint)
            } else if (dotMode && dotIdx > 0) {
                dotPaint.color = finalColor
                canvas.drawPoints(dotBuf, 0, dotIdx, dotPaint)
            }
        }
    }

    private fun emitLine(
        mask: Int, buf: FloatArray, start: Int,
        x0: Float, y0: Float, x1: Float, y1: Float,
        topX: Float, rightY: Float, bottomX: Float, leftY: Float
    ): Int {
        var i = start
        when (mask) {
            1, 14 -> { buf[i++] = x0; buf[i++] = leftY; buf[i++] = topX; buf[i++] = y0 }
            2, 13 -> { buf[i++] = topX; buf[i++] = y0; buf[i++] = x1; buf[i++] = rightY }
            3, 12 -> { buf[i++] = x0; buf[i++] = leftY; buf[i++] = x1; buf[i++] = rightY }
            4, 11 -> { buf[i++] = x1; buf[i++] = rightY; buf[i++] = bottomX; buf[i++] = y1 }
            5 -> {
                buf[i++] = x0; buf[i++] = leftY; buf[i++] = topX; buf[i++] = y0
                buf[i++] = x1; buf[i++] = rightY; buf[i++] = bottomX; buf[i++] = y1
            }
            6, 9 -> { buf[i++] = topX; buf[i++] = y0; buf[i++] = bottomX; buf[i++] = y1 }
            7, 8 -> { buf[i++] = x0; buf[i++] = leftY; buf[i++] = bottomX; buf[i++] = y1 }
            10 -> {
                buf[i++] = topX; buf[i++] = y0; buf[i++] = x1; buf[i++] = rightY
                buf[i++] = x0; buf[i++] = leftY; buf[i++] = bottomX; buf[i++] = y1
            }
        }
        return i
    }

    private fun emitDot(
        mask: Int, buf: FloatArray, start: Int,
        x0: Float, y0: Float, x1: Float, y1: Float,
        topX: Float, rightY: Float, bottomX: Float, leftY: Float
    ): Int {
        var i = start
        when (mask) {
            1, 14 -> { buf[i++] = (x0 + topX) * 0.5f; buf[i++] = (leftY + y0) * 0.5f }
            2, 13 -> { buf[i++] = (topX + x1) * 0.5f; buf[i++] = (y0 + rightY) * 0.5f }
            3, 12 -> { buf[i++] = (x0 + x1) * 0.5f; buf[i++] = (leftY + rightY) * 0.5f }
            4, 11 -> { buf[i++] = (x1 + bottomX) * 0.5f; buf[i++] = (rightY + y1) * 0.5f }
            5 -> {
                buf[i++] = (x0 + topX) * 0.5f; buf[i++] = (leftY + y0) * 0.5f
                buf[i++] = (x1 + bottomX) * 0.5f; buf[i++] = (rightY + y1) * 0.5f
            }
            6, 9 -> { buf[i++] = (topX + bottomX) * 0.5f; buf[i++] = (y0 + y1) * 0.5f }
            7, 8 -> { buf[i++] = (x0 + bottomX) * 0.5f; buf[i++] = (leftY + y1) * 0.5f }
            10 -> {
                buf[i++] = (topX + x1) * 0.5f; buf[i++] = (y0 + rightY) * 0.5f
                buf[i++] = (x0 + bottomX) * 0.5f; buf[i++] = (leftY + y1) * 0.5f
            }
        }
        return i
    }

    private fun interp(p0: Float, p1: Float, v0: Float, v1: Float, threshold: Float): Float {
        val diff = v1 - v0
        if (abs(diff) < 0.0001f) return (p0 + p1) * 0.5f
        val t = ((threshold - v0) / diff).coerceIn(0f, 1f)
        return p0 + (p1 - p0) * t
    }

    private fun parseColorSafe(hex: String?, fallback: Int): Int {
        return try { Color.parseColor(hex ?: "#FFFFFF") } catch (_: Exception) { fallback }
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt(),
            (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt(),
            (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
        )
    }

    private fun applyBrightness(color: Int, factor: Float): Int {
        val f = factor.coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(color) * f).toInt().coerceIn(0, 255),
            (Color.green(color) * f).toInt().coerceIn(0, 255),
            (Color.blue(color) * f).toInt().coerceIn(0, 255)
        )
    }
}
