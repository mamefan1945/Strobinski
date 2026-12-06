package com.mamefan1945.strobinski

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.mamefan1945.strobinski.audio.ToneGenerator
import com.mamefan1945.strobinski.audio.ToneWaveform
import com.mamefan1945.strobinski.dsp.YinPitchDetector
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sin

@Composable
internal fun ToneGeneratorDialog(onDismiss: () -> Unit, referenceHz: Double) {
    var frequencyText by remember { mutableStateOf(referenceHz.toString()) }
    var frequency by remember { mutableDoubleStateOf(referenceHz) }
    var volume by remember { mutableFloatStateOf(0.18f) }
    var waveform by remember { mutableStateOf(ToneWaveform.SINE) }
    var harmonics by remember { mutableFloatStateOf(8f) }
    var playing by remember { mutableStateOf(false) }
    var selfTestReport by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val generator = remember {
        ToneGenerator { message ->
            Handler(Looper.getMainLooper()).post { error = message; playing = false }
        }
    }
    fun applyTone() { generator.configure(frequency, volume, waveform, harmonics.toInt()) }
    DisposableEffect(Unit) { onDispose { generator.stop() } }

    Dialog(onDismissRequest = onDismiss) {
        Surface(Modifier.fillMaxWidth(), color = Color(0xFF111821), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("TONE GENERATOR", color = Color(0xFFF3F7FA), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("48 kHz · real-time synthesis", color = Color(0xFF8493A5), fontSize = 10.sp)
                    }
                    TextButton(onClick = onDismiss) { Text("CLOSE", color = Color(0xFF5BE7D0)) }
                }
                Text("FREQUENCY", color = Color(0xFF8493A5), fontSize = 10.sp)
                OutlinedTextField(value = frequencyText, onValueChange = { value ->
                    frequencyText = value
                    value.toDoubleOrNull()?.takeIf { it in 20.0..12_000.0 }?.let { frequency = it; applyTone() }
                }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    suffix = { Text("Hz") }, textStyle = TextStyle(color = Color(0xFFF3F7FA)),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text("FREQUENCY ADJUST", color = Color(0xFF8493A5), fontSize = 10.sp)
                val frequencySlider = (log2(frequency / 20.0) / log2(12_000.0 / 20.0)).toFloat().coerceIn(0f, 1f)
                Slider(value = frequencySlider, onValueChange = { position ->
                    frequency = 20.0 * (12_000.0 / 20.0).pow(position.toDouble())
                    frequencyText = "%.3f".format(frequency)
                    applyTone()
                })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("20 Hz", color = Color(0xFF8493A5), fontSize = 9.sp)
                    Text("12 kHz", color = Color(0xFF8493A5), fontSize = 9.sp)
                }
                Text("${toneNoteName(frequency, referenceHz)}  ·  ${"%.3f".format(frequency)} Hz",
                    color = Color(0xFF5BE7D0), fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf("A4" to referenceHz, "A3" to referenceHz / 2.0, "A5" to referenceHz * 2.0,
                        "C4" to referenceHz * 2.0.pow(-9.0 / 12.0), "E4" to referenceHz * 2.0.pow(-5.0 / 12.0)).forEach { (label, hz) ->
                        FilledTonalButton(onClick = { frequency = hz; frequencyText = "%.3f".format(hz); applyTone() },
                            modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 3.dp)) {
                            Text(label, fontSize = 9.sp)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(-1.0, -0.1, 0.1, 1.0).forEach { delta ->
                        FilledTonalButton(onClick = {
                            frequency = (frequency + delta).coerceIn(20.0, 12_000.0)
                            frequencyText = "%.3f".format(frequency); applyTone()
                        }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) {
                            Text(if (delta < 0) "−${abs(delta)}" else "+${delta}", fontSize = 10.sp)
                        }
                    }
                }
                Text("WAVEFORM", color = Color(0xFF8493A5), fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ToneWaveform.entries.forEach { option ->
                        TextButton(onClick = { waveform = option; applyTone() }) {
                            Text(option.label, color = if (waveform == option) Color(0xFF5BE7D0) else Color(0xFF8493A5), fontSize = 9.sp)
                        }
                    }
                }
                Text("HARMONIC CONTENT · ${harmonics.toInt()} PARTIALS", color = Color(0xFF8493A5), fontSize = 10.sp)
                Slider(value = harmonics, onValueChange = { harmonics = it; applyTone() }, valueRange = 1f..31f, steps = 29)
                Text("Affects square, triangle and sawtooth; sine remains a pure tone.",
                    color = Color(0xFF8493A5), fontSize = 9.sp)
                Text("OUTPUT LEVEL · ${(volume * 100).toInt()}%", color = Color(0xFF8493A5), fontSize = 10.sp)
                Slider(value = volume, onValueChange = { volume = it; applyTone() }, valueRange = 0f..0.8f)
                Text("Start low. Audio plays through the phone speaker or selected output.",
                    color = Color(0xFFFFC46B), fontSize = 9.sp)
                Button(onClick = {
                    if (playing) { generator.stop(); playing = false }
                    else { error = null; applyTone(); generator.start(); playing = true }
                }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text(if (playing) "STOP TONE" else "PLAY TONE", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(2.dp))
                Text("INTERNAL PITCH-ENGINE SELF-TEST", color = Color(0xFF5BE7D0), fontSize = 10.sp)
                Text("Known digital signals are analyzed directly by the YIN pitch detector. This bypasses speaker and microphone.",
                    color = Color(0xFF8493A5), fontSize = 9.sp)
                FilledTonalButton(onClick = { selfTestReport = runPitchEngineSelfTest() },
                    modifier = Modifier.fillMaxWidth()) { Text("RUN SELF-TEST") }
                selfTestReport?.let { Text(it, color = if (it.startsWith("PASS")) Color(0xFF5BE7D0) else Color(0xFFFFC46B),
                    fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                error?.let { Text(it, color = Color(0xFFFFC46B), fontSize = 10.sp) }
            }
        }
    }
}

private fun toneNoteName(frequency: Double, referenceHz: Double): String {
    if (frequency <= 0.0 || !frequency.isFinite()) return "—"
    val midi = (69.0 + 12.0 * log2(frequency / referenceHz)).let { kotlin.math.round(it).toInt() }
    val names = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
    return names[Math.floorMod(midi, 12)] + (Math.floorDiv(midi, 12) - 1)
}

private fun runPitchEngineSelfTest(): String {
    val rate = 12_000
    val detector = YinPitchDetector(rate, 20.0, 5_000.0)
    val tests = listOf(55.0, 82.4069, 110.0, 220.0, 440.0, 880.0, 1760.0)
    val failures = mutableListOf<String>()
    var maxCents = 0.0
    tests.forEach { expected ->
        val samples = FloatArray(4_096) { i -> (0.75 * sin(2.0 * PI * expected * i / rate)).toFloat() }
        val result = detector.estimate(samples)
        if (result == null || !result.isUsable) failures += "${expected.toInt()}Hz:no lock"
        else {
            val cents = abs(1200.0 * log2(result.frequencyHz / expected))
            maxCents = maxOf(maxCents, cents)
            if (cents > 3.0) failures += "${expected.toInt()}Hz:${"%.1f".format(cents)}¢"
        }
    }
    val base = 110.0
    val richSamples = FloatArray(4_096) { i ->
        val p = 2.0 * PI * base * i / rate
        (0.18 * sin(p) + 0.65 * sin(2.0 * p) + 0.3 * sin(3.0 * p)).toFloat()
    }
    val rich = detector.estimate(richSamples)
    if (rich == null || abs(1200.0 * log2(rich.frequencyHz / base)) > 5.0) failures += "harmonics:fundamental"
    return if (failures.isEmpty()) "PASS · ${tests.size + 1} tests · max error ${"%.2f".format(maxCents)}¢"
    else "CHECK · " + failures.joinToString(", ")
}
