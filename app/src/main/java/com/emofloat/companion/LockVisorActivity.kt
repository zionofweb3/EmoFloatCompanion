package com.emofloat.companion

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.GradientDrawable
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class LockVisorActivity : AppCompatActivity() {

    private lateinit var glSurfaceView: GLSurfaceView
    private var previousBrightness = -1f

    private val unplugReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_POWER_DISCONNECTED) {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EmoStateBus.loadSettings(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val attrs = window.attributes
        previousBrightness = attrs.screenBrightness
        attrs.screenBrightness = 0.22f
        window.attributes = attrs

        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        }

        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(
                Bmo3DRenderer(
                    getMotion = { EmoStateBus.currentMotion },
                    getTheme = { EmoStateBus.currentTheme },
                    getMusicActive = { EmoStateBus.isEffectiveMusicPlaying },
                    getCharging = { EmoStateBus.isCharging },
                    getBattery = { EmoStateBus.batteryPercent },
                    getSpeaking = { EmoStateBus.isSpeakingVoice }
                )
            )
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val dimShield = View(this).apply {
            setBackgroundColor(0x66000000.toInt())
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = false
            isFocusable = false
        }

        val controlsBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(12, 12, 12, 12)
        }

        for (motion in EmoBodyMotion.entries) {
            val chip = TextView(this).apply {
                text = motion.label
                textSize = 12f
                setTextColor(0xFF0A0E17.toInt())
                setPadding(22, 12, 22, 12)
                background = GradientDrawable().apply {
                    setColor(0xFF00F0FF.toInt())
                    cornerRadius = 24f
                }
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = 10 }
                layoutParams = lp
                setOnClickListener {
                    EmoStateBus.currentMotion = motion
                }
            }
            controlsBar.addView(chip)
        }

        val scrollBar = HorizontalScrollView(this).apply {
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = 36 }
            layoutParams = lp
            addView(controlsBar)
        }

        val exitBtn = TextView(this).apply {
            text = "Exit Visor"
            textSize = 12f
            setTextColor(0xFF94A3B8.toInt())
            setPadding(28, 14, 28, 14)
            background = GradientDrawable().apply {
                setColor(0x66111827)
                cornerRadius = 24f
            }
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = 36
                rightMargin = 28
            }
            layoutParams = lp
            setOnClickListener { finish() }
        }

        root.addView(glSurfaceView)
        root.addView(dimShield)
        root.addView(scrollBar)
        root.addView(exitBtn)
        setContentView(root)

        registerReceiver(unplugReceiver, IntentFilter(Intent.ACTION_POWER_DISCONNECTED))
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        glSurfaceView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(unplugReceiver)
        } catch (_: Exception) {
        }
        val attrs = window.attributes
        attrs.screenBrightness = previousBrightness
        window.attributes = attrs
        super.onDestroy()
    }
}
