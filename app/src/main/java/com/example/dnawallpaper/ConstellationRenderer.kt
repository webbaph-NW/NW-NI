package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.ColorUtils
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

object ConstellationRenderer {

    private class Node(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float
    )

    private val previewNodes = mutableListOf<Node>()
    private val wallpaperNodes = mutableListOf<Node>()

    private fun parseSafeColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
        } catch (e: Exception) {
            fallback
        }
    }

    // Физика касания: отталкиваем звезды от пальца
    fun applyTouch(touchX: Float, touchY: Float, radius: Float = 260f, force: Float = 14f) {
        for (node in wallpaperNodes) {
            val dx = node.x - touchX
            val dy = node.y - touchY
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist in 1f..radius) {
                val push = (1f - dist / radius) * force
                node.x += (dx / dist) * push
                node.y += (dy / dist) * push
            }
        }
    }

    private fun ensureNodes(
        list: MutableList<Node>,
        width: Float,
        height: Float,
        targetCount: Int
    ) {
        if (width <= 0f || height <= 0f) return

        for (node in list) {
            if (node.x > width) node.x = Random.nextFloat() * width
            if (node.y > height) node.y = Random.nextFloat() * height
        }

        while (list.size < targetCount) {
            val angle = Random.nextFloat() * (Math.PI * 2).toFloat()
            val baseSpeed = 0.5f + Random.nextFloat() * 1.2f
            list.add(
                Node(
                    x = Random.nextFloat() * width,
                    y = Random.nextFloat() * height,
                    vx = cos(angle) * baseSpeed,
                    vy = sin(angle) * baseSpeed
                )
            )
        }

        while (list.size > targetCount) {
            list.removeAt(list.lastIndex)
        }
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        speedMultiplier: Float,
        prefs: SharedPreferences,
        isPreview: Boolean = false
    ) {
        val densityPercent = prefs.getInt("turns", 30)
        val radiusPercent = prefs.getInt("width", 16)
        val thickness = prefs.getInt("thickness", 6).coerceAtLeast(1).toFloat()
        val brightness = prefs.getInt("brightness", 100)
        val gradientEnabled = prefs.getBoolean("gradient_enabled", false)

        val color1 = parseSafeColor(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val color2 = if (gradientEnabled) {
            parseSafeColor(prefs.getString("color_hex_2", "#D71921"), Color.RED)
        } else {
            color1
        }

        val maxAlpha = ((brightness / 100f) * 255).toInt().coerceIn(20, 255)
        val targetCount = 20 + ((densityPercent / 100f) * 65).toInt()
        val maxDist = width * (0.12f + (radiusPercent / 45f) * 0.28f)

        val activeNodes = if (isPreview) previewNodes else wallpaperNodes
        ensureNodes(activeNodes, width, height, targetCount)

        canvas.drawColor(Color.BLACK)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (thickness * 0.35f).coerceAtLeast(1f)
            strokeCap = Paint.Cap.ROUND
        }

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        for (node in activeNodes) {
            node.x += node.vx * speedMultiplier
            node.y += node.vy * speedMultiplier

            if (node.x < 0f) {
                node.x = 0f
                node.vx = -node.vx
            } else if (node.x > width) {
                node.x = width
                node.vx = -node.vx
            }

            if (node.y < 0f) {
                node.y = 0f
                node.vy = -node.vy
            } else if (node.y > height) {
                node.y = height
                node.vy = -node.vy
            }
        }

        for (i in activeNodes.indices) {
            val a = activeNodes[i]
            for (j in i + 1 until activeNodes.size) {
                val b = activeNodes[j]
                val dist = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
                if (dist < maxDist) {
                    val midY = ((a.y + b.y) * 0.5f / height).coerceIn(0f, 1f)
                    linePaint.color = ColorUtils.blendARGB(color1, color2, midY)
                    val ratio = 1f - (dist / maxDist)
                    linePaint.alpha = (ratio * ratio * maxAlpha * 0.85f).toInt().coerceIn(0, 255)
                    canvas.drawLine(a.x, a.y, b.x, b.y, linePaint)
                }
            }
        }

        val dotRadius = (thickness * 0.65f).coerceAtLeast(2.2f)
        for (node in activeNodes) {
            val progressY = (node.y / height).coerceIn(0f, 1f)
            dotPaint.color = ColorUtils.blendARGB(color1, color2, progressY)
            dotPaint.alpha = maxAlpha
            canvas.drawCircle(node.x, node.y, dotRadius, dotPaint)
        }
    }
}
