package com.example.dnawallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.nw.wallpaper.R
import kotlin.random.Random

class MainActivity : AppCompatActivity(), SurfaceHolder.Callback {

    private val handler = Handler(Looper.getMainLooper())
    private var previewPhase = 0f
    private var lastPreviewTimeMs = 0L
    private var isPreviewReady = false
    private lateinit var previewSurface: SurfaceView

    private val previewRunnable = object : Runnable {
        override fun run() {
            if (isPreviewReady) {
                val prefs = getSharedPreferences("nw_draft", Context.MODE_PRIVATE)
                val speed = prefs.getInt("speed", 30)
                val reverse = prefs.getBoolean("reverse", false)
                val fps = prefs.getInt("fps", 120)

                val holder = previewSurface.holder
                var canvas: Canvas? = null
                try {
                    canvas = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        try { holder.lockHardwareCanvas() } catch (_: Exception) { holder.lockCanvas() }
                    } else {
                        holder.lockCanvas()
                    }
                    if (canvas != null) {
                        val mode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
                        val speedMult = (speed / 30f) * (120f / fps) * (if (reverse) -1f else 1f)

                        val renderScene: (Canvas) -> Unit = { c ->
                            c.drawColor(android.graphics.Color.BLACK)
                            when (mode) {
                                "constellation" -> ConstellationRenderer.draw(
                                    c,
                                    c.width.toFloat(),
                                    c.height.toFloat(),
                                    speedMult,
                                    prefs,
                                    true
                                )
                                "terrain" -> TerrainRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "eye" -> EyeRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, speedMult, prefs)
                                "magnetic" -> MagneticRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "rain" -> RainRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "quasar" -> QuasarRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "galaxy" -> GalaxyRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "grid" -> GridRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "tornado" -> TornadoRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "warp" -> WarpRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "topo" -> TopoRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "snow" -> SnowRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                                "veins" -> VeinsRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)


                                else -> DnaRenderer.draw(c, c.width.toFloat(), c.height.toFloat(), previewPhase, prefs)
                            }
                        }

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
                } finally {

                    if (canvas != null) {
                        holder.unlockCanvasAndPost(canvas)
                    }
                }

                val nowMs = android.os.SystemClock.elapsedRealtime()
                val dtSec = if (lastPreviewTimeMs == 0L) {
                    (1f / fps.coerceAtLeast(30))
                } else {
                    ((nowMs - lastPreviewTimeMs) / 1000f).coerceIn(0f, 0.05f)
                }
                lastPreviewTimeMs = nowMs

                val step = (speed * 0.06f) * dtSec
                previewPhase += if (reverse) -step else step

                handler.removeCallbacks(this)
                val delay = (1000L / fps).coerceAtLeast(8L)
                handler.postDelayed(this, delay)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        GridRenderer.resetView()
        GalaxyRenderer.resetView()
        QuasarRenderer.resetView()
        TornadoRenderer.resetView()
        window.decorView.post {
            window.decorView.requestLayout()
            findViewById<android.view.View>(android.R.id.content)?.requestLayout()
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("nw_draft", Context.MODE_PRIVATE)

        previewSurface = findViewById(R.id.previewSurface)
        previewSurface.holder.addCallback(this)

        val tvColorLabel = findViewById<TextView>(R.id.tvColorLabel)
        val tvSpeedLabel = findViewById<TextView>(R.id.tvSpeedLabel)
        val seekSpeed = findViewById<SeekBar>(R.id.seekSpeed)
        val tvWidthLabel = findViewById<TextView>(R.id.tvWidthLabel)
        val seekWidth = findViewById<SeekBar>(R.id.seekWidth)
        val tvTurnsLabel = findViewById<TextView>(R.id.tvTurnsLabel)
        val seekTurns = findViewById<SeekBar>(R.id.seekTurns)
        val tvThicknessLabel = findViewById<TextView>(R.id.tvThicknessLabel)
        val seekThickness = findViewById<SeekBar>(R.id.seekThickness)
        val tvBrightnessLabel = findViewById<TextView>(R.id.tvBrightnessLabel)
        val seekBrightness = findViewById<SeekBar>(R.id.seekBrightness)

        val etHexColor = findViewById<EditText>(R.id.etHexColor)
        val etHexColor2 = findViewById<EditText>(R.id.etHexColor2)
        val switchGradient = findViewById<Switch>(R.id.switchGradient)
        val switchInvert = findViewById<Switch>(R.id.switchInvert)
        switchInvert.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("invert_bg", isChecked).apply()
        }
        val layoutSecondColor = findViewById<LinearLayout>(R.id.layoutSecondColor)

        val btnColorWhite = findViewById<Button>(R.id.btnColorWhite)
        val btnColorRed = findViewById<Button>(R.id.btnColorRed)
        val btnColorCyan = findViewById<Button>(R.id.btnColorCyan)
        val btnColor2White = findViewById<Button>(R.id.btnColor2White)
        val btnColor2Red = findViewById<Button>(R.id.btnColor2Red)
        val btnColor2Cyan = findViewById<Button>(R.id.btnColor2Cyan)
        val btnColor2Purple = findViewById<Button>(R.id.btnColor2Purple)


        val switchDots = findViewById<Switch>(R.id.switchDots)
        val switchPixel = findViewById<android.widget.Switch>(R.id.switchPixel)
        val switchAscii = findViewById<android.widget.Switch>(R.id.switchAscii)
        val switchReverse = findViewById<Switch>(R.id.switchReverse)
        val switchTouch = findViewById<Switch>(R.id.switchTouch)
        val switchParallax = findViewById<Switch>(R.id.switchParallax)
        val switchAudio = findViewById<android.widget.Switch>(R.id.switchAudio)

        val rgFps = findViewById<RadioGroup>(R.id.rgFps)
        val rvModeWheel = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvModeWheel)
        val wheelModes = listOf(
            "helix" to "HELIX",
            "constellation" to "CONSTELLATION",
            "terrain" to "TERRAIN",
            "eye" to "EYE",
            "magnetic" to "MAGNETIC",
            "rain" to "RAIN",
            "quasar" to "QUASAR",
            "galaxy" to "GALAXY",
            "grid" to "GRID",
            "tornado" to "TORNADO",
            "warp" to "WARP",
            "topo" to "TOPO",
            "snow" to "SNOW",
            "veins" to "VEINS"



            )


