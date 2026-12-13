package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.ColorUtils
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object DnaRenderer {

    private class RenderItem(
        var z: Float = 0f,
        var type: Int = 0, // 0 = line, 1 = 3d sphere
        var x1: Float = 0f,
        var y1: Float = 0f,
        var x2: Float = 0f,
        var y2: Float = 0f,
        var radius: Float = 0f,
        var color: Int = Color.WHITE,
        var alpha: Int = 255
    )

    private val pool = ArrayList<RenderItem>(600)
    private var poolIndex = 0

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val spherePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private fun obtainItem(): RenderItem {
        if (poolIndex >= pool.size) pool.add(RenderItem())
        return pool[poolIndex++]
    }

    private fun parseSafeColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
        } catch (_: Exception) {
            fallback
        }
    }

    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        val widthPercent = prefs.getInt("width", 16)
        val turnsPercent = prefs.getInt("turns", 30)
        val thickness = prefs.getInt("thickness", 6).coerceAtLeast(1).toFloat()
        val brightness = prefs.getInt("brightness", 100)
        val dotsMode = prefs.getBoolean("dots_mode", false)
        val gradientEnabled = prefs.getBoolean("gradient_enabled", false)

        val color1 = parseSafeColor(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val color2 = if (gradientEnabled) parseSafeColor(prefs.getString("color_hex_2", "#D71921"), Color.RED) else color1
        val maxAlpha = ((brightness / 100f) * 255).toInt().coerceIn(20, 255)

        canvas.drawColor(Color.BLACK)
        if (width <= 0f || height <= 0f) return

        canvas.save()
        canvas.translate(0f, height)
        val angleDegrees = -Math.toDegrees(atan2(height.toDouble(), width.toDouble())).toFloat()
        canvas.rotate(angleDegrees)

        val diagonal = hypot(width.toDouble(), height.toDouble()).toFloat()
        val radius3D = width * (widthPercent / 100f)
        val frequency = 0.004f + (turnsPercent / 100f) * 0.024f
        val focal = (width * 1.45f).coerceAtLeast(300f)
        val tilt = 0.24f // лёгкий 3D-наклон оси к камере

        poolIndex = 0
        val rungStep = if (dotsMode) 32f else 42f
        val step = 12f
        val basePadding = 90f
        val startX = -basePadding
        val endX = diagonal + basePadding

        var prevX1 = 0f; var prevY1 = 0f; var prevZ1 = 0f
        var prevX2 = 0f; var prevY2 = 0f; var prevZ2 = 0f
        var hasPrev = false
        var x = startX

        while (x <= endX) {
            val angle = x * frequency + phase
            val rawY1 = sin(angle) * radius3D
            val rawZ1 = cos(angle) * radius3D
            val rawY2 = sin(angle + Math.PI.toFloat()) * radius3D
            val rawZ2 = cos(angle + Math.PI.toFloat()) * radius3D

            val y1Tilt = rawY1 * cos(tilt) - rawZ1 * sin(tilt)
            val z1Tilt = rawY1 * sin(tilt) + rawZ1 * cos(tilt)
            val y2Tilt = rawY2 * cos(tilt) - rawZ2 * sin(tilt)
            val z2Tilt = rawY2 * sin(tilt) + rawZ2 * cos(tilt)

            val s1 = focal / (focal - z1Tilt)
            val s2 = focal / (focal - z2Tilt)
            val px1 = x; val py1 = y1Tilt * s1
            val px2 = x; val py2 = y2Tilt * s2

            val frac = ((x - startX) / (endX - startX)).coerceIn(0f, 1f)
            val strandColor = ColorUtils.blendARGB(color1, color2, frac)

            if (hasPrev) {
                val midZ1 = (prevZ1 + z1Tilt) * 0.5f
                val depth1 = ((midZ1 + radius3D) / (2f * radius3D.coerceAtLeast(1f))).coerceIn(0f, 1f)
                obtainItem().apply {
                    z = midZ1; type = 0
                    x1 = prevX1; y1 = prevY1; x2 = px1; y2 = py1
                    radius = thickness * (0.55f + 0.65f * depth1)
                    color = strandColor
                    alpha = (maxAlpha * (0.25f + 0.75f * depth1)).toInt()
                }

                val midZ2 = (prevZ2 + z2Tilt) * 0.5f
                val depth2 = ((midZ2 + radius3D) / (2f * radius3D.coerceAtLeast(1f))).coerceIn(0f, 1f)
                obtainItem().apply {
                    z = midZ2; type = 0
                    x1 = prevX2; y1 = prevY2; x2 = px2; y2 = py2
                    radius = thickness * (0.55f + 0.65f * depth2)
                    color = strandColor
                    alpha = (maxAlpha * (0.25f + 0.75f * depth2)).toInt()
                }
            }

            if (((x - startX) % rungStep) < step) {
                val rungZ = (z1Tilt + z2Tilt) * 0.5f
                val depthR = ((rungZ + radius3D) / (2f * radius3D.coerceAtLeast(1f))).coerceIn(0f, 1f)
                if (!dotsMode) {
                    obtainItem().apply {
                        z = rungZ - 1f; type = 0
                        x1 = px1; y1 = py1; x2 = px2; y2 = py2
                        radius = (thickness * 0.42f * (0.5f + 0.6f * depthR)).coerceAtLeast(1.2f)
                        color = strandColor
                        alpha = (maxAlpha * (0.15f + 0.50f * depthR)).toInt()
                    }
                } else {
                    val dotsCount = 5
                    for (d in 1 until dotsCount) {
                        val tDot = d.toFloat() / dotsCount
                        val dz = z1Tilt + (z2Tilt - z1Tilt) * tDot
                        val dDepth = ((dz + radius3D) / (2f * radius3D.coerceAtLeast(1f))).coerceIn(0f, 1f)
                        obtainItem().apply {
                            z = dz; type = 1
                            x1 = px1 + (px2 - px1) * tDot
                            y1 = py1 + (py2 - py1) * tDot
                            radius = (thickness * 0.45f * (0.55f + 0.65f * dDepth)).coerceAtLeast(1.5f)
                            color = strandColor
                            alpha = (maxAlpha * (0.20f + 0.65f * dDepth)).toInt()
                        }
                    }
                }

                val d1 = ((z1Tilt + radius3D) / (2f * radius3D.coerceAtLeast(1f))).coerceIn(0f, 1f)
                obtainItem().apply {
                    z = z1Tilt + 1f; type = 1; x1 = px1; y1 = py1
                    radius = thickness * (0.65f + 0.70f * d1)
                    color = strandColor; alpha = (maxAlpha * (0.30f + 0.70f * d1)).toInt()
                }
                val d2 = ((z2Tilt + radius3D) / (2f * radius3D.coerceAtLeast(1f))).coerceIn(0f, 1f)
                obtainItem().apply {
                    z = z2Tilt + 1f; type = 1; x1 = px2; y1 = py2
                    radius = thickness * (0.65f + 0.70f * d2)
                    color = strandColor; alpha = (maxAlpha * (0.30f + 0.70f * d2)).toInt()
                }
            }

            prevX1 = px1; prevY1 = py1; prevZ1 = z1Tilt
            prevX2 = px2; prevY2 = py2; prevZ2 = z2Tilt
            hasPrev = true
            x += step
        }

        val activeList = pool.subList(0, poolIndex)
        activeList.sortBy { it.z }

        for (i in 0 until poolIndex) {
            val item = activeList[i]
            if (item.type == 0) {
                linePaint.color = item.color
                linePaint.alpha = item.alpha
                linePaint.strokeWidth = item.radius
                canvas.drawLine(item.x1, item.y1, item.x2, item.y2, linePaint)
            } else {
                spherePaint.color = item.color
                spherePaint.alpha = item.alpha
                canvas.drawCircle(item.x1, item.y1, item.radius, spherePaint)
                spherePaint.color = Color.WHITE
                spherePaint.alpha = (item.alpha * 0.75f).toInt()
                canvas.drawCircle(item.x1 - item.radius * 0.28f, item.y1 - item.radius * 0.28f, item.radius * 0.34f, spherePaint)
            }
        }

        canvas.restore()
    }
}