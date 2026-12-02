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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class EmoFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class Mood {
        IDLE, HAPPY, SURPRISED, DIZZY
    }

    private val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#000000")
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3800F0FF")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00F0FF")
        style = Paint.Style.FILL
        setShadowLayer(14f, 0f, 0f, Color.parseColor("#00F0FF"))
    }

    private val chargePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2EFF9E")
        style = Paint.Style.FILL
        setShadowLayer(12f, 0f, 0f, Color.parseColor("#2EFF9E"))
    }

    private val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#24FFFFFF")
        style = Paint.Style.FILL
    }

    private val headphonePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5CD6")
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
        setShadowLayer(12f, 0f, 0f, Color.parseColor("#FF5CD6"))
    }

    private val earCupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5CD6")
        style = Paint.Style.FILL
    }

    private val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF8AE2")
        textSize = 26f
        isFakeBoldText = true
    }

    private val chargeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8FFF5")
        textSize = 21f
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
    private var animTime = 0f
    private var moodResetRunnable: Runnable? = null
    private val uiHandler = Handler(Looper.getMainLooper())

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        scheduleNextBlink()
        scheduleNextGlance()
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
        targetPupilX = (vx / 600f).coerceIn(-1f, 1f) * 10f
        targetPupilY = (vy / 600f).coerceIn(-1f, 1f) * 8f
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
            if (mood == Mood.IDLE && !isCharging) {
                targetPupilX = Random.nextFloat() * 18f - 9f
                targetPupilY = Random.nextFloat() * 12f - 6f
            }
            scheduleNextGlance()
        }, delay)
    }

    fun stepAnimation(dtSeconds: Float) {
        animTime += dtSeconds
        pupilOffsetX += (targetPupilX - pupilOffsetX) * 0.18f
        pupilOffsetY += (targetPupilY - pupilOffsetY) * 0.18f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val pad = if (isMusicMode) 18f else 10f
        val headRect = RectF(pad, pad + 6f, w - pad, h - pad + 4f)
        val cornerRadius = headRect.width() * 0.28f

        canvas.save()

        if (isMusicMode) {
            val beat = sin(animTime * 9.5f)
            val sway = cos(animTime * 4.75f) * 4.5f
            val bobY = -kotlin.math.abs(beat) * 7f
            canvas.translate(sway, bobY)
            canvas.rotate(sway * 0.8f, headRect.centerX(), headRect.centerY())
        }

        canvas.drawRoundRect(headRect, cornerRadius, cornerRadius, visorPaint)
        borderPaint.color = when {
            isCharging -> Color.parseColor("#552EFF9E")
            isMusicMode -> Color.parseColor("#66FF5CD6")
            else -> Color.parseColor("#3800F0FF")
        }
        canvas.drawRoundRect(headRect, cornerRadius, cornerRadius, borderPaint)

        when {
            isCharging -> drawChargingDisplay(canvas, headRect)
            isMusicMode -> drawMusicVibingFace(canvas, headRect)
            else -> drawStandardFace(canvas, headRect)
        }

        if (isMusicMode) {
            drawHeadphonesAndNotes(canvas, headRect)
        }

        canvas.restore()
    }

    private fun drawStandardFace(canvas: Canvas, head: RectF) {
        val eyeW = head.width() * 0.17f
        val baseEyeH = when {
            isBlinking -> 3f
            mood == Mood.SURPRISED -> head.height() * 0.27f
            mood == Mood.HAPPY -> head.height() * 0.11f
            else -> head.height() * 0.22f
        }
        val eyeY = head.centerY() - head.height() * 0.08f + pupilOffsetY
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
        val eqWidth = head.width() * 0.56f
        val eqLeft = head.centerX() - eqWidth / 2f
        val eqBottom = head.bottom - head.height() * 0.13f
        val maxBarH = head.height() * 0.20f
        val gap = 5f
        val barW = ((eqWidth - gap * (barCount - 1)) / barCount).coerceAtLeast(4f)

        for (i in 0 until barCount) {
            val wave = kotlin.math.abs(sin(animTime * 11f + i * 0.9f))
            val barH = (maxBarH * (0.25f + 0.75f * wave)).coerceAtLeast(5f)
            val bx = eqLeft + i * (barW + gap)
            val rect = RectF(bx, eqBottom - barH, bx + barW, eqBottom)
            canvas.drawRoundRect(rect, 3f, 3f, eyePaint)
        }
    }

    private fun drawChargingDisplay(canvas: Canvas, head: RectF) {
        val spacing = head.width() * 0.21f
        val eyeY = head.centerY() - head.height() * 0.15f
        val boltSize = head.width() * 0.18f

        drawBoltIcon(canvas, head.centerX() - spacing, eyeY, boltSize)
        drawBoltIcon(canvas, head.centerX() + spacing, eyeY, boltSize)

        val barWidth = head.width() * 0.68f
        val barHeight = head.height() * 0.21f
        val barLeft = head.centerX() - barWidth / 2f
        val barTop = head.bottom - head.height() * 0.31f
        val trackRect = RectF(barLeft, barTop, barLeft + barWidth, barTop + barHeight)

        canvas.drawRoundRect(trackRect, 10f, 10f, barTrackPaint)

        val animatedPulse = (sin(animTime * 5f) * 0.03f)
        val fillRatio = ((batteryPercent / 100f) + animatedPulse).coerceIn(0.08f, 1f)
        val fillRect = RectF(barLeft + 2f, barTop + 2f, barLeft + 2f + (barWidth - 4f) * fillRatio, barTop + barHeight - 2f)
        canvas.drawRoundRect(fillRect, 8f, 8f, chargePaint)

        canvas.drawText("⚡ $batteryPercent%", head.centerX(), barTop + barHeight * 0.72f, chargeTextPaint)

        for (i in 0 until 3) {
            val progress = ((animTime * 0.7f + i * 0.33f) % 1f)
            val sparkX = head.left + head.width() * (0.2f + i * 0.3f) + sin(animTime * 8f + i) * 6f
            val sparkY = head.top + head.height() * (0.75f - progress * 0.6f)
            canvas.drawCircle(sparkX, sparkY, 3.2f * (1f - progress * 0.5f), chargePaint)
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
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
        }
        val rect = RectF(cx - r, cy - r * 0.5f, cx + r, cy + r * 0.9f)
        canvas.drawArc(rect, 195f, 150f, false, arcPaint)
    }

    private fun drawDizzyEye(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val spiralPaint = Paint(eyePaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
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
            head.left - 4f,
            head.top - 14f,
            head.right + 4f,
            head.centerY() + 8f
        )
        canvas.drawArc(bandRect, 180f, 180f, false, headphonePaint)

        val cupW = 14f
        val cupH = 34f
        val cupY = head.centerY() - cupH / 2f
        canvas.drawRoundRect(RectF(head.left - cupW + 2f, cupY, head.left + 4f, cupY + cupH), 7f, 7f, earCupPaint)
        canvas.drawRoundRect(RectF(head.right - 4f, cupY, head.right + cupW - 2f, cupY + cupH), 7f, 7f, earCupPaint)

        val noteRise = ((animTime * 28f) % 36f)
        canvas.drawText("♪", head.right + 4f, head.top + 14f - noteRise * 0.5f, notePaint)
    }
}
