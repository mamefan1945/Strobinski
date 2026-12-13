package com.mamefan1945.strobinski.dsp

import org.junit.Assume.assumeTrue
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Real-performance corpus test. Each overlapping production-sized YIN window
 * becomes a pitch frame; neighboring frames are grouped into note-like events.
 * These are automatically segmented estimates, not annotated ground truth.
 */
class RecordedPitchCorpusTest {
    private data class PitchFrame(val timeSeconds: Double, val frequencyHz: Double?)
    private data class NoteEvent(
        val startSeconds: Double,
        val endSeconds: Double,
        val frequenciesHz: List<Double>
    ) {
        val durationSeconds: Double get() = endSeconds - startSeconds
        val medianHz: Double get() = percentile(frequenciesHz.sorted(), 0.5)
        val p95SpreadCents: Double
            get() {
                val spread = frequenciesHz.map {
                    abs(1200.0 * ln(it / medianHz) / ln(2.0))
                }.sorted()
                return percentile(spread, 0.95)
            }
    }
    private data class TrackResult(
        val file: File,
        val activeWindows: Int,
        val detectedWindows: Int,
        val frames: List<PitchFrame>,
        val events: List<NoteEvent>
    )

    @Test
    fun tracksIndividualNotesInRealDudukKavalAndOudRecordings() {
        val configuredRoot = System.getenv("STROBINSKI_PITCH_CORPUS")
            ?: System.getProperty("strobinski.pitch.corpus")
        assumeTrue("Optional corpus not installed. See tools/pitch-reference/README.md",
            !configuredRoot.isNullOrBlank())
        val root = File(configuredRoot!!)
        assumeTrue("Corpus directory does not exist: $root", root.isDirectory)
        val files = root.walkTopDown()
            .filter { it.isFile && it.extension.equals("wav", ignoreCase = true) }
            .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
            .toList()
        assumeTrue("No WAV recordings found under $root", files.isNotEmpty())

        val results = files.map { analyze(it) }
        results.forEach { result ->
            val coverage = 100.0 * result.detectedWindows / result.activeWindows
            println(
                "PITCH_TRACK ${result.file.relativeTo(root).invariantSeparatorsPath}: " +
                    "${result.detectedWindows}/${result.activeWindows} active windows " +
                    "(${"%.1f".format(java.util.Locale.US, coverage)}%); " +
                    "${result.events.size} note-like events"
            )
            result.events.forEachIndexed { index, event ->
                val kind = when {
                    event.durationSeconds < 0.25 -> "short"
                    event.durationSeconds < 0.8 -> "medium"
                    else -> "sustained"
                }
                println(
                    "  NOTE ${index + 1}: ${formatTime(event.startSeconds)}–" +
                        "${formatTime(event.endSeconds)}s; ${kind}; " +
                        "${"%.2f".format(java.util.Locale.US, event.durationSeconds)}s; " +
                        "median=${"%.2f".format(java.util.Locale.US, event.medianHz)} Hz; " +
                        "p95 spread=${"%.1f".format(java.util.Locale.US, event.p95SpreadCents)} cents"
                )
            }
            assertTrue("YIN produced no usable pitch windows for ${result.file.name}",
                result.detectedWindows > 0)
            assertTrue("No note-like pitch events found for ${result.file.name}",
                result.events.isNotEmpty())
        }
        val instruments = files.mapNotNull { it.parentFile?.name?.lowercase() }.toSet()
        assertTrue("Add at least one duduk WAV under samples/duduk", "duduk" in instruments)
        assertTrue("Add at least one kaval WAV under samples/kaval", "kaval" in instruments)
        assertTrue("Add at least one oud WAV under samples/oud", "oud" in instruments)
    }

