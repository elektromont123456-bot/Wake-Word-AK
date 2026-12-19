package com.example.voiceassistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import java.util.Locale

class VoiceAssistantService : Service(), TextToSpeech.OnInitListener {

    private val wakePhrases = listOf("треш 26", "трэш 26", "треш двадцать шесть", "трэш двадцать шесть")
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private lateinit var verifier: SpeakerVerifier
    private lateinit var executor: CommandExecutor

    private var awaitingCommand = false
    private var isDestroyed = false

    override fun onCreate() {
        super.onCreate()
        verifier = SpeakerVerifier(this)
        executor = CommandExecutor(this)
        tts = TextToSpeech(this, this)

        createNotificationChannel()
        startForeground(1, buildNotification("Ожидаю кодовое слово «треш 26»"))

        initSpeechRecognizer()
        startListening()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("ru", "RU")
        }
    }

    private fun initSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    scheduleRestart(600)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.lowercase()?.trim().orEmpty()
                    handleRecognizedText(text)
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    private fun handleRecognizedText(text: String) {
        if (text.isEmpty()) {
            scheduleRestart(300)
            return
        }

        if (!awaitingCommand) {
            val wakeWord = wakePhrases.firstOrNull { text.contains(it) }
            if (wakeWord != null) {
                val commandPart = text.substringAfter(wakeWord).trim()
                if (commandPart.isNotEmpty()) {
                    verifyAndExecute(commandPart)
                } else {
                    awaitingCommand = true
                    updateNotification("Слушаю команду...")
                    speak("Слушаю")
                    scheduleRestart(800)
                }
            } else {
                scheduleRestart(300)
            }
        } else {
            awaitingCommand = false
            updateNotification("Ожидаю кодовое слово «треш 26»")
            verifyAndExecute(text)
        }
    }

    private fun verifyAndExecute(command: String) {
        if (!verifier.hasVoiceprint()) {
            speak("Сначала запишите голос владельца в приложении")
            scheduleRestart(1500)
            return
        }

        // Быстрая проверка голоса владельца перед выполнением команды
        Thread {
            val sample = verifier.recordAndExtractVector(1500)
            val isOwner = sample != null && verifier.verifyVoice(sample)
            mainHandler.post {
                if (isOwner) {
                    val reply = executor.execute(command)
                    speak(reply)
                } else {
                    speak("Доступ запрещён")
                }
                scheduleRestart(1200)
            }
        }.start()
    }

    private fun startListening() {
        if (isDestroyed) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            scheduleRestart(1000)
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        if (isDestroyed) return
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({ startListening() }, delayMs)
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "assistant_tts")
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            "assistant_channel",
            "Голосовой помощник",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, "assistant_channel")
            .setContentTitle("Треш 26")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(1, buildNotification(text))
    }

    override fun onDestroy() {
        isDestroyed = true
        mainHandler.removeCallbacksAndMessages(null)
        speechRecognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