        val btnPreset1 = findViewById<Button>(R.id.btnPreset1)
        val btnPreset2 = findViewById<Button>(R.id.btnPreset2)
        val btnPreset3 = findViewById<Button>(R.id.btnPreset3)

        val btnRandom = findViewById<Button>(R.id.btnRandom)
        val btnReset = findViewById<Button>(R.id.btnReset)
        val btnApply = findViewById<Button>(R.id.btnApply)
        fun saveModeProfile(m: String) {
            prefs.edit()
                .putInt("${m}_speed", prefs.getInt("speed", 30))
                .putInt("${m}_width", prefs.getInt("width", 16))
                .putInt("${m}_turns", prefs.getInt("turns", 30))
                .putInt("${m}_thickness", prefs.getInt("thickness", 6))
                .putInt("${m}_brightness", prefs.getInt("brightness", 100))
                .putString("${m}_hex", prefs.getString("color_hex", "#FFFFFF"))
                .putString("${m}_hex2", prefs.getString("color_hex_2", "#D71921"))
                .putBoolean("${m}_grad", prefs.getBoolean("gradient_enabled", false))
                .putBoolean("${m}_dots", prefs.getBoolean("dots_mode", false))
                .putBoolean("${m}_rev", prefs.getBoolean("reverse", false))
                .apply()
        }

        fun loadModeProfile(m: String) {
            prefs.edit()
                .putInt("speed", prefs.getInt("${m}_speed", 30))
                .putInt("width", prefs.getInt("${m}_width", 16))
                .putInt("turns", prefs.getInt("${m}_turns", 30))
                .putInt("thickness", prefs.getInt("${m}_thickness", 6))
                .putInt("brightness", prefs.getInt("${m}_brightness", 100))
                .putString("color_hex", prefs.getString("${m}_hex", "#FFFFFF"))
                .putString("color_hex_2", prefs.getString("${m}_hex2", "#D71921"))
                .putBoolean("gradient_enabled", prefs.getBoolean("${m}_grad", false))
                .putBoolean("dots_mode", prefs.getBoolean("${m}_dots", false))
                .putBoolean("reverse", prefs.getBoolean("${m}_rev", false))
                .apply()
        }

