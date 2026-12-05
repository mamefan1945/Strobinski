package com.mamefan1945.strobinski.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class ToneWaveform(val label: String) {
    SINE("Sine"), SQUARE("Square"), TRIANGLE("Triangle"), SAWTOOTH("Sawtooth")
}

/** Continuous 48 kHz mono tone output. All synthesis happens off the UI thread. */
class ToneGenerator(private val onError: (String) -> Unit = {}) {
    companion object {
        const val SAMPLE_RATE = 48_000
        private const val BLOCK_FRAMES = 1_024
    }

    private val playing = AtomicBoolean(false)
    @Volatile private var track: AudioTrack? = null
    @Volatile private var worker: Thread? = null
    @Volatile private var frequencyHz = 440.0
    @Volatile private var amplitude = 0.18
    @Volatile private var waveform = ToneWaveform.SINE
    @Volatile private var harmonicCount = 8

    fun configure(frequency: Double, volume: Float, shape: ToneWaveform, harmonics: Int) {
        frequencyHz = frequency.coerceIn(20.0, 12_000.0)
        amplitude = volume.coerceIn(0f, 0.8f).toDouble()
        waveform = shape
        harmonicCount = harmonics.coerceIn(1, 31)
    }

    fun start() {
        if (!playing.compareAndSet(false, true)) return
        worker = thread(name = "Strobinski-Tone") {
            var audio: AudioTrack? = null
            try {
                val minBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                require(minBytes > 0) { "Audio output is unavailable on this device." }
                audio = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                    .setAudioFormat(AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                    .setBufferSizeInBytes(maxOf(minBytes, BLOCK_FRAMES * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (audio.state != AudioTrack.STATE_INITIALIZED) error("Audio output could not be initialized.")
                track = audio
                audio.play()
                val samples = ShortArray(BLOCK_FRAMES)
                var phase = 0.0
                while (playing.get()) {
                    val f = frequencyHz
                    val gain = amplitude
                    val shape = waveform
                    val count = minOf(harmonicCount, maxOf(1, ((SAMPLE_RATE * 0.48) / f).toInt()))
                    val step = 2.0 * PI * f / SAMPLE_RATE
                    for (i in samples.indices) {
                        val value = when (shape) {
                            ToneWaveform.SINE -> sin(phase)
                            ToneWaveform.SQUARE -> fourier(phase, count, 1)
                            ToneWaveform.TRIANGLE -> fourier(phase, count, 2)
                            ToneWaveform.SAWTOOTH -> fourier(phase, count, 0)
                        }
                        samples[i] = (value * gain * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        phase = (phase + step).mod(2.0 * PI)
                    }
                    var offset = 0
                    while (offset < samples.size && playing.get()) {
                        val written = audio.write(samples, offset, samples.size - offset, AudioTrack.WRITE_BLOCKING)
                        if (written < 0) throw IllegalStateException("Audio output failed ($written).")
                        offset += written
                    }
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (failure: Throwable) {
                if (playing.get()) onError(failure.message ?: "Audio output failed.")
            } finally {
                playing.set(false)
                try { audio?.pause() } catch (_: Throwable) { }
                try { audio?.flush() } catch (_: Throwable) { }
                try { audio?.release() } catch (_: Throwable) { }
                track = null
                if (worker === Thread.currentThread()) worker = null
            }
        }
    }

    private fun fourier(phase: Double, count: Int, kind: Int): Double {
        var sum = 0.0
        var weightSum = 0.0
        for (n in 1..count) {
            val weight = when (kind) {
                1 -> if (n % 2 == 0) 0.0 else 1.0 / n
                2 -> if (n % 2 == 0) 0.0 else (if ((n / 2) % 2 == 0) 1.0 else -1.0) / (n * n).toDouble()
                else -> (if (n % 2 == 0) -1.0 else 1.0) / n
            }
            sum += weight * sin(phase * n)
            weightSum += abs(weight)
        }
        return if (weightSum > 0.0) sum / weightSum else 0.0
    }

    fun stop() {
        playing.set(false)
        try { track?.pause() } catch (_: Throwable) { }
        val activeWorker = worker
        if (activeWorker != null && activeWorker !== Thread.currentThread()) {
            try { activeWorker.join(750) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        }
    }

    fun isPlaying(): Boolean = playing.get()
}
