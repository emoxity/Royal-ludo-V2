package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural Web-Audio-style synthesizer built on Android AudioTrack.
 * Generates tactile wooden clicks, dice rattles, capture gongs, and royal chimes
 * with zero external audio asset dependencies.
 */
class SoundEffects {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var enabled: Boolean = true

    fun play(cue: SoundCue) {
        if (!enabled) return
        scope.launch {
            runCatching {
                val samples = when (cue) {
                    SoundCue.DICE_ROLL -> synthesizeDiceRattle()
                    SoundCue.MOVE_STEP -> synthesizeWoodClick(freq = 360.0, durationMs = 65)
                    SoundCue.CAPTURE -> synthesizeCaptureGong()
                    SoundCue.RESCUE -> synthesizeArpeggio(listOf(440.0, 554.37, 659.25), 85)
                    SoundCue.JORI_FORM -> synthesizeChord(listOf(330.0, 495.0), 190)
                    SoundCue.JORI_SPLIT -> synthesizeSplitClicks()
                    SoundCue.BLOCKED -> synthesizeBlockedThud()
                    SoundCue.UNLOCK_HOME -> synthesizeArpeggio(listOf(523.25, 659.25, 783.99, 1046.5), 90)
                    SoundCue.FINISH_TOKEN -> synthesizeArpeggio(listOf(587.33, 739.99, 880.0), 100)
                    SoundCue.ASSIST_UNLOCK -> synthesizeArpeggio(listOf(493.88, 659.25, 987.77), 110)
                    SoundCue.VICTORY -> synthesizeVictoryFanfare()
                }
                playPcm(samples)
            }
        }
    }

    private fun synthesizeDiceRattle(): ShortArray {
        val totalMs = 340
        val count = sampleRate * totalMs / 1000
        val out = ShortArray(count)
        val rng = Random(System.nanoTime())
        val hitTimes = listOf(0, 62, 118, 178, 245, 295)
        for (i in 0 until count) {
            val tMs = i * 1000.0 / sampleRate
            var sample = 0.0
            for (h in hitTimes) {
                val dt = tMs - h
                if (dt >= 0 && dt < 38) {
                    val env = exp(-dt / 8.0)
                    val tone = sin(2 * PI * (480.0 + (h % 130)) * (dt / 1000.0))
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.45
                    sample += env * (tone * 0.55 + noise)
                }
            }
            out[i] = (sample * 11000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeWoodClick(freq: Double, durationMs: Int): ShortArray {
        val count = sampleRate * durationMs / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 58.0)
            val body = sin(2 * PI * freq * t) + 0.35 * sin(2 * PI * (freq * 2.1) * t)
            out[i] = (env * body * 11000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeCaptureGong(): ShortArray {
        val durationMs = 320
        val count = sampleRate * durationMs / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 8.5)
            val dropFreq = 195.0 - t * 140.0
            val sig = sin(2 * PI * dropFreq.coerceAtLeast(80.0) * t) * 0.7 +
                sin(2 * PI * 310.0 * t) * 0.25 +
                sin(2 * PI * 470.0 * t) * 0.15
            out[i] = (env * sig * 15000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeBlockedThud(): ShortArray {
        val durationMs = 190
        val count = sampleRate * durationMs / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 22.0)
            val sig = sin(2 * PI * 145.0 * t) + 0.4 * sin(2 * PI * 110.0 * t)
            out[i] = (env * sig * 13000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeSplitClicks(): ShortArray {
        val partA = synthesizeWoodClick(420.0, 70)
        val partB = synthesizeWoodClick(560.0, 70)
        val gap = ShortArray(sampleRate * 35 / 1000)
        return partA + gap + partB
    }

    private fun synthesizeChord(freqs: List<Double>, durationMs: Int): ShortArray {
        val count = sampleRate * durationMs / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 10.0)
            var sum = 0.0
            for (f in freqs) sum += sin(2 * PI * f * t)
            out[i] = (env * (sum / freqs.size) * 14000).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthesizeArpeggio(freqs: List<Double>, noteMs: Int): ShortArray {
        val noteSamples = sampleRate * noteMs / 1000
        val out = ShortArray(noteSamples * freqs.size)
        for ((idx, f) in freqs.withIndex()) {
            val offset = idx * noteSamples
            for (i in 0 until noteSamples) {
                val t = i.toDouble() / sampleRate
                val attack = (t / 0.008).coerceAtMost(1.0)
                val decay = exp(-t * 14.0)
                val sig = sin(2 * PI * f * t) * 0.75 + sin(2 * PI * f * 2.0 * t) * 0.25
                out[offset + i] = (attack * decay * sig * 13000).toInt().coerceIn(-32767, 32767).toShort()
            }
        }
        return out
    }

    private fun synthesizeVictoryFanfare(): ShortArray {
        val freqs = listOf(523.25, 659.25, 783.99, 1046.5, 1318.5)
        return synthesizeArpeggio(freqs, 120)
    }

    private fun playPcm(pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val byteLen = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, byteLen))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        // Wait for playback to finish before releasing safely
        val sleepMs = (pcm.size * 1000L / sampleRate) + 40L
        Thread.sleep(sleepMs)
        track.stop()
        track.release()
    }
}
