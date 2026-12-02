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
        IDLE, HAPPY, SURPRISED, DIZZY, SHY, THINKING
    }

    private var activeTheme = VisorTheme.CYAN

    private val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#000000")
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4400F0FF")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00F0FF")
        style = Paint.Style.FILL
        setShadowLayer(11f, 0f, 0f, Color.parseColor("#00F0FF"))
    }

    private val chargePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2EFF9E")
        style = Paint.Style.FILL
        setShadowLayer(10f, 0f, 0f, Color.parseColor("#2EFF9E"))
    }

    private val timerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFB800")
        style = Paint.Style.FILL
        setShadowLayer(8f, 0f, 0f, Color.parseColor("#FFB800"))
    }

    private val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#28FFFFFF")
        style = Paint.Style.FILL
    }

    private val headphonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5CD6")
        style = Paint.Style.STROKE
        strokeWidth = 5.5f
        strokeCap = Paint.Cap.ROUND
        setShadowLayer(10f, 0f, 0f, Color.parseColor("#FF5CD6"))
    }

    private val earCupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5CD6")
        style = Paint.Style.FILL
    }

    private val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF8AE2")
        textSize = 20f
        isFakeBoldText = true
    }

    private val sleepyZPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 18f
        isFakeBoldText = true
    }

    private val chargeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8FFF5")
        textSize = 16f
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
        scheduleNextBlink()
        scheduleNextGlance()
        scheduleIdleMiniGame()
    }

    fun applyTheme(theme: VisorTheme) {
        activeTheme = theme
        val primaryColor = Color.parseColor(theme.primaryHex)
        val accentColor = Color.parseColor(theme.accentHex)

        eyePaint.color = primaryColor
        eyePaint.setShadowLayer(11f, 0f, 0f, primaryColor)

        headphonePaint.color = accentColor
        headphonePaint.setShadowLayer(10f, 0f, 0f, accentColor)
        earCupPaint.color = accentColor
        notePaint.color = accentColor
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
        targetPupilX = (vx / 600f).coerceIn(-1f, 1f) * 8f
        targetPupilY = (vy / 600f).coerceIn(-1f, 1f) * 6f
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
                targetPupilX = Random.nextFloat() * 14f - 7f
                targetPupilY = Random.nextFloat() * 10f - 5f
            }
            scheduleNextGlance()
        }, delay)
    }

    private fun scheduleIdleMiniGame() {
        val delay = Random.nextLong(11000L, 20000L)
        uiHandler.postDelayed({
            if (mood == Mood.IDLE && !isCharging && !isMusicMode && !EmoStateBus.isSilentShyMode) {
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
        animTime += dtSeconds
        if (isChasingDot) {
            targetPupilX = cos(animTime * 4.2f) * 11f
            targetPupilY = sin(animTime * 6.4f) * 7f
        } else if (mood == Mood.THINKING) {
            targetPupilX = sin(animTime * 5.5f) * 9f
            targetPupilY = -5f
        }
        pupilOffsetX += (targetPupilX - pupilOffsetX) * 0.20f
        pupilOffsetY += (targetPupilY - pupilOffsetY) * 0.20f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = if (isMusicMode) 14f else 8f
        val headRect = RectF(pad, pad + 5f, w - pad, h - pad + 3f)
        val cornerRadius = headRect.width() * 0.28f
        val isLowBatterySleepy = !isCharging && batteryPercent <= 15 && mood == Mood.IDLE

        canvas.save()

        if (isMusicMode && !isCharging) {
            val beat = sin(animTime * 9.5f)
            val sway = cos(animTime * 4.75f) * 3.5f
            val bobY = -abs(beat) * 5.5f
            canvas.translate(sway, bobY)
            canvas.rotate(sway * 0.8f, headRect.centerX(), headRect.centerY())
        }

        canvas.drawRoundRect(headRect, cornerRadius, cornerRadius, visorPaint)

        val primaryColor = Color.parseColor(activeTheme.primaryHex)
        val accentColor = Color.parseColor(activeTheme.accentHex)
        borderPaint.color = when {
            isCharging -> Color.parseColor("#662EFF9E")
            isMusicMode -> Color.argb(110, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            EmoStateBus.isSilentShyMode -> Color.parseColor("#5594A3B8")
            else -> Color.argb(75, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
        }
        canvas.drawRoundRect(headRect, cornerRadius, cornerRadius, borderPaint)

        when {
            isCharging -> drawChargingDisplay(canvas, headRect)
            isMusicMode -> drawMusicVibingFace(canvas, headRect)
            isLowBatterySleepy -> drawSleepyLowBatteryFace(canvas, headRect)
            EmoStateBus.isSilentShyMode && mood == Mood.IDLE -> drawSilentShyFace(canvas, headRect)
            else -> drawStandardFace(canvas, headRect)
        }

        if (isChasingDot && !isCharging && !isMusicMode) {
            val dotX = headRect.centerX() + cos(animTime * 4.2f) * (headRect.width() * 0.30f)
            val dotY = headRect.centerY() + sin(animTime * 6.4f) * (headRect.height() * 0.24f)
            canvas.drawCircle(dotX, dotY, 3.2f, earCupPaint)
        }

        // Focus timer progress bar along bottom edge when active
        val remaining = EmoStateBus.timerEndMillis - System.currentTimeMillis()
        if (remaining > 0L && EmoStateBus.timerTotalMillis > 0L && !isCharging) {
            val ratio = (remaining.toFloat() / EmoStateBus.timerTotalMillis.toFloat()).coerceIn(0f, 1f)
            val barW = headRect.width() * 0.64f
            val barLeft = headRect.centerX() - barW / 2f
            val barTop = headRect.bottom - 9f
            canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + barW, barTop + 3.5f), 2f, 2f, barTrackPaint)
            canvas.drawRoundRect(RectF(barLeft, barTop, barLeft + barW * ratio, barTop + 3.5f), 2f, 2f, timerPaint)
        }

        if (isMusicMode && !isCharging) {
            drawHeadphonesAndNotes(canvas, headRect)
        }

        canvas.restore()
    }

    private fun drawStandardFace(canvas: Canvas, head: RectF) {
        val contextScaleH = when (EmoStateBus.appContextMode) {
            AppContextMode.FOCUS -> 0.82f
            AppContextMode.HYPED -> 1.12f
            AppContextMode.NEUTRAL -> 1.0f
        }
        val eyeW = head.width() * 0.17f
        val baseEyeH = when {
            isBlinking -> 2.5f
            mood == Mood.SURPRISED -> head.height() * 0.27f
            mood == Mood.HAPPY -> head.height() * 0.11f
            mood == Mood.THINKING -> head.height() * 0.15f
            else -> head.height() * 0.22f * contextScaleH
        }
        val eyeY = head.centerY() - head.height() * 0.06f + pupilOffsetY
        val spacing = head.width() * 0.21f
        val leftX = head.centerX() - spacing + pupilOffsetX
        val rightX = head.centerX() + spacing + pupilOffsetX

        if (mood == Mood.DIZZY) {
            drawDizzyEye(canvas, leftX, eyeY, eyeW * 0.55f)
            drawDizzyEye(canvas, rightX, eyeY, eyeW * 0.55f)
            return
        }

        if (mood == Mood.HAPPY && !isBlinking) {
            drawHappyArcEye(canvas, leftX, eyeY, eyeW * 0.62f)
            drawHappyArcEye(canvas, rightX, eyeY, eyeW * 0.62f)
            return
        }

        val leftRect = RectF(leftX - eyeW / 2f, eyeY - baseEyeH / 2f, leftX + eyeW / 2f, eyeY + baseEyeH / 2f)
        val rightRect = RectF(rightX - eyeW / 2f, eyeY - baseEyeH / 2f, rightX + eyeW / 2f, eyeY + baseEyeH / 2f)
        canvas.drawRoundRect(leftRect, eyeW * 0.45f, eyeW * 0.45f, eyePaint)
        canvas.drawRoundRect(rightRect, eyeW * 0.45f, eyeW * 0.45f, eyePaint)
    }

    private fun drawSilentShyFace(canvas: Canvas, head: RectF) {
        val eyeW = head.width() * 0.15f
        val eyeH = if (isBlinking) 2.5f else head.height() * 0.13f
        val eyeY = head.centerY() + 2f + pupilOffsetY * 0.4f
        val spacing = head.width() * 0.20f

        val leftRect = RectF(head.centerX() - spacing - eyeW / 2f, eyeY - eyeH / 2f, head.centerX() - spacing + eyeW / 2f, eyeY + eyeH / 2f)
        val rightRect = RectF(head.centerX() + spacing - eyeW / 2f, eyeY - eyeH / 2f, head.centerX() + spacing + eyeW / 2f, eyeY + eyeH / 2f)
        canvas.drawRoundRect(leftRect, eyeW * 0.4f, eyeW * 0.4f, eyePaint)
        canvas.drawRoundRect(rightRect, eyeW * 0.4f, eyeW * 0.4f, eyePaint)

        // Small "shh" dot indicator below center
        canvas.drawCircle(head.centerX(), head.bottom - 14f, 2.5f, earCupPaint)
    }

    private fun drawSleepyLowBatteryFace(canvas: Canvas, head: RectF) {
        val eyeW = head.width() * 0.20f
        val eyeH = head.height() * 0.07f
        val droop = sin(animTime * 2.2f) * 2f
        val eyeY = head.centerY() + droop
        val spacing = head.width() * 0.21f

        val leftRect = RectF(head.centerX() - spacing - eyeW / 2f, eyeY - eyeH / 2f, head.centerX() - spacing + eyeW / 2f, eyeY + eyeH / 2f)
        val rightRect = RectF(head.centerX() + spacing - eyeW / 2f, eyeY - eyeH / 2f, head.centerX() + spacing + eyeW / 2f, eyeY + eyeH / 2f)
        canvas.drawRoundRect(leftRect, 4f, 4f, eyePaint)
        canvas.drawRoundRect(rightRect, 4f, 4f, eyePaint)

        val zRise = ((animTime * 16f) % 24f)
        canvas.drawText("zZ", head.right - 26f, head.top + 22f - zRise * 0.5f, sleepyZPaint)
    }

    private fun drawMusicVibingFace(canvas: Canvas, head: RectF) {
        val spacing = head.width() * 0.21f
        val eyeY = head.centerY() - head.height() * 0.14f
        val radius = head.width() * 0.11f

        if (isBlinking) {
            val lRect = RectF(head.centerX() - spacing - radius, eyeY - 2f, head.centerX() - spacing + radius, eyeY + 2f)
            val rRect = RectF(head.centerX() + spacing - radius, eyeY - 2f, head.centerX() + spacing + radius, eyeY + 2f)
            canvas.drawRoundRect(lRect, 2f, 2f, eyePaint)
            canvas.drawRoundRect(rRect, 2f, 2f, eyePaint)
        } else {
            drawHappyArcEye(canvas, head.centerX() - spacing, eyeY, radius)
            drawHappyArcEye(canvas, head.centerX() + spacing, eyeY, radius)
        }

        val barCount = 7
        val eqWidth = head.width() * 0.58f
        val eqLeft = head.centerX() - eqWidth / 2f
        val eqBottom = head.bottom - head.height() * 0.13f
        val maxBarH = head.height() * 0.21f
        val gap = 4f
        val barW = ((eqWidth - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)

        for (i in 0 until barCount) {
            val wave = abs(sin(animTime * 11f + i * 0.9f))
            val barH = (maxBarH * (0.25f + 0.75f * wave)).coerceAtLeast(4f)
            val bx = eqLeft + i * (barW + gap)
            val rect = RectF(bx, eqBottom - barH, bx + barW, eqBottom)
            canvas.drawRoundRect(rect, 2.5f, 2.5f, eyePaint)
        }
    }

    private fun drawChargingDisplay(canvas: Canvas, head: RectF) {
        val spacing = head.width() * 0.21f
        val eyeY = head.centerY() - head.height() * 0.15f
        val boltSize = head.width() * 0.18f

        drawBoltIcon(canvas, head.centerX() - spacing, eyeY, boltSize)
        drawBoltIcon(canvas, head.centerX() + spacing, eyeY, boltSize)

        val barWidth = head.width() * 0.70f
        val barHeight = head.height() * 0.22f
        val barLeft = head.centerX() - barWidth / 2f
        val barTop = head.bottom - head.height() * 0.31f
        val trackRect = RectF(barLeft, barTop, barLeft + barWidth, barTop + barHeight)

        canvas.drawRoundRect(trackRect, 8f, 8f, barTrackPaint)

        val animatedPulse = sin(animTime * 5f) * 0.03f
        val fillRatio = ((batteryPercent / 100f) + animatedPulse).coerceIn(0.08f, 1f)
        val fillRect = RectF(barLeft + 2f, barTop + 2f, barLeft + 2f + (barWidth - 4f) * fillRatio, barTop + barHeight - 2f)
        canvas.drawRoundRect(fillRect, 6f, 6f, chargePaint)

        canvas.drawText("⚡$batteryPercent%", head.centerX(), barTop + barHeight * 0.74f, chargeTextPaint)

        for (i in 0 until 3) {
            val progress = ((animTime * 0.7f + i * 0.33f) % 1f)
            val sparkX = head.left + head.width() * (0.2f + i * 0.3f) + sin(animTime * 8f + i) * 5f
            val sparkY = head.top + head.height() * (0.75f - progress * 0.6f)
            canvas.drawCircle(sparkX, sparkY, 2.6f * (1f - progress * 0.5f), chargePaint)
        }
    }

    private fun drawBoltIcon(canvas: Canvas, cx: Float, cy: Float, size: Float) {
        val half = size * 0.5f
        val path = Path().apply {
            moveTo(cx + half * 0.2f, cy - half)
            lineTo(cx - half * 0.65f, cy + half * 0.08f)
            lineTo(cx - half * 0.05f, cy + half * 0.08f)
            lineTo(cx - half * 0.25f, cy + half)
            lineTo(cx + half * 0.65f, cy - half * 0.08f)
            lineTo(cx + half * 0.05f, cy - half * 0.08f)
            close()
        }
        canvas.drawPath(path, chargePaint)
    }

    private fun drawHappyArcEye(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val arcPaint = Paint(eyePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            strokeCap = Paint.Cap.ROUND
        }
        val rect = RectF(cx - r, cy - r * 0.5f, cx + r, cy + r * 0.9f)
        canvas.drawArc(rect, 195f, 150f, false, arcPaint)
    }

    private fun drawDizzyEye(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val spiralPaint = Paint(eyePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }
        val path = Path()
        val steps = 28
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val angle = t * 4.5f * PI.toFloat() + animTime * 10f
            val rad = t * r
            val x = cx + cos(angle) * rad
            val y = cy + sin(angle) * rad
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, spiralPaint)
    }

    private fun drawHeadphonesAndNotes(canvas: Canvas, head: RectF) {
        val bandRect = RectF(
            head.left - 3f,
            head.top - 11f,
            head.right + 3f,
            head.centerY() + 6f
        )
        canvas.drawArc(bandRect, 180f, 180f, false, headphonePaint)

        val cupW = 11f
        val cupH = 26f
        val cupY = head.centerY() - cupH / 2f
        canvas.drawRoundRect(RectF(head.left - cupW + 2f, cupY, head.left + 3f, cupY + cupH), 5.5f, 5.5f, earCupPaint)
        canvas.drawRoundRect(RectF(head.right - 3f, cupY, head.right + cupW - 2f, cupY + cupH), 5.5f, 5.5f, earCupPaint)

        val noteRise = ((animTime * 24f) % 28f)
        canvas.drawText("♪", head.right + 2f, head.top + 12f - noteRise * 0.5f, notePaint)
    }
}
