package com.example.dnawallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

object PixelMatrixEffect {
    private var fullBitmap: Bitmap? = null
    private var fullCanvas: Canvas? = null
    private var smallBitmap: Bitmap? = null
    private var smallCanvas: Canvas? = null
    private var pixelBuffer = IntArray(0)

    private val scalePaint = Paint().apply {
        isFilterBitmap = true
    }
    private val cellPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = false
    }
    private val srcRect = Rect()
    private val dstRect = Rect()

    fun drawPixelated(
        targetCanvas: Canvas,
        width: Int,
        height: Int,
        pixelStep: Int = 16,
        renderScene: (Canvas) -> Unit
    ) {
        if (width <= 0 || height <= 0) return
        val cols = (width / pixelStep).coerceAtLeast(16)
        val rows = (height / pixelStep).coerceAtLeast(16)

        if (fullBitmap == null || fullBitmap?.width != width || fullBitmap?.height != height) {
            fullBitmap?.recycle()
            fullBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            fullCanvas = Canvas(fullBitmap!!)
        }

        if (smallBitmap == null || smallBitmap?.width != cols || smallBitmap?.height != rows) {
            smallBitmap?.recycle()
            smallBitmap = Bitmap.createBitmap(cols, rows, Bitmap.Config.ARGB_8888)
            smallCanvas = Canvas(smallBitmap!!)
            pixelBuffer = IntArray(cols * rows)
        }

        val fCanvas = fullCanvas ?: return
        val sCanvas = smallCanvas ?: return

        fCanvas.drawColor(Color.BLACK)
        renderScene(fCanvas)

        srcRect.set(0, 0, width, height)
        dstRect.set(0, 0, cols, rows)
        sCanvas.drawColor(Color.BLACK)
        sCanvas.drawBitmap(fullBitmap!!, srcRect, dstRect, scalePaint)

        targetCanvas.drawColor(Color.BLACK)
        smallBitmap?.getPixels(pixelBuffer, 0, cols, 0, 0, cols, rows)

        val cellW = width.toFloat() / cols
        val cellH = height.toFloat() / rows
        val gap = (minOf(cellW, cellH) * 0.18f).coerceAtLeast(1.2f)

        for (y in 0 until rows) {
            val rowOffset = y * cols
            val top = y * cellH + gap * 0.5f
            val bottom = (y + 1) * cellH - gap * 0.5f
            for (x in 0 until cols) {
                val color = pixelBuffer[rowOffset + x]
                if ((color and 0x00FFFFFF) != 0) {
                    cellPaint.color = color
                    val left = x * cellW + gap * 0.5f
                    val right = (x + 1) * cellW - gap * 0.5f
                    targetCanvas.drawRect(left, top, right, bottom, cellPaint)
                }
            }
        }
    }
}
