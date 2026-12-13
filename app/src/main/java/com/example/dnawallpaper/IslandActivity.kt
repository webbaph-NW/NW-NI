package com.example.dnawallpaper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.Toast
import com.nw.wallpaper.R

class IslandActivity : AppCompatActivity() {

    private lateinit var switchIsland: Switch
    private lateinit var tvStatus: TextView

    private lateinit var tvPosX: TextView
    private lateinit var seekPosX: SeekBar
    private lateinit var tvPosY: TextView
    private lateinit var seekPosY: SeekBar
    private lateinit var tvWidth: TextView
    private lateinit var seekWidth: SeekBar
    private lateinit var tvHeight: TextView
    private lateinit var seekHeight: SeekBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.island_activity)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        initViews()
        applySharedStyle()
        requestNotificationPermissionIfNeeded()
        setupSliders()
        setupControls()
    }

    override fun onResume() {
        super.onResume()
        applySharedStyle()
        updatePermissionUI()
    }

    private fun initViews() {
        switchIsland = findViewById(R.id.switchIsland)
        tvStatus = findViewById(R.id.tvStatusBadge)

        tvPosX = findViewById(R.id.tvPosX)
        seekPosX = findViewById(R.id.seekPosX)
        tvPosY = findViewById(R.id.tvPosY)
        seekPosY = findViewById(R.id.seekPosY)
        tvWidth = findViewById(R.id.tvWidth)
        seekWidth = findViewById(R.id.seekWidth)
        tvHeight = findViewById(R.id.tvHeight)
        seekHeight = findViewById(R.id.seekHeight)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }
    }

    private fun updatePermissionUI() {
        val active = IslandOverlayService.isRunning
        val statusDot = findViewById<android.view.View>(R.id.viewStatusDot)

        switchIsland.setOnCheckedChangeListener(null)
        switchIsland.isChecked = active
        setupIslandSwitchListener()

        if (active) {
            tvStatus.text = "ACTIVE"
            tvStatus.setTextColor(android.graphics.Color.parseColor("#ff2f2f"))
            statusDot.setBackgroundColor(android.graphics.Color.parseColor("#ff2f2f"))
        } else {
            tvStatus.text = "OFFLINE"
            tvStatus.setTextColor(android.graphics.Color.parseColor("#777777"))
            statusDot.setBackgroundColor(android.graphics.Color.parseColor("#777777"))
        }

        val notifGranted = hasNotificationListenerPermission()
        val btnNotif = findViewById<Button>(R.id.btnNotifPermission)
        btnNotif.visibility = if (notifGranted) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun setupIslandSwitchListener() {
        switchIsland.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (!IslandOverlayService.isRunning) {
                    switchIsland.isChecked = false
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            } else {
                IslandPrefs.setEnabled(this, false)
                IslandOverlayService.stopOverlayService()
                updatePermissionUI()
            }
        }
    }


    private fun setupControls() {

        findViewById<TextView>(R.id.navWallpapers)?.setOnClickListener {
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }


        val switchMedia = findViewById<Switch>(R.id.switchMedia)
        switchMedia.isChecked = IslandPrefs.getMediaEnabled(this)
        switchMedia.setOnCheckedChangeListener { _, isChecked ->
            IslandPrefs.setMediaEnabled(this, isChecked)
            notifyOverlayUpdate()
        }

        val switchNotifications = findViewById<Switch>(R.id.switchNotifications)
        switchNotifications.isChecked = IslandPrefs.isNotifEnabled(this)
        switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            IslandPrefs.setNotifEnabled(this, isChecked)
            if (!isChecked) {
                IslandNotificationListener.lastPendingIntent = null
                IslandNotificationListener.lastPackageName = null
            }
        }

        val switchBattery = findViewById<Switch>(R.id.switchBattery)
        switchBattery.isChecked = IslandPrefs.isBatteryEnabled(this)
        switchBattery.setOnCheckedChangeListener { _, isChecked ->
            IslandPrefs.setBatteryEnabled(this, isChecked)
            notifyOverlayUpdate()
        }


        val previewIsland = findViewById<IslandView>(R.id.previewIslandView)
        previewIsland.isPreviewMode = true
        previewIsland.updateBaseSize(150, 42)
        previewIsland.setAccent(IslandPrefs.getCustomAccentHex(this))

        val tvPreviewHint = findViewById<TextView>(R.id.tvPreviewHint)
        tvPreviewHint?.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = 999f
            setColor(android.graphics.Color.parseColor("#121215"))
            setStroke(2, android.graphics.Color.parseColor("#2E2E34"))
        }
        tvPreviewHint?.setPadding(28, 10, 28, 10)
        previewIsland.onPreviewStageChanged = { label ->
            tvPreviewHint?.text = label
        }
        previewIsland.onBodyClick = {
            previewIsland.cyclePreviewDemo()
        }


        val switchStroke = findViewById<Switch>(R.id.switchStroke)
        switchStroke.isChecked = IslandPrefs.isStrokeEnabled(this)
        switchStroke.setOnCheckedChangeListener { _, isChecked ->
            IslandPrefs.setStrokeEnabled(this, isChecked)
            previewIsland.invalidate()
            notifyOverlayUpdate()
        }

        val switchLiquidGlass = findViewById<Switch>(R.id.switchLiquidGlass)
        switchLiquidGlass.isChecked = IslandPrefs.isLiquidGlassEnabled(this)
        switchLiquidGlass.setOnCheckedChangeListener { _, isChecked ->
            IslandPrefs.setLiquidGlassEnabled(this, isChecked)
            previewIsland.invalidate()
            notifyOverlayUpdate()
        }

        val switchVolumeHud = findViewById<Switch>(R.id.switchVolumeHud)
        switchVolumeHud.isChecked = IslandPrefs.isVolumeHudEnabled(this)
        switchVolumeHud.setOnCheckedChangeListener { _, isChecked ->
            IslandPrefs.setVolumeHudEnabled(this, isChecked)
        }

        // Настройка выбора акцентного цвета
        findViewById<View>(R.id.btnAccentColor)?.setOnClickListener {
            val currentHex = IslandPrefs.getCustomAccentHex(this)
            val input = android.widget.EditText(this).apply {
                setText(currentHex)
                hint = "#FF2A2A"
                setPadding(50, 30, 50, 30)
            }
            android.app.AlertDialog.Builder(this)
                .setTitle("Кастомный цвет (HEX)")
                .setMessage("Введите код цвета (например, #FF2A2A для красного или #9D4EDD для фиолетового)")
                .setView(input)
                .setPositiveButton("Применить") { _, _ ->
                    var hex = input.text.toString().trim()
                    if (!hex.startsWith("#")) hex = "#$hex"

                    if (hex.length == 7 || hex.length == 9) {
                        IslandPrefs.setCustomAccentHex(this, hex)

                        // Обновляем превью (с принудительным запросом)
                        previewIsland.setAccent(hex)
                        previewIsland.requestLayout()
                        previewIsland.invalidate()

                        // Обновляем живой островок
                        IslandOverlayService.updateAccentColor() // <-- Используй этот метод!
                    } else {
                        Toast.makeText(this, "Неверный формат HEX", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Отмена", null)
                .show()
        }




        findViewById<Button>(R.id.btnNotifPermission).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }


        findViewById<Button>(R.id.btnAutoCutout).setOnClickListener {
            autoFitToCameraCutout()
        }

        findViewById<android.view.View>(R.id.btnResetCalibration).setOnClickListener {
            IslandPrefs.resetCalibration(this)
            seekPosX.progress = 150
            tvPosX.text = "Смещение X: 0 dp"
            seekPosY.progress = 12
            tvPosY.text = "Отступ сверху Y: 12 dp"
            seekWidth.progress = 70
            tvWidth.text = "Ширина: 110 dp"
            seekHeight.progress = 16
            tvHeight.text = "Высота: 32 dp"
            notifyOverlayUpdate()
        }

        setupBottomTabs()
    }

    private fun setupSliders() {
        val savedX = IslandPrefs.getPosX(this)
        seekPosX.progress = savedX + 150
        tvPosX.text = "Смещение X: $savedX dp"

        val savedY = IslandPrefs.getPosY(this)
        seekPosY.progress = savedY
        tvPosY.text = "Отступ сверху Y: $savedY dp"

        val savedW = IslandPrefs.getWidth(this)
        seekWidth.progress = (savedW - 40).coerceIn(0, 220)
        tvWidth.text = "Ширина: $savedW dp"

        val savedH = IslandPrefs.getHeight(this)
        seekHeight.progress = (savedH - 16).coerceIn(0, 64)
        tvHeight.text = "Высота: $savedH dp"

        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                when (seekBar?.id) {
                    R.id.seekPosX -> {
                        val x = progress - 150
                        tvPosX.text = "Смещение X: $x dp"
                        IslandPrefs.setPosX(this@IslandActivity, x)
                    }
                    R.id.seekPosY -> {
                        tvPosY.text = "Отступ сверху Y: $progress dp"
                        IslandPrefs.setPosY(this@IslandActivity, progress)
                    }
                    R.id.seekWidth -> {
                        val w = progress + 40
                        tvWidth.text = "Ширина: $w dp"
                        IslandPrefs.setWidth(this@IslandActivity, w)
                    }
                    R.id.seekHeight -> {
                        val h = progress + 16
                        tvHeight.text = "Высота: $h dp"
                        IslandPrefs.setHeight(this@IslandActivity, h)
                    }
                }
                notifyOverlayUpdate()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }

        seekPosX.setOnSeekBarChangeListener(listener)
        seekPosY.setOnSeekBarChangeListener(listener)
        seekWidth.setOnSeekBarChangeListener(listener)
        seekHeight.setOnSeekBarChangeListener(listener)
    }

    private fun startIslandService() {
        val intent = Intent(this, IslandOverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun notifyOverlayUpdate() {
        IslandOverlayService.refreshOverlay()
    }

    private fun autoFitToCameraCutout() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            Toast.makeText(this, "Автоподгонка доступна с Android 9+", Toast.LENGTH_SHORT).show()
            return
        }

        val cutout = window.decorView.rootWindowInsets?.displayCutout
        val rect = cutout?.boundingRects?.firstOrNull()

        if (rect == null || rect.isEmpty) {
            Toast.makeText(this, "Вырез камеры не обнаружен системой", Toast.LENGTH_SHORT).show()
            return
        }

        val density = resources.displayMetrics.density
        // Берем реальную ширину самого decorView, в координатах которого пришел rect
        val viewWidthPx = window.decorView.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels

        // 1. Вычисляем смещение X. Если отклонение меньше 35 dp — камера стоит по центру (X = 0)
        val rawOffsetX = ((rect.exactCenterX() - viewWidthPx / 2f) / density).toInt()
        val offsetX = if (kotlin.math.abs(rawOffsetX) < 35) 0 else rawOffsetX

        // 2. Ширина выреза в dp (обычно 24–36 dp)
        val cutoutWidthDp = (rect.width() / density).toInt().coerceIn(22, 50)
        val rawRectHeightDp = (rect.height() / density).toInt()

        // Реальная высота глазка обычно равна его ширине, а отступ сверху берется от нижнего края выреза
        val cameraDiameterDp = cutoutWidthDp.coerceAtMost(rawRectHeightDp)
        val targetH = (cameraDiameterDp + 6).coerceIn(28, 42)
        val bottomY = (rect.bottom / density).toInt()
        val topY = (bottomY - targetH - 2).coerceIn(6, 24)

        // Ширина капсулы: ширина камеры + запас по бокам под индикатор
        val targetW = (cutoutWidthDp + 76).coerceIn(104, 160)

        // Сохраняем в память
        IslandPrefs.setPosX(this, offsetX)
        IslandPrefs.setPosY(this, topY)
        IslandPrefs.setWidth(this, targetW)
        IslandPrefs.setHeight(this, targetH)

        // Обновляем ползунки и подписи
        seekPosX.progress = (offsetX + 150).coerceIn(0, 300)
        tvPosX.text = "Смещение X: $offsetX dp"

        seekPosY.progress = topY.coerceIn(0, 120)
        tvPosY.text = "Отступ сверху Y: $topY dp"

        seekWidth.progress = (targetW - 40).coerceIn(0, 220)
        tvWidth.text = "Ширина: $targetW dp"

        seekHeight.progress = (targetH - 16).coerceIn(0, 64)
        tvHeight.text = "Высота: $targetH dp"

        notifyOverlayUpdate()
        Toast.makeText(this, "Калибровка: X=$offsetX, Y=$topY (${targetW}x${targetH} dp)", Toast.LENGTH_SHORT).show()
    }
    private fun hasNotificationListenerPermission(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        )
        return !enabledListeners.isNullOrEmpty() && enabledListeners.contains(packageName)
    }
    private fun setupBottomTabs() {
        val tabHome = findViewById<TextView>(R.id.tabHome)
        val tabAppearance = findViewById<TextView>(R.id.tabAppearance)
        val tabSystem = findViewById<TextView>(R.id.tabSystem)

        val sectionFeatures = findViewById<View>(R.id.sectionFeatures)
        val sectionAppearance = findViewById<View>(R.id.sectionAppearance)

        // По умолчанию открыта "Главная" (показываем функции, скрываем ползунки)
        sectionFeatures.visibility = View.VISIBLE
        sectionAppearance.visibility = View.GONE

        tabHome.setOnClickListener {
            sectionFeatures.visibility = View.VISIBLE
            sectionAppearance.visibility = View.GONE
            tabHome.setTextColor(android.graphics.Color.parseColor("#ff2f2f"))
            tabAppearance.setTextColor(android.graphics.Color.parseColor("#777777"))
            tabSystem.setTextColor(android.graphics.Color.parseColor("#777777"))
        }

        tabAppearance.setOnClickListener {
            sectionFeatures.visibility = View.GONE
            sectionAppearance.visibility = View.VISIBLE
            tabHome.setTextColor(android.graphics.Color.parseColor("#777777"))
            tabAppearance.setTextColor(android.graphics.Color.parseColor("#ff2f2f"))
            tabSystem.setTextColor(android.graphics.Color.parseColor("#777777"))
        }

        tabSystem.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    private fun applySharedStyle() {
        val draftPrefs = getSharedPreferences("nw_draft", MODE_PRIVATE)
        val fontKey = draftPrefs.getString("ui_font", "strejen") ?: "strejen"
        val tf = when (fontKey) {
            "sonko" -> androidx.core.content.res.ResourcesCompat.getFont(this, R.font.sonko_medium)
            "system" -> android.graphics.Typeface.DEFAULT
            else -> androidx.core.content.res.ResourcesCompat.getFont(this, R.font.strejen)
        }
        fun setFontAll(v: View?) {
            if (v is TextView) v.typeface = tf
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) setFontAll(v.getChildAt(i))
            }
        }
        setFontAll(findViewById(android.R.id.content))

        findViewById<TextView>(R.id.btnFontPicker)?.text = when (fontKey) {
            "sonko" -> "FONT: SONKO"
            "system" -> "FONT: SYS"
            else -> "FONT: STREJEN"
        }


        val accentHex = draftPrefs.getString("ui_accent_hex", "#FFFFFF") ?: "#FFFFFF"
        val accentColor = try {
            android.graphics.Color.parseColor(accentHex)
        } catch (_: Exception) {
            android.graphics.Color.WHITE
        }
        val csl = android.content.res.ColorStateList.valueOf(accentColor)

        listOf(seekPosX, seekPosY, seekWidth, seekHeight).forEach {
            it.progressTintList = csl
            it.thumbTintList = csl
        }
        listOf<Switch?>(
            switchIsland,
            findViewById(R.id.switchMedia),
            findViewById(R.id.switchNotifications),
            findViewById(R.id.switchBattery),
            findViewById(R.id.switchStroke)
        ).forEach {
            it?.thumbTintList = csl
        }
        findViewById<View>(R.id.btnAutoCutout)?.backgroundTintList = csl

        findViewById<TextView>(R.id.btnFontPicker)?.setOnClickListener {
            val draft = getSharedPreferences("nw_draft", MODE_PRIVATE)
            val cur = draft.getString("ui_font", "strejen") ?: "strejen"
            val next = when (cur) {
                "strejen" -> "sonko"
                "sonko" -> "system"
                else -> "strejen"
            }
            draft.edit().putString("ui_font", next).apply()
            applySharedStyle()
        }

        findViewById<View>(R.id.tvTgLink)?.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://t.me")))
            } catch (_: Exception) {}
        }

        findViewById<TextView>(R.id.btnThemePicker)?.setOnClickListener {
            val themes = listOf(
                "Monochrome (Белый)" to "#FFFFFF",
                "Nothing Crimson (Красный)" to "#D71921",
                "Neon Purple (Фиолетовый)" to "#B388FF",
                "Emerald Matrix (Изумрудный)" to "#00E676",
                "Anniversary Gold (Золотой)" to "#FFD740"
            )
            val labels = themes.map { it.first }.toTypedArray()
            android.app.AlertDialog.Builder(this)
                .setTitle("Тема интерфейса")
                .setItems(labels) { _, which ->
                    val hex = themes[which].second
                    getSharedPreferences("nw_draft", MODE_PRIVATE)
                        .edit()
                        .putString("ui_accent_hex", hex)
                        .apply()
                    applySharedStyle()
                }
                .show()
        }
    }
}