package com.mamefan1945.strobinski.dsp

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Tracks the fundamental and first two overtones independently.
 * Frequencies are measured from the spectrum; they are not inferred by
 * multiplying the fundamental, so inharmonic partials remain independent.
 */
class HarmonicAnalyzer(
    private val sampleRate: Int,
    @Volatile private var maxAnalysisFrequencyHz: Double = 12_000.0
) {
    fun setMaxAnalysisFrequencyHz(value: Double) {
        require(value > 0.0 && value < sampleRate / 2.0)
        maxAnalysisFrequencyHz = value
    }

    fun estimate(samples: FloatArray, fundamentalHz: Double): List<Double?> {
        val n = samples.size
        if (n < 256 || Integer.bitCount(n) != 1 || fundamentalHz <= 0.0) {
            return List(3) { null }
        }

        val real = DoubleArray(n)
        val imag = DoubleArray(n)
        for (i in samples.indices) {
            val window = 0.5 - 0.5 * cos(2.0 * PI * i / (n - 1))
            real[i] = samples[i] * window
        }
        fft(real, imag)

        val peaks = DoubleArray(3)
        val bins = DoubleArray(3)
        for (harmonic in 1..3) {
            val expected = fundamentalHz * harmonic
            // Keep a small margin below Nyquist and honor the configured harmonic ceiling.
            if (expected >= minOf(maxAnalysisFrequencyHz, sampleRate * 0.49)) continue
            val expectedBin = expected * n / sampleRate
            val radius = max(2, ceil(expectedBin * 0.07).toInt())
            val first = max(1, expectedBin.toInt() - radius)
            val last = minOf(n / 2 - 1, expectedBin.toInt() + radius)
            var best = -1
            var bestPower = 0.0
            for (bin in first..last) {
                val power = real[bin] * real[bin] + imag[bin] * imag[bin]
                if (power > bestPower) {
                    bestPower = power
                    best = bin
                }
            }
            if (best > 0) {
                fun logMagnitude(bin: Int): Double {
                    val power = real[bin] * real[bin] + imag[bin] * imag[bin]
                    return ln(sqrt(power).coerceAtLeast(1e-20))
                }
                val left = logMagnitude(best - 1)
                val center = logMagnitude(best)
                val right = logMagnitude(best + 1)
                val denominator = left - 2.0 * center + right
                val correction = if (kotlin.math.abs(denominator) > 1e-12) {
                    (0.5 * (left - right) / denominator).coerceIn(-0.5, 0.5)
                } else 0.0
                bins[harmonic - 1] = best + correction
                peaks[harmonic - 1] = bestPower
            }
        }

        val fundamentalPower = peaks[0]
        return (1..3).map { harmonic ->
            val index = harmonic - 1
            if (peaks[index] <= 0.0 ||
                (harmonic > 1 && peaks[index] < fundamentalPower * 0.0001)
            ) null else bins[index] * sampleRate / n
        }
    }

    private fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var length = 2
        while (length <= n) {
            val angle = -2.0 * PI / length
            val stepReal = cos(angle)
            val stepImag = sin(angle)
            for (start in 0 until n step length) {
                var wr = 1.0
                var wi = 0.0
                for (offset in 0 until length / 2) {
                    val even = start + offset
                    val odd = even + length / 2
                    val tr = wr * real[odd] - wi * imag[odd]
                    val ti = wr * imag[odd] + wi * real[odd]
                    real[odd] = real[even] - tr
                    imag[odd] = imag[even] - ti
                    real[even] += tr
                    imag[even] += ti
                    val nextWr = wr * stepReal - wi * stepImag
                    wi = wr * stepImag + wi * stepReal
                    wr = nextWr
                }
            }
            length = length shl 1
        }
    }
}
