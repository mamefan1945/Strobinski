package com.mamefan1945.strobinski

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mamefan1945.strobinski.audio.AudioPitchEngine
import com.mamefan1945.strobinski.dsp.PitchEstimate
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

private val Ink = Color(0xFF080B10)
private val Panel = Color(0xFF111821)
private val Cyan = Color(0xFF5BE7D0)
private val Muted = Color(0xFF8493A5)
private val White = Color(0xFFF3F7FA)
private val Amber = Color(0xFFFFC46B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StrobinskiApp() }
    }
}

@androidx.compose.runtime.Composable
private fun StrobinskiApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var estimate by remember { mutableStateOf<PitchEstimate?>(null) }
    var running by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var referenceHz by remember { mutableDoubleStateOf(440.0) }
    var phases by remember { mutableStateOf<List<Double?>>(List(4) { 0.0 }) }
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val engine = remember {
        AudioPitchEngine(
            onPitch = { estimate = it },
            onError = { error = it; running = false }
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        if (granted) {
            error = null
            running = true
            engine.start()
        } else error = "Microphone permission is required to tune."
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { engine.stop() }
    }

    LaunchedEffect(running) {
        var last = 0L
        while (running) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000.0).coerceIn(0.0, 0.05)
                    val current = estimate
                    if (current?.isUsable == true) {
                        val midi = 69.0 + 12.0 * log2(current.frequencyHz / referenceHz)
                        val targetFundamental = referenceHz * 2.0.pow((midi.roundToInt() - 69) / 12.0)
                        val partials = current.harmonicFrequenciesHz
                        phases = (1..4).mapIndexed { index, harmonic ->
                            val partial = partials.getOrNull(index)
                            val previous = phases.getOrNull(index) ?: 0.0
                            if (partial == null) null
                            else previous + (partial - harmonic * targetFundamental) * dt
                        }.map { it?.mod(1.0) }
                    }
                }
                last = now
            }
        }
    }

    val measured = estimate?.frequencyHz
    val note = measured?.let { noteName(it, referenceHz) }
    val cents = measured?.let {
        val midi = 69.0 + 12.0 * log2(it / referenceHz)
        val target = referenceHz * 2.0.pow((midi.roundToInt() - 69) / 12.0)
        1200.0 * log2(it / target)
    }
    val usable = estimate?.isUsable == true

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            Column(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("STROBINSKI", color = White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Text("PRECISION STROBE TUNER", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                    Text("A4  ${referenceHz.roundToInt()} Hz", color = Cyan, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(26.dp))
                Column(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(if (usable) "DETECTED NOTE" else "LISTENING FOR A NOTE", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(note ?: "—", color = White, fontSize = 68.sp, lineHeight = 74.sp, fontWeight = FontWeight.Light)
                    Text(
                        measured?.let { "%.3f Hz".format(it) } ?: "Play a single note",
                        color = Cyan, fontSize = 17.sp, fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        cents?.let { "%+.2f cents".format(it) } ?: "Waiting for stable signal",
                        color = when { cents == null -> Muted; abs(cents) < 0.5 -> Cyan; else -> Amber },
                        fontSize = 21.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(18.dp))
                    StrobeDisplay(phases = listOf(phases[3], phases[2], phases[1], phases[0]), active = usable, modifier = Modifier.fillMaxWidth().height(184.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("FLAT", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                        Text(if (usable) "CONFIDENCE ${(estimate!!.confidence * 100).roundToInt()}%" else "NO LOCK", color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        Text("SHARP", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("REFERENCE PITCH", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                        Text("${referenceHz.roundToInt()} Hz", color = White, fontSize = 24.sp, fontFamily = FontFamily.Monospace)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.FilledTonalButton(onClick = { referenceHz = (referenceHz - 1).coerceAtLeast(400.0) }) { Text("−1") }
                        Spacer(Modifier.width(8.dp))
                        androidx.compose.material3.FilledTonalButton(onClick = { referenceHz = (referenceHz + 1).coerceAtMost(480.0) }) { Text("+1") }
                    }
                }
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.Button(
                    onClick = {
                        if (running) {
                            engine.stop()
                            running = false
                            estimate = null
                        } else if (permissionGranted) {
                            error = null
                            running = true
                            engine.start()
                        } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(if (running) "PAUSE LISTENING" else "START TUNING", letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = Amber, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text("STROBE MOTION IS PROPORTIONAL TO PITCH ERROR", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun StrobeDisplay(phases: List<Double?>, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.background(Color(0xFF05080C), RoundedCornerShape(14.dp))) {
        val bandCount = 4
        val bandHeight = size.height / bandCount
        for (band in 0 until bandCount) {
            val top = band * bandHeight
            // Top to bottom: 4th, 3rd, 2nd harmonic, then fundamental.
            // Bar density follows the actual harmonic number, not powers of two:
            // fundamental = 4, 2nd = 8, 3rd = 12, 4th = 16 bars across.
            // Top-to-bottom rows are 4f, 3f, 2f, f.
            val harmonic = bandCount - band
            val barsAcross = 4 * harmonic
            val period = size.width / barsAcross.toFloat()
            val barWidth = period * 0.55f
            // Move by a fraction of one repeating period, not the full display width.
            val rowPhase = phases.getOrNull(band)
            val offset = if (active && rowPhase != null) (rowPhase * period).toFloat() else 0f
            var x = -period + offset
            while (x < size.width + period) {
                // Visual hierarchy: the fundamental (bottom) is dominant;
                // each higher harmonic is progressively quieter.
                val prominence = listOf(0.38f, 0.54f, 0.74f, 1.0f)[band]
                val baseColor = if (band % 2 == 0) Cyan else Color(0xFFB5C8D5)
                val color = baseColor.copy(alpha = prominence * if (rowPhase == null) 0.22f else 1.0f)
                // Each register is a paired track driven by that harmonic's measured phase.
                for (lane in 0..1) {
                    val laneCenter = top + bandHeight * if (lane == 0) 0.31f else 0.69f
                    drawLine(
                        color = color,
                        start = Offset(x, laneCenter - bandHeight * 0.12f),
                        end = Offset(x + barWidth, laneCenter + bandHeight * 0.12f),
                        strokeWidth = barWidth * (0.52f + 0.36f * prominence),
                        cap = StrokeCap.Butt
                    )
                }
                x += period
            }
            if (band < bandCount - 1) {
                drawLine(Color(0xFF26313B), Offset(0f, top + bandHeight), Offset(size.width, top + bandHeight), 1.dp.toPx())
            }
        }
        if (!active) {
            drawCircle(color = Muted.copy(alpha = 0.25f), radius = 4.dp.toPx(), center = Offset(size.width / 2, size.height / 2), style = Stroke(width = 1.dp.toPx()))
        }
    }
}

private fun noteName(frequency: Double, referenceHz: Double): String {
    val midi = 69.0 + 12.0 * log2(frequency / referenceHz)
    val names = arrayOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
    val rounded = midi.roundToInt()
    val octave = Math.floorDiv(rounded, 12) - 1
    return names[Math.floorMod(rounded, 12)] + octave
}