        fun syncUiFromPrefs() {
            val mode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
            val isConstellation = mode == "constellation"

            val isTerrain = mode == "terrain"

            val s = prefs.getInt("speed", 30)
            val w = prefs.getInt("width", 16)
            val t = prefs.getInt("turns", 30)
            val th = prefs.getInt("thickness", 6)
            val br = prefs.getInt("brightness", 100)
            val hex = prefs.getString("color_hex", "#FFFFFF") ?: "#FFFFFF"
            val hex2 = prefs.getString("color_hex_2", "#D71921") ?: "#D71921"
            val grad = prefs.getBoolean("gradient_enabled", false)
            val dots = prefs.getBoolean("dots_mode", false)
            val rev = prefs.getBoolean("reverse", false)
            val touch = prefs.getBoolean("touch_enabled", true)
            val parallax = prefs.getBoolean("parallax_enabled", false)
            val fps = prefs.getInt("fps", 120)

            tvColorLabel.text = when (mode) {
                "constellation" -> "Цвет созвездий (HEX):"
                "terrain" -> "Цвет рельефа (HEX):"
                else -> "Основной цвет (HEX):"
            }

            seekSpeed.progress = s
            tvSpeedLabel.text = "Скорость: $s%"

            seekWidth.progress = w
            tvWidthLabel.text = when (mode) {
                "constellation" -> "Радиус связей: $w%"
                "terrain" -> "Глубина рельефа: $w%"
                "quasar", "galaxy" -> "дистанция: $w%"
                "snow" -> "Размер снежинок: $w%"

                else -> "Ширина: $w%"
            }

            seekTurns.progress = t
            tvTurnsLabel.text = when (mode) {
                "rain", "quasar", "galaxy" -> "плотность: $t%"
                "constellation" -> "Количество звезд: $t%"
                "terrain" -> "Плотность сетки: $t%"
                "rain", "snow" -> "плотность: $t%"

                else -> "Плотность витков: $t%"
            }

            seekThickness.progress = th
            tvThicknessLabel.text = when (mode) {
                "constellation", "terrain" -> "Размер точек: $th"
                else -> "толщина линий: $th"
            }


            seekBrightness.progress = br
            tvBrightnessLabel.text = "Яркость: $br%"

            if (etHexColor.text.toString() != hex) etHexColor.setText(hex)
            if (etHexColor2.text.toString() != hex2) etHexColor2.setText(hex2)

            switchGradient.isChecked = grad
            switchInvert.isChecked = prefs.getBoolean("invert_bg", false)
            layoutSecondColor.visibility = if (grad) View.VISIBLE else View.GONE

            switchDots.visibility = if (isConstellation || isTerrain) View.GONE else View.VISIBLE
            val disableSpecial = isConstellation || mode == "veins"
            switchPixel.visibility = if (disableSpecial) View.GONE else View.VISIBLE
            switchAscii.visibility = if (disableSpecial) View.GONE else View.VISIBLE
            if (disableSpecial) {
                if (prefs.getBoolean("pixel_mode", false) || prefs.getBoolean("ascii_mode", false)) {
                    prefs.edit().putBoolean("pixel_mode", false).putBoolean("ascii_mode", false).apply()
                }
                switchPixel.isChecked = false
                switchAscii.isChecked = false
            }

            switchTouch.visibility = if (mode == "rain" || mode == "snow" || mode == "helix") android.view.View.GONE else android.view.View.VISIBLE
            switchReverse.visibility = if (mode == "helix" || mode == "terrain" || mode == "quasar" || mode == "galaxy" || mode == "grid" || mode == "topo") android.view.View.VISIBLE else android.view.View.GONE
            switchReverse.isChecked = rev
            switchDots.isChecked = dots
            switchPixel.isChecked = if (disableSpecial) false else prefs.getBoolean("pixel_mode", false)
            switchAscii.isChecked = if (disableSpecial) false else prefs.getBoolean("ascii_mode", false)
            switchTouch.isChecked = touch
            switchParallax.isChecked = parallax


            when (fps) {
                30 -> rgFps.check(R.id.rbFps30)
                60 -> rgFps.check(R.id.rbFps60)
                else -> rgFps.check(R.id.rbFps120)
            }

            btnPreset1.text = if (prefs.contains("p1_mode")) "PRESET 1 ●" else "PRESET 1"
            btnPreset2.text = if (prefs.contains("p2_mode")) "PRESET 2 ●" else "PRESET 2"
            btnPreset3.text = if (prefs.contains("p3_mode")) "PRESET 3 ●" else "PRESET 3"
        }

