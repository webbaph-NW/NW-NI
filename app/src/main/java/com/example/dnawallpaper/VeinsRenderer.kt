package com.example.dnawallpaper

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

object VeinsRenderer {

    private var touchX = -1000f
    private var touchY = -1000f
    private var touchStrength = 0f
    private var targetTouchStrength = 0f

    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var cachedBitmap: Bitmap? = null
    private var lastCacheKey = ""
    private var cachedPrefs: SharedPreferences? = null

    private val meshCols = 14
    private val meshRows = 28
    private val meshVerts = FloatArray((meshCols + 1) * (meshRows + 1) * 2)
    private var shaderInstance: Any? = null

    private const val AGSL_VEINS = """
        uniform float2 iResolution;
        uniform float iTime;
        uniform float iDensity;
        uniform float iThickness;
        uniform float iSpread;
        uniform float iBrightness;
        uniform float4 iColor1;
        uniform float4 iColor2;
        uniform float iUseGrad;
        uniform float iDotMode;
        uniform float2 iTouch;
        uniform float iTouchStr;

        float2 hash2(float2 p) {
            p = float2(dot(p, float2(127.1, 311.7)), dot(p, float2(269.5, 183.3)));
            return fract(sin(p) * 43758.5453);
        }

        float voronoiEdge(float2 x, float time) {
            float2 n = floor(x);
            float2 f = fract(x);
            float2 mg, mr;
            float md = 8.0;
            for (int j = -1; j <= 1; j++) {
                for (int i = -1; i <= 1; i++) {
                    float2 g = float2(float(i), float(j));
                    float2 o = hash2(n + g);
                    o = 0.5 + 0.42 * sin(time + 6.2831 * o);
                    float2 r = g + o - f;
                    float d = dot(r, r);
                    if (d < md) { md = d; mr = r; mg = g; }
                }
            }
            md = 8.0;
            for (int j = -1; j <= 1; j++) {
                for (int i = -1; i <= 1; i++) {
                    float2 g = mg + float2(float(i), float(j));
                    float2 o = hash2(n + g);
                    o = 0.5 + 0.42 * sin(time + 6.2831 * o);
                    float2 r = g + o - f;
                    if (dot(mr - r, mr - r) > 0.0001) {
                        md = min(md, dot(0.5 * (mr + r), normalize(r - mr)));
                    }
                }
            }
            return md;
        }

        half4 main(float2 fragCoord) {
                float refSize = max(iResolution.x, iResolution.y * 0.55);
    float2 uv = fragCoord / refSize;
    if (iTouchStr > 0.01 && iTouch.x > -500.0) {
        float2 tUv = iTouch / refSize;
        float2 diff = uv - tUv;
        float dist = length(diff);
        if (dist < 0.35 && dist > 0.0001) {
            float push = exp(-dist * dist * 18.0) * 0.11 * iTouchStr;
            uv -= (diff / dist) * push;
        }
    }
            float scale = mix(3.2, 6.8, iDensity);
            float2 warp = float2(sin(uv.y * 5.0 + iTime * 0.6), cos(uv.x * 4.5 - iTime * 0.5)) * 0.16 * (0.4 + iSpread);
            float e1 = voronoiEdge((uv + warp) * scale, iTime * 0.75);
            float e2 = voronoiEdge((uv * 1.85 - warp * 0.8) * scale + 3.1, -iTime * 0.55);
            float w1 = mix(0.045, 0.14, iThickness);
            float h = max(smoothstep(w1, 0.0, e1), smoothstep(w1 * 0.55, 0.0, e2) * 0.52);
            if (h <= 0.01) return half4(0.0, 0.0, 0.0, 1.0);
            float rim = sin(h * 3.14159);
            float spec = pow(clamp(h * 1.18, 0.0, 1.0), 5.5);
            float darkBand = smoothstep(0.35, 0.55, h) * (1.0 - smoothstep(0.65, 0.85, h));
            float3 baseCol = mix(iColor1.rgb, iColor2.rgb, iUseGrad * clamp(uv.y * 0.7 + e1, 0.0, 1.0));
            float3 chrome = baseCol * (0.28 + 0.85 * rim - 0.38 * darkBand) + float3(1.0) * spec * 0.95;
            if (iDotMode > 0.5) {
    float2 cell = mod(fragCoord, 11.0) - 5.5;
    if (dot(cell, cell) > 13.0) return half4(0.0, 0.0, 0.0, 1.0);
}
            return half4(clamp(chrome * iBrightness * smoothstep(0.01, 0.12, h), 0.0, 1.0), 1.0);
        }
    """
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
        cachedPrefs = prefs
        canvas.drawColor(Color.BLACK)
        if (width <= 0f || height <= 0f) return

