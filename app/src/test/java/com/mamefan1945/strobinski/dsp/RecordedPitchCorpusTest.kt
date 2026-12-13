package com.mamefan1945.strobinski.dsp

import org.junit.Assume.assumeTrue
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Optional real-recording smoke/robustness corpus.
 *
 * Set STROBINSKI_PITCH_CORPUS to tools/pitch-reference/samples. Files are decoded,
 * converted to mono 48 kHz PCM, box-averaged 4:1, then passed to the same YIN
 * implementation and 2048-sample/1024-hop analysis geometry used by AudioPitchEngine.
 */
class RecordedPitchCorpusTest {
    private data class TrackResult(
        val file: File,
        val activeWindows: Int,
        val detectedWindows: Int,
        val medianHz: Double,
        val p95SpreadCents: Double
    )

    @Test
    fun tracksRealDudukKavalAndOudRecordingsThroughProductionYinWindow() {
        val configuredRoot = System.getenv("STROBINSKI_PITCH_CORPUS")
            ?: System.getProperty("strobinski.pitch.corpus")
        assumeTrue(
            "Optional corpus not installed. See tools/pitch-reference/README.md",
            !configuredRoot.isNullOrBlank()
        )
        val root = File(configuredRoot!!)
        assumeTrue("Corpus directory does not exist: $root", root.isDirectory)
        val files = root.walkTopDown()
            .filter { it.isFile && it.extension.equals("wav", ignoreCase = true) }
            .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
            .toList()
        assumeTrue("No WAV recordings found under $root", files.isNotEmpty())

        val results = files.map { analyze(it) }
        results.forEach { result ->
            println(
                "PITCH_CORPUS ${result.file.relativeTo(root).invariantSeparatorsPath}: " +
                    "${result.detectedWindows}/${result.activeWindows} active windows detected; " +
                    "median=${"%.2f".format(java.util.Locale.US, result.medianHz)} Hz; " +
                    "p95 spread=${"%.1f".format(java.util.Locale.US, result.p95SpreadCents)} cents"
            )
            assertTrue(
                "YIN produced no usable pitch windows for ${result.file.name}",
                result.detectedWindows > 0
            )
        }
        val instruments = files.mapNotNull { it.parentFile?.name?.lowercase() }.toSet()
        assertTrue("Add at least one duduk WAV under samples/duduk", "duduk" in instruments)
        assertTrue("Add at least one kaval WAV under samples/kaval", "kaval" in instruments)
        assertTrue("Add at least one oud WAV under samples/oud", "oud" in instruments)
    }

    private fun analyze(file: File): TrackResult {
        val mono48k = readMono48k(file)
        val analysis = FloatArray(mono48k.size / DECIMATION)
        var out = 0
        var i = 0
        while (i + DECIMATION <= mono48k.size) {
            var sum = 0f
            for (j in 0 until DECIMATION) sum += mono48k[i + j]
            analysis[out++] = sum / DECIMATION
            i += DECIMATION
        }

        val detector = YinPitchDetector(
            sampleRate = ANALYSIS_RATE,
            minFrequencyHz = 25.0,
            maxFrequencyHz = 5_000.0,
            threshold = 0.191
        )
        val estimates = mutableListOf<Double>()
        var activeWindows = 0
        var start = 0
        while (start + WINDOW_SIZE <= analysis.size) {
            val window = analysis.copyOfRange(start, start + WINDOW_SIZE)
            val mean = window.average().toFloat()
            var energy = 0.0
            for (sample in window) {
                val centered = sample - mean
                energy += centered * centered
            }
            val rms = sqrt(energy / window.size)
            if (rms >= 0.0004) {
                activeWindows++
                val estimate = detector.estimate(window)
                if (estimate != null && estimate.isUsable) {
                    estimates += estimate.frequencyHz
                }
            }
            start += HOP_SIZE
        }

        assertTrue("Recording is too short for a production-sized analysis window: $file",
            activeWindows > 0)
        assertTrue("No active pitch windows in recording: $file", estimates.isNotEmpty())
        val sorted = estimates.sorted()
        val median = percentile(sorted, 0.50)
        val spreads = sorted.map { abs(1200.0 * ln(it / median) / ln(2.0)) }.sorted()
        return TrackResult(
            file = file,
            activeWindows = activeWindows,
            detectedWindows = estimates.size,
            medianHz = median,
            p95SpreadCents = percentile(spreads, 0.95)
        )
    }

    private fun readMono48k(file: File): FloatArray {
        val input = AudioSystem.getAudioInputStream(file)
        val source = input.format
        require(source.sampleRate > 0 && source.channels > 0) {
            "Unsupported WAV format in $file: $source"
        }
        val pcm16 = AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED,
            source.sampleRate,
            16,
            source.channels,
            source.channels * 2,
            source.sampleRate,
            false
        )
        val converted = AudioSystem.getAudioInputStream(pcm16, input)
        val bytes = ByteArrayOutputStream().use { output ->
            converted.use { it.transferTo(output) }
            output.toByteArray()
        }
        val frameSize = pcm16.frameSize
        val frames = bytes.size / frameSize
        val mono = FloatArray(frames)
        for (frame in 0 until frames) {
            var sum = 0f
            val base = frame * frameSize
            for (channel in 0 until pcm16.channels) {
                val offset = base + channel * 2
                val low = bytes[offset].toInt() and 0xff
                val high = bytes[offset + 1].toInt()
                val sample = (high shl 8) or low
                sum += sample / 32768f
            }
            mono[frame] = sum / pcm16.channels
        }
        if (source.sampleRate.toInt() == TARGET_RATE) return mono

        // Linear interpolation is only the file-rate normalization step. The
        // production 4-sample box average and YIN window are applied afterward.
        val outputSize = (mono.size.toDouble() * TARGET_RATE / source.sampleRate).toInt()
        return FloatArray(outputSize) { index ->
            val position = index.toDouble() * source.sampleRate / TARGET_RATE
            val left = position.toInt().coerceIn(0, mono.lastIndex)
            val right = (left + 1).coerceAtMost(mono.lastIndex)
            val fraction = (position - left).toFloat()
            mono[left] * (1f - fraction) + mono[right] * fraction
        }
    }

    private fun percentile(sorted: List<Double>, fraction: Double): Double {
        val index = ((sorted.size - 1) * fraction).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }

    private companion object {
        const val TARGET_RATE = 48_000
        const val DECIMATION = 4
        const val ANALYSIS_RATE = TARGET_RATE / DECIMATION
        const val WINDOW_SIZE = 2_048
        const val HOP_SIZE = 1_024
    }
}
