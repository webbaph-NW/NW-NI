package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object SnowRenderer {

    private data class Snowflake(
        val startX: Float,
        val startY: Float,
        val speed: Float,
        val scale: Float,
        val spinSpeed: Float,
        val spinOffset: Float,
        val swayPhase: Float,
        val layer: Int,
        val isSecondary: Boolean
    )

    private val flakes = ArrayList<Snowflake>()
    private val matrix = Matrix()
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dotPaint = Paint().apply { style = Paint.Style.FILL }

    private var cachedSprite1: Bitmap? = null
    private var cachedSprite2: Bitmap? = null
    private var lastColor1 = 0
    private var lastColor2 = 0
    private var lastThickness = -1f

    private fun buildFlakeSprite(color: Int, strokeW: Float): Bitmap {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = strokeW
            this.color = color
        }

        val cx = size * 0.5f
        val cy = size * 0.5f
        val r = size * 0.42f
        val branchDist = r * 0.56f
        val branchLen = r * 0.34f

        for (i in 0 until 6) {
            val a = i * 1.0471976f
            val cosA = cos(a)
            val sinA = sin(a)

            c.drawLine(cx, cy, cx + cosA * r, cy + sinA * r, p)

            val bx = cx + cosA * branchDist
            val by = cy + sinA * branchDist
            c.drawLine(bx, by, bx + cos(a - 0.95f) * branchLen, by + sin(a - 0.95f) * branchLen, p)
            c.drawLine(bx, by, bx + cos(a + 0.95f) * branchLen, by + sin(a + 0.95f) * branchLen, p)
        }
        return bmp
    }

    fun draw(canvas: Canvas, width: Float, height: Float, phase: Float, prefs: SharedPreferences) {
        canvas.drawColor(Color.BLACK)

        val speedPercent = prefs.getInt("speed", 30)
        val sizePercent = prefs.getInt("width", 20)
        val densityPercent = prefs.getInt("turns", 45)
        val thickness = prefs.getInt("thickness", 4).toFloat()
        val brightness = prefs.getInt("brightness", 100) / 100f
        val dotMode = prefs.getBoolean("dots_mode", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#AEE6FF"), Color.parseColor("#AEE6FF"))

        val primaryColor = applyBrightness(c1, brightness)
        val secondaryColor = applyBrightness(if (useGradient) c2 else adjustAlpha(c1, 0.72f), brightness)

        if (flakes.isEmpty()) {
            val maxPool = 95
            for (i in 0 until maxPool) {
                val layer = i % 3
                flakes.add(
                    Snowflake(
                        startX = Random.nextFloat(),
                        startY = Random.nextFloat(),
                        speed = 0.72f + layer * 0.22f + Random.nextFloat() * 0.16f,
                        scale = 0.30f + layer * 0.18f + Random.nextFloat() * 0.12f,
                        spinSpeed = (if (i % 2 == 0) 1f else -1f) * (0.45f + Random.nextFloat() * 0.65f),
                        spinOffset = Random.nextFloat() * 360f,
                        swayPhase = Random.nextFloat() * 6.283185f,
                        layer = layer,
                        isSecondary = (i % 2 == 1)
                    )
                )
            }
        }

        val safeW = width.coerceAtLeast(1f)
        val safeH = height.coerceAtLeast(1f)
        val heightScale = (2000f / safeH).coerceIn(0.8f, 3.2f)
        val flow = if (speedPercent == 0) 0f else (speedPercent / 98f) * heightScale
        val sizeMult = 0.65f + (sizePercent / 28f)
        val targetCount = (22 + (densityPercent / 100f) * 73).toInt().coerceAtMost(flakes.size)

        if (dotMode) {
            val gridStep = 14f
            dotPaint.color = primaryColor
            val halfDot = (thickness * 0.6f).coerceAtLeast(2.5f)

            for (i in 0 until targetCount) {
                val f = flakes[i]
                val travel = phase * f.speed * flow
                val sway = if (speedPercent == 0) 0f else sin(phase * 1.1f + f.swayPhase) * 0.006f * (f.layer + 1)
                val rawY = (f.startY + travel) % 1f
                val rawX = (f.startX + (travel * safeH * 0.48f) / safeW + sway) % 1f

                val normX = if (rawX < 0f) rawX + 1f else rawX
                val normY = if (rawY < 0f) rawY + 1f else rawY

                val cx = kotlin.math.round((normX * safeW) / gridStep) * gridStep
                val cy = kotlin.math.round((normY * safeH) / gridStep) * gridStep

                dotPaint.color = if (useGradient && f.isSecondary) secondaryColor else primaryColor
                canvas.drawRect(cx - halfDot, cy - halfDot, cx + halfDot, cy + halfDot, dotPaint)

                if (f.layer >= 1) {
                    canvas.drawRect(cx - gridStep - halfDot, cy - halfDot, cx - gridStep + halfDot, cy + halfDot, dotPaint)
                    canvas.drawRect(cx + gridStep - halfDot, cy - halfDot, cx + gridStep + halfDot, cy + halfDot, dotPaint)
                    canvas.drawRect(cx - halfDot, cy - gridStep - halfDot, cx + halfDot, cy - gridStep + halfDot, dotPaint)
                    canvas.drawRect(cx - halfDot, cy + gridStep - halfDot, cx + halfDot, cy + gridStep + halfDot, dotPaint)
                }
            }
            return
        }

        val strokeW = (thickness * 0.75f).coerceIn(2.2f, 7.5f)
        if (cachedSprite1 == null || lastColor1 != primaryColor || lastThickness != strokeW) {
            cachedSprite1?.recycle()
            cachedSprite1 = buildFlakeSprite(primaryColor, strokeW)
            lastColor1 = primaryColor
        }
        if (cachedSprite2 == null || lastColor2 != secondaryColor || lastThickness != strokeW) {
            cachedSprite2?.recycle()
            cachedSprite2 = buildFlakeSprite(secondaryColor, strokeW)
            lastColor2 = secondaryColor
        }
        lastThickness = strokeW

        val sp1 = cachedSprite1 ?: return
        val sp2 = cachedSprite2 ?: sp1
        val halfSprite = sp1.width * 0.5f

        for (i in 0 until targetCount) {
            val f = flakes[i]
            val travel = phase * f.speed * flow
            val sway = if (speedPercent == 0) 0f else sin(phase * 1.1f + f.swayPhase) * 0.006f * (f.layer + 1)
            val rawY = (f.startY + travel) % 1f
            val rawX = (f.startX + (travel * safeH * 0.48f) / safeW + sway) % 1f

            val normX = if (rawX < 0f) rawX + 1f else rawX
            val normY = if (rawY < 0f) rawY + 1f else rawY

            val cx = normX * safeW
            val cy = normY * safeH
            val s = f.scale * sizeMult
            val deg = f.spinOffset + phase * f.spinSpeed * (if (speedPercent == 0) 0f else 36f)

            matrix.reset()
            matrix.postTranslate(-halfSprite, -halfSprite)
            matrix.postScale(s, s)
            matrix.postRotate(deg)
            matrix.postTranslate(cx, cy)

            canvas.drawBitmap(if (useGradient && f.isSecondary) sp2 else sp1, matrix, bmpPaint)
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