    private fun analyze(file: File): TrackResult {
        val mono48k = readMono48kPcmWav(file)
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
        val frames = mutableListOf<PitchFrame>()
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
            var frequency: Double? = null
            if (rms >= 0.0004) {
                activeWindows++
                val estimate = detector.estimate(window)
                if (estimate != null && estimate.isUsable) frequency = estimate.frequencyHz
            }
            frames += PitchFrame(start.toDouble() / ANALYSIS_RATE, frequency)
            start += HOP_SIZE
        }
        assertTrue("Recording is too short for a production-sized analysis window: $file",
            activeWindows > 0)
        val events = segmentNoteEvents(frames)
        return TrackResult(file, activeWindows, frames.count { it.frequencyHz != null }, frames, events)
    }

    /**
     * Split on silence/dropouts or a sustained pitch jump. The 75-cent boundary
     * tolerates ordinary vibrato while separating clearly different notes.
     * Events shorter than 250 ms are retained and reported, not discarded.
     */
    private fun segmentNoteEvents(frames: List<PitchFrame>): List<NoteEvent> {
        val events = mutableListOf<NoteEvent>()
        var current = mutableListOf<PitchFrame>()
        fun finish() {
            if (current.isNotEmpty()) {
                val values = current.mapNotNull { it.frequencyHz }
                if (values.isNotEmpty()) {
                    val first = current.first()
                    val last = current.last()
                    events += NoteEvent(
                        first.timeSeconds,
                        last.timeSeconds + HOP_SIZE.toDouble() / ANALYSIS_RATE,
                        values
                    )
                }
                current = mutableListOf()
            }
        }
        for (frame in frames) {
            val hz = frame.frequencyHz
            if (hz == null) {
                finish()
                continue
            }
            val currentMedian = if (current.isEmpty()) null else
                percentile(current.mapNotNull { it.frequencyHz }.sorted(), 0.5)
            val jumpCents = if (currentMedian == null) 0.0 else
                abs(1200.0 * ln(hz / currentMedian) / ln(2.0))
            if (current.isNotEmpty() && jumpCents > NOTE_SPLIT_CENTS) finish()
            current += frame
        }
        finish()
        return events
    }

    /** Minimal PCM WAV decoder: supports integer PCM, 16-bit little-endian mono/stereo. */
    private fun readMono48kPcmWav(file: File): FloatArray {
        val bytes = file.readBytes()
        require(bytes.size >= 44 && ascii(bytes, 0, 4) == "RIFF" &&
            ascii(bytes, 8, 4) == "WAVE") { "Not a RIFF/WAVE file: $file" }
        var offset = 12
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var format = 0
        var blockAlign = 0
        var dataOffset = -1
        var dataSize = 0
        while (offset + 8 <= bytes.size) {
            val chunkId = ascii(bytes, offset, 4)
            val chunkSize = readUInt32(bytes, offset + 4).toInt()
            val body = offset + 8
            require(chunkSize >= 0 && body.toLong() + chunkSize <= bytes.size) {
                "Invalid WAV chunk in $file"
            }
            when (chunkId) {
                "fmt " -> {
                    require(chunkSize >= 16) { "Invalid WAV fmt chunk in $file" }
                    format = readUInt16(bytes, body)
                    channels = readUInt16(bytes, body + 2)
                    sampleRate = readUInt32(bytes, body + 4).toInt()
                    blockAlign = readUInt16(bytes, body + 12)
                    bitsPerSample = readUInt16(bytes, body + 14)
                    // WAVE_FORMAT_EXTENSIBLE stores the real encoding in its SubFormat GUID.
                    if (format == 0xfffe && chunkSize >= 40) {
                        format = readUInt16(bytes, body + 24)
                        val validBits = readUInt16(bytes, body + 18)
                        if (validBits in 1..bitsPerSample) bitsPerSample = validBits
                    }
                }
                "data" -> {
                    dataOffset = body
                    dataSize = chunkSize
                }
            }
            offset = body + chunkSize + (chunkSize and 1)
        }
        val bytesPerSample = (bitsPerSample + 7) / 8
        val supportedPcm = format == 1 && bitsPerSample in listOf(8, 16, 24, 32)
        val supportedFloat = format == 3 && bitsPerSample == 32
        require((supportedPcm || supportedFloat) && channels in 1..8) {
            "Unsupported WAV encoding (format=$format, bits=$bitsPerSample, channels=$channels) in $file; supported: PCM 8/16/24/32-bit or IEEE float 32-bit"
        }
        require(sampleRate > 0 && dataOffset >= 0) { "Missing WAV format/data chunk in $file" }
        val frameSize = blockAlign.takeIf { it >= channels * bytesPerSample }
            ?: (channels * bytesPerSample)
        val frameCount = dataSize / frameSize
        require(frameCount > 1) { "Empty WAV data in $file" }
        val mono = FloatArray(frameCount)
        for (frame in 0 until frameCount) {
            var sum = 0.0
            for (channel in 0 until channels) {
                val p = dataOffset + frame * frameSize + channel * bytesPerSample
                val value = if (supportedFloat) {
                    Float.fromBits(readUInt32(bytes, p).toInt()).toDouble()
                } else {
                    when (bitsPerSample) {
                        8 -> ((bytes[p].toInt() and 0xff) - 128) / 128.0
                        16 -> {
                            val raw = (bytes[p].toInt() and 0xff) or
                                ((bytes[p + 1].toInt() and 0xff) shl 8)
                            raw.toShort() / 32768.0
                        }
                        24 -> {
                            var raw = (bytes[p].toInt() and 0xff) or
                                ((bytes[p + 1].toInt() and 0xff) shl 8) or
                                ((bytes[p + 2].toInt() and 0xff) shl 16)
                            if ((raw and 0x800000) != 0) raw = raw or -0x1000000
                            raw / 8388608.0
                        }
                        else -> {
                            val raw = readUInt32(bytes, p).toInt()
                            raw / 2147483648.0
                        }
                    }
                }
                sum += if (value.isFinite()) value else 0.0
            }
            mono[frame] = (sum / channels).toFloat()
        }
        if (sampleRate == TARGET_RATE) return mono
        val outputSize = (mono.size.toDouble() * TARGET_RATE / sampleRate).toInt()
        return FloatArray(outputSize) { index ->
            val position = index.toDouble() * sampleRate / TARGET_RATE
            val left = position.toInt().coerceIn(0, mono.lastIndex)
            val right = (left + 1).coerceAtMost(mono.lastIndex)
            val fraction = (position - left).toFloat()
            mono[left] * (1f - fraction) + mono[right] * fraction
        }
    }

    private fun ascii(bytes: ByteArray, offset: Int, length: Int) =
        String(bytes, offset, length, Charsets.US_ASCII)

    private fun readUInt16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or ((bytes[offset + 1].toInt() and 0xff) shl 8)

    private fun readUInt32(bytes: ByteArray, offset: Int): Long =
        (bytes[offset].toLong() and 0xff) or
            ((bytes[offset + 1].toLong() and 0xff) shl 8) or
            ((bytes[offset + 2].toLong() and 0xff) shl 16) or
            ((bytes[offset + 3].toLong() and 0xff) shl 24)

    private fun formatTime(seconds: Double) = "%.2f".format(java.util.Locale.US, seconds)

    private companion object {
        // Also used by the nested NoteEvent data class, so this must be static.
        fun percentile(sorted: List<Double>, fraction: Double): Double {
            val index = ((sorted.size - 1) * fraction).toInt().coerceIn(0, sorted.lastIndex)
            return sorted[index]
        }

        const val TARGET_RATE = 48_000
        const val DECIMATION = 4
        const val ANALYSIS_RATE = TARGET_RATE / DECIMATION
        const val WINDOW_SIZE = 2_048
        const val HOP_SIZE = 1_024
        const val NOTE_SPLIT_CENTS = 75.0
    }
}
