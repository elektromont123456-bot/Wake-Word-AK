package com.example.voiceassistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var verifier: SpeakerVerifier
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        verifier = SpeakerVerifier(this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        statusText = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            text = if (verifier.hasVoiceprint()) {
                "Голос владельца сохранён.\nМожно запускать ассистента."
            } else {
                "Сначала запишите свой голос (фраза «треш 26»)."
            }
        }

        val enrollBtn = Button(this).apply {
            text = "1. Записать голос владельца (3 сек)"
            setOnClickListener {
                if (!hasMicPermission()) {
                    requestAllPermissions()
                    return@setOnClickListener
                }
                statusText.text = "Говорите: «треш 26, включи фонарик»..."
                verifier.enrollOwnerVoice { ok ->
                    runOnUiThread {
                        statusText.text = if (ok) {
                            "Голос владельца успешно сохранён!"
                        } else {
                            "Ошибка записи микрофона."
                        }
                    }
                }
            }
        }

        val startBtn = Button(this).apply {
            text = "2. Запустить ассистента"
            setOnClickListener {
                if (!hasMicPermission()) {
                    requestAllPermissions()
                    return@setOnClickListener
                }
                val intent = Intent(this@MainActivity, VoiceAssistantService::class.java)
                ContextCompat.startForegroundService(this@MainActivity, intent)
                statusText.text = "Сервис работает.\nСкажите: «треш 26»"
            }
        }

        val stopBtn = Button(this).apply {
            text = "Остановить"
            setOnClickListener {
                stopService(Intent(this@MainActivity, VoiceAssistantService::class.java))
                statusText.text = "Ассистент остановлен."
            }
        }

        layout.addView(statusText)
        layout.addView(enrollBtn)
        layout.addView(startBtn)
        layout.addView(stopBtn)
        setContentView(layout)

        requestAllPermissions()
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestAllPermissions() {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        ActivityCompat.requestPermissions(this, perms.toTypedArray(), 100)
    }
}
