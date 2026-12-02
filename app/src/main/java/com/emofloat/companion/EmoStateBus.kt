package com.emofloat.companion

import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

data class DockAppItem(
    val packageName: String,
    val label: String
)

data class EmoBubbleEvent(
    val sender: String,
    val preview: String,
    val appPackage: String
)

object EmoStateBus {
    private const val PREFS_NAME = "emo_float_prefs"
    private const val KEY_DOCK_PACKAGES = "dock_packages"
    private const val KEY_MUSIC_MODE = "music_mode_enabled"

    private val bubbleListeners = CopyOnWriteArrayList<(EmoBubbleEvent) -> Unit>()
    private val powerListeners = CopyOnWriteArrayList<(Boolean, Int) -> Unit>()
    private val musicListeners = CopyOnWriteArrayList<(Boolean) -> Unit>()

    @Volatile
    var isCharging: Boolean = false
        private set

    @Volatile
    var batteryPercent: Int = 100
        private set

    @Volatile
    var isMusicMode: Boolean = false
        private set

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
        listener(isMusicMode)
    }

    fun removeMusicListener(listener: (Boolean) -> Unit) {
        musicListeners.remove(listener)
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

    fun setMusicMode(context: Context, enabled: Boolean) {
        isMusicMode = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_MUSIC_MODE, enabled)
            .apply()
        for (listener in musicListeners) {
            listener(enabled)
        }
    }

    fun loadMusicMode(context: Context): Boolean {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MUSIC_MODE, false)
        isMusicMode = saved
        return saved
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
