package com.example.dnawallpaper

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.nw.wallpaper.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

class IslandView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#262626")
        style = Paint.Style.STROKE
        strokeWidth = dpToPx(1f)
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2A2A")
        style = Paint.Style.FILL
    }

    private val eqPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2A2A")
        style = Paint.Style.FILL
    }

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dpToPx(13f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val subTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#AAAAAA")
        textSize = dpToPx(11f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }

    private val controlBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dpToPx(16f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val controlBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A1A1A")
        style = Paint.Style.FILL
    }

    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val clipPath = Path()
    private val rect = RectF()

    private val btnPrevRect = RectF()
    private val btnPlayPauseRect = RectF()
    private val waveActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2A2A")
        style = Paint.Style.STROKE
        strokeWidth = dpToPx(2.8f)
        strokeCap = Paint.Cap.ROUND
    }

    private val waveTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#333333")
        style = Paint.Style.STROKE
        strokeWidth = dpToPx(2.5f)
        strokeCap = Paint.Cap.ROUND
    }

    private val timeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#888888")
        textSize = dpToPx(9.5f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    private val wavePath = Path()
    private val glassFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val glassSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val glassRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpToPx(1.25f)
    }

    private val glassInnerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpToPx(0.8f)
        color = Color.argb(38, 255, 255, 255)
    }

    private var currentMediaInfo: IslandMediaController.MediaInfo? = null
    private var isVolumeHudActive = false
    private var volumePercent = 0
    private var isTorchPanelOpen = false
    var isPreviewMode = false
    private var transientIconRes: Int? = null
    private val transientHideRunnable = Runnable {
        transientIconRes = null
        if (!isExpanded) {
            animateToSize(getTargetCollapsedWidth(), collapsedHeight)
        } else {
            invalidate()
        }
    }

    fun showTransientStatus(iconRes: Int, durationMs: Long = 2500L) {
        transientIconRes = iconRes
        uiHandler.removeCallbacks(transientHideRunnable)
        uiHandler.postDelayed(transientHideRunnable, durationMs)

        if (!isExpanded) {
            // Вызываем анимацию с пружиной
            val targetW = getTargetCollapsedWidth()
            animateToSize(targetW, collapsedHeight, isSpring = true)
        } else {
            invalidate()
        }
    }

    private var ignoreNextUpAfterLongPress = false
    private val torchSliderRect = RectF()
    private val torchToggleRect = RectF()
    private val torchBubbleRect = RectF()
    private val longPressRunnable = Runnable {
        ignoreNextUpAfterLongPress = true
    }


    private fun expandTorchPanel() {
        isExpanded = true
        uiHandler.removeCallbacks(collapseRunnable)
        val targetW =
            (resources.displayMetrics.widthPixels - dpToPx(28f)).coerceAtMost(dpToPx(360f))
        animateToSize(targetW, dpToPx(136f))
    }

    private val volumeHideRunnable = Runnable {
        isVolumeHudActive = false
        if (!isExpanded) {
            animateToSize(getTargetCollapsedWidth(), collapsedHeight)
        } else {
            invalidate()
        }
    }

    fun showVolumeHud(percent: Int) {
        volumePercent = percent.coerceIn(0, 100)
        isVolumeHudActive = true
        uiHandler.removeCallbacks(volumeHideRunnable)
        uiHandler.postDelayed(volumeHideRunnable, 1800L)
        if (!isExpanded) {
            animateToSize(getTargetCollapsedWidth(), collapsedHeight)
        } else {
            invalidate()
        }
    }


    private val btnNextRect = RectF()
    private var isSeeking = false
    private var seekProgress = 0f

    var onMediaPrevClick: (() -> Unit)? = null
    var onMediaPlayPauseClick: (() -> Unit)? = null
    var onMediaNextClick: (() -> Unit)? = null
    var onBodyClick: (() -> Unit)? = null

    private var currentWidth = dpToPx(110f)
    private var currentHeight = dpToPx(32f)

    private var collapsedWidth = dpToPx(110f)
    private var collapsedHeight = dpToPx(32f)
    private var expandedWidth = dpToPx(330f)
    private var expandedHeight = dpToPx(124f)

    var isExpanded = false
        private set

    fun hasActiveNotification(): Boolean = activeNotifTitle != null
    private var callName: String? = null
    var callPendingIntent: android.app.PendingIntent? = null

    private var isCharging = false
    private var batteryLevel = 0

    private var activeNotifTitle: String? = null
    private var activeNotifText: String? = null
    private var activeAppIcon: Bitmap? = null

    private var notifOpenedAt = 0L

    private var lastSavedTitle: String? = null
    private var lastSavedText: String? = null
    private var lastSavedIcon: Bitmap? = null
    private var isMusicPlaying = false
    private var musicTitle: String? = null
    private var musicArtist: String? = null
    private var musicArt: Bitmap? = null
    private var eqPhase = 0f

    private var animator: ValueAnimator? = null
    private val uiHandler = Handler(Looper.getMainLooper())

    private val collapseRunnable = Runnable {
        clearNotificationState()
        if (isExpanded) {
            isExpanded = false
            animateToSize(getTargetCollapsedWidth(), collapsedHeight)
        }
    }

    private val eqTicker = object : Runnable {
        override fun run() {
            if (isMusicPlaying) {
                eqPhase += 0.35f
                invalidate()
                uiHandler.postDelayed(this, 60L)
            }
        }
    }

    private fun clearNotificationState() {
        activeNotifTitle = null
        activeNotifText = null
        activeAppIcon = null
        dotPaint.color = if (isCharging) Color.parseColor("#00E676") else getAccentColor()
    }

    fun updateBaseSize(widthDp: Int, heightDp: Int) {
        collapsedWidth = dpToPx(widthDp.toFloat())
        collapsedHeight = dpToPx(heightDp.toFloat())
        eqPaint.color = getAccentColor()
        if (activeNotifTitle == null) {
            dotPaint.color = if (isCharging) Color.parseColor("#00E676") else getAccentColor()
        }
        if (!isExpanded) {
            currentWidth = getTargetCollapsedWidth()
            currentHeight = collapsedHeight
            requestLayout()
            invalidate()
        }
    }

    fun clearCallState() {
        callName = null
        callPendingIntent = null
        if (isExpanded) {
            toggle()
        }
    }

    fun setAccent(hex: String?) {
        if (hex != null) {
            IslandPrefs.setCustomAccentHex(context, hex)
        }
        val newColor = getAccentColor()
        eqPaint.color = newColor
        waveActivePaint.color = newColor

        // ЖЕСТКО обновляем точку и другие элементы
        dotPaint.color = if (isCharging) Color.parseColor("#00E676") else newColor
        invalidate()
    }


    fun updateBatteryState(charging: Boolean, level: Int) {
        val stateChanged = isCharging != charging
        isCharging = charging
        batteryLevel = level

        if (activeNotifTitle == null) {
            dotPaint.color = if (isCharging) Color.parseColor("#00E676") else getAccentColor()
        }

        if (stateChanged && !isExpanded) {
            animateToSize(getTargetCollapsedWidth(), collapsedHeight)
        } else {
            invalidate()
        }
    }

    fun setMediaInfo(info: IslandMediaController.MediaInfo?) {
        currentMediaInfo = info
        updateMediaState(info?.isPlaying == true, info?.title, info?.artist, info?.albumArt)
    }

    fun updateMediaState(playing: Boolean, title: String?, artist: String?, art: Bitmap?) {
        val wasActive = isMusicPlaying || musicTitle != null
        isMusicPlaying = playing
        musicTitle = title
        musicArtist = artist
        musicArt = art
        val isNowActive = isMusicPlaying || !musicTitle.isNullOrEmpty()

        uiHandler.removeCallbacks(eqTicker)
        if (isMusicPlaying) {
            uiHandler.post(eqTicker)
        }

        if (wasActive != isNowActive && !isExpanded) {
            animateToSize(getTargetCollapsedWidth(), collapsedHeight)
        } else {
            invalidate()
        }
    }

    fun showIncomingCall(name: String, pendingIntent: android.app.PendingIntent?) {
        uiHandler.removeCallbacks(collapseRunnable)
        callName = name
        callPendingIntent = pendingIntent

        isExpanded = true
        animateToSize(expandedWidth, dpToPx(104f))
    }

    fun showNotification(packageName: String?, title: String, text: String) {
        uiHandler.removeCallbacks(collapseRunnable)
        activeNotifTitle = title
        activeNotifText = text
        activeAppIcon = loadAppIconBitmap(packageName)
        notifOpenedAt = System.currentTimeMillis()
        lastSavedTitle = title
        lastSavedText = text
        lastSavedIcon = activeAppIcon
        dotPaint.color = getAccentColor()

        isExpanded = true
        animateToSize(expandedWidth, dpToPx(104f))

        uiHandler.postDelayed(collapseRunnable, 4500L)
    }

    private fun loadAppIconBitmap(pkg: String?): Bitmap? {
        if (pkg.isNullOrEmpty()) return null
        return try {
            val drawable = context.packageManager.getApplicationIcon(pkg)
            val size = dpToPx(44f).toInt()
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun getTargetCollapsedWidth(): Float {
        return when {
            isVolumeHudActive -> collapsedWidth + dpToPx(64f)
            transientIconRes != null -> collapsedWidth + dpToPx(60f)
            isCharging -> collapsedWidth + dpToPx(46f)
            isMusicPlaying || !musicTitle.isNullOrEmpty() -> collapsedWidth + dpToPx(60f)
            !isPreviewMode && IslandTorchController.isTorchOn -> collapsedWidth + dpToPx(60f)

            else -> collapsedWidth
        }
    }

    fun refreshTorchState() {
        if (!isExpanded) {
            animateToSize(getTargetCollapsedWidth(), collapsedHeight)
        } else {
            invalidate()
        }
    }

    fun toggle() {
        // Отменяем таймер, чтобы уведомление не свернулось, пока юзер с ним взаимодействует
        uiHandler.removeCallbacks(collapseRunnable)
        if (isMusicPlaying) {
            uiHandler.removeCallbacks(eqTicker); uiHandler.post(eqTicker)
        }
        // Если мы сворачиваем островок вручную, сбрасываем состояние уведомления
        if (isExpanded) {
            clearNotificationState()
        }

        isExpanded = !isExpanded

        if (!isExpanded) {
            if (isMusicPlaying) {
                uiHandler.removeCallbacks(eqTicker)
                uiHandler.post(eqTicker)
            }
        }
        // ... остальной код targetH ...
        val targetH = when {
            !isExpanded -> collapsedHeight
            hasActiveNotification() -> dpToPx(104f)
            !musicTitle.isNullOrEmpty() -> dpToPx(174f)
            else -> dpToPx(104f)
        }
        val targetW = if (isExpanded) expandedWidth else getTargetCollapsedWidth()
        animateToSize(targetW, targetH)
    }

    private fun animateToSize(targetW: Float, targetH: Float, isSpring: Boolean = false) {
        animator?.cancel()
        val startW = currentWidth
        val startH = currentHeight

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            // Если это "пружина" — делаем чуть дольше и с овершутом
            duration = if (isSpring) 450L else if (isExpanded) 400L else 280L

            interpolator = if (isSpring) {
                android.view.animation.AnticipateOvershootInterpolator(1.5f)
            } else if (isExpanded) {
                OvershootInterpolator(1.05f)
            } else {
                DecelerateInterpolator(1.5f)
            }

            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                currentWidth = startW + (targetW - startW) * f
                currentHeight = startH + (targetH - startH) * f
                requestLayout()
                invalidate()
            }
            start()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_OUTSIDE) {
            if (isExpanded) {
                if (hasActiveNotification() && System.currentTimeMillis() - notifOpenedAt < 3000L) {
                    return true
                }
                uiHandler.removeCallbacks(collapseRunnable)
                isExpanded = false
                clearNotificationState()
                if (isMusicPlaying) {
                    uiHandler.removeCallbacks(eqTicker)
                    uiHandler.post(eqTicker)
                }
                animateToSize(getTargetCollapsedWidth(), collapsedHeight)
            }
            return true
        }

        if (event.action == MotionEvent.ACTION_DOWN) {
            if (!isExpanded) {
                uiHandler.removeCallbacks(longPressRunnable)
                uiHandler.postDelayed(longPressRunnable, 420L)
            }
        }

        // --- ОБРАБОТКА ДВИЖЕНИЯ ПАЛЬЦА ---
        if (event.action == MotionEvent.ACTION_MOVE) {
            // 1. Логика ФОНАРИКА
            if (isExpanded && isTorchPanelOpen) {
                val ratio = ((event.x - torchSliderRect.left) / torchSliderRect.width()
                    .coerceAtLeast(1f)).coerceIn(0f, 1f)
                IslandTorchController.setTorchBrightness(context, (ratio * 100).toInt())
                invalidate()
                return true
            }
            // 2. Логика ПЕРЕМОТКИ ТРЕКА (свайп по волне)
            else if (isExpanded && !hasActiveNotification() && !musicTitle.isNullOrEmpty()) {

                val isInProgressArea = event.y > currentHeight - dpToPx(80f) && event.y < btnPrevRect.top - dpToPx(4f)

                if (isSeeking || isInProgressArea) {
                    isSeeking = true
                    val barStart = dpToPx(20f)
                    val barEnd = currentWidth - dpToPx(20f)
                    seekProgress = ((event.x - barStart) / (barEnd - barStart)).coerceIn(0f, 1f)
                    invalidate()
                    return true
                }
            }
        }

        // --- ОБРАБОТКА ОТПУСКАНИЯ ПАЛЬЦА ---
        if (event.action == MotionEvent.ACTION_UP) {
            uiHandler.removeCallbacks(longPressRunnable)
            if (ignoreNextUpAfterLongPress) {
                ignoreNextUpAfterLongPress = false
                return true
            }

            // 1. Завершение ПЕРЕМОТКИ
            if (isSeeking) {
                isSeeking = false
                val dur = currentMediaInfo?.durationMs ?: 0L
                if (dur > 0L) {
                    val targetPos = (dur * seekProgress).toLong()
                    IslandMediaController.seekTo(targetPos)
                }
                return true
            }

            val x = event.x
            val y = event.y

            // 2. Клики по ФОНАРИКУ
            if (isExpanded && isTorchPanelOpen) {
                when {
                    torchToggleRect.contains(x, y) -> {
                        IslandTorchController.toggle(context)
                        invalidate()
                        return true
                    }
                    y >= torchSliderRect.top - dpToPx(12f) -> {
                        val ratio = ((x - torchSliderRect.left) / torchSliderRect.width()
                            .coerceAtLeast(1f)).coerceIn(0f, 1f)
                        IslandTorchController.setTorchBrightness(context, (ratio * 100).toInt())
                        invalidate()
                        return true
                    }
                    else -> {
                        isTorchPanelOpen = false
                        isExpanded = false
                        animateToSize(getTargetCollapsedWidth(), collapsedHeight)
                        return true
                    }
                }
            }

            // 3. Клики по МЕДИА-КНОПКАМ (Пауза, Вперед, Назад)
            if (isExpanded && !hasActiveNotification() && !musicTitle.isNullOrEmpty()) {
                when {
                    btnPrevRect.contains(x, y) -> {
                        onMediaPrevClick?.invoke()
                        return true
                    }
                    btnPlayPauseRect.contains(x, y) -> {
                        onMediaPlayPauseClick?.invoke()
                        return true
                    }
                    btnNextRect.contains(x, y) -> {
                        onMediaNextClick?.invoke()
                        return true
                    }
                }
            }

            // 4. Нажатие на пузырек фонарика в СВЕРНУТОМ состоянии
            if (!isPreviewMode && !isExpanded && IslandTorchController.isTorchOn && torchBubbleRect.contains(x, y)) {
                isTorchPanelOpen = true
                expandTorchPanel()
                return true
            }

            // 5. Обычный клик по телу островка
            onBodyClick?.invoke()
            return true
        }
        return true
    }



    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val pad = dpToPx(4f).toInt()
        val minTouchHeight = dpToPx(68f).toInt()
        setMeasuredDimension(
            (currentWidth + pad).toInt(),
            (currentHeight + pad).toInt().coerceAtLeast(minTouchHeight)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = dpToPx(2f)
        rect.set(pad, pad, currentWidth + pad, currentHeight + pad)

        val radius = if (isExpanded) dpToPx(28f) else currentHeight / 2f

        drawLiquidGlassCapsule(canvas, rect, radius)


        if (!isExpanded) {

            if (isVolumeHudActive) {
                val accent = getAccentColor()
                val cy = rect.centerY()
                val leftX = dpToPx(18f)

                val volRes = when {
                    volumePercent <= 0 -> R.drawable.baseline_volume_off_24
                    volumePercent <= 50 -> R.drawable.baseline_volume_down_24
                    else -> R.drawable.baseline_volume_up_24
                }
                androidx.core.content.ContextCompat.getDrawable(context, volRes)?.let { drawable ->
                    val iconSize = dpToPx(25f).toInt()
                    val top = (cy - iconSize / 2f).toInt()
                    val left = leftX.toInt()
                    drawable.setTint(accent)
                    drawable.setBounds(left, top, left + iconSize, top + iconSize)
                    drawable.draw(canvas)
                }

                // Процент громкости справа от камеры
                timeTextPaint.color = accent
                timeTextPaint.textSize = dpToPx(11.5f)
                val volStr = "$volumePercent%"
                val volW = timeTextPaint.measureText(volStr)
                canvas.drawText(
                    volStr,
                    width - dpToPx(12f) - volW,
                    cy - (timeTextPaint.descent() + timeTextPaint.ascent()) / 2f,
                    timeTextPaint
                )
                timeTextPaint.color = Color.parseColor("#888888")
                timeTextPaint.textSize = dpToPx(9.5f)
                return
            }


            val dotRadius = dpToPx(3f)
            when {
                transientIconRes != null -> {
                    torchBubbleRect.setEmpty()
                    transientIconRes?.let { resId ->
                        androidx.core.content.ContextCompat.getDrawable(context, resId)?.let { drawable ->
                            val iconSize = dpToPx(17.5f).toInt()
                            val left = (blobRect.centerX() - iconSize / 2f).toInt()
                            val top = (blobRect.centerY() - iconSize / 2f).toInt()
                            drawable.setTint(getAccentColor())
                            drawable.setBounds(left, top, left + iconSize, top + iconSize)

                            // Плавное появление (Fade in) с помощью альфа-канала
                            val alpha = if (currentWidth > collapsedWidth + dpToPx(20f)) 255 else 100
                            drawable.alpha = alpha

                            drawable.draw(canvas)
                        }
                    }
                }

                isCharging -> {
                    torchBubbleRect.setEmpty()
                    val pctText = "$batteryLevel%"
                    val oldTextSize = textPaint.textSize
                    textPaint.textSize = dpToPx(9.5f)
                    val textWidth = textPaint.measureText(pctText)
                    val textX = blobRect.centerX() - textWidth / 2f
                    val textY = blobRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
                    canvas.drawText(pctText, textX, textY, textPaint)
                    textPaint.textSize = oldTextSize
                }

                isMusicPlaying || !musicTitle.isNullOrEmpty() -> {
                    torchBubbleRect.setEmpty()
                    musicArt?.let { art ->
                        val artSize = (rect.height() - dpToPx(8f)).coerceAtLeast(10f)
                        val artX = rect.left + dpToPx(5f)
                        val artY = rect.centerY() - artSize / 2f
                        canvas.save()
                        clipPath.reset()
                        clipPath.addCircle(
                            artX + artSize / 2f,
                            artY + artSize / 2f,
                            artSize / 2f,
                            Path.Direction.CW
                        )
                        canvas.clipPath(clipPath)
                        canvas.drawBitmap(
                            art,
                            null,
                            RectF(artX, artY, artX + artSize, artY + artSize),
                            iconPaint
                        )
                        canvas.restore()
                    }
                    drawMiniEqualizer(canvas, blobRect.centerX() - dpToPx(4.5f), rect.centerY())
                }

                !isPreviewMode && IslandTorchController.isTorchOn -> {
                    torchBubbleRect.set(blobRect)
                    torchBubbleRect.inset(-dpToPx(6f), -dpToPx(6f))

                    val bx = blobRect.centerX()
                    val by = blobRect.centerY()
                    dotPaint.color = getAccentColor()
                    dotPaint.style = Paint.Style.FILL

                    clipPath.reset()
                    clipPath.moveTo(bx - dpToPx(4.2f), by - dpToPx(5.5f))
                    clipPath.lineTo(bx + dpToPx(4.2f), by - dpToPx(5.5f))
                    clipPath.lineTo(bx + dpToPx(2.4f), by - dpToPx(1.5f))
                    clipPath.lineTo(bx - dpToPx(2.4f), by - dpToPx(1.5f))
                    clipPath.close()
                    clipPath.addRoundRect(
                        RectF(bx - dpToPx(2.2f), by - dpToPx(1.0f), bx + dpToPx(2.2f), by + dpToPx(5.5f)),
                        dpToPx(1.2f), dpToPx(1.2f), Path.Direction.CW
                    )
                    canvas.drawPath(clipPath, dotPaint)
                }

                else -> {
                    torchBubbleRect.setEmpty()
                    canvas.drawCircle(rect.right - dpToPx(14f), rect.centerY(), dotRadius, dotPaint)
                }

            }
        } else {
            if (currentWidth < collapsedWidth + dpToPx(65f)) return
            if (isTorchPanelOpen) {
                drawExpandedTorchPanel(canvas)
                return
            }

            // --- НОВЫЙ БЛОК: Отрисовка звонка ---
            if (callName != null) {
                drawExpandedIncomingCall(canvas)
                return
            }

            val isMediaMode = !hasActiveNotification() && !musicTitle.isNullOrEmpty()
            if (isMediaMode) {
                drawExpandedMediaPlayer(canvas)
            } else {
                drawExpandedNotificationOrStatus(canvas)
            }
        }
    }

    private fun drawExpandedIncomingCall(canvas: Canvas) {
        val accent = Color.parseColor("#00E676") // Зеленый цвет для звонка

        // Пульсирующий фон-кружок слева
        val pulseRadius = dpToPx(22f) + (sin(eqPhase * 0.5f) * dpToPx(2f)).toFloat()
        val cx = rect.left + dpToPx(38f)
        val cy = rect.centerY()

        dotPaint.color = accent
        dotPaint.alpha = 100
        canvas.drawCircle(cx, cy, pulseRadius, dotPaint)
        dotPaint.alpha = 255
        canvas.drawCircle(cx, cy, dpToPx(18f), dotPaint)

        // Иконка трубки (можно использовать вектор из drawable или нарисовать палочками)
        // Для простоты нарисуем зеленый кружок с белой трубкой
        val phoneIcon = androidx.core.content.ContextCompat.getDrawable(context, android.R.drawable.ic_menu_call) // Или твоя иконка
        phoneIcon?.let {
            val size = dpToPx(24f).toInt()
            it.setTint(Color.WHITE)
            it.setBounds((cx - size/2).toInt(), (cy - size/2).toInt(), (cx + size/2).toInt(), (cy + size/2).toInt())
            it.draw(canvas)
        }

        // Текст имени
        textPaint.textSize = dpToPx(15f)
        canvas.drawText(callName ?: "Неизвестный", cx + dpToPx(30f), cy - dpToPx(4f), textPaint)

        // Подтекст
        subTextPaint.textSize = dpToPx(11f)
        canvas.drawText("ВХОДЯЩИЙ ЗВОНОК", cx + dpToPx(30f), cy + dpToPx(14f), subTextPaint)

        // Если есть PendingIntent, по тапу на островок мы откроем экран звонка
    }

    private fun drawExpandedTorchPanel(canvas: Canvas) {
        val accent = getAccentColor()
        val pad = dpToPx(16f)
        val topPad = pad + dpToPx(14f)
        val pct = IslandTorchController.brightnessPercent
        val isOn = IslandTorchController.isTorchOn

        textPaint.color = Color.WHITE
        canvas.drawText(if (isOn) "TORCH // $pct%" else "TORCH // OFF", pad, topPad + dpToPx(14f), textPaint)

        val btnW = dpToPx(64f)
        val btnH = dpToPx(28f)
        torchToggleRect.set(width - pad - btnW, topPad - dpToPx(4f), width - pad, topPad - dpToPx(4f) + btnH)
        controlBgPaint.color = if (isOn) accent else Color.parseColor("#242424")
        canvas.drawRoundRect(torchToggleRect, dpToPx(10f), dpToPx(10f), controlBgPaint)
        timeTextPaint.color = if (isOn) Color.BLACK else Color.WHITE
        timeTextPaint.textSize = dpToPx(10.5f)
        val lbl = if (isOn) "ON" else "OFF"
        val lw = timeTextPaint.measureText(lbl)
        canvas.drawText(lbl, torchToggleRect.centerX() - lw / 2f, torchToggleRect.centerY() + dpToPx(3.5f), timeTextPaint)

        val sliderTop = topPad + dpToPx(36f)
        val sliderBottom = height - pad
        torchSliderRect.set(pad, sliderTop, width - pad, sliderBottom)
        controlBgPaint.color = Color.parseColor("#1A1A1E")
        canvas.drawRoundRect(torchSliderRect, dpToPx(14f), dpToPx(14f), controlBgPaint)

        val fillW = torchSliderRect.width() * (pct / 100f)
        if (fillW > dpToPx(6f)) {
            val fillRect = RectF(torchSliderRect.left, torchSliderRect.top, torchSliderRect.left + fillW, torchSliderRect.bottom)
            dotPaint.color = if (isOn) accent else Color.parseColor("#444444")
            dotPaint.style = Paint.Style.FILL
            canvas.drawRoundRect(fillRect, dpToPx(14f), dpToPx(14f), dotPaint)
        }
    }


    private val metaballPath = Path()
    private val blobRect = RectF()

    private fun drawLiquidGlassCapsule(canvas: Canvas, mainRect: RectF, mainRadius: Float) {
        val accent = getAccentColor()
        val rAccent = Color.red(accent)
        val gAccent = Color.green(accent)
        val bAccent = Color.blue(accent)

        val extraW = (mainRect.width() - collapsedWidth).coerceAtLeast(0f)
        val isPreview = isPreviewMode && previewDemoStage != 1
        val isCollapsingFromExpanded = !isExpanded && currentHeight > collapsedHeight + dpToPx(4f)
        val splitT = if (!isExpanded && !isPreview && !isCollapsingFromExpanded) {
            (extraW / dpToPx(38f)).coerceIn(0f, 1f)
        } else {
            0f
        }

        metaballPath.reset()
        if (splitT > 0.15f) {
            val h = mainRect.height()
            val blobSize = h
            val gap = dpToPx(6f) * splitT
            val leftW = (mainRect.width() - blobSize - gap).coerceAtLeast(h)
            val leftRect = RectF(mainRect.left, mainRect.top, mainRect.left + leftW, mainRect.bottom)
            blobRect.set(mainRect.right - blobSize, mainRect.top, mainRect.right, mainRect.bottom)

            metaballPath.addRoundRect(leftRect, mainRadius, mainRadius, Path.Direction.CW)
            metaballPath.addOval(blobRect, Path.Direction.CW)

            if (splitT < 0.92f) {
                val bx1 = leftRect.right - mainRadius * 0.45f
                val bx2 = blobRect.left + blobSize * 0.45f
                val midX = (bx1 + bx2) * 0.5f
                val pinch = h * 0.34f * (1f - splitT * 0.65f)
                val cy = mainRect.centerY()

                val bridge = Path()
                bridge.moveTo(bx1, mainRect.top + dpToPx(2f))
                bridge.quadTo(midX, cy - pinch, bx2, mainRect.top + dpToPx(2f))
                bridge.lineTo(bx2, mainRect.bottom - dpToPx(2f))
                bridge.quadTo(midX, cy + pinch, bx1, mainRect.bottom - dpToPx(2f))
                bridge.close()
                metaballPath.op(bridge, Path.Op.UNION)
            }
        } else {
            blobRect.set(mainRect)
            metaballPath.addRoundRect(mainRect, mainRadius, mainRadius, Path.Direction.CW)
        }

        val glassOn = IslandPrefs.isLiquidGlassEnabled(context)

        glassFillPaint.color = when {
            !glassOn -> Color.BLACK
            isExpanded -> Color.argb(248, 8, 8, 11)
            else -> Color.argb(250, 4, 4, 6)
        }
        canvas.drawPath(metaballPath, glassFillPaint)

        if (glassOn) {
            glassSheenPaint.shader = android.graphics.LinearGradient(
                mainRect.left, mainRect.top, mainRect.left, mainRect.top + mainRect.height() * 0.28f,
                intArrayOf(Color.argb(if (isExpanded) 18 else 22, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawPath(metaballPath, glassSheenPaint)
        }


        val strokeOn = IslandPrefs.isStrokeEnabled(context)
        val rimAlphaTop = if (strokeOn) 210 else 0
        val rimAlphaAccent = if (strokeOn) 150 else 0
        if (strokeOn) {
            glassRimPaint.shader = android.graphics.LinearGradient(
                mainRect.left, mainRect.top, mainRect.right, mainRect.bottom,
                intArrayOf(
                    Color.argb(rimAlphaTop, 255, 255, 255),
                    Color.argb(55, 220, 230, 255),
                    Color.argb(rimAlphaAccent, rAccent, gAccent, bAccent)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            canvas.drawPath(metaballPath, glassRimPaint)
        }
    }



    private fun drawMiniEqualizer(canvas: Canvas, startX: Float, centerY: Float) {
        val barW = dpToPx(2.2f)
        val gap = dpToPx(2f)
        for (i in 0..2) {
            val h = if (isMusicPlaying) {
                val wave = abs(sin(eqPhase + i * 1.1)).toFloat()
                dpToPx(4f) + wave * dpToPx(9f)
            } else {
                dpToPx(4f)
            }
            val left = startX + i * (barW + gap)
            canvas.drawRoundRect(
                left,
                centerY - h / 2f,
                left + barW,
                centerY + h / 2f,
                barW / 2f,
                barW / 2f,
                eqPaint
            )
        }
    }

    private fun drawExpandedMediaPlayer(canvas: Canvas) {
        val accent = getAccentColor()
        waveActivePaint.color = accent

        val pad = dpToPx(14f)
        val topPad = pad + dpToPx(16f)
        val artSize = dpToPx(46f)
        val artRect = RectF(pad, topPad, pad + artSize, topPad + artSize)
        val artR = dpToPx(12f)

        val art = musicArt
        if (art != null && !art.isRecycled) {
            val save = canvas.save()
            clipPath.reset()
            clipPath.addRoundRect(artRect, artR, artR, Path.Direction.CW)
            canvas.clipPath(clipPath)
            canvas.drawBitmap(art, null, artRect, iconPaint)
            canvas.restoreToCount(save)
        } else {
            controlBgPaint.color = Color.parseColor("#1E1E1E")
            canvas.drawRoundRect(artRect, artR, artR, controlBgPaint)
        }

        // Живой 5-полосный спектроанализатор справа от названия трека
        val eqWidth = dpToPx(24f)
        val eqStartX = width - pad - eqWidth
        val eqCenterY = topPad + artSize * 0.48f
        eqPaint.color = accent
        eqPaint.strokeWidth = dpToPx(2.4f)
        for (i in 0 until 5) {
            val bx = eqStartX + i * dpToPx(5f)
            val bh = if (isMusicPlaying) {
                dpToPx(3.5f) + dpToPx(8.5f) * ((sin(eqPhase + i * 1.15f) + 1f) * 0.5f)
            } else {
                dpToPx(2.5f)
            }
            canvas.drawLine(bx, eqCenterY - bh, bx, eqCenterY + bh, eqPaint)
        }

        val textLeft = artRect.right + dpToPx(11f)
        val textMaxW = (eqStartX - textLeft - dpToPx(8f)).coerceAtLeast(dpToPx(40f))
        val titleStr = TextUtils.ellipsize(musicTitle ?: "Unknown", textPaint, textMaxW, TextUtils.TruncateAt.END).toString()
        val artistStr = TextUtils.ellipsize(musicArtist ?: "", subTextPaint, textMaxW, TextUtils.TruncateAt.END).toString()

        canvas.drawText(titleStr, textLeft, topPad + dpToPx(19f), textPaint)
        if (artistStr.isNotEmpty()) {
            canvas.drawText(artistStr, textLeft, topPad + dpToPx(36f), subTextPaint)
        }

        // Волнистая шкала прогресса Material 3 Expressive + таймкоды
        val info = currentMediaInfo
        val durMs = info?.durationMs ?: 0L
        val posMs = info?.getCurrentPosition() ?: 0L
        // Если мы сейчас свайпаем, показываем позицию пальца, иначе реальную позицию из плеера
        val progress = if (isSeeking) seekProgress else {
            if (durMs > 0L) (posMs.toFloat() / durMs).coerceIn(0f, 1f) else 0f
        }

        val posText = formatTimeMs(posMs)
        val durText = if (durMs > 0L) formatTimeMs(durMs) else "--:--"
        val barY = artRect.bottom + dpToPx(18f)

        canvas.drawText(posText, pad, barY + dpToPx(3.5f), timeTextPaint)
        val durW = timeTextPaint.measureText(durText)
        canvas.drawText(durText, width - pad - durW, barY + dpToPx(3.5f), timeTextPaint)

        val barStart = pad + timeTextPaint.measureText(posText) + dpToPx(8f)
        val barEnd = width - pad - durW - dpToPx(8f)
        if (barEnd > barStart + dpToPx(16f)) {
            val splitX = barStart + (barEnd - barStart) * progress
            canvas.drawLine(splitX, barY, barEnd, barY, waveTrackPaint)

            wavePath.reset()
            wavePath.moveTo(barStart, barY)
            val amp = if (isMusicPlaying) dpToPx(2.8f) else 0f
            val freq = 0.24f
            var wx = barStart
            var endY = barY
            while (wx <= splitX) {
                endY = barY + sin((wx - barStart) * freq - eqPhase * 1.4f) * amp
                wavePath.lineTo(wx, endY)
                wx += dpToPx(2f)
            }
            canvas.drawPath(wavePath, waveActivePaint)
            dotPaint.color = accent
            canvas.drawCircle(splitX, endY, dpToPx(3.4f), dotPaint)
        }

        // Кнопки управления снизу (настоящие векторные иконки)
        val btnTop = currentHeight - dpToPx(60f) // Фиксированная высота кнопок
        val btnBottom = currentHeight - dpToPx(10f)
        val gap = dpToPx(10f)
        val btnW = (width - pad * 2f - gap * 2f) / 3f
        val btnR = dpToPx(14f)
        controlBgPaint.color = Color.parseColor("#1D1D1D")

        btnPrevRect.set(pad, btnTop, pad + btnW, btnBottom)
        btnPlayPauseRect.set(pad + btnW + gap, btnTop, pad + btnW * 2f + gap, btnBottom)
        btnNextRect.set(pad + (btnW + gap) * 2f, btnTop, width - pad, btnBottom)

        canvas.drawRoundRect(btnPrevRect, btnR, btnR, controlBgPaint)
        canvas.drawRoundRect(btnPlayPauseRect, btnR, btnR, controlBgPaint)
        canvas.drawRoundRect(btnNextRect, btnR, btnR, controlBgPaint)

        drawMediaIcon(canvas, btnPrevRect.centerX(), btnPrevRect.centerY(), 0)
        drawMediaIcon(canvas, btnPlayPauseRect.centerX(), btnPlayPauseRect.centerY(), if (isMusicPlaying) 1 else 2)
        drawMediaIcon(canvas, btnNextRect.centerX(), btnNextRect.centerY(), 3)
    }

    private fun drawMediaIcon(canvas: Canvas, cx: Float, cy: Float, type: Int) {
        val paint = dotPaint.apply { color = Color.WHITE; style = Paint.Style.FILL }
        val r = dpToPx(6.5f)
        clipPath.reset()
        when (type) {
            0 -> { // Prev: палочка слева + треугольник влево
                canvas.drawRect(cx - r * 1.05f, cy - r, cx - r * 0.65f, cy + r, paint)
                clipPath.moveTo(cx + r * 0.95f, cy - r)
                clipPath.lineTo(cx - r * 0.45f, cy)
                clipPath.lineTo(cx + r * 0.95f, cy + r)
                clipPath.close()
                canvas.drawPath(clipPath, paint)
            }
            1 -> { // Pause: две ровные вертикальные полоски
                val w = dpToPx(2.8f)
                val gap = dpToPx(2.2f)
                canvas.drawRoundRect(cx - gap - w, cy - r, cx - gap, cy + r, dpToPx(1f), dpToPx(1f), paint)
                canvas.drawRoundRect(cx + gap, cy - r, cx + gap + w, cy + r, dpToPx(1f), dpToPx(1f), paint)
            }
            2 -> { // Play: чистый треугольник вправо
                clipPath.moveTo(cx - r * 0.7f, cy - r * 1.05f)
                clipPath.lineTo(cx + r * 1.05f, cy)
                clipPath.lineTo(cx - r * 0.7f, cy + r * 1.05f)
                clipPath.close()
                canvas.drawPath(clipPath, paint)
            }
            3 -> { // Next: треугольник вправо + палочка справа
                clipPath.moveTo(cx - r * 0.95f, cy - r)
                clipPath.lineTo(cx + r * 0.45f, cy)
                clipPath.lineTo(cx - r * 0.95f, cy + r)
                clipPath.close()
                canvas.drawPath(clipPath, paint)
                canvas.drawRect(cx + r * 0.65f, cy - r, cx + r * 1.05f, cy + r, paint)

                paint.color = if (isCharging) Color.parseColor("#00E676") else getAccentColor()
            }
        }
    }

    private fun formatTimeMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(java.util.Locale.US, "%02d:%02d", min, sec)
    }

    private fun drawExpandedNotificationOrStatus(canvas: Canvas) {
        val displayTitle = activeNotifTitle ?: lastSavedTitle
        val displayText = activeNotifText ?: lastSavedText
        val icon = activeAppIcon ?: lastSavedIcon
        val textLeftOffset: Float

        if (icon != null && currentWidth > dpToPx(180f)) {
            val iconSize = dpToPx(44f)
            val iconX = rect.left + dpToPx(20f)
            val iconY = rect.centerY() - iconSize / 2f + dpToPx(6f)

            canvas.save()
            clipPath.reset()
            clipPath.addCircle(iconX + iconSize / 2f, iconY + iconSize / 2f, iconSize / 2f, Path.Direction.CW)
            canvas.clipPath(clipPath)
            canvas.drawBitmap(icon, iconX, iconY, iconPaint)
            canvas.restore()

            textLeftOffset = iconX + iconSize + dpToPx(14f)
        } else {
            textLeftOffset = rect.left + dpToPx(22f)
        }

        val maxTextWidth = (rect.right - textLeftOffset - dpToPx(32f)).coerceAtLeast(10f)

        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(Date())

        val rawTitle = displayTitle ?: if (isCharging) "CHARGING // ACTIVE" else "NI // $timeStr"
        val rawSubtitle = displayText ?: if (isCharging) "BATTERY LEVEL: $batteryLevel%" else "NO NEW NOTIFICATIONS // BAT $batteryLevel%"

        val title = TextUtils.ellipsize(rawTitle, textPaint, maxTextWidth, TextUtils.TruncateAt.END).toString()
        val subtitle = TextUtils.ellipsize(rawSubtitle, subTextPaint, maxTextWidth, TextUtils.TruncateAt.END).toString()

        val centerY = rect.centerY() + dpToPx(6f)
        canvas.drawText(title, textLeftOffset, centerY - dpToPx(4f), textPaint)
        canvas.drawText(subtitle, textLeftOffset, centerY + dpToPx(14f), subTextPaint)

        canvas.drawCircle(rect.right - dpToPx(20f), rect.top + dpToPx(26f), dpToPx(4f), dotPaint)
    }

    private fun dpToPx(dp: Float): Float {
        return dp * context.resources.displayMetrics.density
    }

    private fun getAccentColor(): Int {
        val hex = IslandPrefs.getCustomAccentHex(context)
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.parseColor("#FF2A2A")
        }
    }

    private var previewDemoStage = 0

    var onPreviewStageChanged: ((String) -> Unit)? = null
    fun cyclePreviewDemo() {
        previewDemoStage = (previewDemoStage + 1) % 4
        when (previewDemoStage) {
            0 -> {
                isExpanded = false
                isMusicPlaying = false
                musicTitle = null
                musicArtist = null
                currentMediaInfo = null
                animateToSize(collapsedWidth, collapsedHeight)
            }
            1 -> {
                isExpanded = false
                isMusicPlaying = true
                musicTitle = "DANCING NIHILIST"
                musicArtist = "PATHETIC240PX"
                animateToSize(collapsedWidth + dpToPx(42f), collapsedHeight)
                uiHandler.removeCallbacks(eqTicker)
                uiHandler.post(eqTicker)
            }
            2 -> {
                isMusicPlaying = false
                musicTitle = null
                isExpanded = true
                val targetW = (resources.displayMetrics.widthPixels - dpToPx(28f)).coerceAtMost(dpToPx(360f))
                animateToSize(targetW, dpToPx(116f))
            }
            3 -> {
                isMusicPlaying = true
                musicTitle = "DANCING NIHILIST"
                musicArtist = "PATHETIC240PX"
                currentMediaInfo = IslandMediaController.MediaInfo(
                    title = "DANCING NIHILIST",
                    artist = "PATHETIC240PX",
                    isPlaying = true,
                    albumArt = null,
                    packageName = context.packageName,
                    durationMs = 154000L,
                    positionMs = 68000L
                )
                isExpanded = true
                val targetW = (resources.displayMetrics.widthPixels - dpToPx(28f)).coerceAtMost(dpToPx(360f))
                animateToSize(targetW, dpToPx(174f))
                uiHandler.removeCallbacks(eqTicker)
                uiHandler.post(eqTicker)
            }
        }
        val stageLabel = when (previewDemoStage) {
            1 -> "PREVIEW // COMPACT SPLIT"
            2 -> "PREVIEW // NOTIFICATION"
            3 -> "PREVIEW // MEDIA PLAYER"
            else -> "TAP TO EXPAND // IDLE"
        }
        onPreviewStageChanged?.invoke(stageLabel)
    }
}