        syncUiFromPrefs()
        fun setupPresetSlot(button: Button, slotPrefix: String, slotName: String) {
            button.setOnLongClickListener {
                prefs.edit()
                    .putString("${slotPrefix}_mode", prefs.getString("wallpaper_mode", "helix"))
                    .putInt("${slotPrefix}_speed", prefs.getInt("speed", 30))
                    .putInt("${slotPrefix}_width", prefs.getInt("width", 16))
                    .putInt("${slotPrefix}_turns", prefs.getInt("turns", 30))
                    .putInt("${slotPrefix}_thickness", prefs.getInt("thickness", 6))
                    .putInt("${slotPrefix}_brightness", prefs.getInt("brightness", 100))
                    .putString("${slotPrefix}_hex", prefs.getString("color_hex", "#FFFFFF"))
                    .putString("${slotPrefix}_hex2", prefs.getString("color_hex_2", "#D71921"))
                    .putBoolean("${slotPrefix}_grad", prefs.getBoolean("gradient_enabled", false))
                    .putBoolean("${slotPrefix}_dots", prefs.getBoolean("dots_mode", false))
                    .putBoolean("${slotPrefix}_rev", prefs.getBoolean("reverse", false))
                    .apply()
                syncUiFromPrefs()
                Toast.makeText(this, "Сохранено в $slotName", Toast.LENGTH_SHORT).show()
                true
            }

            button.setOnClickListener {
                if (!prefs.contains("${slotPrefix}_mode")) {
                    Toast.makeText(this, "Удерживайте кнопку для сохранения", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit()
                    .putString("wallpaper_mode", prefs.getString("${slotPrefix}_mode", "helix"))
                    .putInt("speed", prefs.getInt("${slotPrefix}_speed", 30))
                    .putInt("width", prefs.getInt("${slotPrefix}_width", 16))
                    .putInt("turns", prefs.getInt("${slotPrefix}_turns", 30))
                    .putInt("thickness", prefs.getInt("${slotPrefix}_thickness", 6))
                    .putInt("brightness", prefs.getInt("${slotPrefix}_brightness", 100))
                    .putString("color_hex", prefs.getString("${slotPrefix}_hex", "#FFFFFF"))
                    .putString("color_hex_2", prefs.getString("${slotPrefix}_hex2", "#D71921"))
                    .putBoolean("gradient_enabled", prefs.getBoolean("${slotPrefix}_grad", false))
                    .putBoolean("dots_mode", prefs.getBoolean("${slotPrefix}_dots", false))
                    .putBoolean("reverse", prefs.getBoolean("${slotPrefix}_rev", false))
                    .apply()
                syncUiFromPrefs()
                Toast.makeText(this, "Загружен $slotName", Toast.LENGTH_SHORT).show()
            }
        }

        setupPresetSlot(btnPreset1, "p1", "Preset 1")
        setupPresetSlot(btnPreset2, "p2", "Preset 2")
        setupPresetSlot(btnPreset3, "p3", "Preset 3")

        fun setupSeek(bar: SeekBar, onUpdate: (Int) -> Unit) {
            bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser && (p % 5 == 0 || p == 0 || p == 100)) {
                        bar.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    }
                    onUpdate(p)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        setupSeek(seekSpeed) { p ->
            tvSpeedLabel.text = "Скорость: $p%"
            prefs.edit().putInt("speed", p).apply()
        }

        setupSeek(seekWidth) { p ->
            val m = prefs.getString("wallpaper_mode", "helix")
            tvWidthLabel.text = when (m) {
                "constellation" -> "Радиус связей: $p%"
                "terrain" -> "Глубина рельефа: $p%"
                "quasar", "galaxy" -> "дистанция: $p%"
                "snow" -> "Размер снежинок: $p%"

                else -> "Ширина: $p%"
            }
            prefs.edit().putInt("width", p).apply()
        }

        setupSeek(seekTurns) { p ->
            val mode = prefs.getString("wallpaper_mode", "helix")
            tvTurnsLabel.text = when (mode) {
                "rain", "snow" -> "плотность: $p%"
                "quasar", "galaxy" -> "плотность: $p%"
                "constellation" -> "Количество звезд: $p%"
                "terrain" -> "Плотность сетки: $p%"

                else -> "Плотность витков: $p%"
            }
            prefs.edit().putInt("turns", p).apply()
        }

        setupSeek(seekThickness) { p ->
            val mode = prefs.getString("wallpaper_mode", "helix")
            tvThicknessLabel.text = when (mode) {
                "constellation", "terrain" -> "Размер точек: $p"
                else -> "толщина линий: $p"
            }
            prefs.edit().putInt("thickness", p).apply()
        }

        setupSeek(seekBrightness) { p ->
            tvBrightnessLabel.text = "Яркость: $p%"
            prefs.edit().putInt("brightness", p).apply()
        }

        btnColorWhite.setOnClickListener {
            etHexColor.setText("#FFFFFF")
            prefs.edit().putString("color_hex", "#FFFFFF").apply()
        }

        btnColorRed.setOnClickListener {
            etHexColor.setText("#D71921")
            prefs.edit().putString("color_hex", "#D71921").apply()
        }

        btnColorCyan.setOnClickListener {
            etHexColor.setText("#00FFCC")
            prefs.edit().putString("color_hex", "#00FFCC").apply()
        }

        btnColor2White.setOnClickListener {
            etHexColor2.setText("#FFFFFF")
            prefs.edit().putString("color_hex_2", "#FFFFFF").apply()
        }
        btnColor2Red.setOnClickListener {
            etHexColor2.setText("#D71921")
            prefs.edit().putString("color_hex_2", "#D71921").apply()
        }

        btnColor2Cyan.setOnClickListener {
            etHexColor2.setText("#00FFCC")
            prefs.edit().putString("color_hex_2", "#00FFCC").apply()
        }

        btnColor2Purple.setOnClickListener {
            etHexColor2.setText("#B388FF")
            prefs.edit().putString("color_hex_2", "#B388FF").apply()
        }


        etHexColor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val text = s?.toString()?.trim() ?: return
                if (text.length == 7 && text.startsWith("#")) {
                    prefs.edit().putString("color_hex", text).apply()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        etHexColor2.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val text = s?.toString()?.trim() ?: return
                if (text.length == 7 && text.startsWith("#")) {
                    prefs.edit().putString("color_hex_2", text).apply()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        switchGradient.setOnCheckedChangeListener { _, isChecked ->
            layoutSecondColor.visibility = if (isChecked) View.VISIBLE else View.GONE
            prefs.edit().putBoolean("gradient_enabled", isChecked).apply()
        }

        switchDots.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("dots_mode", isChecked).apply()
            markSettingsDirty()
        }

        switchPixel.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("pixel_mode", isChecked).apply()
            if (isChecked && switchAscii.isChecked) switchAscii.isChecked = false
            markSettingsDirty()
        }

        switchAscii.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("ascii_mode", isChecked).apply()
            if (isChecked && switchPixel.isChecked) switchPixel.isChecked = false
            markSettingsDirty()
        }

        switchReverse.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("reverse", isChecked).apply()
        }

