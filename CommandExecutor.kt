package com.example.voiceassistant

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings

class CommandExecutor(private val context: Context) {

    fun execute(rawCommand: String): String {
        val cmd = rawCommand.lowercase().trim()

        return when {
            cmd.contains("включи фонарик") || cmd.contains("фонарик включи") -> {
                toggleFlashlight(true)
            }
            cmd.contains("выключи фонарик") || cmd.contains("фонарик выключи") -> {
                toggleFlashlight(false)
            }
            cmd.contains("громче") || cmd.contains("прибавь громкость") -> {
                adjustVolume(AudioManager.ADJUST_RAISE)
                "Громкость увеличена"
            }
            cmd.contains("тише") || cmd.contains("убавь громкость") -> {
                adjustVolume(AudioManager.ADJUST_LOWER)
                "Громкость уменьшена"
            }
            cmd.contains("без звука") || cmd.contains("выключи звук") -> {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                "Звук выключен"
            }
            cmd.contains("камера") || cmd.contains("открой камеру") -> {
                startIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
                "Открываю камеру"
            }
            cmd.contains("настройки") -> {
                startIntent(Intent(Settings.ACTION_SETTINGS))
                "Открываю настройки"
            }
            cmd.contains("вай фай") || cmd.contains("wi-fi") || cmd.contains("интернет") -> {
                startIntent(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
                "Открываю панель интернета"
            }
            cmd.contains("youtube") || cmd.contains("ютуб") -> {
                openApp("com.google.android.youtube", "YouTube")
            }
            cmd.contains("телеграм") || cmd.contains("telegram") -> {
                openApp("org.telegram.messenger", "Telegram")
            }
            cmd.contains("ватсап") || cmd.contains("whatsapp") -> {
                openApp("com.whatsapp", "WhatsApp")
            }
            cmd.contains("браузер") || cmd.contains("хром") -> {
                startIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")))
                "Открываю браузер"
            }
            cmd.contains("позвони") -> {
                val digits = cmd.filter { it.isDigit() || it == '+' }
                if (digits.length >= 3) {
                    val callIntent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$digits"))
                    startIntent(callIntent)
                    "Звоню на номер $digits"
                } else {
                    startIntent(Intent(Intent.ACTION_DIAL))
                    "Открываю набор номера"
                }
            }
            else -> "Команда не распознана: $cmd"
        }
    }

    private fun toggleFlashlight(enable: Boolean): String {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull() ?: return "Вспышка не найдена"
            cm.setTorchMode(cameraId, enable)
            if (enable) "Фонарик включён" else "Фонарик выключен"
        } catch (e: Exception) {
            "Ошибка управления фонариком"
        }
    }

    private fun adjustVolume(direction: Int) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        repeat(2) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        }
    }

    private fun openApp(packageName: String, name: String): String {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        return if (intent != null) {
            startIntent(intent)
            "Открываю $name"
        } else {
            "Приложение $name не установлено"
        }
    }

    private fun startIntent(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
