package com.example.dnawallpaper

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.nw.wallpaper.R

object NwSyncBridge {

    const val ACTION_THEME_SYNCED = "com.example.dnawallpaper.ACTION_THEME_SYNCED"

    fun syncAccentFromWallpapers(context: Context): Int {
        val draftPrefs = context.getSharedPreferences("nw_draft", Context.MODE_PRIVATE)
        val hex = draftPrefs.getString("ui_accent_hex", "#FFFFFF") ?: "#FFFFFF"

        val color = try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.WHITE
        }

        context.getSharedPreferences("nw_island_prefs", Context.MODE_PRIVATE)
            .edit()
            .putInt("accent_color", color)
            .putString("accent_hex", hex)
            .commit()

        val intent = Intent(ACTION_THEME_SYNCED).apply {
            setPackage(context.packageName)
            putExtra("synced_accent_color", color)
            putExtra("synced_accent_hex", hex)
        }
        context.sendBroadcast(intent)

        return color
    }

    fun getSyncedTypeface(context: Context): Typeface? {
        val draftPrefs = context.getSharedPreferences("nw_draft", Context.MODE_PRIVATE)
        val fontMode = draftPrefs.getString("ui_font", "strejen") ?: "strejen"

        return try {
            when (fontMode) {
                "strejen" -> ResourcesCompat.getFont(context, R.font.strejen)
                "sonko" -> ResourcesCompat.getFont(context, R.font.sonko_medium)
                "system" -> Typeface.DEFAULT
                else -> ResourcesCompat.getFont(context, R.font.strejen)
            } ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            try {
                when (fontMode) {
                    "strejen" -> Typeface.createFromAsset(context.assets, "fonts/strejen.ttf")
                    "sonko" -> Typeface.createFromAsset(context.assets, "fonts/sonko.ttf")
                    else -> Typeface.DEFAULT
                }
            } catch (_: Exception) {
                Typeface.DEFAULT_BOLD
            }
        }
    }
}
