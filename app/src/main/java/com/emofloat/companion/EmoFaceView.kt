package com.emofloat.companion

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class EmoFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class Mood {
        IDLE, HAPPY, SURPRISED, DIZZY, SHY, THINKING, ANNOYED, LOVE
    }

    private var activeTheme = VisorTheme.CYAN
    private var activeAccessory = VisorAccessory.NONE

    private val bodyMainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#26A69A")
        style = Paint.Style.FILL
    }

    private val bodySidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#187D73")
        style = Paint.Style.FILL
    }

    private val bodyTopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4ECDC4")
        style = Paint.Style.FILL
    }

    private val inkOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F2A2E")
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val screenBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E3F6F1")
        style = Paint.Style.FILL
    }

    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F2A2E")
        style = Paint.Style.FILL
    }

    private val dpadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FACC15")
        style = Paint.Style.FILL
    }

    private val redBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EF4444")
        style = Paint.Style.FILL
    }

    private val blueBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#38BDF8")
        style = Paint.Style.FILL
    }

    private val greenBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22C55E")
        style = Paint.Style.FILL
    }

    private val chargePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#16A34A")
        style = Paint.Style.FILL
    }

    private val timerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F59E0B")
        style = Paint.Style.FILL
    }

    private val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#330F2A2E")
        style = Paint.Style.FILL
    }

    private val headphonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5CD6")
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
    }

    private val earCupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5CD6")
        style = Paint.Style.FILL
    }

    private val lovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E11D48")
        textSize = 18f
        isFakeBoldText = true
    }

    private val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0284C7")
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
    }

    private val shadesPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E60F172A")
        style = Paint.Style.FILL
    }

    private val shadesRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F2A2E")
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
    }

    private val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D946EF")
        textSize = 20f
        isFakeBoldText = true
    }

    private val sleepyZPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        textSize = 17f
        isFakeBoldText = true
    }

    private val chargeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F2A2E")
        textSize = 15f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }

    private var mood: Mood = Mood.IDLE
    private var isCharging: Boolean = false
    private var isMusicMode: Boolean = false
    private var batteryPercent: Int = 85

    private var pupilOffsetX = 0f
    private var pupilOffsetY = 0f
    private var targetPupilX = 0f
    private var targetPupilY = 0f

    private var isBlinking = false
    private var isChasingDot = false
    private var animTime = 0f
    private var moodResetRunnable: Runnable? = null
    private val uiHandler = Handler(Looper.getMainLooper())

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        applyTheme(EmoStateBus.currentTheme)
        applyAccessory(EmoStateBus.currentAccessory)
        scheduleNextBlink()
        scheduleNextGlance()
        scheduleIdleMiniGame()
    }

    fun applyTheme(theme: VisorTheme) {
        activeTheme = theme
        when (theme) {
            VisorTheme.CYAN -> {
                bodyMainPaint.color = Color.parseColor("#26A69A")
                bodySidePaint.color = Color.parseColor("#187D73")
                bodyTopPaint.color = Color.parseColor("#4ECDC4")
            }
            VisorTheme.PINK -> {
                bodyMainPaint.color = Color.parseColor("#EC4899")
                bodySidePaint.color = Color.parseColor("#BE185D")
                bodyTopPaint.color = Color.parseColor("#F472B6")
            }
            VisorTheme.GREEN -> {
                bodyMainPaint.color = Color.parseColor("#22C55E")
                bodySidePaint.color = Color.parseColor("#15803D")
                bodyTopPaint.color = Color.parseColor("#4ADE80")
            }
            VisorTheme.AMBER -> {
                bodyMainPaint.color = Color.parseColor("#F59E0B")
                bodySidePaint.color = Color.parseColor("#B45309")
                bodyTopPaint.color = Color.parseColor("#FBBF24")
            }
        }
        invalidate()
    }

    fun applyAccessory(accessory: VisorAccessory) {
        activeAccessory = accessory
        invalidate()
    }

    fun setPowerState(charging: Boolean, percent: Int) {
        isCharging = charging
        batteryPercent = percent.coerceIn(0, 100)
        invalidate()
    }

    fun setMusicMode(enabled: Boolean) {
        isMusicMode = enabled
        invalidate()
    }

    fun triggerMood(newMood: Mood, durationMs: Long = 3200L) {
        mood = newMood
        isChasingDot = false
        moodResetRunnable?.let { uiHandler.removeCallbacks(it) }
        if (newMood != Mood.IDLE && durationMs > 0L) {
            val resetAction = Runnable {
                mood = Mood.IDLE
                invalidate()
            }
            moodResetRunnable = resetAction
            uiHandler.postDelayed(resetAction, durationMs)
        }
        invalidate()
    }

    fun setDragTilt(vx: Float, vy: Float) {
        isChasingDot = false
        targetPupilX = (vx / 600f).coerceIn(-1f, 1f) * 6f
        targetPupilY = (vy / 600f).coerceIn(-1f, 1f) * 4f
    }

    private fun scheduleNextBlink() {
        val delay = Random.nextLong(2400L, 4800L)
        uiHandler.postDelayed({
            isBlinking = true
            uiHandler.postDelayed({
                isBlinking = false
                scheduleNextBlink()
            }, 140L)
        }, delay)
    }

    private fun scheduleNextGlance() {
        val delay = Random.nextLong(1800L, 4200L)
        uiHandler.postDelayed({
            if (mood == Mood.IDLE && !isCharging && !isChasingDot) {
                targetPupilX = Random.nextFloat() * 10f - 5f
                targetPupilY = Random.nextFloat() * 6f - 3f
            }
            scheduleNextGlance()
        }, delay)
    }

    private fun scheduleIdleMiniGame() {
        val delay = Random.nextLong(11000L, 20000L)
        uiHandler.postDelayed({
            if (mood == Mood.IDLE && !isCharging && !isMusicMode && !EmoStateBus.isSilentShyMode && !EmoStateBus.isPocketSleep) {
                isChasingDot = true
                uiHandler.postDelayed({
                    isChasingDot = false
                    targetPupilX = 0f
                    targetPupilY = 0f
                }, 4200L)
            }
            scheduleIdleMiniGame()
        }, delay)
    }

    fun stepAnimation(dtSeconds: Float) {
        if (EmoStateBus.isPocketSleep) return
        animTime += dtSeconds
        if (isChasingDot) {
            targetPupilX = cos(animTime * 4.2f) * 8f
            targetPupilY = sin(animTime * 6.4f) * 5f
        } else if (mood == Mood.THINKING) {
            targetPupilX = sin(animTime * 5.5f) * 7f
            targetPupilY = -3f
        }
        pupilOffsetX += (targetPupilX - pupilOffsetX) * 0.20f
        pupilOffsetY += (targetPupilY - pupilOffsetY) * 0.20f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val sideDepth = w * 0.16f
        val topDepth = h * 0.09f
        val bottomLegSpace = h * 0.14f

        val frontLeft = w * 0.14f
        val frontRight = w * 0.72f
        val frontTop = h * 0.18f
        val frontBottom = h - bottomLegSpace

        val frontRect = RectF(frontLeft, frontTop, frontRight, frontBottom)
        val cornerR = frontRect.width() * 0.14f

        if (EmoStateBus.isPocketSleep) {
            val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#99000000") }
            canvas.drawRoundRect(frontRect, cornerR, cornerR, darkPaint)
            return
        }

        val isLowBatterySleepy = !isCharging && batteryPercent <= 15 && mood == Mood.IDLE

        canvas.save()
        if (isMusicMode && !isCharging) {
            val beat = sin(animTime * 9.5f)
            val sway = cos(animTime * 4.75f) * 3f
            canvas.translate(sway, -abs(beat) * 4.5f)
        }

        // Little sitting legs at bottom
        val legY = frontBottom - 2f
        val legLen = bottomLegSpace * 0.9f
        val leftLeg = RectF(frontLeft + frontRect.width() * 0.22f, legY, frontLeft + frontRect.width() * 0.36f, legY + legLen)
        val rightLeg = RectF(frontLeft + frontRect.width() * 0.56f, legY, frontLeft + frontRect.width() * 0.70f, legY + legLen)
        canvas.drawRoundRect(leftLeg, 6f, 6f, bodySidePaint)
        canvas.drawRoundRect(leftLeg, 6f, 6f, inkOutlinePaint)
        canvas.drawRoundRect(rightLeg, 6f, 6f, bodySidePaint)
        canvas.drawRoundRect(rightLeg, 6f, 6f, inkOutlinePaint)

        // Side 3D block extrusion on right
        val sidePoly = Path().apply {
            moveTo(frontRight, frontTop + cornerR * 0.5f)
            lineTo(frontRight + sideDepth, frontTop - topDepth + cornerR * 0.5f)
            lineTo(frontRight + sideDepth, frontBottom - topDepth - cornerR * 0.5f)
            lineTo(frontRight, frontBottom - cornerR * 0.5f)
            close()
        }
        canvas.drawPath(sidePoly, bodySidePaint)
        canvas.drawPath(sidePoly, inkOutlinePaint)

        // Top 3D cap
        val topPoly = Path().apply {
            moveTo(frontLeft + cornerR * 0.4f, frontTop)
            lineTo(frontLeft + sideDepth + cornerR * 0.4f, frontTop - topDepth)
            lineTo(frontRight + sideDepth, frontTop - topDepth + cornerR * 0.5f)
            lineTo(frontRight, frontTop + cornerR * 0.5f)
            close()
        }
        canvas.drawPath(topPoly, bodyTopPaint)
        canvas.drawPath(topPoly, inkOutlinePaint)

        // Little side arms
        val armY = frontTop + frontRect.height() * 0.68f
        canvas.drawLine(frontLeft, armY, frontLeft - w * 0.10f, armY + h * 0.09f, inkOutlinePaint)
        canvas.drawLine(frontRight + sideDepth, armY - topDepth * 0.5f, w - 2f, armY + h * 0.07f, inkOutlinePaint)

        // Main front console casing
        canvas.drawRoundRect(frontRect, cornerR, cornerR, bodyMainPaint)
        canvas.drawRoundRect(frontRect, cornerR, cornerR, inkOutlinePaint)

        // Screen panel on upper half of front face
        val screenPadX = frontRect.width() * 0.12f
        val screenRect = RectF(
            frontLeft + screenPadX,
            frontTop + frontRect.height() * 0.10f,
            frontRight - screenPadX,
            frontTop + frontRect.height() * 0.54f
        )
        canvas.drawRoundRect(screenRect, 8f, 8f, screenBgPaint)
        canvas.drawRoundRect(screenRect, 8f, 8f, inkOutlinePaint)

        when {
            isCharging -> drawChargingOnScreen(canvas, screenRect)
            isMusicMode -> drawMusicOnScreen(canvas, screenRect)
            isLowBatterySleepy -> drawSleepyOnScreen(canvas, screenRect)
            EmoStateBus.isSilentShyMode && mood == Mood.IDLE -> drawShyOnScreen(canvas, screenRect)
            else -> drawFaceOnScreen(canvas, screenRect)
        }

        if (!isCharging) {
            drawWeatherOnScreen(canvas, screenRect)
            if (EmoStateBus.isSpeakingVoice) {
                drawVoiceBarsOnScreen(canvas, screenRect)
            }
        }

        if (mood == Mood.LOVE) {
            canvas.drawText("♥", screenRect.right - 16f, screenRect.top + 15f, lovePaint)
        }

        if (isChasingDot && !isCharging && !isMusicMode) {
            val dotX = screenRect.centerX() + cos(animTime * 4.2f) * (screenRect.width() * 0.30f)
            val dotY = screenRect.centerY() + sin(animTime * 6.4f) * (screenRect.height() * 0.24f)
            canvas.drawCircle(dotX, dotY, 3f, redBtnPaint)
        }

        // Console controls below screen
        val controlsTop = screenRect.bottom + frontRect.height() * 0.11f
        val dpadCx = frontLeft + frontRect.width() * 0.28f
        val dpadCy = controlsTop + frontRect.height() * 0.13f
        val armSpan = frontRect.width() * 0.15f
        val armThick = frontRect.width() * 0.052f

        val hBar = RectF(dpadCx - armSpan, dpadCy - armThick / 2f, dpadCx + armSpan, dpadCy + armThick / 2f)
        val vBar = RectF(dpadCx - armThick / 2f, dpadCy - armSpan, dpadCx + armThick / 2f, dpadCy + armSpan)
        canvas.drawRoundRect(hBar, 2f, 2f, dpadPaint)
        canvas.drawRoundRect(vBar, 2f, 2f, dpadPaint)
        canvas.drawRoundRect(hBar, 2f, 2f, inkOutlinePaint)
        canvas.drawRoundRect(vBar, 2f, 2f, inkOutlinePaint)

        // Action buttons on right side of front face
        val btnBaseX = frontLeft + frontRect.width() * 0.72f
        val redY = controlsTop + frontRect.height() * 0.14f
        canvas.drawCircle(btnBaseX, redY, frontRect.width() * 0.065f, redBtnPaint)
        canvas.drawCircle(btnBaseX, redY, frontRect.width() * 0.065f, inkOutlinePaint)

        canvas.drawCircle(btnBaseX - frontRect.width() * 0.11f, redY - frontRect.height() * 0.06f, frontRect.width() * 0.036f, blueBtnPaint)
        canvas.drawCircle(btnBaseX + frontRect.width() * 0.08f, redY - frontRect.height() * 0.08f, frontRect.width() * 0.036f, greenBtnPaint)

        // Focus timer progress bar at bottom of screen
        val remaining = EmoStateBus.timerEndMillis - System.currentTimeMillis()
        if (remaining > 0L && EmoStateBus.timerTotalMillis > 0L) {
            val ratio = (remaining.toFloat() / EmoStateBus.timerTotalMillis.toFloat()).coerceIn(0f, 1f)
            val barW = screenRect.width() * 0.76f
            val barLeft = screenRect.centerX() - barW / 2f
            val barTop = screenRect.bottom - 6f
            canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + barW, barTop + 3f), 2f, 2f, barTrackPaint)
            canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + barW * ratio, barTop + 3f), 2f, 2f, timerPaint)
        }

        if (isMusicMode && !isCharging) {
            drawHeadphonesAndNotes(canvas, screenRect)
        } else {
            drawAccessoryOverlay(canvas, screenRect)
        }

        canvas.restore()
    }

    private fun drawFaceOnScreen(canvas: Canvas, scr: RectF) {
        val eyeW = scr.width() * 0.11f
        val baseEyeH = when {
            isBlinking -> 2.2f
            mood == Mood.SURPRISED -> scr.height() * 0.28f
            mood == Mood.HAPPY || mood == Mood.LOVE -> scr.height() * 0.12f
            mood == Mood.ANNOYED -> scr.height() * 0.14f
            mood == Mood.THINKING -> scr.height() * 0.16f
            else -> scr.height() * 0.22f
        }
        val eyeY = scr.centerY() - scr.height() * 0.06f + pupilOffsetY
        val spacing = scr.width() * 0.22f
        val leftX = scr.centerX() - spacing + pupilOffsetX
        val rightX = scr.centerX() + spacing + pupilOffsetX

        if (mood == Mood.DIZZY) {
            drawDizzyEye(canvas, leftX, eyeY, eyeW * 0.7f)
            drawDizzyEye(canvas, rightX, eyeY, eyeW * 0.7f)
            return
        }

        if ((mood == Mood.HAPPY || mood == Mood.LOVE) && !isBlinking) {
            drawHappyArcEye(canvas, leftX, eyeY, eyeW * 0.75f)
            drawHappyArcEye(canvas, rightX, eyeY, eyeW * 0.75f)
        } else {
            canvas.drawRoundRect(
                RectF(leftX - eyeW / 2f, eyeY - baseEyeH / 2f, leftX + eyeW / 2f, eyeY + baseEyeH / 2f),
                eyeW * 0.45f, eyeW * 0.45f, eyePaint
            )
            canvas.drawRoundRect(
                RectF(rightX - eyeW / 2f, eyeY - baseEyeH / 2f, rightX + eyeW / 2f, eyeY + baseEyeH / 2f),
                eyeW * 0.45f, eyeW * 0.45f, eyePaint
            )
        }

        // Cute BMO smile arc
        val smileRect = RectF(
            scr.centerX() - scr.width() * 0.12f,
            eyeY - 2f,
            scr.centerX() + scr.width() * 0.12f,
            eyeY + scr.height() * 0.28f
        )
        canvas.drawArc(smileRect, 15f, 150f, false, inkOutlinePaint)
    }

    private fun drawShyOnScreen(canvas: Canvas, scr: RectF) {
        val eyeW = scr.width() * 0.10f
        val eyeH = if (isBlinking) 2f else scr.height() * 0.14f
        val eyeY = scr.centerY() - 2f
        val spacing = scr.width() * 0.20f
        canvas.drawRoundRect(RectF(scr.centerX() - spacing - eyeW / 2f, eyeY - eyeH / 2f, scr.centerX() - spacing + eyeW / 2f, eyeY + eyeH / 2f), 4f, 4f, eyePaint)
        canvas.drawRoundRect(RectF(scr.centerX() + spacing - eyeW / 2f, eyeY - eyeH / 2f, scr.centerX() + spacing + eyeW / 2f, eyeY + eyeH / 2f), 4f, 4f, eyePaint)
        canvas.drawCircle(scr.centerX(), scr.bottom - 10f, 2f, redBtnPaint)
    }

    private fun drawSleepyOnScreen(canvas: Canvas, scr: RectF) {
        val eyeW = scr.width() * 0.14f
        val eyeY = scr.centerY()
        val spacing = scr.width() * 0.22f
        canvas.drawRoundRect(RectF(scr.centerX() - spacing - eyeW / 2f, eyeY - 2f, scr.centerX() - spacing + eyeW / 2f, eyeY + 2f), 2f, 2f, eyePaint)
        canvas.drawRoundRect(RectF(scr.centerX() + spacing - eyeW / 2f, eyeY - 2f, scr.centerX() + spacing + eyeW / 2f, eyeY + 2f), 2f, 2f, eyePaint)
        val zRise = ((animTime * 14f) % 18f)
        canvas.drawText("zZ", scr.right - 20f, scr.top + 16f - zRise * 0.4f, sleepyZPaint)
    }

    private fun drawMusicOnScreen(canvas: Canvas, scr: RectF) {
        val spacing = scr.width() * 0.22f
        val eyeY = scr.centerY() - scr.height() * 0.14f
        drawHappyArcEye(canvas, scr.centerX() - spacing, eyeY, scr.width() * 0.08f)
        drawHappyArcEye(canvas, scr.centerX() + spacing, eyeY, scr.width() * 0.08f)

        val barCount = 6
        val eqW = scr.width() * 0.56f
        val eqLeft = scr.centerX() - eqW / 2f
        val eqBottom = scr.bottom - 7f
        val maxH = scr.height() * 0.26f
        val gap = 3f
        val barW = ((eqW - gap * (barCount - 1)) / barCount).coerceAtLeast(2.5f)
        for (i in 0 until barCount) {
            val h = maxH * (0.25f + 0.75f * abs(sin(animTime * 11f + i * 0.9f)))
            val bx = eqLeft + i * (barW + gap)
            canvas.drawRoundRect(RectF(bx, eqBottom - h, bx + barW, eqBottom), 2f, 2f, eyePaint)
        }
    }

    private fun drawChargingOnScreen(canvas: Canvas, scr: RectF) {
        val barW = scr.width() * 0.74f
        val barH = scr.height() * 0.34f
        val barLeft = scr.centerX() - barW / 2f
        val barTop = scr.centerY() - barH / 2f
        canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + barW, barTop + barH), 6f, 6f, barTrackPaint)
        val ratio = (batteryPercent / 100f).coerceIn(0.1f, 1f)
        canvas.drawRoundRect(RectF(barLeft + 2f, barTop + 2f, barLeft + 2f + (barW - 4f) * ratio, barTop + barH - 2f), 5f, 5f, chargePaint)
        canvas.drawText("⚡$batteryPercent%", scr.centerX(), barTop + barH * 0.72f, chargeTextPaint)
    }

    private fun drawWeatherOnScreen(canvas: Canvas, scr: RectF) {
        when (EmoStateBus.weatherEffect) {
            WeatherEffect.RAIN -> {
                for (i in 0 until 4) {
                    val p = ((animTime * 1.4f + i * 0.25f) % 1f)
                    val rx = scr.left + scr.width() * (0.18f + i * 0.21f)
                    val ry = scr.top + 4f + p * (scr.height() - 10f)
                    canvas.drawLine(rx, ry, rx - 2.5f, ry + 6f, rainPaint)
                }
            }
            WeatherEffect.SUNNY -> {
                if (mood == Mood.IDLE && !isMusicMode) {
                    val eyeY = scr.centerY() - scr.height() * 0.06f
                    val spacing = scr.width() * 0.22f
                    val lw = scr.width() * 0.24f
                    val lh = scr.height() * 0.25f
                    val lLens = RectF(scr.centerX() - spacing - lw / 2f, eyeY - lh / 2f, scr.centerX() - spacing + lw / 2f, eyeY + lh / 2f)
                    val rLens = RectF(scr.centerX() + spacing - lw / 2f, eyeY - lh / 2f, scr.centerX() + spacing + lw / 2f, eyeY + lh / 2f)
                    canvas.drawRoundRect(lLens, 3f, 3f, shadesPaint)
                    canvas.drawRoundRect(rLens, 3f, 3f, shadesPaint)
                    canvas.drawRoundRect(lLens, 3f, 3f, shadesRimPaint)
                    canvas.drawRoundRect(rLens, 3f, 3f, shadesRimPaint)
                }
            }
            WeatherEffect.COLD -> {
                for (i in 0 until 3) {
                    val p = ((animTime * 0.5f + i * 0.33f) % 1f)
                    val sx = scr.left + scr.width() * (0.22f + i * 0.28f)
                    val sy = scr.top + 5f + p * (scr.height() - 10f)
                    canvas.drawCircle(sx, sy, 2f, rainPaint)
                }
            }
            WeatherEffect.CLEAR -> Unit
        }
    }

    private fun drawVoiceBarsOnScreen(canvas: Canvas, scr: RectF) {
        val barCount = 5
        val wTotal = scr.width() * 0.38f
        val left = scr.centerX() - wTotal / 2f
        val cy = scr.bottom - 7f
        val gap = 3f
        val bw = ((wTotal - gap * (barCount - 1)) / barCount).coerceAtLeast(2.5f)
        for (i in 0 until barCount) {
            val bh = 3f + abs(sin(animTime * 16f + i * 1.1f)) * 8f
            val bx = left + i * (bw + gap)
            canvas.drawRoundRect(RectF(bx, cy - bh / 2f, bx + bw, cy + bh / 2f), 2f, 2f, redBtnPaint)
        }
    }

    private fun drawAccessoryOverlay(canvas: Canvas, scr: RectF) {
        when (activeAccessory) {
            VisorAccessory.NONE -> Unit
            VisorAccessory.CAT_EARS -> {
                val lEar = Path().apply {
                    moveTo(scr.left + 4f, scr.top + 2f)
                    lineTo(scr.left + 9f, scr.top - 9f)
                    lineTo(scr.left + 16f, scr.top + 2f)
                    close()
                }
                val rEar = Path().apply {
                    moveTo(scr.right - 4f, scr.top + 2f)
                    lineTo(scr.right - 9f, scr.top - 9f)
                    lineTo(scr.right - 16f, scr.top + 2f)
                    close()
                }
                canvas.drawPath(lEar, earCupPaint)
                canvas.drawPath(rEar, earCupPaint)
            }
            VisorAccessory.CROWN -> {
                val cx = scr.centerX()
                val ty = scr.top - 8f
                val by = scr.top + 1f
                val crown = Path().apply {
                    moveTo(cx - 12f, by)
                    lineTo(cx - 14f, ty)
                    lineTo(cx - 5f, ty + 4f)
                    lineTo(cx, ty - 2f)
                    lineTo(cx + 5f, ty + 4f)
                    lineTo(cx + 14f, ty)
                    lineTo(cx + 12f, by)
                    close()
                }
                canvas.drawPath(crown, dpadPaint)
            }
            VisorAccessory.HALO -> {
                val haloPaint = Paint(dpadPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                }
                canvas.drawOval(RectF(scr.centerX() - 16f, scr.top - 9f, scr.centerX() + 16f, scr.top - 3f), haloPaint)
            }
            VisorAccessory.GOGGLES -> {
                canvas.drawLine(scr.left, scr.top + 4f, scr.right, scr.top + 4f, headphonePaint)
            }
        }
    }

    private fun drawHappyArcEye(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val arcPaint = Paint(eyePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(RectF(cx - r, cy - r * 0.5f, cx + r, cy + r * 0.9f), 195f, 150f, false, arcPaint)
    }

    private fun drawDizzyEye(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val spPaint = Paint(eyePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.8f
            strokeCap = Paint.Cap.ROUND
        }
        val path = Path()
        val steps = 22
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val angle = t * 4f * PI.toFloat() + animTime * 10f
            val rad = t * r
            val x = cx + cos(angle) * rad
            val y = cy + sin(angle) * rad
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, spPaint)
    }

    private fun drawHeadphonesAndNotes(canvas: Canvas, scr: RectF) {
        canva
cat << 'EOF' > app/src/main/java/com/emofloat/companion/Bmo3DRenderer.kt
package com.emofloat.companion

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class Bmo3DRenderer(
    private val getMotion: () -> EmoBodyMotion,
    private val getTheme: () -> VisorTheme,
    private val getMusicActive: () -> Boolean,
    private val getCharging: () -> Boolean,
    private val getBattery: () -> Int,
    private val getSpeaking: () -> Boolean
) : GLSurfaceView.Renderer {

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var programId = 0
    private var posAttr = -1
    private var texAttr = -1
    private var mvpUniform = -1
    private var texUniform = -1

    private var unitCubeBuffer: FloatBuffer? = null
    private var unitTexBuffer: FloatBuffer? = null

    private var frontTextureId = 0
    private var sideTextureId = 0
    private var bodyTextureId = 0
    private var limbTextureId = 0

    private var lastFrameMs = 0L
    private var animTime = 0f
    private var lastTheme: VisorTheme? = null
    private var lastMusic = false
    private var lastCharging = false
    private var lastBattery = -1
    private var lastSpeaking = false

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec4 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;
        void main() {
            gl_Position = uMVPMatrix * aPosition;
            vTexCoord = aTexCoord;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        uniform sampler2D uTexture;
        varying vec2 vTexCoord;
        void main() {
            gl_FragColor = texture2D(uTexture, vTexCoord);
        }
    """.trimIndent()

    init {
        val cubeVerts = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f,   0.5f, -0.5f,  0.5f,   0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f,  0.5f,   0.5f,  0.5f,  0.5f,  -0.5f,  0.5f,  0.5f,
            // Back (-Z)
             0.5f, -0.5f, -0.5f,  -0.5f, -0.5f, -0.5f,  -0.5f,  0.5f, -0.5f,
             0.5f, -0.5f, -0.5f,  -0.5f,  0.5f, -0.5f,   0.5f,  0.5f, -0.5f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f,  -0.5f, -0.5f,  0.5f,  -0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f,  -0.5f,  0.5f,  0.5f,  -0.5f,  0.5f, -0.5f,
            // Right (+X)
             0.5f, -0.5f,  0.5f,   0.5f, -0.5f, -0.5f,   0.5f,  0.5f, -0.5f,
             0.5f, -0.5f,  0.5f,   0.5f,  0.5f, -0.5f,   0.5f,  0.5f,  0.5f,
            // Top (+Y)
            -0.5f,  0.5f,  0.5f,   0.5f,  0.5f,  0.5f,   0.5f,  0.5f, -0.5f,
            -0.5f,  0.5f,  0.5f,   0.5f,  0.5f, -0.5f,  -0.5f,  0.5f, -0.5f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f,   0.5f, -0.5f, -0.5f,   0.5f, -0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f,   0.5f, -0.5f,  0.5f,  -0.5f, -0.5f,  0.5f
        )

        val faceTex = floatArrayOf(
            0f, 1f,  1f, 1f,  1f, 0f,
            0f, 1f,  1f, 0f,  0f, 0f
        )
        val allTex = FloatArray(36 * 2)
        for (face in 0 until 6) {
            faceTex.copyInto(allTex, destinationOffset = face * 12)
        }

        unitCubeBuffer = ByteBuffer.allocateDirect(cubeVerts.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(cubeVerts)
                position(0)
            }

        unitTexBuffer = ByteBuffer.allocateDirect(allTex.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(allTex)
                position(0)
            }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.05f, 0.09f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vShader)
            GLES20.glAttachShader(prog, fShader)
            GLES20.glLinkProgram(prog)
        }

        posAttr = GLES20.glGetAttribLocation(programId, "aPosition")
        texAttr = GLES20.glGetAttribLocation(programId, "aTexCoord")
        mvpUniform = GLES20.glGetUniformLocation(programId, "uMVPMatrix")
        texUniform = GLES20.glGetUniformLocation(programId, "uTexture")

        rebuildTexturesIfNeeded(force = true)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = if (height > 0) width.toFloat() / height.toFloat() else 1f
        Matrix.frustumM(projMatrix, 0, -ratio, ratio, -1f, 1f, 2f, 12f)
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.25f, 4.4f, 0f, -0.1f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = android.os.SystemClock.uptimeMillis()
        if (lastFrameMs != 0L) {
            val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
            animTime += dt
        }
        lastFrameMs = now

        val theme = getTheme()
        val music = getMusicActive()
        val charging = getCharging()
        val battery = getBattery()
        val speaking = getSpeaking()
        if (theme != lastTheme || music != lastMusic || charging != lastCharging || battery != lastBattery || speaking != lastSpeaking) {
            rebuildTexturesIfNeeded(force = false)
            lastTheme = theme
            lastMusic = music
            lastCharging = charging
            lastBattery = battery
            lastSpeaking = speaking
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(programId)

        val effectiveMotion = if (music && getMotion() == EmoBodyMotion.IDLE) EmoBodyMotion.DANCE else getMotion()

        var bodyYaw = sin(animTime * 1.1f) * 14f
        var bodyPitch = 0f
        var jumpOffsetY = 0f
        var leftArmAngle = 0f
        var rightArmAngle = 0f
        var leftArmSwingZ = 0f
        var rightArmSwingZ = 0f
        var leftLegAngle = 0f
        var rightLegAngle = 0f

        when (effectiveMotion) {
            EmoBodyMotion.IDLE -> {
                jumpOffsetY = sin(animTime * 2.4f) * 0.03f
                leftArmAngle = sin(animTime * 2.4f) * 8f
                rightArmAngle = -sin(animTime * 2.4f) * 8f
            }
            EmoBodyMotion.TURN -> {
                bodyYaw = (animTime * 160f) % 360f
            }
            EmoBodyMotion.RUN -> {
                val stride = sin(animTime * 13f)
                bodyPitch = 10f
                jumpOffsetY = abs(cos(animTime * 13f)) * 0.14f
                leftLegAngle = stride * 42f
                rightLegAngle = -stride * 42f
                rightArmAngle = stride * 48f
                leftArmAngle = -stride * 48f
            }
            EmoBodyMotion.CLAP -> {
                val clapPhase = abs(sin(animTime * 8f))
                jumpOffsetY = clapPhase * 0.05f
                leftArmSwingZ = -clapPhase * 42f
                rightArmSwingZ = clapPhase * 42f
                leftArmAngle = -35f
                rightArmAngle = -35f
            }
            EmoBodyMotion.JUMP -> {
                val hop = abs(sin(animTime * 5.2f))
                jumpOffsetY = hop * 0.55f
                leftArmAngle = -hop * 55f
                rightArmAngle = -hop * 55f
                leftLegAngle = hop * 28f
                rightLegAngle = -hop * 20f
            }
            EmoBodyMotion.DANCE -> {
                val beat = sin(animTime * 8.5f)
                val groove = cos(animTime * 4.25f)
                bodyYaw = groove * 24f
                jumpOffsetY = abs(beat) * 0.18f
                leftArmAngle = -45f + beat * 35f
                rightArmAngle = -45f - beat * 35f
                leftLegAngle = beat * 26f
                rightLegAngle = -beat * 26f
            }
        }

        // 1. Main 3D BMO Chassis
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, jumpOffsetY, 0f)
        Matrix.rotateM(modelMatrix, 0, bodyYaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, bodyPitch, 1f, 0f, 0f)
        val chassisMatrix = modelMatrix.copyOf()
        Matrix.scaleM(modelMatrix, 0, 1.05f, 1.25f, 0.85f)
        drawUnitCube(frontTextureId)

        // 2. Left Arm (pivoted from chassis shoulder)
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = -0.64f,
            pivotY = 0.08f,
            pivotZ = 0f,
            rotX = leftArmAngle,
            rotZ = leftArmSwingZ,
            length = 0.58f,
            thickness = 0.14f,
            isLeg = false
        )

        // 3. Right Arm
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = 0.64f,
            pivotY = 0.08f,
            pivotZ = 0f,
            rotX = rightArmAngle,
            rotZ = rightArmSwingZ,
            length = 0.58f,
            thickness = 0.14f,
            isLeg = false
        )

        // 4. Left Leg
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = -0.26f,
            pivotY = -0.64f,
            pivotZ = 0.05f,
            rotX = leftLegAngle,
            rotZ = 0f,
            length = 0.44f,
            thickness = 0.16f,
            isLeg = true
        )

        // 5. Right Leg
        drawLimb(
            parentMatrix = chassisMatrix,
            pivotX = 0.26f,
            pivotY = -0.64f,
            pivotZ = 0.05f,
            rotX = rightLegAngle,
            rotZ = 0f,
            length = 0.44f,
            thickness = 0.16f,
            isLeg = true
        )
    }

    private fun drawLimb(
        parentMatrix: FloatArray,
        pivotX: Float,
        pivotY: Float,
        pivotZ: Float,
        rotX: Float,
        rotZ: Float,
        length: Float,
        thickness: Float,
        isLeg: Boolean
    ) {
        val m = parentMatrix.copyOf()
        Matrix.translateM(m, 0, pivotX, pivotY, pivotZ)
        Matrix.rotateM(m, 0, rotX, 1f, 0f, 0f)
        Matrix.rotateM(m, 0, rotZ, 0f, 0f, 1f)
        Matrix.translateM(m, 0, 0f, -length * 0.5f, 0f)
        Matrix.scaleM(m, 0, thickness, length, thickness)
        System.arraycopy(m, 0, modelMatrix, 0, 16)
        drawUnitCube(if (isLeg) sideTextureId else limbTextureId)
    }

    private fun drawUnitCube(textureId: Int) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(mvpUniform, 1, false, mvpMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(texUniform, 0)

        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, 0, unitCubeBuffer)

        GLES20.glEnableVertexAttribArray(texAttr)
        GLES20.glVertexAttribPointer(texAttr, 2, GLES20.GL_FLOAT, false, 0, unitTexBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)

        GLES20.glDisableVertexAttribArray(posAttr)
        GLES20.glDisableVertexAttribArray(texAttr)
    }

    private fun rebuildTexturesIfNeeded(force: Boolean) {
        val ids = IntArray(4)
        if (force || frontTextureId == 0) {
            GLES20.glGenTextures(4, ids, 0)
            frontTextureId = ids[0]
            sideTextureId = ids[1]
            bodyTextureId = ids[2]
            limbTextureId = ids[3]
        } else {
            ids[0] = frontTextureId
            ids[1] = sideTextureId
            ids[2] = bodyTextureId
            ids[3] = limbTextureId
        }

        val theme = getTheme()
        val mainColor = when (theme) {
            VisorTheme.CYAN -> Color.parseColor("#26A69A")
            VisorTheme.PINK -> Color.parseColor("#EC4899")
            VisorTheme.GREEN -> Color.parseColor("#22C55E")
            VisorTheme.AMBER -> Color.parseColor("#F59E0B")
        }
        val darkColor = Color.parseColor("#115E59")

        uploadBitmapTexture(ids[0], createFrontConsoleBitmap(mainColor))
        uploadBitmapTexture(ids[1], createSideVentBitmap(darkColor))
        uploadBitmapTexture(ids[2], createSolidBitmap(mainColor))
        uploadBitmapTexture(ids[3], createSolidBitmap(darkColor))
    }

    private fun createFrontConsoleBitmap(bodyColor: Int): Bitmap {
        val w = 256
        val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bodyColor)

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A2E")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        c.drawRect(3f, 3f, w - 3f, h - 3f, ink)

        val screen = RectF(28f, 24f, w - 28f, 132f)
        val scrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E3F6F1") }
        c.drawRoundRect(screen, 14f, 14f, scrPaint)
        c.drawRoundRect(screen, 14f, 14f, ink)

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F2A2E") }
        c.drawCircle(92f, 74f, 9f, eyePaint)
        c.drawCircle(164f, 74f, 9f, eyePaint)

        val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A2E")
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        if (getSpeaking()) {
            c.drawCircle(128f, 100f, 11f, mouthPaint)
        } else {
            c.drawArc(RectF(104f, 84f, 152f, 110f), 15f, 150f, false, mouthPaint)
        }

        // D-pad & buttons
        val dpadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FACC15") }
        c.drawRect(54f, 174f, 94f, 188f, dpadPaint)
        c.drawRect(67f, 161f, 81f, 201f, dpadPaint)
        c.drawRect(54f, 174f, 94f, 188f, ink)
        c.drawRect(67f, 161f, 81f, 201f, ink)

        val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
        val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
        val greenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22C55E") }
        c.drawCircle(186f, 184f, 14f, redPaint)
        c.drawCircle(186f, 184f, 14f, ink)
        c.drawCircle(156f, 166f, 8f, bluePaint)
        c.drawCircle(206f, 158f, 8f, greenPaint)

        return bmp
    }

    private fun createSideVentBitmap(colorInt: Int): Bitmap {
        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(colorInt)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F2A2E") }
        for (row in 0..2) {
            for (col in 0..2) {
                c.drawCircle(36f + col * 24f, 36f + row * 24f, 5f, dotPaint)
            }
        }
        return bmp
    }

    private fun createSolidBitmap(colorInt: Int): Bitmap {
        return Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(colorInt)
        }
    }

    private fun uploadBitmapTexture(texId: Int, bitmap: Bitmap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
    }

    private fun compileShader(type: Int, code: String): Int {
        return GLES20.glCreateShader(type).also { s ->
            GLES20.glShaderSource(s, code)
            GLES20.glCompileShader(s)
        }
    }
}
