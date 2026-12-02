package com.emofloat.companion

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val selectedPackages = linkedSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EmoStateBus.loadSettings(this)
        selectedPackages.addAll(EmoStateBus.getDockPackages(this))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
            setBackgroundColor(0xFF0A0E17.toInt())
        }

        val titleTv = TextView(this).apply {
            text = "EMO Float Companion"
            textSize = 24f
            setTextColor(0xFF00F0FF.toInt())
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val subtitleTv = TextView(this).apply {
            text = "74dp compact visor • Auto music vibing • Edge-snap & tuck • Double-tap to switch color"
            textSize = 13f
            setTextColor(0xFFA7B7D1.toInt())
            setPadding(0, 8, 0, 24)
        }

        val overlayBtn = Button(this).apply {
            text = "1. Grant Overlay Permission"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "Overlay permission already enabled", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val notifPermBtn = Button(this).apply {
            text = "2. Enable Notification & Music Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val startBtn = Button(this).apply {
            text = "Start Floating EMO"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Please grant Overlay permission first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val serviceIntent = Intent(this@MainActivity, FloatingEmoService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                Toast.makeText(this@MainActivity, "EMO Float started", Toast.LENGTH_SHORT).show()
            }
        }

        val stopBtn = Button(this).apply {
            text = "Stop Floating EMO"
            setOnClickListener {
                stopService(Intent(this@MainActivity, FloatingEmoService::class.java))
                Toast.makeText(this@MainActivity, "EMO Float stopped", Toast.LENGTH_SHORT).show()
            }
        }

        val themeBtn = Button(this).apply {
            text = "Visor Color: ${EmoStateBus.currentTheme.label}"
            setOnClickListener {
                val next = EmoStateBus.currentTheme.next()
                EmoStateBus.setTheme(this@MainActivity, next)
                text = "Visor Color: ${next.label}"
            }
        }

        val tuckCheckBox = CheckBox(this).apply {
            text = "Auto-tuck visor on screen edge when idle"
            setTextColor(0xFFE2E8F0.toInt())
            isChecked = EmoStateBus.edgeTuckEnabled
            setOnCheckedChangeListener { _, checked ->
                EmoStateBus.setEdgeTuck(this@MainActivity, checked)
            }
        }

        val musicToggleBtn = Button(this).apply {
            text = if (EmoStateBus.manualMusicMode) "Force Music Vibing: ON" else "Force Music Vibing: OFF (Auto Active)"
            setOnClickListener {
                val next = !EmoStateBus.manualMusicMode
                EmoStateBus.setManualMusicMode(this@MainActivity, next)
                text = if (next) "Force Music Vibing: ON" else "Force Music Vibing: OFF (Auto Active)"
            }
        }

        val dockHeaderTv = TextView(this).apply {
            text = "Select Dock Apps (up to 5):"
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 24, 0, 12)
        }

        val appListContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        populateLaunchableApps(appListContainer)

        val saveDockBtn = Button(this).apply {
            text = "Save Dock Apps"
            setOnClickListener {
                val chosen = selectedPackages.take(5)
                EmoStateBus.saveDockPackages(this@MainActivity, chosen)
                Toast.makeText(this@MainActivity, "Saved ${chosen.size} dock apps", Toast.LENGTH_SHORT).show()
            }
        }

        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            addView(root)
        }

        root.addView(titleTv)
        root.addView(subtitleTv)
        root.addView(overlayBtn)
        root.addView(notifPermBtn)
        root.addView(startBtn)
        root.addView(stopBtn)
        root.addView(themeBtn)
        root.addView(tuckCheckBox)
        root.addView(musicToggleBtn)
        root.addView(dockHeaderTv)
        root.addView(appListContainer)
        root.addView(saveDockBtn)

        setContentView(scrollView)
    }

    private fun populateLaunchableApps(container: LinearLayout) {
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = packageManager.queryIntentActivities(mainIntent, 0)
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }

        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName
            if (pkg == packageName) continue
            val label = info.loadLabel(packageManager).toString()

            val checkBox = CheckBox(this).apply {
                text = "$label ($pkg)"
                setTextColor(0xFFE2E8F0.toInt())
                isChecked = selectedPackages.contains(pkg)
                setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        if (selectedPackages.size >= 5) {
                            this.isChecked = false
                            Toast.makeText(this@MainActivity, "Max 5 dock apps allowed", Toast.LENGTH_SHORT).show()
                        } else {
                            selectedPackages.add(pkg)
                        }
                    } else {
                        selectedPackages.remove(pkg)
                    }
                }
            }
            container.addView(checkBox)
        }
    }
}