        switchTouch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("touch_enabled", isChecked).apply()
        }

        switchParallax.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("parallax_enabled", isChecked).apply()
        }

        rgFps.setOnCheckedChangeListener { _, checkedId ->
            val fps = when (checkedId) {
                R.id.rbFps30 -> 30
                R.id.rbFps60 -> 60
                else -> 120
            }
            prefs.edit().putInt("fps", fps).apply()
        }

        val wheelLayoutManager = androidx.recyclerview.widget.LinearLayoutManager(
            this,
            androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL,
            false
        )
        rvModeWheel.layoutManager = wheelLayoutManager

        val snapHelper = androidx.recyclerview.widget.LinearSnapHelper()
        snapHelper.attachToRecyclerView(rvModeWheel)

        var userTouchedWheel = false
        rvModeWheel.setOnTouchListener { _, _ ->
            userTouchedWheel = true
            false
        }

        val wheelAdapter = ModeWheelAdapter(wheelModes) { clickedPos ->
            userTouchedWheel = true
            val targetView = wheelLayoutManager.findViewByPosition(clickedPos)
            if (targetView != null) {
                val dist = snapHelper.calculateDistanceToFinalSnap(wheelLayoutManager, targetView)
                if (dist != null) {
                    rvModeWheel.smoothScrollBy(dist[0], dist[1])
                }
            } else {
                rvModeWheel.smoothScrollToPosition(clickedPos)
            }
        }


        rvModeWheel.adapter = wheelAdapter

        val savedMode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
        val startIdx = wheelModes.indexOfFirst { it.first == savedMode }.coerceAtLeast(0)
        val middleStart = (Int.MAX_VALUE / 2) - ((Int.MAX_VALUE / 2) % wheelModes.size) + startIdx
        wheelAdapter.selectedPosition = middleStart


        rvModeWheel.addOnLayoutChangeListener(object : android.view.View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: android.view.View?, left: Int, top: Int, right: Int, bottom: Int,
                oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int
            ) {
                if (rvModeWheel.width > 0) {
                    rvModeWheel.removeOnLayoutChangeListener(this)
                    val halfWidth = rvModeWheel.width / 2
                    rvModeWheel.setPadding(halfWidth, 0, halfWidth, 0)
                    wheelLayoutManager.scrollToPositionWithOffset(middleStart, 0)

                    rvModeWheel.post {
                        val view = wheelLayoutManager.findViewByPosition(middleStart)
                        if (view != null) {
                            val snapDist = snapHelper.calculateDistanceToFinalSnap(wheelLayoutManager, view)
                            if (snapDist != null) {
                                rvModeWheel.scrollBy(snapDist[0], snapDist[1])
                            }
                        }
                        wheelAdapter.selectedPosition = middleStart
                        wheelAdapter.accentColor = android.graphics.Color.parseColor(
                            prefs.getString("ui_accent_hex", "#FFFFFF") ?: "#FFFFFF"
                        )
                        wheelAdapter.notifyDataSetChanged()
                    }
                }
            }
        })

        fun updateWheelSelection(forceFromUser: Boolean = false) {
            val snapView = snapHelper.findSnapView(wheelLayoutManager) ?: return
            val pos = wheelLayoutManager.getPosition(snapView)
            if (pos != androidx.recyclerview.widget.RecyclerView.NO_POSITION && pos != wheelAdapter.selectedPosition) {
                val oldMode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
                val selectedMode = wheelModes[pos % wheelModes.size].first

                wheelAdapter.selectedPosition = pos
                rvModeWheel.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                for (i in 0 until rvModeWheel.childCount) {
                    val child = rvModeWheel.getChildAt(i)
                    val childPos = rvModeWheel.getChildAdapterPosition(child)
                    val tv = child.findViewById<android.widget.TextView>(android.R.id.text1) ?: (child as? android.widget.TextView)
                    val isSelected = (childPos == pos)
                    tv?.setTextColor(if (isSelected) wheelAdapter.accentColor else android.graphics.Color.parseColor("#777777"))
                    tv?.alpha = if (isSelected) 1f else 0.55f
                }

                if (forceFromUser && oldMode != selectedMode) {
                    saveModeProfile(oldMode)
                    prefs.edit().putString("wallpaper_mode", selectedMode).apply()
                    loadModeProfile(selectedMode)
                    syncUiFromPrefs()
                }
            }
        }




        rvModeWheel.addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: androidx.recyclerview.widget.RecyclerView, dx: Int, dy: Int) {
                if (userTouchedWheel) updateWheelSelection(true)
            }
            override fun onScrollStateChanged(recyclerView: androidx.recyclerview.widget.RecyclerView, newState: Int) {
                if (newState == androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_IDLE) {
                    if (userTouchedWheel) {
                        updateWheelSelection(true)
                        userTouchedWheel = false
                    }
                }
            }
        })






        btnRandom.setOnClickListener {
            val colors = listOf("#FFFFFF", "#D71921", "#00FFCC", "#FFCC00", "#B388FF", "#FF5252")
            val currentMode = prefs.getString("wallpaper_mode", "helix") ?: "helix"
            val randomReverse = if (currentMode == "helix" || currentMode == "terrain" || currentMode == "quasar" || currentMode == "galaxy" || currentMode == "grid" || currentMode == "topo") {
                Random.nextBoolean()
            } else {
                false
            }
            prefs.edit()
                .putInt("speed", Random.nextInt(15, 75))
                .putInt("width", Random.nextInt(10, 38))
                .putInt("turns", Random.nextInt(15, 75))
                .putInt("thickness", Random.nextInt(3, 12))
                .putInt("brightness", Random.nextInt(70, 101))
                .putString("color_hex", colors.random())
                .putString("color_hex_2", colors.random())
                .putBoolean("gradient_enabled", Random.nextBoolean())
                .putBoolean("dots_mode", Random.nextBoolean())
                .putBoolean("reverse", randomReverse)
                .apply()
            syncUiFromPrefs()
        }


        saveModeProfile(prefs.getString("wallpaper_mode", "helix") ?: "helix")
        btnReset.setOnClickListener {
            prefs.edit()
                .putInt("speed", 30)
                .putInt("width", 16)
                .putInt("turns", 30)
                .putInt("thickness", 6)
                .putInt("brightness", 100)
                .putString("color_hex", "#FFFFFF")
                .putString("color_hex_2", "#D71921")
                .putBoolean("gradient_enabled", false)
                .putBoolean("dots_mode", false)
                .putBoolean("reverse", false)
                .putBoolean("touch_enabled", true)
                .putBoolean("parallax_enabled", false)
                .putInt("fps", 120)
                .apply()
            syncUiFromPrefs()
        }

        val navIslandBtn = findViewById<View>(R.id.navIsland)
        android.util.Log.e("NW_NAV", "Кнопка navIsland при старте = $navIslandBtn")
        navIslandBtn?.setOnClickListener {
            android.util.Log.e("NW_NAV", "КЛИК ПО ОСТРОВКУ СРАБОТАЛ!")
            it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            NwSyncBridge.syncAccentFromWallpapers(this)
            startActivity(Intent(this, IslandActivity::class.java))
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }

        btnApply.setOnClickListener {
            commitDraftToLive(this)

            val wm = android.app.WallpaperManager.getInstance(this)
            val currentInfo = wm.wallpaperInfo
            val isAlreadyActive = currentInfo != null &&
                    currentInfo.packageName == packageName &&
                    currentInfo.serviceName == DnaWallpaperService::class.java.name

            if (isAlreadyActive) {
                btnApply.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                val defaultText = "ПРИМЕНИТЬ ОБОИ"
                btnApply.text = "ПРИМЕНЕНО ✓"
                btnApply.postDelayed({
                    btnApply.text = defaultText
                }, 1400L)
            } else {
                try {
                    val intent = android.content.Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                        putExtra(
                            android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            android.content.ComponentName(this@MainActivity, DnaWallpaperService::class.java)
                        )
                    }
                    startActivity(intent)
                } catch (e: Exception) {
                    try {
                        startActivity(android.content.Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                    } catch (e2: Exception) {
                        android.widget.Toast.makeText(
                            this,
                            "Система блокирует установку живых обоев (попробуй через Google Обои)",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }


        findViewById<TextView>(R.id.tvTgLink)?.setOnClickListener {
            try {
                // Сначала пробуем открыть напрямую в приложении Telegram
                val tgIntent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("tg://resolve?domain=NW_dev")
                )
                startActivity(tgIntent)
            } catch (e: Exception) {
                // Если Telegram не установлен — открываем веб-ссылку в браузере
                try {
                    val webIntent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://t.me")
                    )
                    startActivity(webIntent)
                } catch (e2: Exception) {
                    android.widget.Toast.makeText(this, "t.me/NW_dev", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        val btnThemePicker = findViewById<TextView>(R.id.btnThemePicker)
        val savedAccent = prefs.getString("ui_accent_hex", "#FFFFFF") ?: "#FFFFFF"
        applyAccentTheme(savedAccent)

        btnThemePicker?.setOnClickListener {
            showThemePickerDialog()
        }

        val btnFontPicker = findViewById<TextView>(R.id.btnFontPicker)
        val applyUiFont: (String) -> Unit = { fontKey ->
            val tf = when (fontKey) {
                "sonko" -> androidx.core.content.res.ResourcesCompat.getFont(this, R.font.sonko_medium)
                "system" -> android.graphics.Typeface.DEFAULT
                else -> androidx.core.content.res.ResourcesCompat.getFont(this, R.font.strejen)
            }
            btnFontPicker?.text = when (fontKey) {
                "sonko" -> "FONT: SONKO"
                "system" -> "FONT: SYS"
                else -> "FONT: STREJEN"
            }
            fun setFontAll(v: android.view.View?) {
                if (v is TextView) v.typeface = tf
                if (v is android.view.ViewGroup) {
                    for (i in 0 until v.childCount) setFontAll(v.getChildAt(i))
                }
            }
            setFontAll(findViewById(android.R.id.content))
        }

        val savedFont = prefs.getString("ui_font", "strejen") ?: "strejen"
        applyUiFont(savedFont)

        btnFontPicker?.setOnClickListener {
            val current = prefs.getString("ui_font", "strejen") ?: "strejen"
            val next = when (current) {
                "strejen" -> "sonko"
                "sonko" -> "system"
                else -> "strejen"
            }
            prefs.edit().putString("ui_font", next).apply()
            applyUiFont(next)
        }

        val hapticViews = listOf<View?>(
            switchDots, switchPixel, switchAscii, switchInvert, switchGradient,
            switchReverse, switchTouch, switchParallax,
            btnRandom, btnReset, btnApply, btnPreset1, btnPreset2, btnPreset3,
            btnColorWhite, btnColorRed, btnColorCyan,
            btnColor2White, btnColor2Red, btnColor2Cyan, btnColor2Purple,
            btnThemePicker, btnFontPicker
        )
        hapticViews.forEach { v ->
            v?.setOnTouchListener { view, event ->
                if (event.action == android.view.MotionEvent.ACTION_DOWN) {
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK)
                }
                false
            }
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        lastPreviewTimeMs = 0L
        isPreviewReady = true
        handler.removeCallbacks(previewRunnable)
        handler.post(previewRunnable)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isPreviewReady = false
        handler.removeCallbacks(previewRunnable)
    }
    private fun showThemePickerDialog() {
        val names = arrayOf(
            "Monochrome (Белый)",
            "Nothing Crimson (Красный)",
            "Neon Purple (Фиолетовый)",
            "Emerald Matrix (Изумрудный)",
            "Anniversary Gold (Золотой)"
        )
        val hexes = arrayOf("#FFFFFF", "#D71921", "#9D4EDD", "#00E676", "#FFD60A")

        android.app.AlertDialog.Builder(this)
            .setTitle("Тема интерфейса")
            .setItems(names) { _, which ->
                val chosenHex = hexes[which]
                getSharedPreferences("nw_draft", MODE_PRIVATE).edit().putString("ui_accent_hex", chosenHex).apply()
                applyAccentTheme(chosenHex)
            }
            .show()
    }

    private fun applyAccentTheme(hex: String) {
        val color = try {
            android.graphics.Color.parseColor(hex)
        } catch (e: Exception) {
            android.graphics.Color.WHITE
        }
        val csl = android.content.res.ColorStateList.valueOf(color)

        listOf<SeekBar?>(
            findViewById(R.id.seekSpeed),
            findViewById(R.id.seekWidth),
            findViewById(R.id.seekTurns),
            findViewById(R.id.seekThickness),
            findViewById(R.id.seekBrightness)
        ).forEach {
            it?.progressTintList = csl
            it?.thumbTintList = csl
        }


        listOf<Switch?>(
            findViewById(R.id.switchGradient),
            findViewById(R.id.switchInvert),
            findViewById(R.id.switchDots),
            findViewById(R.id.switchPixel),
            findViewById(R.id.switchAscii),
            findViewById(R.id.switchReverse),
            findViewById(R.id.switchTouch),
            findViewById(R.id.switchParallax)
        ).forEach {
            it?.thumbTintList = csl
            it?.compoundDrawableTintList = csl
        }


        listOf<TextView?>(
            findViewById(R.id.tvSpeedLabel),
            findViewById(R.id.tvWidthLabel),
            findViewById(R.id.tvTurnsLabel),
            findViewById(R.id.tvThicknessLabel),
            findViewById(R.id.tvBrightnessLabel)
        ).forEach {
            it?.compoundDrawableTintList = csl
        }

        listOf<android.widget.RadioButton?>(

            findViewById(R.id.rbFps30),
            findViewById(R.id.rbFps60),
            findViewById(R.id.rbFps120)
        ).forEach {
            it?.buttonTintList = csl
        }

        findViewById<TextView>(R.id.btnThemePicker)?.setTextColor(color)
        (findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvModeWheel)?.adapter as? ModeWheelAdapter)?.let {
            it.accentColor = color
            it.notifyDataSetChanged()
        }
        findViewById<android.view.View>(R.id.btnApply)?.backgroundTintList = csl
    }

    private fun markSettingsDirty() {
        val btn = findViewById<Button>(R.id.btnApply) ?: return
        if (btn.text != "ПРИМЕНИТЬ ОБОИ" && btn.text != "УСТАНОВИТЬ ОБОИ") {
            btn.text = "ПРИМЕНИТЬ ОБОИ"
        }
    }


}
class ModeWheelAdapter(
    private val modes: List<Pair<String, String>>,
    private val onModeClick: (Int) -> Unit
) : androidx.recyclerview.widget.RecyclerView.Adapter<ModeWheelAdapter.ModeVH>() {

    var selectedPosition = 0
    var accentColor: Int = android.graphics.Color.WHITE

    class ModeVH(view: android.view.View) :
        androidx.recyclerview.widget.RecyclerView.ViewHolder(view) {
        val tv: android.widget.TextView = view.findViewById(R.id.tvModeItem)
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ModeVH {
        val v = android.view.LayoutInflater.from(parent.context)
            .inflate(R.layout.item_mode_wheel, parent, false)
        return ModeVH(v)
    }

    override fun onBindViewHolder(holder: ModeVH, position: Int) {
        val realPos = position % modes.size
        holder.tv.text = modes[realPos].second

        val isSelected = position == selectedPosition
        holder.tv.scaleX = if (isSelected) 1.15f else 0.85f
        holder.tv.scaleY = if (isSelected) 1.15f else 0.85f
        holder.tv.alpha = if (isSelected) 1.0f else 0.45f
        holder.tv.setTextColor(if (isSelected) accentColor else android.graphics.Color.parseColor("#888888"))

        holder.itemView.setOnClickListener {
            onModeClick(position)
        }
    }

    override fun getItemCount(): Int = Int.MAX_VALUE
}
    fun commitDraftToLive(context: android.content.Context) {
        val draft = context.getSharedPreferences("nw_draft", android.content.Context.MODE_PRIVATE)
        val live = context.getSharedPreferences("nw_live", android.content.Context.MODE_PRIVATE)
        val editor = live.edit().clear()
        for ((key, value) in draft.all) {
            when (value) {
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                is Boolean -> editor.putBoolean(key, value)
                is Float -> editor.putFloat(key, value)
                is Long -> editor.putLong(key, value)
            }
        }
        editor.apply()
    }
