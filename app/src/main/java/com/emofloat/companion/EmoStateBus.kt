package com.emofloat.companion

import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

enum class VisorTheme(val label: String, val primaryHex: String, val accentHex: String) {
    CYAN("Neon Cyan", "#00F0FF", "#FF5CD6"),
    PINK("Cyber Pink", "#FF4FD8", "#00F0FF"),
    GREEN("Matrix Green", "#2EFF9E", "#00E5FF"),
    AMBER("Warm Amber", "#FFB800", "#FF6B35");

    fun next(): VisorTheme {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class VisorAccessory(val label: String) {
    NONE("None"),
    CAT_EARS("Cat Ears"),
    GOGGLES("Cyber Goggles"),
    CROWN("Mini Crown"),
    HALO("Neon Halo");

    fun next(): VisorAccessory {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class WeatherEffect {
    CLEAR, SUNNY, RAIN, COLD
}

enum class EmoBodyMotion(val label: String) {
    IDLE("Idle"),
    TURN("Turn"),
    RUN("Run"),
    CLAP("Clap"),
    JUMP("Jump"),
    DANCE("Dance")
}

enum class AppContextMode {
    NEUTRAL, FOCUS, HYPED
}

data class EmoBubbleEvent(
    val sender: String,
    val preview: String,
    val appPackage: String,
    val actionUrl: String? = null
)

object EmoStateBus {
    private const val PREFS_NAME = "emo_float_prefs"
    private const val KEY_DOCK_PACKAGES = "dock_packages"
    private const val KEY_RECENT_PACKAGES = "recent_packages"
    private const val KEY_MANUAL_MUSIC = "manual_music_enabled"
    private const val KEY_THEME = "visor_theme"
    private const val KEY_ACCESSORY = "visor_accessory"
    private const val KEY_EDGE_TUCK = "edge_tuck_enabled"
    private const val KEY_CLIPBOARD_WATCH = "clipboard_watch_enabled"
    private const val KEY_SHAKE_SHUFFLE = "shake_shuffle_enabled"
    private const val KEY_BOOT_AUTOSTART = "boot_autostart_enabled"
    private const val KEY_VOICE_SPEAK = "voice_speak_enabled"
    private const val KEY_BREAK_REMINDER = "break_reminder_enabled"
    private const val KEY_GEMINI_KEY = "gemini_api_key"
    private const val KEY_SCRATCHPAD_NOTE = "scratchpad_note"
    private const val KEY_WEATHER_LAT = "weather_lat"
    private const val KEY_WEATHER_LON = "weather_lon"
    private const val KEY_MARKET_SYMBOL = "market_symbol"
    private const val KEY_MARKET_TARGET = "market_target"
    private const val KEY_MARKET_ALERTED = "market_alerted"

    private val bubbleListeners = CopyOnWriteArrayList<(EmoBubbleEvent) -> Unit>()
    private val powerListeners = CopyOnWriteArrayList<(Boolean, Int) -> Unit>()
    private val musicListeners = CopyOnWriteArrayList<(Boolean) -> Unit>()
    private val themeListeners = CopyOnWriteArrayList<(VisorTheme) -> Unit>()
    private val accessoryListeners = CopyOnWriteArrayList<(VisorAccessory) -> Unit>()

    @Volatile
    var isCharging: Boolean = false
        private set

    @Volatile
    var batteryPercent: Int = 100
        private set

    @Volatile
    var manualMusicMode: Boolean = false
        private set

    @Volatile
    var autoMediaPlaying: Boolean = false
        private set

    @Volatile
    var currentTheme: VisorTheme = VisorTheme.CYAN
        private set

    @Volatile
    var currentAccessory: VisorAccessory = VisorAccessory.NONE
        private set

    @Volatile
    var edgeTuckEnabled: Boolean = true
        private set

    @Volatile
    var clipboardWatchEnabled: Boolean = true
        private set

    @Volatile
    var shakeShuffleEnabled: Boolean = true
        private set

    @Volatile
    var autoStartOnBoot: Boolean = true
        private set

    @Volatile
    var voiceSpeakEnabled: Boolean = true
        private set

    @Volatile
    var breakReminderEnabled: Boolean = true
        private set

    @Volatile
    var isSilentShyMode: Boolean = false

    @Volatile
    var isPocketSleep: Boolean = false

    @Volatile
    var isSpeakingVoice: Boolean = false

    @Volatile
    var currentMotion: EmoBodyMotion = EmoBodyMotion.IDLE

    @Volatile
    var weatherEffect: WeatherEffect = WeatherEffect.CLEAR

    @Volatile
    var weatherTempC: String = ""

    @Volatile
    var appContextMode: AppContextMode = AppContextMode.NEUTRAL

    @Volatile
    var timerEndMillis: Long = 0L

    @Volatile
    var timerTotalMillis: Long = 0L

    val isEffectiveMusicPlaying: Boolean
        get() = manualMusicMode || autoMediaPlaying

    fun addBubbleListener(listener: (EmoBubbleEvent) -> Unit) {
        bubbleListeners.add(listener)
    }

    fun removeBubbleListener(listener: (EmoBubbleEvent) -> Unit) {
        bubbleListeners.remove(listener)
    }

    fun addPowerListener(listener: (Boolean, Int) -> Unit) {
        powerListeners.add(listener)
        listener(isCharging, batteryPercent)
    }

    fun removePowerListener(listener: (Boolean, Int) -> Unit) {
        powerListeners.remove(listener)
    }

    fun addMusicListener(listener: (Boolean) -> Unit) {
        musicListeners.add(listener)
        listener(isEffectiveMusicPlaying)
    }

    fun removeMusicListener(listener: (Boolean) -> Unit) {
        musicListeners.remove(listener)
    }

    fun addThemeListener(listener: (VisorTheme) -> Unit) {
        themeListeners.add(listener)
        listener(currentTheme)
    }

    fun removeThemeListener(listener: (VisorTheme) -> Unit) {
        themeListeners.remove(listener)
    }

    fun addAccessoryListener(listener: (VisorAccessory) -> Unit) {
        accessoryListeners.add(listener)
        listener(currentAccessory)
    }

    fun removeAccessoryListener(listener: (VisorAccessory) -> Unit) {
        accessoryListeners.remove(listener)
    }

    fun postBubble(event: EmoBubbleEvent) {
        for (listener in bubbleListeners) {
            listener(event)
        }
    }

    fun updatePower(charging: Boolean, percent: Int) {
        isCharging = charging
        batteryPercent = percent
        for (listener in powerListeners) {
            listener(charging, percent)
        }
    }

    fun setManualMusicMode(context: Context, enabled: Boolean) {
        manualMusicMode = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MANUAL_MUSIC, enabled)
            .apply()
        notifyMusicChanged()
    }

    fun setAutoMediaPlaying(playing: Boolean) {
        if (autoMediaPlaying != playing) {
            autoMediaPlaying = playing
            notifyMusicChanged()
        }
    }

    private fun notifyMusicChanged() {
        val active = isEffectiveMusicPlaying
        for (listener in musicListeners) {
            listener(active)
        }
    }

    fun setTheme(context: Context, theme: VisorTheme) {
        currentTheme = theme
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, theme.name)
            .apply()
        for (listener in themeListeners) {
            listener(theme)
        }
    }

    fun setAccessory(context: Context, accessory: VisorAccessory) {
        currentAccessory = accessory
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCESSORY, accessory.name)
            .apply()
        for (listener in accessoryListeners) {
            listener(accessory)
        }
    }

    fun setEdgeTuck(context: Context, enabled: Boolean) {
        edgeTuckEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_EDGE_TUCK, enabled).apply()
    }

