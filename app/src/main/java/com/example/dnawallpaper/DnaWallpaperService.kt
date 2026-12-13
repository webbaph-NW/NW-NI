package com.example.dnawallpaper

import android.content.Context
import android.graphics.Canvas
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder

class DnaWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DnaEngine()

    inner class DnaEngine : Engine(), SensorEventListener {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var phase = 0f
        private var touchBoost = 0f
        private var lastFrameTimeMs = 0L

        private var sensorManager: SensorManager? = null
        private var rotationSensor: Sensor? = null

        private val rotationMatrix = FloatArray(9)
        private val orientationAngles = FloatArray(3)
        private var basePitch: Float? = null
        private var baseRoll: Float? = null

        private var targetOffsetX = 0f
        private var targetOffsetY = 0f
        private var currentOffsetX = 0f
        private var currentOffsetY = 0f

        private val drawRunner = object : Runnable {
            override fun run() {
                draw()
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder?) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        }


        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            handler.removeCallbacks(drawRunner)
            if (visible) {
                lastFrameTimeMs = 0L
                basePitch = null
                baseRoll = null
                rotationSensor?.let {
                    sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
                }
                handler.post(drawRunner)
            } else {
                sensorManager?.unregisterListener(this)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            sensorManager?.unregisterListener(this)
            handler.removeCallbacks(drawRunner)
        }

        override fun onTouchEvent(event: MotionEvent?) {
            super.onTouchEvent(event)
            if (event == null) return
            val prefs = getSharedPreferences("nw_live", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("touch_enabled", true)) return
            val density = resources.displayMetrics.density
            val edgeMargin = 48f * density
            val screenW = resources.displayMetrics.widthPixels.toFloat()
            val screenH = resources.displayMetrics.heightPixels.toFloat()

            // Игнорируем системный жест "Назад" от левого/правого края и жест "Домой" снизу
            if (event.x < edgeMargin || event.x > screenW - edgeMargin || event.y > screenH - edgeMargin) {
                return
            }

            if (event.action == MotionEvent.ACTION_CANCEL) {
                return
            }

            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                val mode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
                when (mode) {
                    "constellation" -> ConstellationRenderer.applyTouch(event.x - currentOffsetX, event.y - currentOffsetY)
                    "terrain" -> TerrainRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )
                    "eye" -> EyeRenderer.applyTouch(
                        touchX = event.x - currentOffsetX,
                        touchY = event.y - currentOffsetY,
                        screenW = resources.displayMetrics.widthPixels.toFloat(),
                        screenH = resources.displayMetrics.heightPixels.toFloat()
                    )
                    "magnetic" -> MagneticRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY
                    )
                    "rain" -> Unit

                    "quasar" -> QuasarRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )

                    "galaxy" -> GalaxyRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )
                    "grid" -> GridRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )
                    "tornado" -> TornadoRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )
                    "warp" -> WarpRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )
                    "topo" -> TopoRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )
                    "veins" -> VeinsRenderer.applyTouch(
                        event.x - currentOffsetX,
                        event.y - currentOffsetY,
                        resources.displayMetrics.widthPixels.toFloat(),
                        resources.displayMetrics.heightPixels.toFloat()
                    )


                    else -> Unit

                }

            }
        }


        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null) return
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR || event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val pitch = orientationAngles.get(1)
                val roll = orientationAngles.get(2)

                if (pitch == 0f && roll == 0f) return

                if (basePitch == null || baseRoll == null) {
                    basePitch = pitch
                    baseRoll = roll
                }

                val deltaRoll = roll - (baseRoll ?: roll)
                val deltaPitch = pitch - (basePitch ?: pitch)

                targetOffsetX = (-deltaRoll * 140f).coerceIn(-75f, 75f)
                targetOffsetY = (deltaPitch * 140f).coerceIn(-75f, 75f)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

        private fun draw() {
            val prefs = getSharedPreferences("nw_live", Context.MODE_PRIVATE)
            val speedPercent = prefs.getInt("speed", 30)
            val reverse = prefs.getBoolean("reverse", false)
            val fps = prefs.getInt("fps", 120)
            val mode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
            val parallaxEnabled = prefs.getBoolean("parallax_enabled", false)

            if (parallaxEnabled) {
                currentOffsetX += (targetOffsetX - currentOffsetX) * 0.14f
                currentOffsetY += (targetOffsetY - currentOffsetY) * 0.14f
            } else {
                currentOffsetX = 0f
                currentOffsetY = 0f
            }

            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    holder.surface?.setFrameRate(
                        fps.toFloat(),
                        android.view.Surface.FRAME_RATE_COMPATIBILITY_DEFAULT
                    )
                }

                canvas = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }

                if (canvas != null) {
                    canvas.save()
                    canvas.translate(currentOffsetX, currentOffsetY)

                    val speed = prefs.getInt("speed", 30)
                    val reverse = prefs.getBoolean("reverse", false)
                    val speedMult = (speed / 30f) * (if (reverse) -1f else 1f)

                    val renderScene: (android.graphics.Canvas) -> Unit = { c ->
                        when (mode) {
                            "constellation" -> ConstellationRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), speedMult, prefs, false)
                            "terrain" -> TerrainRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "eye" -> EyeRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, speedMult, prefs)
                            "magnetic" -> MagneticRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "rain" -> RainRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "quasar" -> QuasarRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "galaxy" -> GalaxyRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "grid" -> GridRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "tornado" -> TornadoRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "warp" -> WarpRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "topo" -> TopoRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "snow" -> SnowRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                            "veins" -> VeinsRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)


                            else -> DnaRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), phase, prefs)
                        }
                    }

                        if (canvas != null) {
                            val currentMode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
                            val isNativeInvert = (currentMode == "grid")

                            ThemeColorHelper.drawWithOptionalInvert(
                                targetCanvas = canvas,
                                width = canvas.width,
                                height = canvas.height,
                                prefs = prefs,
                                isNativeInvert = isNativeInvert
                            ) { drawCanvas ->
                                if (prefs.getBoolean("ascii_mode", false) && currentMode != "constellation" && currentMode != "veins") {
                                    AsciiMatrixEffect.drawAscii(drawCanvas, drawCanvas.width, drawCanvas.height, 18, renderScene)
                                } else if (prefs.getBoolean("pixel_mode", false) && currentMode != "constellation" && currentMode != "veins") {
                                    PixelMatrixEffect.drawPixelated(drawCanvas, drawCanvas.width, drawCanvas.height, 10, renderScene)
                                } else {
                                    renderScene(drawCanvas)
                                }
                            }
                        }



                        canvas.restore()
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }

            val nowMs = android.os.SystemClock.elapsedRealtime()
            val dtSec = if (lastFrameTimeMs == 0L) {
                0f
            } else {
                ((nowMs - lastFrameTimeMs) / 1000f).coerceIn(0f, 0.05f)
            }
            lastFrameTimeMs = nowMs

            // Эталонная скорость (120 кадров * (speedPercent / 1000f) * 0.5f = speedPercent * 0.06f в секунду)
            val baseStep = (speedPercent * 0.06f) * dtSec
            val safeBoost = touchBoost.coerceIn(0f, 0.025f) * (dtSec * 60f)
            val totalStep = (baseStep + safeBoost).coerceAtMost(0.075f)
            phase += if (reverse) -totalStep else totalStep
            touchBoost *= 0.85f
            handler.removeCallbacks(drawRunner)
            if (visible) {
                val delay = (1000L / fps).coerceAtLeast(8L)
                handler.postDelayed(drawRunner, delay)
            }
        }
    }
}
