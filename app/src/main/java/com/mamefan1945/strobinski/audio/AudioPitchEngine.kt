package com.mamefan1945.strobinski.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import com.mamefan1945.strobinski.dsp.PitchEstimate
import com.mamefan1945.strobinski.dsp.YinPitchDetector
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Low-latency mono PCM capture with an overlapped analysis window.
 * Blocking reads and DSP work happen away from the UI thread.
 */
class AudioPitchEngine(
    private val onPitch: (PitchEstimate?) -> Unit,
    private val onError: (String) -> Unit
) {
    companion object {
        const val SAMPLE_RATE = 48_000
        private const val WINDOW_SIZE = 8_192
        private const val HOP_SIZE = 1_024
    }

    private val running = AtomicBoolean(false)
    @Volatile private var recorder: AudioRecord? = null
    private var worker: Thread? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        worker = thread(name = "Strobinski-Audio") {
            try { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) } catch (_: SecurityException) { }
            captureLoop()
        }
    }

    private fun captureLoop() {
        var audioRecord: AudioRecord? = null
        try {
            val minBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) throw IllegalStateException("This device does not support the requested audio format.")

            val bufferBytes = maxOf(minBuffer * 2, HOP_SIZE * 4)
            audioRecord = createRecorder(bufferBytes)
            recorder = audioRecord
            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("The microphone could not be initialized.")
            }

            val chunk = ShortArray(HOP_SIZE)
            val window = FloatArray(WINDOW_SIZE)
            var filled = 0
            val detector = YinPitchDetector(SAMPLE_RATE)

            audioRecord.startRecording()
            while (running.get()) {
                val count = audioRecord.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                if (count < 0) throw IllegalStateException("Microphone read failed ($count).")
                if (count == 0) continue

                if (filled + count > WINDOW_SIZE) {
                    val overflow = filled + count - WINDOW_SIZE
                    System.arraycopy(window, overflow, window, 0, filled - overflow)
                    filled -= overflow
                }
                for (i in 0 until count) window[filled + i] = chunk[i] / 32768f
                filled += count

                if (filled == WINDOW_SIZE) {
                    val estimate = detector.estimate(window)
                    onPitch(estimate?.takeIf { it.isUsable })
                }
            }
        } catch (t: Throwable) {
            if (running.get()) onError(t.message ?: "Audio capture failed.")
        } finally {
            running.set(false)
            try { audioRecord?.stop() } catch (_: Throwable) { }
            audioRecord?.release()
            recorder = null
        }
    }

    private fun createRecorder(bufferBytes: Int): AudioRecord {
        if (android.os.Build.VERSION.SDK_INT >= 24) {
            try {
                val unprocessed = AudioRecord(
                    MediaRecorder.AudioSource.UNPROCESSED,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
                if (unprocessed.state == AudioRecord.STATE_INITIALIZED) return unprocessed
                unprocessed.release()
            } catch (_: Throwable) { }
        }
        return AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferBytes
        )
    }

    fun stop() {
        running.set(false)
        try { recorder?.stop() } catch (_: Throwable) { }
        worker?.join(500)
        worker = null
    }
}
