package com.mamefan1945.strobinski.audio

import android.media.AudioFormat
import android.media.AudioDeviceInfo
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import android.os.Handler
import android.os.Looper
import com.mamefan1945.strobinski.dsp.PitchEstimate
import com.mamefan1945.strobinski.dsp.PitchStabilizer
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
        private const val WINDOW_SIZE = 2_048
        private const val HOP_SIZE = 1_024
        private const val DECIMATION = 4
        private const val ANALYSIS_RATE = SAMPLE_RATE / DECIMATION
    }

    private val running = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var recorder: AudioRecord? = null
    @Volatile private var preferredInputDevice: AudioDeviceInfo? = null

    fun setInputDevice(device: AudioDeviceInfo?) {
        preferredInputDevice = device
        recorder?.setPreferredDevice(device)
    }
    @Volatile private var activeDetector: YinPitchDetector? = null
    @Volatile private var activeHarmonicAnalyzer: com.mamefan1945.strobinski.dsp.HarmonicAnalyzer? = null
    @Volatile private var minimumFundamentalHz = 25.0
    @Volatile private var maximumFundamentalHz = 5_000.0
    @Volatile private var harmonicCeilingHz = 12_000.0

    fun setInstrumentRange(minimumHz: Double, maximumHz: Double, harmonicLimitHz: Double) {
        require(minimumHz > 0.0 && maximumHz > minimumHz && maximumHz < ANALYSIS_RATE / 2.0)
        require(harmonicLimitHz > 0.0 && harmonicLimitHz < SAMPLE_RATE / 2.0)
        minimumFundamentalHz = minimumHz
        maximumFundamentalHz = maximumHz
        harmonicCeilingHz = harmonicLimitHz
        activeDetector?.setFrequencyRange(minimumHz, maximumHz)
        activeHarmonicAnalyzer?.setMaxAnalysisFrequencyHz(harmonicLimitHz)
    }
    @Volatile private var sensitivity: Float = 65f

    /** Higher values accept weaker periodicity; lower values are stricter. */
    fun setSensitivity(value: Float) {
        sensitivity = value.coerceIn(10f, 100f)
        val normalized = (sensitivity / 100f)
        activeDetector?.setThreshold(0.10 + normalized * 0.14)
    }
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
            preferredInputDevice?.let { audioRecord.setPreferredDevice(it) }
            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                throw IllegalStateException("The microphone could not be initialized.")
            }

            val chunk = ShortArray(HOP_SIZE)
            val window = FloatArray(WINDOW_SIZE)
            // Keep a time-aligned full-rate window for upper-harmonic analysis.
            val rawWindow = FloatArray(WINDOW_SIZE * DECIMATION)
            val decimated = FloatArray(HOP_SIZE / DECIMATION)
            val rawPending = ShortArray(DECIMATION)
            var rawPendingCount = 0
            var filled = 0
            var rawFilled = 0
            val detector = YinPitchDetector(ANALYSIS_RATE, minimumFundamentalHz, maximumFundamentalHz)
            activeDetector = detector
            detector.setThreshold(0.10 + (sensitivity / 100f) * 0.14)
            val stabilizer = PitchStabilizer()
            val harmonicAnalyzer = com.mamefan1945.strobinski.dsp.HarmonicAnalyzer(SAMPLE_RATE, harmonicCeilingHz)
            activeHarmonicAnalyzer = harmonicAnalyzer

            audioRecord.startRecording()
            while (running.get()) {
                val count = audioRecord.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                if (count < 0) throw IllegalStateException("Microphone read failed ($count).")
                if (count == 0) continue

                // Preserve the original 48 kHz samples before decimation. This window
                // spans the same duration as the 12 kHz YIN window.
                val rawChunk = FloatArray(count) { i -> chunk[i] / 32768f }
                if (rawFilled + count > rawWindow.size) {
                    val overflow = rawFilled + count - rawWindow.size
                    System.arraycopy(rawWindow, overflow, rawWindow, 0, rawFilled - overflow)
                    rawFilled -= overflow
                }
                System.arraycopy(rawChunk, 0, rawWindow, rawFilled, count)
                rawFilled += count

                var groups = 0
                for (i in 0 until count) {
                    rawPending[rawPendingCount++] = chunk[i]
                    if (rawPendingCount == DECIMATION) {
                        // Four-sample box average provides inexpensive anti-alias filtering
                        // before reducing the analysis rate to 12 kHz.
                        val average = rawPending.sumOf { it.toInt() } * 0.25f
                        decimated[groups++] = average / 32768f
                        rawPendingCount = 0
                    }
                }

                if (groups == 0) continue
                if (filled + groups > WINDOW_SIZE) {
                    val overflow = filled + groups - WINDOW_SIZE
                    System.arraycopy(window, overflow, window, 0, filled - overflow)
                    filled -= overflow
                }
                System.arraycopy(decimated, 0, window, filled, groups)
                filled += groups

                if (filled == WINDOW_SIZE && rawFilled == rawWindow.size) {
                    val estimate = detector.estimate(window)
                    val enriched = estimate?.copy(harmonicFrequenciesHz = harmonicAnalyzer.estimate(rawWindow, estimate.frequencyHz))
                    val stable = stabilizer.update(enriched)
                    mainHandler.post { if (running.get()) onPitch(stable) }
                }
            }
        } catch (t: Throwable) {
            if (running.get()) {
                val message = t.message ?: "Audio capture failed."
                // The capture loop clears running in finally before this main-thread
                // callback is normally dispatched. Do not re-check running here:
                // that suppressed every real startup/read error.
                mainHandler.post { onError(message) }
            }
        } finally {
            running.set(false)
            try { audioRecord?.stop() } catch (_: Throwable) { }
            audioRecord?.release()
            recorder = null
            activeDetector = null
            activeHarmonicAnalyzer = null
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
