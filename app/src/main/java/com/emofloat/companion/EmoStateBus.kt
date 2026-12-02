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

data class EmoBubbleEvent(
    val sender: String,
    val preview: String,
    val appPackage: String
)

object EmoStateBus {
    private const val PREFS_NAME = "emo_float_prefs"
    private const val KEY_DOCK_PACKAGES = "dock_packages"
    private const val KEY_MANUAL_MUSIC = "manual_music_enabled"
    private const val KEY_THEME = "visor_theme"
    private const val KEY_EDGE_TUCK = "edge_tuck_enabled"

    private val bubbleListeners = CopyOnWriteArrayList<(EmoBubbleEvent) -> Unit>()
    private val powerListeners = CopyOnWriteArrayList<(Boolean, Int) -> Unit>()
    private val musicListeners = CopyOnWriteArrayList<(Boolean) -> Unit>()
    private val themeListeners = CopyOnWriteArrayList<(VisorTheme) -> Unit>()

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
    var edgeTuckEnabled: Boolean = true
        private set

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

    fun setEdgeTuck(context: Context, enabled: Boolean) {
        edgeTuckEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_EDGE_TUCK, enabled)
            .apply()
    }

    fun loadSettings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        manualMusicMode = prefs.getBoolean(KEY_MANUAL_MUSIC, false)
        edgeTuckEnabled = prefs.getBoolean(KEY_EDGE_TUCK, true)
        val themeName = prefs.getString(KEY_THEME, VisorTheme.CYAN.name) ?: VisorTheme.CYAN.name
        currentTheme = try {
            VisorTheme.valueOf(themeName)
        } catch (_: Exception) {
            VisorTheme.CYAN
        }
    }

    fun saveDockPackages(context: Context, packages: List<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DOCK_PACKAGES, packages.joinToString(","))
            .apply()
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
}
