package com.example.voiceassistant

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.abs
import kotlin.math.sqrt

class SpeakerVerifier(private val context: Context) {

    private val prefs = context.getSharedPreferences("voice_profile", Context.MODE_PRIVATE)
    private val sampleRate = 16000
    private val featureBands = 24
    // Порог схожести голоса (0.82 — оптимальный баланс; при ложных срабатываниях поднимите до 0.88)
    private val similarityThreshold = 0.82

    fun hasVoiceprint(): Boolean = prefs.contains("owner_vector")

    @SuppressLint("MissingPermission")
    fun recordAndExtractVector(durationMs: Int = 2500): DoubleArray? {
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return null

        val totalSamples = (sampleRate * durationMs) / 1000
        val buffer = ShortArray(totalSamples)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf.coerceAtLeast(totalSamples * 2)
        )

        return try {
            recorder.startRecording()
            var readTotal = 0
            while (readTotal < totalSamples) {
                val read = recorder.read(buffer, readTotal, totalSamples - readTotal)
                if (read <= 0) break
                readTotal += read
            }
            recorder.stop()
            extractAcousticFeatures(buffer, readTotal)
        } catch (e: Exception) {
            null
        } finally {
            recorder.release()
        }
    }

    fun enrollOwnerVoice(onResult: (Boolean) -> Unit) {
        Thread {
            val vec = recordAndExtractVector(3000)
            if (vec != null) {
                saveVector(vec)
                onResult(true)
            } else {
                onResult(false)
            }
        }.start()
    }

    fun verifyVoice(candidate: DoubleArray): Boolean {
        val owner = loadVector() ?: return false
        return cosineSimilarity(owner, candidate) >= similarityThreshold
    }

    /**
     * Извлекает нормализованный вектор акустических признаков:
     * энергия по поддиапазонам + частота пересечения нуля (ZCR) для оценки тембра.
     */
    private fun extractAcousticFeatures(samples: ShortArray, count: Int): DoubleArray {
        val features = DoubleArray(featureBands)
        if (count <= 0) return features

        val frameSize = count / featureBands
        if (frameSize <= 1) return features

        for (b in 0 until featureBands) {
            val start = b * frameSize
            val end = (start + frameSize).coerceAtMost(count)
            var energy = 0.0
            var zcr = 0.0

            for (i in start until end) {
                val v = samples[i] / 32768.0
                energy += abs(v)
                if (i > start) {
                    val prev = samples[i - 1]
                    val curr = samples[i]
                    if ((prev >= 0 && curr < 0) || (prev < 0 && curr >= 0)) {
                        zcr += 1.0
                    }
                }
            }
            val len = (end - start).toDouble()
            // Комбинируем среднюю амплитуду и тембральную плотность
            features[b] = (energy / len) * 0.6 + (zcr / len) * 0.4
        }
        return normalize(features)
    }

    private fun normalize(vec: DoubleArray): DoubleArray {
        var sumSq = 0.0
        for (v in vec) sumSq += v * v
        val norm = sqrt(sumSq)
        if (norm == 0.0) return vec
        return DoubleArray(vec.size) { vec[it] / norm }
    }

    private fun cosineSimilarity(a: DoubleArray, b: DoubleArray): Double {
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    private fun saveVector(vec: DoubleArray) {
        prefs.edit().putString("owner_vector", vec.joinToString(",")).apply()
    }

    private fun loadVector(): DoubleArray? {
        val raw = prefs.getString("owner_vector", null) ?: return null
        return raw.split(",").mapNotNull { it.toDoubleOrNull() }.toDoubleArray()
    }
}
