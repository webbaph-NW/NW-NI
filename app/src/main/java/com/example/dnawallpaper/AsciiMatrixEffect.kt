package com.example.dnawallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

object AsciiMatrixEffect {
    private var fullBitmap: Bitmap? = null
    private var fullCanvas: Canvas? = null
    private var fullPixels = IntArray(0)

    private const val CHAR_RAMP = ".:-=+*#%@&"

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("monospace", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    fun drawAscii(
        targetCanvas: Canvas,
        width: Int,
        height: Int,
        cellStep: Int = 15,
        renderScene: (Canvas) -> Unit
    ) {
        if (width <= 0 || height <= 0) return
        val step = cellStep.coerceAtLeast(11)
        val cols = (width / step).coerceAtLeast(22)
        val rows = (height / (step * 1.15f)).toInt().coerceAtLeast(22)

        if (fullBitmap == null || fullBitmap?.width != width || fullBitmap?.height != height) {
            fullBitmap?.recycle()
            fullBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            fullCanvas = Canvas(fullBitmap!!)
            fullPixels = IntArray(width * height)
        }

        val fCanvas = fullCanvas ?: return
        fCanvas.drawColor(Color.BLACK)
        renderScene(fCanvas)

        targetCanvas.drawColor(Color.BLACK)
        fullBitmap?.getPixels(fullPixels, 0, width, 0, 0, width, height)

        val cellW = width.toFloat() / cols
        val cellH = height.toFloat() / rows
        textPaint.textSize = (cellH * 0.94f).coerceAtLeast(8f)
        val maxIdx = CHAR_RAMP.length - 1

        for (y in 0 until rows) {
            val cy = ((y + 0.5f) * cellH).toInt().coerceIn(0, height - 1)
            val ty = ((y + 0.25f) * cellH).toInt().coerceIn(0, height - 1)
            val drawY = (y + 0.84f) * cellH

            for (x in 0 until cols) {
                val cx = ((x + 0.5f) * cellW).toInt().coerceIn(0, width - 1)
                val tx = ((x + 0.25f) * cellW).toInt().coerceIn(0, width - 1)

                val p1 = fullPixels[cy * width + cx]
                val p2 = fullPixels[ty * width + tx]
                val l1 = (((p1 shr 16) and 0xFF) * 77 + ((p1 shr 8) and 0xFF) * 150 + (p1 and 0xFF) * 29) shr 8
                val l2 = (((p2 shr 16) and 0xFF) * 77 + ((p2 shr 8) and 0xFF) * 150 + (p2 and 0xFF) * 29) shr 8

                val bestLum = if (l1 >= l2) l1 else l2
                val bestColor = if (l1 >= l2) p1 else p2

                if (bestLum <= 10) {
                    textPaint.color = Color.rgb(52, 52, 52)
                    targetCanvas.drawText(".", (x + 0.5f) * cellW, drawY, textPaint)
                } else {
                    val idx = ((bestLum * maxIdx) / 255).coerceIn(1, maxIdx)
                    textPaint.color = bestColor
                    targetCanvas.drawText(CHAR_RAMP, idx, idx + 1, (x + 0.5f) * cellW, drawY, textPaint)
                }
            }
        }
    }
}
