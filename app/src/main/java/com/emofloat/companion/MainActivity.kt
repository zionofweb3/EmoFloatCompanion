package com.emofloat.companion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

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
            text = "Rub to pet • Tap for dock/torch/AI • Long-press for scratchpad • Voice & weather reactive"
            textSize = 13f
            setTextColor(0xFFA7B7D1.toInt())
            setPadding(0, 8, 0, 20)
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

        val micPermBtn = Button(this).apply {
            text = "3. Grant Mic & Camera Permissions (Voice & Torch)"
            setOnClickListener {
                val needed = mutableListOf<String>()
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    needed.add(Manifest.permission.RECORD_AUDIO)
                }
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    needed.add(Manifest.permission.CAMERA)
                }
                if (needed.isNotEmpty()) {
                    ActivityCompat.requestPermissions(this@MainActivity, needed.toTypedArray(), 202)
                } else {
                    Toast.makeText(this@MainActivity, "Mic & Camera permissions already granted", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val usagePermBtn = Button(this).apply {
            text = "4. Enable App-Aware Mood Access (Optional)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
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

        val accessoryBtn = Button(this).apply {
            text = "Visor Accessory: ${EmoStateBus.currentAccessory.label}"
            setOnClickListener {
                val next = EmoStateBus.currentAccessory.next()
                EmoStateBus.setAccessory(this@MainActivity, next)
                text = "Visor Accessory: ${next.label}"
            }
        }

        val bootCheckBox = CheckBox(this).apply {
            text = "Auto-start EMO Float when phone reboots"
            setTextColor(0xFFE2E8F0.toInt())
            isChecked = EmoStateBus.autoStartOnBoot
            setOnCheckedChangeListener { _, checked -> EmoStateBus.setAutoStartOnBoot(this@MainActivity, checked) }
        }

        val voiceCheckBox = CheckBox(this).apply {
            text = "EMO speaks AI replies out loud (Robot TTS)"
            setTextColor(0xFFE2E8F0.toInt())
            isChecked = EmoStateBus.voiceSpeakEnabled
            setOnCheckedChangeListener { _, checked -> EmoStateBus.setVoiceSpeak(this@MainActivity, checked) }
        }

        val breakCheckBox = CheckBox(this).apply {
            text = "1-hour continuous screen-time stretch reminder"
            setTextColor(0xFFE2E8F0.toInt())
            isChecked = EmoStateBus.breakReminderEnabled
            setOnCheckedChangeListener { _, checked -> EmoStateBus.setBreakReminder(this@MainActivity, checked) }
        }

        val tuckCheckBox = CheckBox(this).apply {
            text = "Auto-tuck visor on screen edge when idle"
            setTextColor(0xFFE2E8F0.toInt())
            isChecked = EmoStateBus.edgeTuckEnabled
            setOnCheckedChangeListener { _, checked -> EmoStateBus.setEdgeTuck(this@MainActivity, checked) }
        }

        val clipCheckBox = CheckBox(this).apply {
            text = "Clipboard watch (quick bubbles for copied links/text)"
            setTextColor(0xFFE2E8F0.toInt())
            isChecked = EmoStateBus.clipboardWatchEnabled
            setOnCheckedChangeListener { _, checked -> EmoStateBus.setClipboardWatch(this@MainActivity, checked) }
        }

        val shakeCheckBox = CheckBox(this).apply {
            text = "Shake phone to clear bubbles & shuffle theme"
            setTextColor(0xFFE2E8F0.toInt())
            isChecked = EmoStateBus.shakeShuffleEnabled
            setOnCheckedChangeListener { _, checked -> EmoStateBus.setShakeShuffle(this@MainActivity, checked) }
        }

        val musicToggleBtn = Button(this).apply {
            text = if (EmoStateBus.manualMusicMode) "Force Music Vibing: ON" else "Force Music Vibing: OFF (Auto Active)"
            setOnClickListener {
                val next = !EmoStateBus.manualMusicMode
                EmoStateBus.setManualMusicMode(this@MainActivity, next)
                text = if (next) "Force Music Vibing: ON" else "Force Music Vibing: OFF (Auto Active)"
            }
        }

        val aiHeaderTv = TextView(this).apply {
            text = "Gemini API Key (for Voice & Text AI chat):"
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 20, 0, 6)
        }

        val apiKeyInput = EditText(this).apply {
            hint = "Paste Gemini API key (AIza...)"
            setHintTextColor(0xFF64748B.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setText(EmoStateBus.getGeminiApiKey(this@MainActivity))
        }

        val saveApiKeyBtn = Button(this).apply {
            text = "Save Gemini Key"
            setOnClickListener {
                EmoStateBus.saveGeminiApiKey(this@MainActivity, apiKeyInput.text.toString())
                Toast.makeText(this@MainActivity, "Gemini API key saved", Toast.LENGTH_SHORT).show()
            }
        }

        val marketHeaderTv = TextView(this).apply {
            text = "Market Price Alert (BTC, ETH, SOL, or XAU):"
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 20, 0, 6)
        }

        val symbolInput = EditText(this).apply {
            hint = "Symbol (e.g. BTC or XAU)"
            setHintTextColor(0xFF64748B.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setText(EmoStateBus.getMarketSymbol(this@MainActivity))
        }

        val targetPriceInput = EditText(this).apply {
            hint = "Target USD Price (0 = off)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setHintTextColor(0xFF64748B.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            val savedTarget = EmoStateBus.getMarketTarget(this@MainActivity)
            if (savedTarget > 0.0) setText(savedTarget.toString())
        }

        val saveMarketBtn = Button(this).apply {
            text = "Save Market Alert"
            setOnClickListener {
                val sym = symbolInput.text.toString()
                val target = targetPriceInput.text.toString().toDoubleOrNull() ?: 0.0
                EmoStateBus.saveMarketAlert(this@MainActivity, sym, target)
                Toast.makeText(this@MainActivity, "Market alert saved for $sym", Toast.LENGTH_SHORT).show()
            }
        }

        val dockHeaderTv = TextView(this).apply {
            text = "Select Favorite Dock Apps (up to 5):"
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
        root.addView(micPermBtn)
        root.addView(usagePermBtn)
        root.addView(startBtn)
        root.addView(stopBtn)
        root.addView(themeBtn)
        root.addView(accessoryBtn)
        root.addView(bootCheckBox)
        root.addView(voiceCheckBox)
        root.addView(breakCheckBox)
        root.addView(tuckCheckBox)
        root.addView(clipCheckBox)
        root.addView(shakeCheckBox)
        root.addView(musicToggleBtn)
        root.addView(aiHeaderTv)
        root.addView(apiKeyInput)
        root.addView(saveApiKeyBtn)
        root.addView(marketHeaderTv)
        root.addView(symbolInput)
        root.addView(targetPriceInput)
        root.addView(saveMarketBtn)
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
