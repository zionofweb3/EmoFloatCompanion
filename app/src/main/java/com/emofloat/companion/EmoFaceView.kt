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
        val motion = if (isMusicMode && EmoStateBus.currentMotion == EmoBodyMotion.IDLE) EmoBodyMotion.DANCE else EmoStateBus.currentMotion
        var bodyYawScale = 1f
        var bodyShiftX = 0f
        var bodyShiftY = 0f
        var clapOffset = 0f
        var jumpLift = 0f
        var legSwing = 0f

        when (motion) {
            EmoBodyMotion.IDLE -> {
                jumpLift = sin(animTime * 2.5f) * 2.5f
            }
            EmoBodyMotion.TURN -> {
                bodyYawScale = cos(animTime * 3.2f)
                bodyShiftX = sin(animTime * 3.2f) * 6f
            }
            EmoBodyMotion.RUN -> {
                legSwing = sin(animTime * 14f) * 10f
                jumpLift = abs(cos(animTime * 14f)) * 9f
                bodyShiftX = cos(animTime * 7f) * 4f
            }
            EmoBodyMotion.CLAP -> {
                clapOffset = abs(sin(animTime * 8.5f)) * 12f
                jumpLift = abs(sin(animTime * 8.5f)) * 4f
            }
            EmoBodyMotion.JUMP -> {
                jumpLift = abs(sin(animTime * 5.2f)) * 22f
                legSwing = sin(animTime * 5.2f) * 6f
            }
            EmoBodyMotion.DANCE -> {
                val beat = sin(animTime * 9.5f)
                val sway = cos(animTime * 4.75f) * 6f
                bodyShiftX = sway
                jumpLift = abs(beat) * 9f
                legSwing = beat * 8f
            }
        }
        canvas.translate(bodyShiftX, -jumpLift + bodyShiftY)
        if (abs(bodyYawScale) > 0.12f) {
            canvas.scale(bodyYawScale, 1f, frontRect.centerX(), frontRect.centerY())
        }

        val legY = frontBottom - 2f
        val legLen = bottomLegSpace * 0.9f
        val leftLeg = RectF(frontLeft + frontRect.width() * 0.22f, legY + legSwing * 0.4f, frontLeft + frontRect.width() * 0.36f, legY + legLen + legSwing)
        val rightLeg = RectF(frontLeft + frontRect.width() * 0.56f, legY - legSwing * 0.4f, frontLeft + frontRect.width() * 0.70f, legY + legLen - legSwing)
        canvas.drawRoundRect(leftLeg, 6f, 6f, bodySidePaint)
        canvas.drawRoundRect(leftLeg, 6f, 6f, inkOutlinePaint)
        canvas.drawRoundRect(rightLeg, 6f, 6f, bodySidePaint)
        canvas.drawRoundRect(rightLeg, 6f, 6f, inkOutlinePaint)

        val sidePoly = Path().apply {
            moveTo(frontRight, frontTop + cornerR * 0.5f)
            lineTo(frontRight + sideDepth, frontTop - topDepth + cornerR * 0.5f)
            lineTo(frontRight + sideDepth, frontBottom - topDepth - cornerR * 0.5f)
            lineTo(frontRight, frontBottom - cornerR * 0.5f)
            close()
        }
        canvas.drawPath(sidePoly, bodySidePaint)
        canvas.drawPath(sidePoly, inkOutlinePaint)

        val topPoly = Path().apply {
            moveTo(frontLeft + cornerR * 0.4f, frontTop)
            lineTo(frontLeft + sideDepth + cornerR * 0.4f, frontTop - topDepth)
            lineTo(frontRight + sideDepth, frontTop - topDepth + cornerR * 0.5f)
            lineTo(frontRight, frontTop + cornerR * 0.5f)
            close()
        }
        canvas.drawPath(topPoly, bodyTopPaint)
        canvas.drawPath(topPoly, inkOutlinePaint)

        val armY = frontTop + frontRect.height() * 0.68f
        canvas.drawLine(frontLeft, armY, frontLeft - w * 0.10f + clapOffset, armY + h * 0.09f - clapOffset * 0.5f, inkOutlinePaint)
        canvas.drawLine(frontRight + sideDepth, armY - topDepth * 0.5f, w - 2f - clapOffset, armY + h * 0.07f - clapOffset * 0.5f, inkOutlinePaint)

        canvas.drawRoundRect(frontRect, cornerR, cornerR, bodyMainPaint)
        canvas.drawRoundRect(frontRect, cornerR, cornerR, inkOutlinePaint)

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

        val btnBaseX = frontLeft + frontRect.width() * 0.72f
        val redY = controlsTop + frontRect.height() * 0.14f
        canvas.drawCircle(btnBaseX, redY, frontRect.width() * 0.065f, redBtnPaint)
        canvas.drawCircle(btnBaseX, redY, frontRect.width() * 0.065f, inkOutlinePaint)

        canvas.drawCircle(btnBaseX - frontRect.width() * 0.11f, redY - frontRect.height() * 0.06f, frontRect.width() * 0.036f, blueBtnPaint)
        canvas.drawCircle(btnBaseX + frontRect.width() * 0.08f, redY - frontRect.height() * 0.08f, frontRect.width() * 0.036f, greenBtnPaint)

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
        canvas.drawArc(RectF(scr.left - 2f, scr.top - 8f, scr.right + 2f, scr.centerY() + 4f), 180f, 180f, false, headphonePaint)
        canvas.drawRoundRect(RectF(scr.left - 7f, scr.centerY() - 8f, scr.left + 1f, scr.centerY() + 8f), 3f, 3f, earCupPaint)
        canvas.drawRoundRect(RectF(scr.right - 1f, scr.centerY() - 8f, scr.right + 7f, scr.centerY() + 8f), 3f, 3f, earCupPaint)
        val nRise = ((animTime * 20f) % 20f)
        canvas.drawText("♪", scr.right + 2f, scr.top + 8f - nRise * 0.4f, notePaint)
    }
}
