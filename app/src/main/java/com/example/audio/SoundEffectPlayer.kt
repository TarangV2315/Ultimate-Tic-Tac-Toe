package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Zero-asset synthesizer producing warm, sombre chalk-on-slate strokes and mellow felt chimes
 * so every tap and outcome feels calm, tactile, and pleasing.
 */
class SoundEffectPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val chalkXBuffer: ShortArray by lazy { synthesizeChalkX() }
  private val chalkOBuffer: ShortArray by lazy { synthesizeChalkO() }

  fun playMoveTap(isX: Boolean) {
    val samples = if (isX) chalkXBuffer else chalkOBuffer
    playBuffer(samples)
  }

  fun playSubBoardCaptured() {
    scope.launch {
      val chalk = synthesizeVelvetChalkSweep(durationMs = 115, startHz = 740.0, endHz = 980.0, gain = 0.22)
      // Sombre warm minor-fifth felt chime (D4 -> A4)
      val chime =
        synthesizeWarmChimes(
          listOf(
            WarmNote(freqHz = 293.66, onsetMs = 0, durationMs = 260, amplitude = 0.16),
            WarmNote(freqHz = 440.00, onsetMs = 95, durationMs = 340, amplitude = 0.18),
          )
        )
      val merged = blendOverlap(chalk, chime, overlapSamples = (SAMPLE_RATE * 45) / 1000)
      playBufferBlocking(merged)
    }
  }

  fun playVictory() {
    // Sombre, meditative D-minor-9th ambient chord swell (D4 -> F4 -> A4 -> E5)
    val buffer =
      synthesizeWarmChimes(
        listOf(
          WarmNote(freqHz = 293.66, onsetMs = 0, durationMs = 460, amplitude = 0.18),
          WarmNote(freqHz = 349.23, onsetMs = 110, durationMs = 480, amplitude = 0.17),
          WarmNote(freqHz = 440.00, onsetMs = 220, durationMs = 520, amplitude = 0.19),
          WarmNote(freqHz = 659.25, onsetMs = 340, durationMs = 680, amplitude = 0.16),
        )
      )
    playBuffer(buffer)
  }

  fun playDraw() {
    // Gentle resolving low fifth (A3 -> E4)
    val buffer =
      synthesizeWarmChimes(
        listOf(
          WarmNote(freqHz = 220.00, onsetMs = 0, durationMs = 340, amplitude = 0.17),
          WarmNote(freqHz = 329.63, onsetMs = 140, durationMs = 440, amplitude = 0.15),
        )
      )
    playBuffer(buffer)
  }

  private fun synthesizeChalkX(): ShortArray {
    // Two soft, muted slate-chalk glides with a warm D3-fifth undertone
    val stroke1 = synthesizeVelvetChalkSweep(durationMs = 90, startHz = 760.0, endHz = 940.0, gain = 0.24)
    val gapSamples = (SAMPLE_RATE * 55) / 1000
    val stroke2 = synthesizeVelvetChalkSweep(durationMs = 100, startHz = 860.0, endHz = 680.0, gain = 0.25)
    val chalk = ShortArray(stroke1.size + gapSamples + stroke2.size)
    stroke1.copyInto(chalk, 0)
    stroke2.copyInto(chalk, stroke1.size + gapSamples)

    val undertone =
      synthesizeWarmChimes(
        listOf(WarmNote(freqHz = 196.00, onsetMs = 0, durationMs = 240, amplitude = 0.12))
      )
    return mixBuffers(chalk, undertone)
  }

  private fun synthesizeChalkO(): ShortArray {
    // Continuous smooth low-friction chalk arc with a warm F3 felt undertone
    val durationMs = 200
    val count = (SAMPLE_RATE * durationMs) / 1000
    val chalk = ShortArray(count)
    val rng = Random(107)

    var bp = 0.0
    var lp = 0.0
    var smoothNoise = 0.0

    for (i in 0 until count) {
      val tNorm = i.toDouble() / count
      val timeSec = i.toDouble() / SAMPLE_RATE

      val attack = (tNorm / 0.15).coerceIn(0.0, 1.0)
      val release = ((1.0 - tNorm) / 0.24).coerceIn(0.0, 1.0)
      // Gentle, velvety stick-slip envelope (no harsh high-frequency chatter)
      val glide = 0.85 + 0.15 * sin(2.0 * PI * 32.0 * timeSec)
      val env = attack * release * glide

      val white = rng.nextDouble(-1.0, 1.0)
      smoothNoise = smoothNoise * 0.72 + white * 0.28

      // Warm dark-slate resonance centered around 700..960 Hz
      val centerHz = 700.0 + 260.0 * sin(PI * tNorm)
      val f = (2.0 * sin(PI * centerHz / SAMPLE_RATE)).coerceIn(0.03, 0.85)
      val q = 0.38

      lp += f * bp
      val hp = smoothNoise - lp - q * bp
      bp += f * hp

      val slateTap =
        if (timeSec < 0.030) sin(2.0 * PI * 145.0 * timeSec) * exp(-timeSec * 125.0) * 0.14 else 0.0

      val mixed = (bp * 0.65 + lp * 0.25) * env * 0.26 + slateTap
      val sample = (mixed * Short.MAX_VALUE).toInt()
      chalk[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    val undertone =
      synthesizeWarmChimes(
        listOf(WarmNote(freqHz = 174.61, onsetMs = 0, durationMs = 240, amplitude = 0.12))
      )
    return mixBuffers(chalk, undertone)
  }

  private fun synthesizeVelvetChalkSweep(
    durationMs: Int,
    startHz: Double,
    endHz: Double,
    gain: Double,
  ): ShortArray {
    val count = (SAMPLE_RATE * durationMs) / 1000
    val out = ShortArray(count)
    val rng = Random(durationMs * 31 + startHz.toInt())

    var bp = 0.0
    var lp = 0.0
    var smoothNoise = 0.0

    for (i in 0 until count) {
      val tNorm = i.toDouble() / count
      val timeSec = i.toDouble() / SAMPLE_RATE
      val attack = (tNorm / 0.14).coerceIn(0.0, 1.0)
      val release = ((1.0 - tNorm) / 0.25).coerceIn(0.0, 1.0)
      val glide = 0.86 + 0.14 * sin(2.0 * PI * 36.0 * timeSec)
      val env = attack * release * glide

      val white = rng.nextDouble(-1.0, 1.0)
      smoothNoise = smoothNoise * 0.70 + white * 0.30

      val centerHz = startHz + (endHz - startHz) * tNorm
      val f = (2.0 * sin(PI * centerHz / SAMPLE_RATE)).coerceIn(0.03, 0.85)
      val q = 0.36

      lp += f * bp
      val hp = smoothNoise - lp - q * bp
      bp += f * hp

      val slateTap =
        if (timeSec < 0.024) sin(2.0 * PI * 150.0 * timeSec) * exp(-timeSec * 140.0) * 0.13 else 0.0

      val mixed = (bp * 0.65 + lp * 0.25) * env * gain + slateTap
      val sample = (mixed * Short.MAX_VALUE).toInt()
      out[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return out
  }

  private fun synthesizeWarmChimes(notes: List<WarmNote>): ShortArray {
    if (notes.isEmpty()) return ShortArray(0)
    val totalSamples = notes.maxOf { ((it.onsetMs + it.durationMs) * SAMPLE_RATE) / 1000 }
    if (totalSamples <= 0) return ShortArray(0)
    val mix = DoubleArray(totalSamples)

    for (note in notes) {
      val startSample = (note.onsetMs * SAMPLE_RATE) / 1000
      val count = (note.durationMs * SAMPLE_RATE) / 1000
      val attackSamples = (0.022 * SAMPLE_RATE).toInt().coerceAtLeast(1)

      for (i in 0 until count) {
        val idx = startSample + i
        if (idx >= totalSamples) break
        val t = i.toDouble() / SAMPLE_RATE
        val attack = (i.toDouble() / attackSamples).coerceIn(0.0, 1.0).pow(0.8)
        val decay = exp(-t * 4.2)
        val tail = if (i > count - 300) (count - i) / 300.0 else 1.0
        val env = attack * decay * tail

        // Warm felt-mallet harmonic profile (pure fundamental + soft 2nd harmonic)
        val wave =
          sin(2.0 * PI * note.freqHz * t) * 0.82 +
            sin(2.0 * PI * note.freqHz * 2.0 * t) * 0.18 * exp(-t * 6.0)
        mix[idx] += wave * env * note.amplitude
      }
    }

    return ShortArray(totalSamples) { i ->
      (mix[i] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun mixBuffers(a: ShortArray, b: ShortArray): ShortArray {
    val len = maxOf(a.size, b.size)
    return ShortArray(len) { i ->
      val va = if (i < a.size) a[i].toInt() else 0
      val vb = if (i < b.size) b[i].toInt() else 0
      (va + vb).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun blendOverlap(a: ShortArray, b: ShortArray, overlapSamples: Int): ShortArray {
    val overlap = minOf(overlapSamples, a.size, b.size)
    val totalLen = a.size + b.size - overlap
    val out = ShortArray(totalLen)
    a.copyInto(out, 0)
    val startB = a.size - overlap
    for (i in b.indices) {
      val idx = startB + i
      val sum = out[idx].toInt() + b[i].toInt()
      out[idx] = sum.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return out
  }

  private fun playBuffer(buffer: ShortArray) {
    if (buffer.isEmpty()) return
    scope.launch { playBufferBlocking(buffer) }
  }

  private suspend fun playBufferBlocking(buffer: ShortArray) {
    if (buffer.isEmpty()) return
    runCatching {
      val minBufBytes =
        AudioTrack.getMinBufferSize(
          SAMPLE_RATE,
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
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(byteCount)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

      track.write(buffer, 0, buffer.size)
      track.play()
      val durationMs = (buffer.size * 1000L) / SAMPLE_RATE + 60L
      delay(durationMs)
      track.stop()
      track.release()
    }
  }

  private data class WarmNote(
    val freqHz: Double,
    val onsetMs: Int,
    val durationMs: Int,
    val amplitude: Double,
  )

  companion object {
    private const val SAMPLE_RATE = 22050
  }
}
