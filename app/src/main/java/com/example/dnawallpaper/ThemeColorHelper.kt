package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Color

object ThemeColorHelper {
    private var progress = 0f
    private var lastFrameTime = 0L

    fun updateAndGetProgress(prefs: SharedPreferences): Float {
        val target = if (prefs.getBoolean("invert_bg", false)) 1f else 0f
        val now = System.nanoTime()
        val dt = if (lastFrameTime == 0L) 0.016f else ((now - lastFrameTime) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameTime = now

        val speed = 2.6f // ~0.38 сек на полный плавный переход
        if (progress < target) {
            progress = (progress + speed * dt).coerceAtMost(1f)
        } else if (progress > target) {
            progress = (progress - speed * dt).coerceAtLeast(0f)
        }
        // Плавная S-кривая (smoothstep) для кинематографичности
        return progress * progress * (3f - 2f * progress)
    }

    fun getBackgroundColor(t: Float): Int {
        return blend(Color.BLACK, Color.parseColor("#F5F5F5"), t)
    }

    fun resolvePrimaryColor(rawColor: Int, t: Float): Int {
        // Если основной цвет близкий к белому, плавно переводим его в глубокий чёрный на светлом фоне
        val luminance = (0.299f * Color.red(rawColor) + 0.587f * Color.green(rawColor) + 0.114f * Color.blue(rawColor)) / 255f
        return if (luminance > 0.85f) {
            blend(rawColor, Color.parseColor("#121212"), t)
        } else {
            rawColor
        }
    }

    fun fadeToBg(color: Int, bgColor: Int, factor: Float): Int {
        return blend(bgColor, color, factor.coerceIn(0f, 1f))
    }

    fun blend(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
        return Color.rgb(r, g, b)
    }

    private val invertMatrix = android.graphics.ColorMatrix()
    private val invertPaint = android.graphics.Paint()

    fun getInvertedFramePaint(t: Float): android.graphics.Paint? {
        if (t <= 0.001f) return null
        // Матрица плавной яркостной инверсии с сохранением цветового тона (Hue-preserving invert)
        val s = 1f - 2f * t
        val offset = 255f * t
        // Смешиваем обычную инверсию с сохранением цветности (0.299 R + 0.587 G + 0.114 B)
        val lumR = 0.299f * 2f * t
        val lumG = 0.587f * 2f * t
        val lumB = 0.114f * 2f * t

        invertMatrix.set(floatArrayOf(
            1f - lumR, -lumG,     -lumB,     0f, offset,
            -lumR,     1f - lumG, -lumB,     0f, offset,
            -lumR,     -lumG,     1f - lumB, 0f, offset,
            0f,        0f,        0f,        1f, 0f
        ))
        invertPaint.colorFilter = android.graphics.ColorMatrixColorFilter(invertMatrix)
        return invertPaint
    }
    private var invBuffer: android.graphics.Bitmap? = null
    private var invCanvas: android.graphics.Canvas? = null

    fun drawWithOptionalInvert(
        targetCanvas: android.graphics.Canvas,
        width: Int,
        height: Int,
        prefs: SharedPreferences,
        isNativeInvert: Boolean,
        renderScene: (android.graphics.Canvas) -> Unit
    ) {
        if (isNativeInvert) {
            renderScene(targetCanvas)
            return
        }
        val t = updateAndGetProgress(prefs)
        val filterPaint = getInvertedFramePaint(t)
        if (filterPaint == null) {
            renderScene(targetCanvas)
            return
        }
        if (width <= 0 || height <= 0) return
        if (invBuffer == null || invBuffer?.width != width || invBuffer?.height != height) {
            invBuffer?.recycle()
            invBuffer = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
            invCanvas = android.graphics.Canvas(invBuffer!!)
        }
        val bufCanvas = invCanvas ?: return
        renderScene(bufCanvas)
        targetCanvas.drawBitmap(invBuffer!!, 0f, 0f, filterPaint)
    }

}