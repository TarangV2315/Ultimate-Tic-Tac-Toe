package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight, zero-asset synthesizer for crisp tactile UI audio feedback.
 * All playback runs safely on Dispatchers.IO and degrades gracefully on muted/headless audio sinks.
 */
class SoundEffectPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun playMoveTap(isX: Boolean) {
    val freq = if (isX) 540.0 else 440.0
    playTones(listOf(ToneSpec(freqHz = freq, durationMs = 55, amplitude = 0.22)))
  }

  fun playSubBoardCaptured() {
    playTones(
      listOf(
        ToneSpec(freqHz = 523.25, durationMs = 70, amplitude = 0.25),
        ToneSpec(freqHz = 659.25, durationMs = 110, amplitude = 0.28),
      )
    )
  }

  fun playVictory() {
    playTones(
      listOf(
        ToneSpec(freqHz = 523.25, durationMs = 85, amplitude = 0.26),
        ToneSpec(freqHz = 659.25, durationMs = 85, amplitude = 0.26),
        ToneSpec(freqHz = 783.99, durationMs = 100, amplitude = 0.28),
        ToneSpec(freqHz = 1046.50, durationMs = 180, amplitude = 0.30),
      )
    )
  }

  fun playDraw() {
    playTones(
      listOf(
        ToneSpec(freqHz = 440.0, durationMs = 100, amplitude = 0.22),
        ToneSpec(freqHz = 392.0, durationMs = 150, amplitude = 0.22),
      )
    )
  }

  private fun playTones(tones: List<ToneSpec>) {
    scope.launch {
      runCatching {
        val sampleRate = 22050
        val totalSamples = tones.sumOf { (sampleRate * it.durationMs) / 1000 }
        if (totalSamples <= 0) return@runCatching

        val buffer = ShortArray(totalSamples)
        var offset = 0
        for (tone in tones) {
          val count = (sampleRate * tone.durationMs) / 1000
          val fadeSamples = minOf(count / 5, 160)
          for (i in 0 until count) {
            val phase = 2.0 * PI * tone.freqHz * i / sampleRate
            val env =
              when {
                i < fadeSamples -> i.toDouble() / fadeSamples
                i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                else -> 1.0
              }
            val sample = (sin(phase) * env * tone.amplitude * Short.MAX_VALUE).toInt()
            buffer[offset + i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
          }
          offset += count
        }

        val minBufBytes =
          AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        val byteCount = maxOf(buffer.size * 2, minBufBytes)

        val track =
          AudioTrack.Builder()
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
            .setBufferSizeInBytes(byteCount)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(buffer, 0, buffer.size)
        track.play()
        val totalDurationMs = tones.sumOf { it.durationMs }.toLong() + 60L
        kotlinx.coroutines.delay(totalDurationMs)
        track.stop()
        track.release()
      }
    }
  }

  private data class ToneSpec(
    val freqHz: Double,
    val durationMs: Int,
    val amplitude: Double,
  )
}
