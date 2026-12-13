package com.example.dnawallpaper

import android.content.Context
import android.content.SharedPreferences

object IslandPrefs {
    private const val PREFS_NAME = "nw_island_prefs"

    private const val KEY_ENABLED = "island_enabled"
    private const val KEY_POS_X = "pos_x"
    private const val KEY_POS_Y = "pos_y"
    private const val KEY_WIDTH = "width_dp"
    private const val KEY_HEIGHT = "height_dp"
    private const val KEY_HAPTICS = "haptics_enabled"

    private const val KEY_MEDIA_ENABLED = "media_enabled"


    private fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun resetCalibration(context: Context) {
        prefs(context).edit()
            .putInt(KEY_POS_X, 0)
            .putInt(KEY_POS_Y, 12)
            .putInt(KEY_WIDTH, 110)
            .putInt(KEY_HEIGHT, 32)
            .apply()
    }

    fun getEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)
    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun getPosX(context: Context): Int = prefs(context).getInt(KEY_POS_X, 0)
    fun setPosX(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_POS_X, value).apply()
    }

    fun getPosY(context: Context): Int = prefs(context).getInt(KEY_POS_Y, 12)
    fun setPosY(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_POS_Y, value).apply()
    }

    fun getWidth(context: Context): Int = prefs(context).getInt(KEY_WIDTH, 110)
    fun setWidth(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_WIDTH, value).apply()
    }

    fun getHeight(context: Context): Int = prefs(context).getInt(KEY_HEIGHT, 32)
    fun setHeight(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_HEIGHT, value).apply()
    }

    fun getHaptics(context: Context): Boolean = prefs(context).getBoolean(KEY_HAPTICS, true)
    fun setHaptics(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_HAPTICS, value).apply()
    }

    fun getMediaEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_MEDIA_ENABLED, false)
    fun setMediaEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_MEDIA_ENABLED, value).apply()
    }
    private const val KEY_DOT_BLUE = "dot_blue"

    fun isDotBlue(context: Context): Boolean = prefs(context).getBoolean(KEY_DOT_BLUE, false)
    fun setDotBlue(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_DOT_BLUE, value).apply()
    }
    private const val KEY_STROKE_ENABLED = "stroke_enabled"
    private const val KEY_NOTIF_ENABLED = "notif_enabled"
    private const val KEY_BATTERY_ENABLED = "battery_enabled"


    fun isStrokeEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_STROKE_ENABLED, true)
    fun setStrokeEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_STROKE_ENABLED, value).apply()
    }
    fun isNotifEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_NOTIF_ENABLED, true)
    fun setNotifEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIF_ENABLED, value).apply()
    }

    fun isBatteryEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_BATTERY_ENABLED, true)
    fun setBatteryEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_BATTERY_ENABLED, value).apply()
    }

    fun isLiquidGlassEnabled(context: Context): Boolean =
        prefs(context).getBoolean("liquid_glass_enabled", false)

    fun setLiquidGlassEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("liquid_glass_enabled", enabled).apply()
    }

    fun isVolumeHudEnabled(context: Context): Boolean =
        prefs(context).getBoolean("volume_hud_enabled", true)

    fun setVolumeHudEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("volume_hud_enabled", enabled).apply()
    }

    // Заменяем старые методы на новые
    private const val KEY_ACCENT_HEX = "accent_hex_custom"

    fun getCustomAccentHex(context: Context): String =
        prefs(context).getString(KEY_ACCENT_HEX, "#FF2A2A") ?: "#FF2A2A"

    fun setCustomAccentHex(context: Context, hex: String) {
        prefs(context).edit().putString(KEY_ACCENT_HEX, hex).apply()
    }
}
