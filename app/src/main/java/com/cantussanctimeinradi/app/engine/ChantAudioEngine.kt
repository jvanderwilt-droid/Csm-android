package com.cantussanctimeinradi.app.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.cantussanctimeinradi.app.model.ChantPiece
import com.cantussanctimeinradi.app.model.DivisionType
import com.cantussanctimeinradi.app.model.NeumeKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Native Android PCM synthesizer producing a warm monastic portative-organ / vocal-formant tone
 * (triangle fundamental + gentle octave sine harmonic with smooth attack/release envelope).
 */
class ChantAudioEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    private fun midiToFrequency(midi: Int): Double {
        return 440.0 * 2.0.pow((midi - 69) / 12.0)
    }

    fun playMidiNote(midi: Int, durationSec: Double = 0.42, volume: Double = 0.35) {
        scope.launch {
            playToneBlocking(midiToFrequency(midi), durationSec, volume)
        }
    }

    private fun playToneBlocking(freq: Double, durationSec: Double, volume: Double) {
        val totalSec = durationSec + 0.08
        val numSamples = max(1, (totalSec * sampleRate).toInt())
        val pcm = ShortArray(numSamples)
        val attackSamples = (0.035 * sampleRate).toInt().coerceAtLeast(1)
        val sustainEnd = (durationSec * 0.72 * sampleRate).toInt().coerceAtLeast(attackSamples + 1)

        var lpState = 0.0
        val cutoff = min(2200.0, freq * 3.4)
        val rc = 1.0 / (2.0 * PI * cutoff)
        val dt = 1.0 / sampleRate
        val alpha = dt / (rc + dt)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            // Warm triangle wave fundamental + soft 2nd harmonic sine
            val phase1 = 2.0 * PI * freq * t
            val tri = (2.0 / PI) * asin(sin(phase1))
            val harmonic = sin(2.0 * phase1) * 0.18
            val raw = tri + harmonic

            // Single-pole lowpass filter
            lpState += alpha * (raw - lpState)

            // Smooth monastic envelope
            val env = when {
                i < attackSamples -> i.toDouble() / attackSamples
                i < sustainEnd -> {
                    val frac = (i - attackSamples).toDouble() / (sustainEnd - attackSamples)
                    1.0 - 0.28 * frac
                }
                else -> {
                    val frac = (i - sustainEnd).toDouble() / max(1, numSamples - sustainEnd)
                    0.72 * exp(-5.0 * frac)
                }
            }

            val sample = (lpState * env * volume * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = sample.toShort()
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferBytes = max(minBuf, pcm.size * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.getOrNull() ?: return

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((totalSec * 1000).toLong() + 30L)
        } catch (_: InterruptedException) {
            // Cancelled cleanly
        } catch (_: Throwable) {
            // Audio device unavailable on headless emulator
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    fun stopAll() {
        playbackJob?.cancel()
        playbackJob = null
    }

    fun playPiece(
        piece: ChantPiece,
        bpm: Int,
        onHighlight: (lineIdx: Int, tokenId: String?) -> Unit,
        onComplete: () -> Unit
    ) {
        stopAll()
        val beatMs = max(180L, ((60.0 / bpm.coerceIn(40, 200)) * 1000.0).roundToLong())

        playbackJob = scope.launch {
            try {
                piece.lines.forEachIndexed { lineIdx, line ->
                    for (token in line.tokens) {
                        if (!isActive) return@launch

                        if (token.kind == NeumeKind.DIVISION) {
                            val pauseMult = when (token.division) {
                                DivisionType.FINALIS -> 1.4
                                DivisionType.MAIOR -> 1.1
                                DivisionType.MINOR -> 0.85
                                else -> 0.45
                            }
                            onHighlight(lineIdx, token.id)
                            delay((beatMs * pauseMult).roundToLong())
                            continue
                        }

                        if (token.pitches.isEmpty()) continue

                        val baseDurMs = if (token.episema == true) {
                            (beatMs * 1.25).roundToLong()
                        } else {
                            beatMs
                        }

                        token.pitches.forEachIndexed { idx, pos ->
                            if (!isActive) return@launch
                            val isLast = idx == token.pitches.lastIndex
                            val noteMs = if (isLast && token.mora == true) {
                                (baseDurMs * 1.75).roundToLong()
                            } else {
                                baseDurMs
                            }
                            val midi = MeinradEngine.staffPosToMidi(
                                pos = pos,
                                clef = line.clef,
                                bFlat = line.bFlatKey,
                                accidental = if (idx == 0) token.accidental else null
                            )
                            onHighlight(lineIdx, token.id)
                            playMidiNote(midi, max(0.18, (noteMs * 0.92) / 1000.0))
                            delay(noteMs)
                        }
                    }
                    delay((beatMs * 0.6).roundToLong())
                }
            } finally {
                onHighlight(-1, null)
                onComplete()
            }
        }
    }

    fun playLine(
        piece: ChantPiece,
        lineIndex: Int,
        bpm: Int,
        onHighlight: (lineIdx: Int, tokenId: String?) -> Unit,
        onComplete: () -> Unit
    ) {
        val line = piece.lines.getOrNull(lineIndex)
        if (line == null) {
            onComplete()
            return
        }
        val singleLinePiece = piece.copy(lines = listOf(line))
        playPiece(
            piece = singleLinePiece,
            bpm = bpm,
            onHighlight = { _, tokId -> onHighlight(lineIndex, tokId) },
            onComplete = onComplete
        )
    }
}
