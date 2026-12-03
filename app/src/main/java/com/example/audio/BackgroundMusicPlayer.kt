package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.MusicStyle
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Offline procedural background music engine supporting sombre, meditative Soft Piano
 * and Slow Jazz loops rendered into seamless hardware-looped PCM buffers.
 */
class BackgroundMusicPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val mutex = Mutex()

  private var activeTrack: AudioTrack? = null
  private var activeStyle: MusicStyle? = null
  private var isPlaying = false
  private var pendingJob: Job? = null

  private val cachedLoops = mutableMapOf<MusicStyle, ShortArray>()

  fun startOrUpdate(style: MusicStyle) {
    pendingJob?.cancel()
    pendingJob =
      scope.launch {
        mutex.withLock {
          if (isPlaying && activeStyle == style && activeTrack != null) {
            return@withLock
          }
          stopLocked()

          val pcm =
            cachedLoops.getOrPut(style) {
              when (style) {
                MusicStyle.SOFT_PIANO -> synthesizeSoftPianoLoop()
                MusicStyle.SLOW_JAZZ -> synthesizeSlowJazzLoop()
              }
            }

          runCatching {
            val track =
              AudioTrack.Builder()
                .setAudioAttributes(
                  AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                )
                .setAudioFormat(
                  AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.setLoopPoints(0, pcm.size, -1)
            track.play()

            activeTrack = track
            activeStyle = style
            isPlaying = true
          }
        }
      }
  }

  fun stop() {
    pendingJob?.cancel()
    pendingJob =
      scope.launch {
        mutex.withLock { stopLocked() }
      }
  }

  fun release() {
    pendingJob?.cancel()
    scope.launch {
      mutex.withLock {
        stopLocked()
        cachedLoops.clear()
      }
    }
  }

  private fun stopLocked() {
    runCatching {
      activeTrack?.let { track ->
        if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
          track.pause()
          track.flush()
        }
        track.stop()
        track.release()
      }
    }
    activeTrack = null
    activeStyle = null
    isPlaying = false
  }

  /**
   * Sombre 4-bar minor nocturne for muted felt piano (Dm9 -> Bbmaj7 -> Gm9 -> Asus4/A) at 54 BPM.
   * Soft hammer attack, warm low-mid resonance, and seamless modulo tail wrapping.
   */
  private fun synthesizeSoftPianoLoop(): ShortArray {
    val beatSec = 60.0 / 54.0
    val totalBeats = 16.0
    val totalSamples = (SAMPLE_RATE * totalBeats * beatSec).toInt()
    val mix = DoubleArray(totalSamples)

    val chords =
      listOf(
        // Dm9
        ChordBar(startBeat = 0.0, notes = listOf(38, 45, 53, 57, 64), melody = listOf(69 to 1.0, 65 to 2.25, 64 to 3.25)),
        // Bbmaj7
        ChordBar(startBeat = 4.0, notes = listOf(34, 46, 53, 57, 62), melody = listOf(65 to 1.0, 62 to 2.25, 60 to 3.25)),
        // Gm9
        ChordBar(startBeat = 8.0, notes = listOf(43, 50, 58, 62, 69), melody = listOf(67 to 1.0, 65 to 2.25, 62 to 3.25)),
        // Asus4 -> A7b9 feel
        ChordBar(startBeat = 12.0, notes = listOf(45, 52, 57, 62, 64), melody = listOf(64 to 1.0, 61 to 2.5, 64 to 3.5)),
      )

    for (bar in chords) {
      bar.notes.forEachIndexed { idx, midi ->
        val onsetSec = (bar.startBeat + idx * 0.18) * beatSec
        addSombreFeltNote(
          mix = mix,
          freqHz = midiToHz(midi),
          startSample = (onsetSec * SAMPLE_RATE).toInt(),
          durationSec = 3.85 * beatSec,
          velocity = if (idx == 0) 0.14 else 0.08,
        )
      }
      for ((midi, beatOffset) in bar.melody) {
        val onsetSec = (bar.startBeat + beatOffset) * beatSec
        addSombreFeltNote(
          mix = mix,
          freqHz = midiToHz(midi),
          startSample = (onsetSec * SAMPLE_RATE).toInt(),
          durationSec = 1.9 * beatSec,
          velocity = 0.095,
        )
      }
    }

    return normalizeToPcm(mix, targetPeak = 0.19)
  }

  /**
   * Mellow, sombre midnight-jazz progression (Cm9 -> Abmaj7 -> Fm9 -> G7sus4) at 52 BPM
   * with warm muted Rhodes, deep walking upright bass, and soft low-passed brush whisper.
   */
  private fun synthesizeSlowJazzLoop(): ShortArray {
    val beatSec = 60.0 / 52.0
    val totalBeats = 16.0
    val totalSamples = (SAMPLE_RATE * totalBeats * beatSec).toInt()
    val mix = DoubleArray(totalSamples)

    data class JazzBar(
      val startBeat: Double,
      val bassNotes: List<Int>,
      val rhodesChord: List<Int>,
    )

    val bars =
      listOf(
        JazzBar(0.0, listOf(36, 43, 39, 41), listOf(51, 55, 58, 62)), // Cm9
        JazzBar(4.0, listOf(44, 43, 41, 39), listOf(51, 55, 60, 63)), // Abmaj7
        JazzBar(8.0, listOf(41, 48, 44, 43), listOf(51, 56, 60, 63)), // Fm9
        JazzBar(12.0, listOf(43, 41, 39, 38), listOf(53, 55, 59, 62)), // G7sus4 -> G7
      )

    for (bar in bars) {
      bar.bassNotes.forEachIndexed { beatIdx, bassMidi ->
        val onsetSec = (bar.startBeat + beatIdx) * beatSec
        addUprightBassNote(
          mix = mix,
          freqHz = midiToHz(bassMidi),
          startSample = (onsetSec * SAMPLE_RATE).toInt(),
          durationSec = 0.96 * beatSec,
          velocity = 0.18,
        )
      }

      for (compOffset in listOf(0.0, 2.66)) {
        val onsetSec = (bar.startBeat + compOffset) * beatSec
        val dur = if (compOffset == 0.0) 2.1 * beatSec else 1.5 * beatSec
        bar.rhodesChord.forEach { midi ->
          addSombreRhodesNote(
            mix = mix,
            freqHz = midiToHz(midi),
            startSample = (onsetSec * SAMPLE_RATE).toInt(),
            durationSec = dur,
            velocity = if (compOffset == 0.0) 0.070 else 0.050,
          )
        }
      }
    }

    // Ultra-soft, warm low-passed brush pulse (no sharp treble hiss)
    val rng = Random(42)
    for (beat in 0 until 16) {
      addSoftBrushTick(mix, ((beat * beatSec) * SAMPLE_RATE).toInt(), gain = 0.016, rng = rng)
      if (beat % 2 == 1) {
        val swingTime = (beat + 0.66) * beatSec
        addSoftBrushTick(mix, (swingTime * SAMPLE_RATE).toInt(), gain = 0.011, rng = rng)
      }
    }

    return normalizeToPcm(mix, targetPeak = 0.19)
  }

  private fun addSombreFeltNote(
    mix: DoubleArray,
    freqHz: Double,
    startSample: Int,
    durationSec: Double,
    velocity: Double,
  ) {
    val len = mix.size
    val count = (durationSec * SAMPLE_RATE).toInt()
    val attackSamples = (0.030 * SAMPLE_RATE).toInt().coerceAtLeast(1)

    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val attack = (i.toDouble() / attackSamples).coerceIn(0.0, 1.0).pow(0.85)
      val decay = exp(-t * 1.45)
      val tailFade = if (i > count - 450) (count - i) / 450.0 else 1.0
      val env = attack * decay * tailFade

      // Muted felt-damper harmonic profile (almost pure fundamental + gentle 2nd harmonic)
      val wave =
        sin(2.0 * PI * freqHz * t) * 0.84 +
          sin(2.0 * PI * freqHz * 2.0 * t) * 0.14 * exp(-t * 3.0) +
          sin(2.0 * PI * freqHz * 3.0 * t) * 0.02 * exp(-t * 5.0)

      val idx = (startSample + i) % len
      mix[idx] += wave * env * velocity
    }
  }

  private fun addSombreRhodesNote(
    mix: DoubleArray,
    freqHz: Double,
    startSample: Int,
    durationSec: Double,
    velocity: Double,
  ) {
    val len = mix.size
    val count = (durationSec * SAMPLE_RATE).toInt()
    val attackSamples = (0.028 * SAMPLE_RATE).toInt().coerceAtLeast(1)

    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val attack = (i.toDouble() / attackSamples).coerceIn(0.0, 1.0)
      val decay = exp(-t * 1.25)
      val tremolo = 0.92 + 0.08 * sin(2.0 * PI * 2.6 * t)
      val tailFade = if (i > count - 450) (count - i) / 450.0 else 1.0
      val env = attack * decay * tremolo * tailFade

      val body = sin(2.0 * PI * freqHz * t) * 0.88 + sin(2.0 * PI * freqHz * 2.0 * t) * 0.12 * exp(-t * 2.5)
      val idx = (startSample + i) % len
      mix[idx] += body * env * velocity
    }
  }

  private fun addUprightBassNote(
    mix: DoubleArray,
    freqHz: Double,
    startSample: Int,
    durationSec: Double,
    velocity: Double,
  ) {
    val len = mix.size
    val count = (durationSec * SAMPLE_RATE).toInt()
    val attackSamples = (0.026 * SAMPLE_RATE).toInt().coerceAtLeast(1)

    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val attack = (i.toDouble() / attackSamples).coerceIn(0.0, 1.0)
      val decay = exp(-t * 2.3)
      val tailFade = if (i > count - 320) (count - i) / 320.0 else 1.0
      val env = attack * decay * tailFade

      val wave =
        sin(2.0 * PI * freqHz * t) * 0.84 +
          sin(2.0 * PI * freqHz * 2.0 * t) * 0.16 * exp(-t * 4.5)
      val idx = (startSample + i) % len
      mix[idx] += wave * env * velocity
    }
  }

  private fun addSoftBrushTick(mix: DoubleArray, startSample: Int, gain: Double, rng: Random) {
    val len = mix.size
    val count = (0.075 * SAMPLE_RATE).toInt()
    var lp = 0.0
    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE
      val attack = (t / 0.008).coerceIn(0.0, 1.0)
      val env = attack * exp(-t * 44.0)
      val white = rng.nextDouble(-1.0, 1.0)
      lp = lp * 0.78 + white * 0.22
      val idx = (startSample + i) % len
      mix[idx] += lp * env * gain
    }
  }

  private fun normalizeToPcm(mix: DoubleArray, targetPeak: Double): ShortArray {
    var maxAbs = 0.0001
    for (v in mix) {
      val abs = kotlin.math.abs(v)
      if (abs > maxAbs) maxAbs = abs
    }
    val scale = (targetPeak / maxAbs) * Short.MAX_VALUE
    return ShortArray(mix.size) { i ->
      (mix[i] * scale).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
  }

  private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

  private data class ChordBar(
    val startBeat: Double,
    val notes: List<Int>,
    val melody: List<Pair<Int, Double>>,
  )

  companion object {
    private const val SAMPLE_RATE = 22050
  }
}
