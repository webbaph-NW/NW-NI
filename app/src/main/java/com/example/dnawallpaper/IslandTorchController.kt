package com.example.dnawallpaper

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper

object IslandTorchController {
    private var torchCameraId: String? = null
    private var maxStrengthLevel = 1
    private var isCallbackRegistered = false

    var isTorchOn = false
        private set
    var brightnessPercent = 100
        private set
    var onTorchStateChanged: ((Boolean) -> Unit)? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId && isTorchOn != enabled) {
                isTorchOn = enabled
                if (enabled && brightnessPercent == 0) brightnessPercent = 100
                onTorchStateChanged?.invoke(enabled)
            }
        }
    }

    fun init(context: Context) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        if (torchCameraId == null) {
            try {
                for (id in cm.cameraIdList) {
                    val chars = cm.getCameraCharacteristics(id)
                    val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    val facing = chars.get(CameraCharacteristics.LENS_FACING)
                    if (hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK) {
                        torchCameraId = id
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            maxStrengthLevel = (chars.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1).coerceAtLeast(1)
                        }
                        break
                    }
                }
            } catch (_: Exception) {}
        }

        if (!isCallbackRegistered && torchCameraId != null) {
            try {
                cm.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
                isCallbackRegistered = true
            } catch (_: Exception) {}
        }
    }

    fun setTorchBrightness(context: Context, percent: Int) {
        init(context)
        val id = torchCameraId ?: return
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val clamped = percent.coerceIn(0, 100)
        brightnessPercent = if (clamped == 0) 0 else clamped
        try {
            if (clamped == 0) {
                cm.setTorchMode(id, false)
                isTorchOn = false
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && maxStrengthLevel > 1) {
                    val level = ((clamped / 100f) * maxStrengthLevel).toInt().coerceIn(1, maxStrengthLevel)
                    cm.turnOnTorchWithStrengthLevel(id, level)
                } else {
                    cm.setTorchMode(id, true)
                }
                isTorchOn = true
            }
        } catch (_: Exception) {}
    }

    fun toggle(context: Context) {
        if (isTorchOn) setTorchBrightness(context, 0)
        else setTorchBrightness(context, if (brightnessPercent > 10) brightnessPercent else 80)
    }
}