        val speedPercent = prefs.getInt("speed", 30)
        val spreadPercent = prefs.getInt("width", 50) / 100f
        val densityPercent = prefs.getInt("turns", 50) / 100f
        val thicknessPercent = (prefs.getInt("thickness", 6) / 15f).coerceIn(0.05f, 1f)
        val brightness = prefs.getInt("brightness", 100) / 100f
        val reverse = prefs.getBoolean("reverse", false)
        val useGradient = prefs.getBoolean("gradient_enabled", false)

        val c1 = parseColorSafe(prefs.getString("color_hex", "#FFFFFF"), Color.WHITE)
        val c2 = parseColorSafe(prefs.getString("color_hex_2", "#D71921"), Color.parseColor("#D71921"))

        touchStrength += (targetTouchStrength - touchStrength) * 0.10f
        targetTouchStrength *= 0.96f

        val dir = if (reverse) -1f else 1f
        val t = if (speedPercent == 0) 0f else phase * (0.4f + speedPercent / 35f) * dir

        val dotsEnabled = prefs.getBoolean("dots_mode", false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && canvas.isHardwareAccelerated) {
            try {
                drawWithRuntimeShader(canvas, width, height, t, densityPercent, thicknessPercent, spreadPercent, brightness, c1, c2, useGradient)
                return
            } catch (_: Exception) {}
        }
        drawFallbackMesh(canvas, width, height, t, densityPercent, thicknessPercent, brightness, c1, c2, useGradient)
    }

    private fun drawWithRuntimeShader(
        canvas: Canvas, w: Float, h: Float, t: Float,
        density: Float, thickness: Float, spread: Float, brightness: Float,
        c1: Int, c2: Int, useGrad: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val shader = (shaderInstance as? RuntimeShader) ?: RuntimeShader(AGSL_VEINS).also { shaderInstance = it }
        shader.setFloatUniform("iResolution", w, h)
        shader.setFloatUniform("iTime", t)
        shader.setFloatUniform("iDensity", density)
        shader.setFloatUniform("iThickness", thickness)
        shader.setFloatUniform("iSpread", spread)
        shader.setFloatUniform("iBrightness", brightness)
        shader.setFloatUniform("iColor1", Color.red(c1) / 255f, Color.green(c1) / 255f, Color.blue(c1) / 255f, 1f)
        shader.setFloatUniform("iColor2", Color.red(c2) / 255f, Color.green(c2) / 255f, Color.blue(c2) / 255f, 1f)
        shader.setFloatUniform("iUseGrad", if (useGrad) 1f else 0f)
        shader.setFloatUniform("iTouch", touchX, touchY)
        shader.setFloatUniform("iTouchStr", touchStrength)
        shader.setFloatUniform("iDotMode", if (cachedPrefs?.getBoolean("dots_mode", false) == true) 1f else 0f)

        bitmapPaint.shader = shader
        canvas.drawRect(0f, 0f, w, h, bitmapPaint)
        bitmapPaint.shader = null
    }

    private fun drawFallbackMesh(
        canvas: Canvas, w: Float, h: Float, t: Float,
        density: Float, thickness: Float, brightness: Float,
        c1: Int, c2: Int, useGrad: Boolean
    ) {
        val prefs = cachedPrefs
        val spread = (prefs?.getInt("width", 50) ?: 50) / 100f
        val dotMode = prefs?.getBoolean("dots_mode", false) ?: false

        val bw = 260
        val bh = if (h > w) 540 else 105
        val key = "${bw}x${bh}_${(density * 10).toInt()}_${(thickness * 10).toInt()}_${c1}_${c2}_${useGrad}_${dotMode}"
        if (cachedBitmap == null || lastCacheKey != key) {
            lastCacheKey = key
            cachedBitmap = generateVoronoiBitmap(bw, bh, density, thickness, c1, c2, useGrad, dotMode)
        }
        val bmp = cachedBitmap ?: return
        bitmapPaint.alpha = (brightness * 255).toInt().coerceIn(0, 255)

        val waveX = w * (0.012f + spread * 0.055f)
        val waveY = h * (0.010f + spread * 0.042f)

        var idx = 0
        for (r in 0..meshRows) {
            val ry = r.toFloat() / meshRows
            for (c in 0..meshCols) {
                val rx = c.toFloat() / meshCols
                var vx = rx * w + sin(t * 1.1f + ry * 7f + rx * 4f) * waveX
                var vy = ry * h + cos(t * 0.95f + rx * 6f + ry * 5f) * waveY
                if (touchStrength > 0.01f && touchX > -500f) {
                    val dx = vx - touchX; val dy = vy - touchY
                    val dSq = dx * dx + dy * dy; val rMax = w * 0.35f
                    if (dSq < rMax * rMax && dSq > 1f) {
                        val push = exp(-dSq / (rMax * rMax * 0.35f)) * w * 0.11f * touchStrength
                        val invD = 1f / sqrt(dSq); vx += dx * invD * push; vy += dy * invD * push
                    }
                }
                meshVerts[idx++] = vx; meshVerts[idx++] = vy
            }
        }
        canvas.drawBitmapMesh(bmp, meshCols, meshRows, meshVerts, 0, null, 0, bitmapPaint)
        bitmapPaint.alpha = 255
    }

    private fun generateVoronoiBitmap(
        bw: Int, bh: Int, density: Float, thickness: Float, c1: Int, c2: Int, useGrad: Boolean, dotMode: Boolean
    ): Bitmap {
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val count = (26 + density * 28).toInt()
        val px = FloatArray(count) { ((it * 73 + 19) % 100) / 100f * bw }
        val py = FloatArray(count) { ((it * 137 + 41) % 100) / 100f * bh }
        val pixels = IntArray(bw * bh)
        val edgeWidth = 3.2f + thickness * 6.5f
        for (y in 0 until bh) {
            for (x in 0 until bw) {
                if (dotMode && ((x % 3 != 0) || (y % 3 != 0))) {
                    pixels[y * bw + x] = Color.BLACK
                    continue
                }
                var d1 = 1e9f; var d2 = 1e9f
                for (i in 0 until count) {
                    val dx = x - px[i]; val dy = y - py[i]; val d = sqrt(dx * dx + dy * dy)
                    if (d < d1) { d2 = d1; d1 = d } else if (d < d2) { d2 = d }
                }
                val diff = d2 - d1

                if (diff < edgeWidth) {
                    val n = 1f - (diff / edgeWidth); val spec = n * n * n; val rim = sin(n * 3.14159f)
                    val base = if (useGrad && (x + y) % 3 == 0) c2 else c1
                    pixels[y * bw + x] = Color.rgb(
                        (Color.red(base) * (0.25f + 0.75f * rim) + 255f * spec).toInt().coerceIn(0, 255),
                        (Color.green(base) * (0.25f + 0.75f * rim) + 255f * spec).toInt().coerceIn(0, 255),
                        (Color.blue(base) * (0.25f + 0.75f * rim) + 255f * spec).toInt().coerceIn(0, 255)
                    )
                } else pixels[y * bw + x] = Color.BLACK
            }
        }
        bmp.setPixels(pixels, 0, bw, 0, 0, bw, bh)
        return bmp
    }


    private fun parseColorSafe(hex: String?, fallback: Int): Int =
        try { Color.parseColor(hex ?: "#FFFFFF") } catch (_: Exception) { fallback }
}