package com.mamefan1945.strobinski.dsp

data class PitchEstimate(
    val frequencyHz: Double,
    val confidence: Double,
    val rms: Double,
    val harmonicFrequenciesHz: List<Double?> = emptyList()
) {
    val isUsable: Boolean
        get() = frequencyHz.isFinite() && frequencyHz > 0.0 && confidence >= 0.72 && rms >= 0.0005
}
