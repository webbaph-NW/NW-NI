package com.example.dnawallpaper

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

object IslandMediaController {
    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var listenerComponent: ComponentName? = null
    private var onStateChanged: ((MediaInfo?) -> Unit)? = null
    private var isStarted = false

    data class MediaInfo(
        val title: String,
        val artist: String,
        val isPlaying: Boolean,
        val albumArt: Bitmap?,
        val packageName: String,
        val durationMs: Long = 0L,
        val positionMs: Long = 0L,
        val updateTimeMs: Long = SystemClock.elapsedRealtime()
    ) {
        fun getCurrentPosition(): Long {
            if (!isPlaying || durationMs <= 0L) return positionMs.coerceAtLeast(0L)
            val elapsed = SystemClock.elapsedRealtime() - updateTimeMs
            return (positionMs + elapsed).coerceIn(0L, durationMs)
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateActiveController(controllers)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = emitCurrentState()
        override fun onMetadataChanged(metadata: MediaMetadata?) = emitCurrentState()
    }

    fun start(context: Context, callback: (MediaInfo?) -> Unit) {
        if (isStarted) return
        isStarted = true
        onStateChanged = callback
        try {
            listenerComponent = ComponentName(context, IslandNotificationListener::class.java)
            sessionManager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            sessionManager?.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, Handler(Looper.getMainLooper()))
            updateActiveController(sessionManager?.getActiveSessions(listenerComponent))
        } catch (_: Exception) {}
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        try {
            activeController?.unregisterCallback(controllerCallback)
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {}
        activeController = null
        sessionManager = null
        onStateChanged = null
    }

    private fun updateActiveController(controllers: List<MediaController>?) {
        activeController?.unregisterCallback(controllerCallback)
        activeController = controllers?.firstOrNull {
            val s = it.playbackState?.state
            s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
        } ?: controllers?.firstOrNull {
            val s = it.playbackState?.state
            s != null && s != PlaybackState.STATE_NONE && s != PlaybackState.STATE_STOPPED
        } ?: controllers?.firstOrNull()
        activeController?.registerCallback(controllerCallback)
        emitCurrentState()
    }

    private fun emitCurrentState() {
        val ctrl = activeController
        val meta = ctrl?.metadata
        val pb = ctrl?.playbackState
        val state = pb?.state ?: PlaybackState.STATE_NONE

        if (ctrl == null || (meta == null && state == PlaybackState.STATE_NONE)) {
            onStateChanged?.invoke(null)
            return
        }

        val rawTitle = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val playing = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING

        if (rawTitle.isNullOrBlank() && !playing) {
            onStateChanged?.invoke(null)
            return
        }

        val title = rawTitle?.takeIf { it.isNotBlank() } ?: "Audio Track"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val pos = pb?.position?.coerceAtLeast(0L) ?: 0L

        onStateChanged?.invoke(
            MediaInfo(title, artist, playing, art, ctrl.packageName, duration, pos, SystemClock.elapsedRealtime())
        )
    }


    fun togglePlayPause() {
        val pb = activeController?.playbackState
        if (pb?.state == PlaybackState.STATE_PLAYING) activeController?.transportControls?.pause()
        else activeController?.transportControls?.play()
    }

    fun next() = activeController?.transportControls?.skipToNext()
    fun previous() = activeController?.transportControls?.skipToPrevious()

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs)
    }





}