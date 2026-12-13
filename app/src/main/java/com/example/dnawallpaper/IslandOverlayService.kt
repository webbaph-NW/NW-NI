package com.example.dnawallpaper

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class IslandOverlayService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var islandView: IslandView? = null
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var mediaController: IslandMediaController? = null

    companion object {

        fun dispatchCall(callerName: String, pendingIntent: android.app.PendingIntent?) {
            val localView = instance?.islandView ?: return
            localView.post {
                if (localView.parent != null) {
                    localView.showIncomingCall(callerName, pendingIntent)
                }
            }
        }
        const val ACTION_UPDATE_LAYOUT = "com.nw.island.ACTION_UPDATE_LAYOUT"
        const val ACTION_SHOW_NOTIFICATION = "com.nw.island.ACTION_SHOW_NOTIFICATION"
        const val ACTION_STOP_SERVICE = "com.nw.island.ACTION_STOP_SERVICE"
        var isRunning = false
            private set
        var instance: IslandOverlayService? = null
            private set

        fun dispatchNotification(pkg: String?, title: String, text: String) {
            val localView = instance?.islandView ?: return
            localView.post {
                // Проверяем еще раз, что view не уничтожен
                if (localView.parent != null) {
                    localView.showNotification(pkg, title, text)
                }
            }
        }

        fun stopOverlayService() {
            instance?.let { service ->
                isRunning = false
                IslandPrefs.setEnabled(service, false)
                service.mediaController?.stop()
                service.mediaController = null
                service.removeOverlay()

                // Отвязываем instance ДО того, как убьем сервис
                instance = null

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    try {
                        service.disableSelf()
                    } catch (_: Exception) {}
                }
            }

            fun dispatchCall(callerName: String, pendingIntent: android.app.PendingIntent?) {
                val localView = instance?.islandView ?: return
                localView.post {
                    if (localView.parent != null) {
                        localView.showIncomingCall(callerName, pendingIntent)

                    }
                }
            }
        }

        fun refreshOverlay() {
            val localView = instance?.islandView ?: return
            localView.post {
                if (localView.parent != null && instance != null) {
                    instance?.updateOverlayPositionAndSize()
                }
            }
        }

        fun updateAccentColor() {
            instance?.islandView?.post {
                // Просто заставляем View перерисоваться.
                // Он сам подтянет новый HEX из IslandPrefs через getAccentColor()
                instance?.islandView?.invalidate()
            }
        }

    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val rawCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                val isCharging = rawCharging && IslandPrefs.isBatteryEnabled(this@IslandOverlayService)

                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0

                islandView?.updateBatteryState(isCharging, pct)
            }
        }
    }

    private var lastVpnActive = false
    private var lastWifiConnected = false
    private var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null

    private val statusEventsReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
            when (intent?.action) {
                android.media.AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val mode = intent.getIntExtra(android.media.AudioManager.EXTRA_RINGER_MODE, -1)
                    if (mode == android.media.AudioManager.RINGER_MODE_VIBRATE) {
                        islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.baseline_vibration_24)
                    }
                }
                android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(android.bluetooth.BluetoothAdapter.EXTRA_STATE, -1)
                    if (state == android.bluetooth.BluetoothAdapter.STATE_ON) {
                        islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.round_bluetooth_connected_24)
                    } else if (state == android.bluetooth.BluetoothAdapter.STATE_OFF) {
                        islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.baseline_bluetooth_disabled_24)
                    }
                }
                android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.round_bluetooth_connected_24)
                }
                android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.baseline_bluetooth_disabled_24)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        instance = this
        IslandPrefs.setEnabled(this, true)
        setupOverlay()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        serviceInfo = serviceInfo?.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }


        if (IslandPrefs.getMediaEnabled(this)) {
            IslandMediaController.start(this) { info ->
                islandView?.setMediaInfo(info)
            }
        }

        IslandTorchController.init(this)
        IslandTorchController.onTorchStateChanged = {
            islandView?.post {
                islandView?.refreshTorchState()
            }
        }
        val statusFilter = android.content.IntentFilter().apply {
            addAction(android.media.AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(statusEventsReceiver, statusFilter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(statusEventsReceiver, statusFilter)
        }

        val cm = getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val netReq = android.net.NetworkRequest.Builder()
            .addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(android.net.NetworkCapabilities.TRANSPORT_VPN)
            .removeCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()

        val cb = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                val caps = cm?.getNetworkCapabilities(network) ?: return
                if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) {
                    lastVpnActive = true
                    islandView?.post {
                        islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.baseline_vpn_key_24)
                    }
                } else if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) {
                    lastWifiConnected = true
                    islandView?.post {
                        islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.round_wifi_24)
                    }
                }
            }

            override fun onLost(network: android.net.Network) {
                val allNets = cm?.allNetworks ?: emptyArray()
                val stillHasVpn = allNets.any { net ->
                    cm?.getNetworkCapabilities(net)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
                }
                val stillHasWifi = allNets.any { net ->
                    cm?.getNetworkCapabilities(net)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
                }

                if (lastVpnActive && !stillHasVpn) {
                    lastVpnActive = false
                    islandView?.post {
                        islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.round_vpn_key_off_24)
                    }
                } else if (lastWifiConnected && !stillHasWifi) {
                    lastWifiConnected = false
                    islandView?.post {
                        islandView?.showTransientStatus(com.nw.wallpaper.R.drawable.round_wifi_off_24)
                    }
                }
            }
        }


        networkCallback = cb
        try {
            cm?.registerNetworkCallback(netReq, cb)
        } catch (_: Exception) {}
    }

    private val volHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var heldVolumeDir = 0
    private val volumeRepeatRunnable = object : Runnable {
        override fun run() {
            if (heldVolumeDir != 0) {
                stepVolume(heldVolumeDir)
                volHandler.postDelayed(this, 90L)
            }
        }
    }

    private fun stepVolume(dir: Int) {
        val am = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager ?: return
        val stream = android.media.AudioManager.STREAM_MUSIC
        am.adjustStreamVolume(stream, dir, 0)
        val cur = am.getStreamVolume(stream)
        val max = am.getStreamMaxVolume(stream).coerceAtLeast(1)
        val pct = (cur * 100) / max
        islandView?.showVolumeHud(pct)
    }

    override fun onKeyEvent(event: android.view.KeyEvent): Boolean {
        if (!IslandPrefs.isVolumeHudEnabled(this)) return super.onKeyEvent(event)
        val code = event.keyCode
        if (code == android.view.KeyEvent.KEYCODE_VOLUME_UP || code == android.view.KeyEvent.KEYCODE_VOLUME_DOWN) {
            val dir = if (code == android.view.KeyEvent.KEYCODE_VOLUME_UP) {
                android.media.AudioManager.ADJUST_RAISE
            } else {
                android.media.AudioManager.ADJUST_LOWER
            }
            if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) {
                    heldVolumeDir = dir
                    stepVolume(dir)
                    volHandler.removeCallbacks(volumeRepeatRunnable)
                    volHandler.postDelayed(volumeRepeatRunnable, 350L)
                }
            } else if (event.action == android.view.KeyEvent.ACTION_UP) {
                heldVolumeDir = 0
                volHandler.removeCallbacks(volumeRepeatRunnable)
            }
            return true
        }
        return super.onKeyEvent(event)
    }


    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        removeOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE_LAYOUT -> {
                updateOverlayPositionAndSize()
                if (IslandPrefs.getMediaEnabled(this)) {
                    IslandMediaController.start(this) { info ->
                        islandView?.setMediaInfo(info)
                    }
                } else {
                    IslandMediaController.stop()
                    islandView?.setMediaInfo(null)
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun setupOverlay() {
        if (islandView != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        islandView = IslandView(this).apply {
            updateBaseSize(
                IslandPrefs.getWidth(this@IslandOverlayService),
                IslandPrefs.getHeight(this@IslandOverlayService)
            )
            onMediaPrevClick = {
                triggerHaptic()
                IslandMediaController.previous()
            }
            onMediaPlayPauseClick = {
                triggerHaptic()
                IslandMediaController.togglePlayPause()
            }
            onMediaNextClick = {
                triggerHaptic()
                IslandMediaController.next()
            }
            onBodyClick = {
                triggerHaptic()

                // 1. Проверяем, есть ли входящий звонок
                if (islandView?.callPendingIntent != null) {
                    try {
                        islandView?.callPendingIntent?.send()
                    } catch (_: Exception) {}

                    // Очищаем состояние звонка, чтобы островок свернулся
                    islandView?.clearCallState()
                } else {
                    // 2. Если звонка нет — стандартная логика для уведомлений
                    if (isExpanded && (IslandNotificationListener.lastPendingIntent != null || IslandNotificationListener.lastPackageName != null)) {
                        var opened = false
                        try {
                            IslandNotificationListener.lastPendingIntent?.let {
                                it.send()
                                opened = true
                            }
                        } catch (_: Exception) {}

                        if (!opened) {
                            IslandNotificationListener.lastPackageName?.let { pkg ->
                                packageManager.getLaunchIntentForPackage(pkg)?.let { launchIntent ->
                                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    startActivity(launchIntent)
                                }
                            }
                        }
                        IslandNotificationListener.lastPendingIntent = null
                        IslandNotificationListener.lastPackageName = null
                    }
                    toggle()
                }
            }

        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dpToPx(IslandPrefs.getPosX(this@IslandOverlayService))
            y = dpToPx(IslandPrefs.getPosY(this@IslandOverlayService))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        windowManager.addView(islandView, layoutParams)
    }

    private fun updateOverlayPositionAndSize() {
        val view = islandView ?: return

        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val rawCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        val isChargingNow = rawCharging && IslandPrefs.isBatteryEnabled(this)
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        view.updateBatteryState(isChargingNow, pct)

        if (IslandPrefs.getMediaEnabled(this)) {
            IslandMediaController.start(this) { info ->
                view.setMediaInfo(info)
            }
        } else {
            IslandMediaController.stop()
            view.setMediaInfo(null)
        }
        view.updateBaseSize(
            IslandPrefs.getWidth(this),
            IslandPrefs.getHeight(this)
        )
        layoutParams.x = dpToPx(IslandPrefs.getPosX(this))
        layoutParams.y = dpToPx(IslandPrefs.getPosY(this))
        windowManager.updateViewLayout(view, layoutParams)
    }


    private fun triggerHaptic() {
        if (!IslandPrefs.getHaptics(this)) return

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(15, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(15)
        }
    }

    private fun removeOverlay() {
        islandView?.let {
            windowManager.removeView(it)
            islandView = null
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        mediaController?.stop()
        mediaController = null
        instance = null
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {}
        IslandTorchController.onTorchStateChanged = null
        super.onDestroy()
        isRunning = false
        removeOverlay()

        try { unregisterReceiver(statusEventsReceiver) } catch (_: Exception) {}
        try {
            val cm = getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            networkCallback?.let { cm?.unregisterNetworkCallback(it) }
        } catch (_: Exception) {}

    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val isLandscape = newConfig.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        islandView?.visibility = if (isLandscape) android.view.View.GONE else android.view.View.VISIBLE
        if (!isLandscape && islandView != null && ::windowManager.isInitialized && ::layoutParams.isInitialized) {
            try {
                windowManager.updateViewLayout(islandView, layoutParams)
            } catch (_: Exception) {}
        }
    }
}
