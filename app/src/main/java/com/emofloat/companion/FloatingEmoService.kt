package com.emofloat.companion

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.hypot

class FloatingEmoService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var emoFaceView: EmoFaceView
    private lateinit var emoParams: WindowManager.LayoutParams

    private var bubbleView: LinearLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var dockView: LinearLayout? = null
    private var dockParams: WindowManager.LayoutParams? = null
    private var isDockVisible = false

    private val uiHandler = Handler(Looper.getMainLooper())
    private var hideBubbleRunnable: Runnable? = null

    private var lastFrameNanos = 0L
    private var isRunningLoop = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunningLoop) return
            if (lastFrameNanos != 0L) {
                val dt = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                emoFaceView.stepAnimation(dt)
                emoFaceView.invalidate()
            }
            lastFrameNanos = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else EmoStateBus.batteryPercent
            EmoStateBus.updatePower(charging, pct)
        }
    }

    private val bubbleListener: (EmoBubbleEvent) -> Unit = { event ->
        uiHandler.post { showNotificationBubble(event) }
    }

    private val powerListener: (Boolean, Int) -> Unit = { charging, pct ->
        uiHandler.post { emoFaceView.setPowerState(charging, pct) }
    }

    private val musicListener: (Boolean) -> Unit = { enabled ->
        uiHandler.post { emoFaceView.setMusicMode(enabled) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundWithNotification()

        EmoStateBus.loadMusicMode(this)
        createEmoOverlay()
        createBubbleOverlay()
        createDockOverlay()

        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        EmoStateBus.addBubbleListener(bubbleListener)
        EmoStateBus.addPowerListener(powerListener)
        EmoStateBus.addMusicListener(musicListener)

        isRunningLoop = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onDestroy() {
        isRunningLoop = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        uiHandler.removeCallbacksAndMessages(null)

        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
        }
        EmoStateBus.removeBubbleListener(bubbleListener)
        EmoStateBus.removePowerListener(powerListener)
        EmoStateBus.removeMusicListener(musicListener)

        removeViewSafely(emoFaceView)
        bubbleView?.let { removeViewSafely(it) }
        dockView?.let { removeViewSafely(it) }
        super.onDestroy()
    }

    private fun startForegroundWithNotification() {
        val channelId = "emo_float_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                getString(R.string.emo_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.emo_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }.setContentTitle(getString(R.string.emo_running_title))
            .setContentText(getString(R.string.emo_running_text))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    private fun overlayLayoutParams(
        widthPx: Int,
        heightPx: Int,
        xPx: Int,
        yPx: Int,
        focusable: Boolean = false
    ): WindowManager.LayoutParams {
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }

        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = xPx
            y = yPx
        }
    }

    private fun createEmoOverlay() {
        val sizePx = dp(96)
        emoFaceView = EmoFaceView(this).apply {
            layoutParams = FrameLayout.LayoutParams(sizePx, sizePx)
        }
        emoParams = overlayLayoutParams(sizePx, sizePx, dp(40), dp(180))

        var downRawX = 0f
        var downRawY = 0f
        var initialX = 0
        var initialY = 0
        var lastRawX = 0f
        var lastRawY = 0f
        var lastEventTime = 0L
        var movedDistance = 0f

        emoFaceView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastEventTime = event.eventTime
                    initialX = emoParams.x
                    initialY = emoParams.y
                    movedDistance = 0f
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    movedDistance = hypot((event.rawX - downRawX).toDouble(), (event.rawY - downRawY).toDouble()).toFloat()

                    val dtMs = (event.eventTime - lastEventTime).coerceAtLeast(1L)
                    val vx = ((event.rawX - lastRawX) / dtMs) * 1000f
                    val vy = ((event.rawY - lastRawY) / dtMs) * 1000f

                    emoParams.x = (initialX + dx).coerceAtLeast(0)
                    emoParams.y = (initialY + dy).coerceAtLeast(0)
                    emoFaceView.setDragTilt(vx, vy)

                    if (hypot(vx.toDouble(), vy.toDouble()) > 2600.0) {
                        emoFaceView.triggerMood(EmoFaceView.Mood.DIZZY, 1800L)
                    }

                    windowManager.updateViewLayout(emoFaceView, emoParams)
                    if (isDockVisible) positionDockNearEmo()

                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastEventTime = event.eventTime
                    true
                }

                MotionEvent.ACTION_UP -> {
                    emoFaceView.setDragTilt(0f, 0f)
                    if (movedDistance < dp(10)) {
                        v.performClick()
                        toggleAppDock()
                    } else if (abs(emoParams.x - initialX) < dp(18) && abs(emoParams.y - initialY) < dp(18)) {
                        emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 2000L)
                    }
                    true
                }

                else -> false
            }
        }

        windowManager.addView(emoFaceView, emoParams)
    }

    private fun createBubbleOverlay() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundResource(R.drawable.bg_bubble)
            visibility = View.GONE
        }

        val senderTv = TextView(this).apply {
            tag = "sender"
            setTextColor(0xFF00F0FF.toInt())
            textSize = 12f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val bodyTv = TextView(this).apply {
            tag = "body"
            setTextColor(0xFFF3F7FF.toInt())
            textSize = 13f
            maxLines = 2
        }

        container.addView(senderTv)
        container.addView(bodyTv)

        bubbleParams = overlayLayoutParams(dp(220), WindowManager.LayoutParams.WRAP_CONTENT, dp(144), dp(180))
        bubbleView = container
        windowManager.addView(bubbleView, bubbleParams)
    }

    private fun showNotificationBubble(event: EmoBubbleEvent) {
        val bubble = bubbleView ?: return
        val params = bubbleParams ?: return

        emoFaceView.triggerMood(EmoFaceView.Mood.SURPRISED, 3000L)

        bubble.findViewWithTag<TextView>("sender")?.text = event.sender
        bubble.findViewWithTag<TextView>("body")?.text = event.preview

        bubble.setOnClickListener {
            launchPackage(event.appPackage)
            bubble.visibility = View.GONE
        }

        val metrics = resources.displayMetrics
        val bubbleWidth = dp(220)
        params.x = if (emoParams.x + emoFaceView.width + bubbleWidth + dp(12) < metrics.widthPixels) {
            emoParams.x + emoFaceView.width + dp(8)
        } else {
            (emoParams.x - bubbleWidth - dp(8)).coerceAtLeast(dp(8))
        }
        params.y = emoParams.y.coerceIn(dp(24), (metrics.heightPixels - dp(120)).coerceAtLeast(dp(24)))

        bubble.visibility = View.VISIBLE
        windowManager.updateViewLayout(bubble, params)

        hideBubbleRunnable?.let { uiHandler.removeCallbacks(it) }
        val hideTask = Runnable { bubble.visibility = View.GONE }
        hideBubbleRunnable = hideTask
        uiHandler.postDelayed(hideTask, 4200L)
    }

    private fun createDockOverlay() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(0xEB101622.toInt())
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), 0x8800F0FF.toInt())
            }
            visibility = View.GONE
        }

        dockParams = overlayLayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            dp(144),
            dp(180)
        )
        dockView = bar
        windowManager.addView(dockView, dockParams)
    }

    private fun rebuildDockItems() {
        val bar = dockView ?: return
        bar.removeAllViews()

        val pm = packageManager
        val packages = EmoStateBus.getDockPackages(this)

        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg) ?: continue
            val appInfo = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (_: Exception) {
                continue
            }

            val slot = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(7), dp(4), dp(7), dp(4))
                setOnClickListener {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launchIntent)
                    toggleAppDock(forceClose = true)
                }
            }

            val icon = ImageView(this).apply {
                setImageDrawable(pm.getApplicationIcon(appInfo))
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            }

            val label = TextView(this).apply {
                text = pm.getApplicationLabel(appInfo).toString().take(8)
                setTextColor(0xFFEAF6FF.toInt())
                textSize = 10f
                maxLines = 1
            }

            slot.addView(icon)
            slot.addView(label)
            bar.addView(slot)
        }

        if (bar.childCount == 0) {
            val emptyTv = TextView(this).apply {
                text = "Set dock apps in EMO Float"
                setTextColor(0xFF00F0FF.toInt())
                textSize = 11f
                setPadding(dp(8), dp(6), dp(8), dp(6))
                setOnClickListener {
                    startActivity(Intent(this@FloatingEmoService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    toggleAppDock(forceClose = true)
                }
            }
            bar.addView(emptyTv)
        }
    }

    private fun positionDockNearEmo() {
        val bar = dockView ?: return
        val params = dockParams ?: return
        bar.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)

        val metrics = resources.displayMetrics
        val dockW = bar.measuredWidth.coerceAtLeast(dp(140))
        val dockH = bar.measuredHeight.coerceAtLeast(dp(56))

        params.x = if (emoParams.x + emoFaceView.width + dockW + dp(10) < metrics.widthPixels) {
            emoParams.x + emoFaceView.width + dp(6)
        } else {
            (emoParams.x - dockW - dp(6)).coerceAtLeast(dp(8))
        }
        params.y = (emoParams.y + (emoFaceView.height - dockH) / 2)
            .coerceIn(dp(24), (metrics.heightPixels - dockH - dp(24)).coerceAtLeast(dp(24)))

        windowManager.updateViewLayout(bar, params)
    }

    private fun toggleAppDock(forceClose: Boolean = false) {
        val bar = dockView ?: return
        if (isDockVisible || forceClose) {
            isDockVisible = false
            bar.visibility = View.GONE
        } else {
            rebuildDockItems()
            positionDockNearEmo()
            isDockVisible = true
            bar.visibility = View.VISIBLE
            emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 1600L)
        }
    }

    private fun launchPackage(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            Toast.makeText(this, "App not installed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeViewSafely(view: View) {
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