    fun setClipboardWatch(context: Context, enabled: Boolean) {
        clipboardWatchEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_CLIPBOARD_WATCH, enabled).apply()
    }

    fun setShakeShuffle(context: Context, enabled: Boolean) {
        shakeShuffleEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHAKE_SHUFFLE, enabled).apply()
    }

    fun setAutoStartOnBoot(context: Context, enabled: Boolean) {
        autoStartOnBoot = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BOOT_AUTOSTART, enabled).apply()
    }

    fun setVoiceSpeak(context: Context, enabled: Boolean) {
        voiceSpeakEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_VOICE_SPEAK, enabled).apply()
    }

    fun setBreakReminder(context: Context, enabled: Boolean) {
        breakReminderEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BREAK_REMINDER, enabled).apply()
    }

    fun saveGeminiApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_GEMINI_KEY, key.trim()).apply()
    }

    fun getGeminiApiKey(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GEMINI_KEY, "").orEmpty()
    }

    fun saveScratchpadNote(context: Context, note: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SCRATCHPAD_NOTE, note).apply()
    }

    fun getScratchpadNote(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SCRATCHPAD_NOTE, "").orEmpty()
    }

    fun saveWeatherCoords(context: Context, lat: String, lon: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WEATHER_LAT, lat.trim())
            .putString(KEY_WEATHER_LON, lon.trim())
            .apply()
    }

    fun getWeatherLat(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WEATHER_LAT, "9.8965").orEmpty().ifBlank { "9.8965" }
    }

    fun getWeatherLon(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WEATHER_LON, "8.8583").orEmpty().ifBlank { "8.8583" }
    }

    fun saveMarketAlert(context: Context, symbol: String, targetPrice: Double) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MARKET_SYMBOL, symbol.trim().uppercase())
            .putFloat(KEY_MARKET_TARGET, targetPrice.toFloat())
            .putBoolean(KEY_MARKET_ALERTED, false)
            .apply()
    }

    fun getMarketSymbol(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MARKET_SYMBOL, "BTC").orEmpty().ifBlank { "BTC" }
    }

    fun getMarketTarget(context: Context): Double {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_MARKET_TARGET, 0f).toDouble()
    }

    fun isMarketAlreadyAlerted(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MARKET_ALERTED, false)
    }

    fun setMarketAlreadyAlerted(context: Context, alerted: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_MARKET_ALERTED, alerted).apply()
    }

    fun startFocusTimer(minutes: Int) {
        if (minutes <= 0) {
            timerEndMillis = 0L
            timerTotalMillis = 0L
        } else {
            val total = minutes * 60_000L
            timerTotalMillis = total
            timerEndMillis = System.currentTimeMillis() + total
        }
    }

    fun loadSettings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        manualMusicMode = prefs.getBoolean(KEY_MANUAL_MUSIC, false)
        edgeTuckEnabled = prefs.getBoolean(KEY_EDGE_TUCK, true)
        clipboardWatchEnabled = prefs.getBoolean(KEY_CLIPBOARD_WATCH, true)
        shakeShuffleEnabled = prefs.getBoolean(KEY_SHAKE_SHUFFLE, true)
        autoStartOnBoot = prefs.getBoolean(KEY_BOOT_AUTOSTART, true)
        voiceSpeakEnabled = prefs.getBoolean(KEY_VOICE_SPEAK, true)
        breakReminderEnabled = prefs.getBoolean(KEY_BREAK_REMINDER, true)

        val themeName = prefs.getString(KEY_THEME, VisorTheme.CYAN.name) ?: VisorTheme.CYAN.name
        currentTheme = try {
            VisorTheme.valueOf(themeName)
        } catch (_: Exception) {
            VisorTheme.CYAN
        }

        val accName = prefs.getString(KEY_ACCESSORY, VisorAccessory.NONE.name) ?: VisorAccessory.NONE.name
        currentAccessory = try {
            VisorAccessory.valueOf(accName)
        } catch (_: Exception) {
            VisorAccessory.NONE
        }
    }

    fun saveDockPackages(context: Context, packages: List<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_DOCK_PACKAGES, packages.joinToString(",")).apply()
    }

    fun getDockPackages(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DOCK_PACKAGES, null)
        if (raw.isNullOrBlank()) {
            return listOf(
                "com.whatsapp",
                "com.google.android.youtube",
                "com.android.chrome",
                "com.android.camera2"
            )
        }
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
    }

    fun recordRecentPackage(context: Context, pkg: String) {
        if (pkg.isBlank() || pkg == context.packageName) return
        val current = getRecentPackages(context).toMutableList()
        current.remove(pkg)
        current.add(0, pkg)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_RECENT_PACKAGES, current.take(5).joinToString(",")).apply()
    }

    fun getRecentPackages(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENT_PACKAGES, null)
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(5)
    }
}
