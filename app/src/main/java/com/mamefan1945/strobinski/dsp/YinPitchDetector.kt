package com.mamefan1945.strobinski.dsp

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * YIN cumulative-mean-normalized-difference estimator.
 * The first sufficiently deep trough is preferred over the global minimum to reduce octave errors.
 * Parabolic interpolation refines the selected period between samples.
 */
class YinPitchDetector(
    private val sampleRate: Int = 48_000,
    @Volatile private var minFrequencyHz: Double = 25.0,
    @Volatile private var maxFrequencyHz: Double = 5_000.0,
    @Volatile private var threshold: Double = 0.15
) {
    fun setFrequencyRange(minimumHz: Double, maximumHz: Double) {
        require(minimumHz > 0.0 && maximumHz > minimumHz && maximumHz < sampleRate / 2.0)
        minFrequencyHz = minimumHz
        maxFrequencyHz = maximumHz
    }

    fun setThreshold(value: Double) {
        require(value in 0.05..0.35)
        threshold = value
    }

    fun estimate(samples: FloatArray): PitchEstimate? {
        if (samples.size < 2_048) return null
        val mean = samples.average().toFloat()
        var energy = 0.0
        for (sample in samples) {
            val centered = sample - mean
            energy += centered * centered
        }
        val rms = sqrt(energy / samples.size)
        if (rms < 0.0004) return null

        val minTau = max(2, (sampleRate / maxFrequencyHz).toInt())
        val maxTau = minOf(samples.size / 2, (sampleRate / minFrequencyHz).toInt())
        if (maxTau <= minTau + 2) return null

        val difference = DoubleArray(maxTau + 1)
        for (tau in 1..maxTau) {
            var sum = 0.0
            val limit = samples.size - tau
            var i = 0
            while (i < limit) {
                val a = (samples[i] - mean).toDouble()
                val b = (samples[i + tau] - mean).toDouble()
                val delta = a - b
                sum += delta * delta
                i++
            }
            difference[tau] = sum
        }

        val cmnd = DoubleArray(maxTau + 1)
        cmnd[0] = 1.0
        var runningSum = 0.0
        for (tau in 1..maxTau) {
            runningSum += difference[tau]
            cmnd[tau] = if (runningSum > 0.0) difference[tau] * tau / runningSum else 1.0
        }

        var candidate = -1
        var tau = minTau
        while (tau <= maxTau) {
            if (cmnd[tau] < threshold) {
                while (tau + 1 <= maxTau && cmnd[tau + 1] < cmnd[tau]) tau++
                candidate = tau
                break
            }
            tau++
        }
        if (candidate < 0) {
            var best = minTau
            for (i in minTau..maxTau) if (cmnd[i] < cmnd[best]) best = i
            if (cmnd[best] > 0.35) return null
            candidate = best
        }

        // Interpolate the raw difference-function trough rather than the CMND
        // trough. This avoids a measurable bias around common guitar frequencies.
        val left = difference[maxOf(minTau, candidate - 1)]
        val center = difference[candidate]
        val right = difference[minOf(maxTau, candidate + 1)]
        val denominator = left - 2.0 * center + right
        val shift = if (abs(denominator) > 1e-12) {
            (0.5 * (left - right) / denominator).coerceIn(-1.0, 1.0)
        } else 0.0
        val refinedTau = candidate + shift
        val frequency = sampleRate / refinedTau
        if (!frequency.isFinite() || frequency !in minFrequencyHz..maxFrequencyHz) return null

        return PitchEstimate(
            frequencyHz = frequency,
            // Confidence must come from the normalized CMND trough. The raw
            // difference value is amplitude-dependent and can be far greater than 1,
            // which incorrectly drove confidence to zero for ordinary input levels.
            confidence = (1.0 - cmnd[candidate]).coerceIn(0.0, 1.0),
            rms = rms
        )
    }
}
