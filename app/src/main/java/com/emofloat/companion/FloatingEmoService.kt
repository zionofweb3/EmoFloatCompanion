package com.emofloat.companion

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

class FloatingEmoService : Service(), SensorEventListener {

    private lateinit var windowManager: WindowManager
    private lateinit var emoFaceView: EmoFaceView
    private lateinit var emoParams: WindowManager.LayoutParams

    private var bubbleView: LinearLayout? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var dockView: LinearLayout? = null
    private var dockParams: WindowManager.LayoutParams? = null
    private var isDockVisible = false
    private var showRecentTab = false

    private var panelView: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var isPanelVisible = false

    private val uiHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var hideBubbleRunnable: Runnable? = null
    private var idleTuckRunnable: Runnable? = null
    private var longPressRunnable: Runnable? = null
    private var isTucked = false
    private var lastTapTime = 0L
    private var rapidTapCount = 0
    private var lastClipText = ""
    private var lastShakeTime = 0L
    private var isTorchOn = false

    private var screenSessionStartMillis = System.currentTimeMillis()
    private var breakAlertSentForSession = false
    private var lastWeatherPollMillis = 0L
    private var lastMarketPollMillis = 0L

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeMediaControllers: List<MediaController> = emptyList()
    private var sensorManager: SensorManager? = null
    private var clipboardManager: ClipboardManager? = null

    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    private var lastFrameNanos = 0L
    private var isRunningLoop = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunningLoop) return
            if (!EmoStateBus.isPocketSleep) {
                if (lastFrameNanos != 0L) {
                    val dt = ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    emoFaceView.stepAnimation(dt)
                    emoFaceView.invalidate()
                }
                lastFrameNanos = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val periodicMonitorRunnable = object : Runnable {
        override fun run() {
            if (!isRunningLoop) return
            checkSilentAndDndState()
            checkFocusTimerCompletion()
            checkForegroundAppContext()
            checkScreenTimeBreakReminder()
            pollWeatherIfDue()
            pollMarketIfDue()
            uiHandler.postDelayed(this, 3000L)
        }
    }

    private val mediaControllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            evaluateActiveMediaPlayback()
        }
    }

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindMediaControllers(controllers ?: emptyList())
    }

    private val clipChangedListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!EmoStateBus.clipboardWatchEnabled) return@OnPrimaryClipChangedListener
        val clip = clipboardManager?.primaryClip ?: return@OnPrimaryClipChangedListener
        if (clip.itemCount <= 0) return@OnPrimaryClipChangedListener
        val text = clip.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
        if (text.isEmpty() || text == lastClipText) return@OnPrimaryClipChangedListener
        lastClipText = text

        val urlMatch = Regex("(https?://\\S+)").find(text)?.value
        untuckVisorIfNeeded()
        showNotificationBubble(
            EmoBubbleEvent(
                sender = if (urlMatch != null) "Copied Link" else "Clipboard Ready",
                preview = text.take(64),
                appPackage = "",
                actionUrl = urlMatch
            )
        )
    }

    private val systemEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else EmoStateBus.batteryPercent
                    EmoStateBus.updatePower(charging, pct)
                }

                Intent.ACTION_SCREEN_ON -> {
                    screenSessionStartMillis = System.currentTimeMillis()
                    breakAlertSentForSession = false
                }

                Intent.ACTION_SCREEN_OFF -> {
                    breakAlertSentForSession = false
                }

                Intent.ACTION_USER_PRESENT -> {
                    screenSessionStartMillis = System.currentTimeMillis()
                    breakAlertSentForSession = false
                    untuckVisorIfNeeded()
                    emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 2600L)
                    if (!EmoStateBus.isSilentShyMode) {
                        val weatherTag = if (EmoStateBus.weatherTempC.isNotEmpty()) " (${EmoStateBus.weatherTempC})" else ""
                        showNotificationBubble(
                            EmoBubbleEvent(
                                sender = "EMO$weatherTag",
                                preview = buildUnlockGreeting(),
                                appPackage = ""
                            )
                        )
                    }
                    scheduleIdleTuck()
                }
            }
        }
    }

    private val bubbleListener: (EmoBubbleEvent) -> Unit = { event ->
        uiHandler.post {
            if (EmoStateBus.isSilentShyMode && event.appPackage.isNotEmpty()) {
                emoFaceView.triggerMood(EmoFaceView.Mood.SHY, 1800L)
            } else {
                untuckVisorIfNeeded()
                showNotificationBubble(event)
                scheduleIdleTuck()
            }
        }
    }

    private val powerListener: (Boolean, Int) -> Unit = { charging, pct ->
        uiHandler.post { emoFaceView.setPowerState(charging, pct) }
    }

    private val musicListener: (Boolean) -> Unit = { enabled ->
        uiHandler.post { emoFaceView.setMusicMode(enabled) }
    }

    private val themeListener: (VisorTheme) -> Unit = { theme ->
        uiHandler.post { emoFaceView.applyTheme(theme) }
    }

    private val accessoryListener: (VisorAccessory) -> Unit = { acc ->
        uiHandler.post { emoFaceView.applyAccessory(acc) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundWithNotification()

        EmoStateBus.loadSettings(this)
        createEmoOverlay()
        createBubbleOverlay()
        createDockOverlay()
        createInteractivePanelOverlay()
        initVoiceAndSpeech()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(systemEventReceiver, filter)

        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipChangedListener)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { accel ->
            sensorManager?.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
        }
        sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let { prox ->
            sensorManager?.registerListener(this, prox, SensorManager.SENSOR_DELAY_NORMAL)
        }

        EmoStateBus.addBubbleListener(bubbleListener)
        EmoStateBus.addPowerListener(powerListener)
        EmoStateBus.addMusicListener(musicListener)
        EmoStateBus.addThemeListener(themeListener)
        EmoStateBus.addAccessoryListener(accessoryListener)

        setupAutoMediaDetection()

        isRunningLoop = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
        uiHandler.post(periodicMonitorRunnable)
        scheduleIdleTuck()
    }

    override fun onDestroy() {
        isRunningLoop = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        uiHandler.removeCallbacksAndMessages(null)
        ioExecutor.shutdownNow()

        try {
            unregisterReceiver(systemEventReceiver)
        } catch (_: Exception) {
        }
        try {
            clipboardManager?.removePrimaryClipChangedListener(clipChangedListener)
        } catch (_: Exception) {
        }
        try {
            sensorManager?.unregisterListener(this)
        } catch (_: Exception) {
        }
        try {
            speechRecognizer?.destroy()
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        cleanupAutoMediaDetection()

        EmoStateBus.removeBubbleListener(bubbleListener)
        EmoStateBus.removePowerListener(powerListener)
        EmoStateBus.removeMusicListener(musicListener)
        EmoStateBus.removeThemeListener(themeListener)
        EmoStateBus.removeAccessoryListener(accessoryListener)

        removeViewSafely(emoFaceView)
        bubbleView?.let { removeViewSafely(it) }
        dockView?.let { removeViewSafely(it) }
        panelView?.let { removeViewSafely(it) }
        super.onDestroy()
    }

    private fun initVoiceAndSpeech() {
        textToSpeech = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.US
                textToSpeech?.setPitch(1.22f)
                textToSpeech?.setSpeechRate(1.06f)
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        EmoStateBus.isSpeakingVoice = true
                    }

                    override fun onDone(utteranceId: String?) {
                        EmoStateBus.isSpeakingVoice = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        EmoStateBus.isSpeakingVoice = false
                    }
                })
                ttsReady = true
            }
        }
    }

    private fun speakOutLoud(text: String) {
        if (!EmoStateBus.voiceSpeakEnabled || !ttsReady || EmoStateBus.isSilentShyMode) return
        val clean = text.replace(Regex("[*#`]"), "").take(220)
        textToSpeech?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "emo_tts_${System.currentTimeMillis()}")
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent?) {
        when (event?.sensor?.type) {
            Sensor.TYPE_PROXIMITY -> {
                val maxRange = event.sensor.maximumRange
                val near = event.values[0] < maxRange && event.values[0] < 3.5f
                if (EmoStateBus.isPocketSleep != near) {
                    EmoStateBus.isPocketSleep = near
                    uiHandler.post { emoFaceView.invalidate() }
                }
            }

            Sensor.TYPE_ACCELEROMETER -> {
                if (!EmoStateBus.shakeShuffleEnabled || EmoStateBus.isPocketSleep) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
                if (gForce > 2.45) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeTime > 1600L) {
                        lastShakeTime = now
                        uiHandler.post {
                            untuckVisorIfNeeded()
                            toggleAppDock(forceClose = true)
                            closeInteractivePanel()
                            bubbleView?.visibility = View.GONE
                            val nextTheme = EmoStateBus.currentTheme.next()
                            EmoStateBus.setTheme(this, nextTheme)
                            emoFaceView.triggerMood(EmoFaceView.Mood.DIZZY, 1800L)
                            scheduleIdleTuck()
                        }
                    }
                }
            }
        }
    }

    private fun buildUnlockGreeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning! Ready to roll."
            in 12..16 -> "Afternoon grind! Tap me anytime."
            in 17..21 -> "Evening vibes! What's the move?"
            else -> "Late night session! I'm awake."
        }
    }

    private fun checkSilentAndDndState() {
        val audio = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerSilent = audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndActive = nm?.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        EmoStateBus.isSilentShyMode = ringerSilent || dndActive
    }

    private fun checkScreenTimeBreakReminder() {
        if (!EmoStateBus.breakReminderEnabled || breakAlertSentForSession || EmoStateBus.isSilentShyMode) return
        val elapsedMinutes = (System.currentTimeMillis() - screenSessionStartMillis) / 60_000L
        if (elapsedMinutes >= 60L) {
            breakAlertSentForSession = true
            untuckVisorIfNeeded()
            emoFaceView.triggerMood(EmoFaceView.Mood.SHY, 3200L)
            showNotificationBubble(
                EmoBubbleEvent(
                    sender = "Break Check (1h)",
                    preview = "Been locked in for an hour—grab some water & rest your eyes!",
                    appPackage = ""
                )
            )
        }
    }

    private fun checkFocusTimerCompletion() {
        val end = EmoStateBus.timerEndMillis
        if (end > 0L && System.currentTimeMillis() >= end) {
            EmoStateBus.startFocusTimer(0)
            untuckVisorIfNeeded()
            emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 3500L)
            showNotificationBubble(
                EmoBubbleEvent(
                    sender = "Focus Timer",
                    preview = "Time's up! Take a quick breather.",
                    appPackage = ""
                )
            )
        }
    }

    private fun checkForegroundAppContext() {
        try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000L, now)
            val recent = stats?.maxByOrNull { it.lastTimeUsed }?.packageName.orEmpty()
            EmoStateBus.appContextMode = when {
                recent.contains("chrome") || recent.contains("docs") || recent.contains("pdf") || recent.contains("note") -> AppContextMode.FOCUS
                recent.contains("game") || recent.contains("youtube") || recent.contains("spotify") || recent.contains("tiktok") -> AppContextMode.HYPED
                else -> AppContextMode.NEUTRAL
            }
        } catch (_: Exception) {
            EmoStateBus.appContextMode = AppContextMode.NEUTRAL
        }
    }

    private fun pollWeatherIfDue() {
        val now = System.currentTimeMillis()
        if (now - lastWeatherPollMillis < 30 * 60_000L) return
        lastWeatherPollMillis = now
        val lat = EmoStateBus.getWeatherLat(this)
        val lon = EmoStateBus.getWeatherLon(this)
        ioExecutor.execute {
            try {
                val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val cw = JSONObject(raw).getJSONObject("current_weather")
                val temp = cw.getDouble("temperature")
                val code = cw.getInt("weathercode")
                val isDay = cw.optInt("is_day", 1) == 1
                EmoStateBus.weatherTempC = "${temp.toInt()}°C"
                EmoStateBus.weatherEffect = when {
                    code in 51..67 || code in 80..82 || code >= 95 -> WeatherEffect.RAIN
                    temp <= 15.0 -> WeatherEffect.COLD
                    isDay && code in 0..2 -> WeatherEffect.SUNNY
                    else -> WeatherEffect.CLEAR
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun pollMarketIfDue() {
        val target = EmoStateBus.getMarketTarget(this)
        if (target <= 0.0 || EmoStateBus.isMarketAlreadyAlerted(this)) return
        val now = System.currentTimeMillis()
        if (now - lastMarketPollMillis < 5 * 60_000L) return
        lastMarketPollMillis = now
        val symbol = EmoStateBus.getMarketSymbol(this)
        ioExecutor.execute {
            try {
                val coinId = when (symbol) {
                    "ETH" -> "ethereum"
                    "SOL" -> "solana"
                    "XAU", "GOLD", "XAUUSD" -> "pax-gold"
                    else -> "bitcoin"
                }
                val url = URL("https://api.coingecko.com/api/v3/simple/price?ids=$coinId&vs_currencies=usd")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val price = JSONObject(raw).getJSONObject(coinId).getDouble("usd")
                if (price >= target) {
                    EmoStateBus.setMarketAlreadyAlerted(this, true)
                    uiHandler.post {
                        untuckVisorIfNeeded()
                        emoFaceView.triggerMood(EmoFaceView.Mood.SURPRISED, 4000L)
                        showNotificationBubble(
                            EmoBubbleEvent(
                                sender = "$symbol Alert",
                                preview = "$symbol hit $${String.format(Locale.US, "%.2f", price)} (target $$target)",
                                appPackage = ""
                            )
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun toggleFlashlight() {
        try {
            val camMgr = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = camMgr.cameraIdList.firstOrNull { id ->
                camMgr.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            isTorchOn = !isTorchOn
            camMgr.setTorchMode(cameraId, isTorchOn)
            emoFaceView.triggerMood(if (isTorchOn) EmoFaceView.Mood.SURPRISED else EmoFaceView.Mood.HAPPY, 1400L)
            Toast.makeText(this, if (isTorchOn) "Flashlight ON" else "Flashlight OFF", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Flashlight unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupAutoMediaDetection() {
        try {
            mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val listenerComponent = ComponentName(this, EmoNotificationListener::class.java)
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsChangedListener, listenerComponent)
            val current = mediaSessionManager?.getActiveSessions(listenerComponent) ?: emptyList()
            bindMediaControllers(current)
        } catch (_: Exception) {
        }
    }

    private fun cleanupAutoMediaDetection() {
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            for (controller in activeMediaControllers) {
                controller.unregisterCallback(mediaControllerCallback)
            }
            activeMediaControllers = emptyList()
        } catch (_: Exception) {
        }
    }

    private fun bindMediaControllers(controllers: List<MediaController>) {
        for (old in activeMediaControllers) {
            try {
                old.unregisterCallback(mediaControllerCallback)
            } catch (_: Exception) {
            }
        }
        activeMediaControllers = controllers
        for (controller in controllers) {
            try {
                controller.registerCallback(mediaControllerCallback, uiHandler)
            } catch (_: Exception) {
            }
        }
        evaluateActiveMediaPlayback()
    }

    private fun evaluateActiveMediaPlayback() {
        val isAnyPlaying = activeMediaControllers.any {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        }
        EmoStateBus.setAutoMediaPlaying(isAnyPlaying)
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
            .setSmallIcon(R.drawable.ic_emo_notif)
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
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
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
        val sizePx = dp(74)
        emoFaceView = EmoFaceView(this).apply {
            layoutParams = FrameLayout.LayoutParams(sizePx, sizePx)
        }
        emoParams = overlayLayoutParams(sizePx, sizePx, 0, dp(180))

        var downRawX = 0f
        var downRawY = 0f
        var initialX = 0
        var initialY = 0
        var lastRawX = 0f
        var lastRawY = 0f
        var lastEventTime = 0L
        var movedDistance = 0f
        var strokePathDistance = 0f
        var longPressTriggered = false

        emoFaceView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    idleTuckRunnable?.let { uiHandler.removeCallbacks(it) }
                    untuckVisorIfNeeded()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastEventTime = event.eventTime
                    initialX = emoParams.x
                    initialY = emoParams.y
                    movedDistance = 0f
                    strokePathDistance = 0f
                    longPressTriggered = false

                    longPressRunnable?.let { uiHandler.removeCallbacks(it) }
                    val lpTask = Runnable {
                        if (movedDistance < dp(10)) {
                            longPressTriggered = true
                            toggleAppDock(forceClose = true)
                            openInteractivePanel(isAiChat = false)
                        }
                    }
                    longPressRunnable = lpTask
                    uiHandler.postDelayed(lpTask, 520L)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val stepDist = hypot((event.rawX - lastRawX).toDouble(), (event.rawY - lastRawY).toDouble()).toFloat()
                    strokePathDistance += stepDist
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    movedDistance = hypot((event.rawX - downRawX).toDouble(), (event.rawY - downRawY).toDouble()).toFloat()
                    if (movedDistance >= dp(10)) {
                        longPressRunnable?.let { uiHandler.removeCallbacks(it) }
                    }

                    // Gentle circular rubbing without moving far triggers Love/Petting mood
                    if (movedDistance < dp(16) && strokePathDistance > dp(45)) {
                        emoFaceView.triggerMood(EmoFaceView.Mood.LOVE, 2200L)
                    } else {
                        val dtMs = (event.eventTime - lastEventTime).coerceAtLeast(1L)
                        val vx = ((event.rawX - lastRawX) / dtMs) * 1000f
                        val vy = ((event.rawY - lastRawY) / dtMs) * 1000f

                        val metrics = resources.displayMetrics
                        emoParams.x = (initialX + dx).coerceIn(0, (metrics.widthPixels - emoParams.width).coerceAtLeast(0))
                        emoParams.y = (initialY + dy).coerceIn(dp(20), (metrics.heightPixels - emoParams.height - dp(20)).coerceAtLeast(dp(20)))
                        emoFaceView.setDragTilt(vx, vy)

                        if (hypot(vx.toDouble(), vy.toDouble()) > 2500.0) {
                            emoFaceView.triggerMood(EmoFaceView.Mood.DIZZY, 1800L)
                        }

                        windowManager.updateViewLayout(emoFaceView, emoParams)
                        if (isDockVisible) positionDockNearEmo()
                    }

                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    lastEventTime = event.eventTime
                    true
                }

                MotionEvent.ACTION_UP -> {
                    longPressRunnable?.let { uiHandler.removeCallbacks(it) }
                    emoFaceView.setDragTilt(0f, 0f)
                    if (longPressTriggered) {
                        return@setOnTouchListener true
                    }
                    if (strokePathDistance > dp(45) && movedDistance < dp(16)) {
                        emoFaceView.triggerMood(EmoFaceView.Mood.LOVE, 2400L)
                    } else if (movedDistance < dp(10)) {
                        v.performClick()
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 280L) {
                            rapidTapCount++
                            if (rapidTapCount >= 3) {
                                rapidTapCount = 0
                                toggleAppDock(forceClose = true)
                                emoFaceView.triggerMood(EmoFaceView.Mood.ANNOYED, 2200L)
                                val metrics = resources.displayMetrics
                                emoParams.y = (emoParams.y + dp(60)).coerceIn(dp(40), (metrics.heightPixels - dp(120)).coerceAtLeast(dp(40)))
                                windowManager.updateViewLayout(emoFaceView, emoParams)
                            } else {
                                val nextTheme = EmoStateBus.currentTheme.next()
                                EmoStateBus.setTheme(this, nextTheme)
                                emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 1400L)
                                Toast.makeText(this, "Theme: ${nextTheme.label}", Toast.LENGTH_SHORT).show()
                            }
                            lastTapTime = now
                        } else {
                            rapidTapCount = 1
                            lastTapTime = now
                            toggleAppDock()
                        }
                    } else {
                        snapToNearestEdge()
                    }
                    scheduleIdleTuck()
                    true
                }

                else -> false
            }
        }

        windowManager.addView(emoFaceView, emoParams)
    }

    private fun snapToNearestEdge() {
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - emoParams.width).coerceAtLeast(0)
        val targetX = if (emoParams.x + emoParams.width / 2 < metrics.widthPixels / 2) 0 else maxX
        animateVisorX(emoParams.x, targetX)
    }

    private fun scheduleIdleTuck() {
        idleTuckRunnable?.let { uiHandler.removeCallbacks(it) }
        if (!EmoStateBus.edgeTuckEnabled) return
        val task = Runnable {
            if (isDockVisible || isPanelVisible || bubbleView?.visibility == View.VISIBLE) {
                scheduleIdleTuck()
                return@Runnable
            }
            val metrics = resources.displayMetrics
            val tuckOffset = (emoParams.width * 0.34f).toInt()
            val isLeft = emoParams.x + emoParams.width / 2 < metrics.widthPixels / 2
            val targetX = if (isLeft) -tuckOffset else (metrics.widthPixels - emoParams.width + tuckOffset)
            isTucked = true
            animateVisorX(emoParams.x, targetX)
        }
        idleTuckRunnable = task
        uiHandler.postDelayed(task, 4200L)
    }

    private fun untuckVisorIfNeeded() {
        if (!isTucked) return
        isTucked = false
        val metrics = resources.displayMetrics
        val isLeft = emoParams.x + emoParams.width / 2 < metrics.widthPixels / 2
        val targetX = if (isLeft) 0 else (metrics.widthPixels - emoParams.width).coerceAtLeast(0)
        animateVisorX(emoParams.x, targetX)
    }

    private fun animateVisorX(startX: Int, endX: Int) {
        if (startX == endX) return
        ValueAnimator.ofInt(startX, endX).apply {
            duration = 200L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                emoParams.x = anim.animatedValue as Int
                try {
                    windowManager.updateViewLayout(emoFaceView, emoParams)
                    if (isDockVisible) positionDockNearEmo()
                } catch (_: Exception) {
                }
            }
            start()
        }
    }

    private fun createBubbleOverlay() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(7), dp(11), dp(7))
            setBackgroundResource(R.drawable.bg_bubble)
            visibility = View.GONE
        }

        val senderTv = TextView(this).apply {
            tag = "sender"
            setTextColor(0xFF00F0FF.toInt())
            textSize = 11.5f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val bodyTv = TextView(this).apply {
            tag = "body"
            setTextColor(0xFFF3F7FF.toInt())
            textSize = 12.5f
            maxLines = 3
        }

        container.addView(senderTv)
        container.addView(bodyTv)

        bubbleParams = overlayLayoutParams(dp(210), WindowManager.LayoutParams.WRAP_CONTENT, dp(84), dp(180))
        bubbleView = container
        windowManager.addView(bubbleView, bubbleParams)
    }

    private fun showNotificationBubble(event: EmoBubbleEvent) {
        val bubble = bubbleView ?: return
        val params = bubbleParams ?: return

        emoFaceView.triggerMood(EmoFaceView.Mood.SURPRISED, 2800L)

        bubble.findViewWithTag<TextView>("sender")?.text = event.sender
        bubble.findViewWithTag<TextView>("body")?.text = event.preview

        bubble.setOnClickListener {
            when {
                !event.actionUrl.isNullOrBlank() -> {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(event.actionUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                    }
                }
                event.appPackage.isNotBlank() -> launchPackage(event.appPackage)
            }
            bubble.visibility = View.GONE
        }

        val metrics = resources.displayMetrics
        val bubbleWidth = dp(210)
        val visorWidth = emoParams.width
        params.x = if (emoParams.x + visorWidth + bubbleWidth + dp(10) < metrics.widthPixels) {
            emoParams.x + visorWidth + dp(6)
        } else {
            (emoParams.x - bubbleWidth - dp(6)).coerceAtLeast(dp(8))
        }
        params.y = emoParams.y.coerceIn(dp(24), (metrics.heightPixels - dp(120)).coerceAtLeast(dp(24)))

        bubble.visibility = View.VISIBLE
        windowManager.updateViewLayout(bubble, params)

        hideBubbleRunnable?.let { uiHandler.removeCallbacks(it) }
        val hideTask = Runnable {
            bubble.visibility = View.GONE
            scheduleIdleTuck()
        }
        hideBubbleRunnable = hideTask
        uiHandler.postDelayed(hideTask, 4500L)
    }

    private fun createDockOverlay() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(8), dp(9), dp(8))
            background = GradientDrawable().apply {
                setColor(0xF0101622.toInt())
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0x8800F0FF.toInt())
            }
            visibility = View.GONE
        }

        dockParams = overlayLayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            dp(84),
            dp(180)
        )
        dockView = container
        windowManager.addView(dockView, dockParams)
    }

    private fun rebuildDockItems() {
        val root = dockView ?: return
        root.removeAllViews()

        fun makeChip(label: String, active: Boolean = false, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                textSize = 10f
                setTextColor(if (active) 0xFF0A0E17.toInt() else 0xFF00F0FF.toInt())
                setPadding(dp(6), dp(3), dp(6), dp(3))
                background = GradientDrawable().apply {
                    setColor(if (active) 0xFF00F0FF.toInt() else 0x2200F0FF)
                    cornerRadius = dp(9).toFloat()
                }
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(4) }
                layoutParams = lp
                setOnClickListener { onClick() }
            }
        }

        // Row 1: Favs | Recent | Note | AI
        val topStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(5))
        }
        topStrip.addView(makeChip("Favs", !showRecentTab) {
            showRecentTab = false
            rebuildDockItems()
            positionDockNearEmo()
        })
        topStrip.addView(makeChip("Recent", showRecentTab) {
            showRecentTab = true
            rebuildDockItems()
            positionDockNearEmo()
        })
        topStrip.addView(makeChip("Note") {
            toggleAppDock(forceClose = true)
            openInteractivePanel(isAiChat = false)
        })
        topStrip.addView(makeChip("AI") {
            toggleAppDock(forceClose = true)
            openInteractivePanel(isAiChat = true)
        })
        root.addView(topStrip)

        // Row 2: 15m Timer | Torch | Wi-Fi | Hat
        val toolStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        toolStrip.addView(makeChip("15m") {
            EmoStateBus.startFocusTimer(15)
            toggleAppDock(forceClose = true)
            Toast.makeText(this, "15-min focus timer started", Toast.LENGTH_SHORT).show()
        })
        toolStrip.addView(makeChip(if (isTorchOn) "Torch:ON" else "Torch", isTorchOn) {
            toggleFlashlight()
            rebuildDockItems()
        })
        toolStrip.addView(makeChip("Wi-Fi") {
            toggleAppDock(forceClose = true)
            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        toolStrip.addView(makeChip("Move") {
            val all = EmoBodyMotion.entries
            val next = all[(all.indexOf(EmoStateBus.currentMotion) + 1) % all.size]
            EmoStateBus.currentMotion = next
            Toast.makeText(this, "Motion: ${next.label}", Toast.LENGTH_SHORT).show()
        })
        toolStrip.addView(makeChip("Hat") {
            val nextAcc = EmoStateBus.currentAccessory.next()
            EmoStateBus.setAccessory(this, nextAcc)
            Toast.makeText(this, "Accessory: ${nextAcc.label}", Toast.LENGTH_SHORT).show()
        })
        root.addView(toolStrip)

        // Row 3: App icons
        val appsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val pm = packageManager
        val packages = if (showRecentTab) {
            EmoStateBus.getRecentPackages(this)
        } else {
            EmoStateBus.getDockPackages(this)
        }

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
                setPadding(dp(6), dp(3), dp(6), dp(3))
                setOnClickListener {
                    EmoStateBus.recordRecentPackage(this@FloatingEmoService, pkg)
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launchIntent)
                    toggleAppDock(forceClose = true)
                }
            }

            val icon = ImageView(this).apply {
                setImageDrawable(pm.getApplicationIcon(appInfo))
                layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            }

            val label = TextView(this).apply {
                text = pm.getApplicationLabel(appInfo).toString().take(8)
                setTextColor(0xFFEAF6FF.toInt())
                textSize = 9.5f
                maxLines = 1
            }

            slot.addView(icon)
            slot.addView(label)
            appsRow.addView(slot)
        }

        if (appsRow.childCount == 0) {
            val emptyTv = TextView(this).apply {
                text = if (showRecentTab) "No recent apps launched via EMO yet" else "Set dock apps in EMO Float"
                setTextColor(0xFFA7B7D1.toInt())
                textSize = 11f
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            appsRow.addView(emptyTv)
        }

        root.addView(appsRow)
    }

    private fun positionDockNearEmo() {
        val bar = dockView ?: return
        val params = dockParams ?: return
        bar.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)

        val metrics = resources.displayMetrics
        val dockW = bar.measuredWidth.coerceAtLeast(dp(185))
        val dockH = bar.measuredHeight.coerceAtLeast(dp(105))
        val visorW = emoParams.width

        params.x = if (emoParams.x + visorW + dockW + dp(10) < metrics.widthPixels) {
            emoParams.x + visorW + dp(6)
        } else {
            (emoParams.x - dockW - dp(6)).coerceAtLeast(dp(8))
        }
        params.y = (emoParams.y + (emoParams.height - dockH) / 2)
            .coerceIn(dp(24), (metrics.heightPixels - dockH - dp(24)).coerceAtLeast(dp(24)))

        windowManager.updateViewLayout(bar, params)
    }

    private fun toggleAppDock(forceClose: Boolean = false) {
        val bar = dockView ?: return
        if (isDockVisible || forceClose) {
            isDockVisible = false
            bar.visibility = View.GONE
            scheduleIdleTuck()
        } else {
            closeInteractivePanel()
            rebuildDockItems()
            positionDockNearEmo()
            isDockVisible = true
            bar.visibility = View.VISIBLE
            emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 1600L)
        }
    }

    private fun createInteractivePanelOverlay() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(0xF50B101B.toInt())
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0xAA00F0FF.toInt())
            }
            visibility = View.GONE
        }

        panelParams = overlayLayoutParams(
            dp(265),
            WindowManager.LayoutParams.WRAP_CONTENT,
            dp(36),
            dp(120),
            focusable = true
        )
        panelView = panel
        windowManager.addView(panelView, panelParams)
    }

    private fun openInteractivePanel(isAiChat: Boolean) {
        val panel = panelView ?: return
        val params = panelParams ?: return
        panel.removeAllViews()

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = if (isAiChat) "Ask EMO (Voice / Text)" else "EMO Quick Scratchpad"
            setTextColor(0xFF00F0FF.toInt())
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeTv = TextView(this).apply {
            text = "✕"
            setTextColor(0xFFA7B7D1.toInt())
            textSize = 15f
            setPadding(dp(8), dp(2), dp(4), dp(2))
            setOnClickListener { closeInteractivePanel() }
        }
        headerRow.addView(titleTv)
        headerRow.addView(closeTv)
        panel.addView(headerRow)

        val replyTv = TextView(this).apply {
            setTextColor(0xFFE2E8F0.toInt())
            textSize = 12f
            setPadding(0, dp(6), 0, dp(6))
            visibility = if (isAiChat) View.VISIBLE else View.GONE
            text = "Type or tap Mic to talk with EMO."
        }
        panel.addView(replyTv)

        val inputEt = EditText(this).apply {
            hint = if (isAiChat) "Ask anything..." else "Jot a quick note or reminder..."
            setHintTextColor(0xFF64748B.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 13f
            minLines = 2
            maxLines = 4
            if (!isAiChat) {
                setText(EmoStateBus.getScratchpadNote(this@FloatingEmoService))
            }
        }
        panel.addView(inputEt)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val actionBtn = Button(this).apply {
            text = if (isAiChat) "Send" else "Save & Close"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val text = inputEt.text.toString().trim()
                if (!isAiChat) {
                    EmoStateBus.saveScratchpadNote(this@FloatingEmoService, text)
                    emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 1600L)
                    Toast.makeText(this@FloatingEmoService, "Note saved", Toast.LENGTH_SHORT).show()
                    closeInteractivePanel()
                } else if (text.isNotEmpty()) {
                    sendPromptToGemini(text, replyTv)
                }
            }
        }
        btnRow.addView(actionBtn)

        if (isAiChat) {
            val micBtn = Button(this).apply {
                text = "🎙 Mic"
                setOnClickListener {
                    startVoiceListening(inputEt, replyTv)
                }
            }
            btnRow.addView(micBtn)
        }

        panel.addView(btnRow)

        val metrics = resources.displayMetrics
        params.x = ((metrics.widthPixels - dp(265)) / 2).coerceAtLeast(dp(12))
        params.y = dp(110)

        isPanelVisible = true
        panel.visibility = View.VISIBLE
        windowManager.updateViewLayout(panel, params)
    }

    private fun startVoiceListening(inputEt: EditText, replyTv: TextView) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            replyTv.text = "Speech recognition unavailable on this device."
            return
        }
        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        replyTv.text = "Listening..."
                        emoFaceView.triggerMood(EmoFaceView.Mood.SURPRISED, 4000L)
                    }
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() {
                        replyTv.text = "Processing..."
                    }
                    override fun onError(error: Int) {
                        replyTv.text = "Didn't catch that (grant Mic permission in app)."
                    }
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (spoken.isNotBlank()) {
                            inputEt.setText(spoken)
                            sendPromptToGemini(spoken, replyTv)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            replyTv.text = "Grant Microphone permission in EMO Float settings."
        }
    }

    private fun sendPromptToGemini(text: String, replyTv: TextView) {
        replyTv.text = "Thinking..."
        emoFaceView.triggerMood(EmoFaceView.Mood.THINKING, 8000L)
        queryGeminiForEmo(text) { answer ->
            replyTv.text = answer
            emoFaceView.triggerMood(EmoFaceView.Mood.HAPPY, 2500L)
            speakOutLoud(answer)
        }
    }

    private fun closeInteractivePanel() {
        val panel = panelView ?: return
        isPanelVisible = false
        panel.visibility = View.GONE
        scheduleIdleTuck()
    }

    private fun queryGeminiForEmo(prompt: String, onResult: (String) -> Unit) {
        val apiKey = EmoStateBus.getGeminiApiKey(this)
        if (apiKey.isBlank()) {
            onResult("Add your Gemini API key inside the EMO Float app first!")
            return
        }
        ioExecutor.execute {
            val responseText = try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    doOutput = true
                }
                val payload = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("text", "You are EMO, a tiny witty floating screen companion on an Android phone. Reply concisely in 1-2 short sentences: $prompt")
                                })
                            })
                        })
                    })
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                val json = JSONObject(raw)
                val candidates = json.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    candidates.getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text")
                        .trim()
                } else {
                    json.optJSONObject("error")?.optString("message") ?: "No response from Gemini."
                }
            } catch (e: Exception) {
                "Offline or API error: ${e.message ?: "check connection"}"
            }
            uiHandler.post { onResult(responseText) }
        }
    }

    private fun launchPackage(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            EmoStateBus.recordRecentPackage(this, pkg)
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
