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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mamefan1945.strobinski.audio.AudioPitchEngine
import com.mamefan1945.strobinski.dsp.PitchEstimate
import com.mamefan1945.strobinski.instrument.InstrumentCatalog
import com.mamefan1945.strobinski.instrument.InstrumentProfile
import com.mamefan1945.strobinski.instrument.TuningPreset
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.floor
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
    var selectedInstrumentId by remember { mutableStateOf(InstrumentCatalog.instruments.first().id) }
    var selectedPresetId by remember { mutableStateOf(InstrumentCatalog.instruments.first().presets.first().id) }
    val selectedInstrument = InstrumentCatalog.instrument(selectedInstrumentId)
    val selectedPreset = InstrumentCatalog.preset(selectedInstrument, selectedPresetId)
    var phases by remember { mutableStateOf<List<Double?>>(List(3) { 0.0 }) }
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
                        phases = (1..3).mapIndexed { index, harmonic ->
                            // Use independently measured partials when available. If the
                            // spectrum cannot resolve an overtone, derive its tracking frequency
                            // from the detected fundamental so that band never silently freezes.
                            val partial = partials.getOrNull(index)
                                ?: (current.frequencyHz * harmonic)
                            val previous = phases.getOrNull(index) ?: 0.0
                            previous + (partial - harmonic * targetFundamental) * dt
                        }.map { it?.mod(2.0) }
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
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                val landscape = maxWidth > maxHeight
                if (landscape) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(0.88f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text("STROBINSKI", color = White, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                                Text("PRECISION STROBE TUNER", color = Muted, fontSize = 9.sp, letterSpacing = 1.7.sp)
                            }
                            InstrumentSelectors(
                                instrument = selectedInstrument,
                                preset = selectedPreset,
                                onInstrumentSelected = { selectedInstrumentId = it.id; selectedPresetId = it.presets.first().id },
                                onPresetSelected = { selectedPresetId = it.id },
                                compact = true
                            )
                            Spacer(Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (usable) "DETECTED NOTE" else "LISTENING FOR A NOTE", color = Muted, fontSize = 10.sp, letterSpacing = 1.8.sp)
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(64.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        note ?: "—",
                                        color = White,
                                        fontSize = 52.sp,
                                        lineHeight = 56.sp,
                                        fontWeight = FontWeight.Light,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(measured?.let { "%.3f Hz".format(it) } ?: "Play a single note", color = Cyan, fontSize = 15.sp, fontFamily = FontFamily.Monospace)
                                Text(cents?.let { "%+.2f cents".format(it) } ?: "Waiting for stable signal",
                                    color = when { cents == null -> Muted; abs(cents) < 0.5 -> Cyan; else -> Amber },
                                    fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                            }
                            Spacer(Modifier.weight(1f))
                            Column(
                                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text("REFERENCE PITCH  •  ${referenceHz.roundToInt()} Hz", color = Muted, fontSize = 10.sp)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                    androidx.compose.material3.FilledTonalButton(onClick = { referenceHz = (referenceHz - 1).coerceAtLeast(400.0) }) { Text("−1 Hz") }
                                    Spacer(Modifier.width(12.dp))
                                    androidx.compose.material3.FilledTonalButton(onClick = { referenceHz = (referenceHz + 1).coerceAtMost(480.0) }) { Text("+1 Hz") }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            androidx.compose.material3.Button(
                                onClick = {
                                    if (running) { engine.stop(); running = false; estimate = null }
                                    else if (permissionGranted) { error = null; running = true; engine.start() }
                                    else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(if (running) "PAUSE LISTENING" else "START TUNING", letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold) }
                            if (error != null) Text(error!!, color = Amber, fontSize = 11.sp)
                        }
                        Column(
                            modifier = Modifier.weight(1.12f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("A4  ${referenceHz.roundToInt()} Hz", color = Cyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            Spacer(Modifier.height(8.dp))
                            StrobeDisplay(
                                phases = listOf(phases[2], phases[1], phases[0]),
                                active = usable,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("FLAT", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                                Text(if (usable) "CONFIDENCE ${(estimate!!.confidence * 100).roundToInt()}%" else "NO LOCK", color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                Text("SHARP", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("STROBE MOTION IS PROPORTIONAL TO PITCH ERROR", color = Muted, fontSize = 8.sp, letterSpacing = 0.7.sp)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("STROBINSKI", color = White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                                Text("PRECISION STROBE TUNER", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                            }
                            Text("A4  ${referenceHz.roundToInt()} Hz", color = Cyan, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(Modifier.height(12.dp))
                        InstrumentSelectors(
                            instrument = selectedInstrument,
                            preset = selectedPreset,
                            onInstrumentSelected = { selectedInstrumentId = it.id; selectedPresetId = it.presets.first().id },
                            onPresetSelected = { selectedPresetId = it.id }
                        )
                        Spacer(Modifier.height(14.dp))
                        Column(
                            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(if (usable) "DETECTED NOTE" else "LISTENING FOR A NOTE", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                            Spacer(Modifier.height(5.dp))
                            Box(
                                modifier = Modifier.fillMaxWidth().height(88.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    note ?: "—",
                                    color = White,
                                    fontSize = 68.sp,
                                    lineHeight = 74.sp,
                                    fontWeight = FontWeight.Light,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(measured?.let { "%.3f Hz".format(it) } ?: "Play a single note", color = Cyan, fontSize = 17.sp, fontFamily = FontFamily.Monospace)
                            Spacer(Modifier.height(12.dp))
                            Text(cents?.let { "%+.2f cents".format(it) } ?: "Waiting for stable signal",
                                color = when { cents == null -> Muted; abs(cents) < 0.5 -> Cyan; else -> Amber },
                                fontSize = 21.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                            Spacer(Modifier.height(18.dp))
                            StrobeDisplay(phases = listOf(phases[2], phases[1], phases[0]), active = usable,
                                modifier = Modifier.fillMaxWidth().height(250.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("FLAT", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                                Text(if (usable) "CONFIDENCE ${(estimate!!.confidence * 100).roundToInt()}%" else "NO LOCK", color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                Text("SHARP", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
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
                        Spacer(Modifier.height(20.dp))
                        if (error != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(error!!, color = Amber, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("STROBE MOTION IS PROPORTIONAL TO PITCH ERROR", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                        }
                        androidx.compose.material3.Button(
                            onClick = {
                                if (running) { engine.stop(); running = false; estimate = null }
                                else if (permissionGranted) { error = null; running = true; engine.start() }
                                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)
                        ) { Text(if (running) "PAUSE LISTENING" else "START TUNING", letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}


@androidx.compose.runtime.Composable
private fun InstrumentSelectors(
    instrument: InstrumentProfile,
    preset: TuningPreset,
    onInstrumentSelected: (InstrumentProfile) -> Unit,
    onPresetSelected: (TuningPreset) -> Unit,
    compact: Boolean = false
) {
    var instrumentMenuOpen by remember { mutableStateOf(false) }
    var presetMenuOpen by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp))
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 2.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("INSTRUMENT", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Box {
                TextButton(onClick = { instrumentMenuOpen = true }) { Text(instrument.name + "  ▾", color = White, fontSize = if (compact) 12.sp else 14.sp) }
                DropdownMenu(expanded = instrumentMenuOpen, onDismissRequest = { instrumentMenuOpen = false }) {
                    InstrumentCatalog.instruments.forEach { option ->
                        DropdownMenuItem(text = { Text(option.name) }, onClick = { instrumentMenuOpen = false; onInstrumentSelected(option) })
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(instrument.subOptionLabel.uppercase(), color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Box {
                TextButton(onClick = { presetMenuOpen = true }) { Text(preset.name + "  ▾", color = Cyan, fontSize = if (compact) 12.sp else 14.sp) }
                DropdownMenu(expanded = presetMenuOpen, onDismissRequest = { presetMenuOpen = false }) {
                    instrument.presets.forEach { option ->
                        DropdownMenuItem(text = { Text(option.name) }, onClick = { presetMenuOpen = false; onPresetSelected(option) })
                    }
                }
            }
        }
        Text(preset.strings.joinToString("   "), modifier = Modifier.fillMaxWidth().padding(bottom = if (compact) 2.dp else 4.dp),
            color = Muted, fontSize = if (compact) 9.sp else 11.sp, fontFamily = FontFamily.Monospace,
            textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}
@androidx.compose.runtime.Composable
private fun StrobeDisplay(phases: List<Double?>, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.background(Color(0xFF05080C), RoundedCornerShape(14.dp))) {
        val bandCount = 3
        val frame = 9.dp.toPx()
        val innerLeft = frame
        val innerTop = frame
        val innerWidth = (size.width - 2f * frame).coerceAtLeast(1f)
        val innerHeight = (size.height - 2f * frame).coerceAtLeast(1f)
        val bandHeight = innerHeight / bandCount
        val edgeMaskWidth = 3.dp.toPx()
        val darkMetal = Color(0xFF303943)
        val midMetal = Color(0xFF9AA5AF)
        val brightMetal = Color(0xFFE3E9EE)
        val innerMetal = Color(0xFF68737E)

        // Establish the bezel substrate first. Drawing this after the stripes
        // would cover the entire display opening and leave only a gray field.
        drawRect(darkMetal, Offset.Zero, Size(size.width, size.height))

        // Draw the animated stripe field strictly inside the bezel's inner opening.
        clipRect(
            left = innerLeft,
            top = innerTop,
            right = innerLeft + innerWidth,
            bottom = innerTop + innerHeight
        ) {
            for (band in 0 until bandCount) {
                val top = innerTop + band * bandHeight
                // Top to bottom: second overtone (3rd harmonic), first overtone (2nd), fundamental.
                val harmonic = bandCount - band
                val barsAcross = 4 * harmonic
                val period = innerWidth / barsAcross.toFloat()
                val rowPhase = phases.getOrNull(band)
                val offset = if (active && rowPhase != null) (rowPhase * period).toFloat() else 0f
                val alpha = if (rowPhase == null) 0.30f else 1.0f

                val firstStripeIndex = floor(-offset / period).toInt()
                val firstStripeColor = if (Math.floorMod(firstStripeIndex, 2) == 0) Color.White else Color(0xFF42464C)
                drawRect(firstStripeColor.copy(alpha = alpha), Offset(innerLeft, top), Size(innerWidth, bandHeight))

                var stripeIndex = firstStripeIndex - 1
                var x = innerLeft + stripeIndex * period + offset
                while (x < innerLeft + innerWidth) {
                    val stripe = if (Math.floorMod(stripeIndex, 2) == 0) Color.White else Color(0xFF42464C)
                    drawRect(
                        color = stripe.copy(alpha = alpha),
                        topLeft = Offset(x, top),
                        size = Size(period + 1.5f, bandHeight + 0.5f)
                    )
                    stripeIndex++
                    x = innerLeft + stripeIndex * period + offset
                }

                // Repaint both edges inside the clip with their mathematically correct colors.
                val leftIndex = floor(-offset / period).toInt()
                val rightIndex = floor((innerWidth - 0.5f - offset) / period).toInt()
                val leftColor = if (Math.floorMod(leftIndex, 2) == 0) Color.White else Color(0xFF42464C)
                val rightColor = if (Math.floorMod(rightIndex, 2) == 0) Color.White else Color(0xFF42464C)
                drawRect(leftColor.copy(alpha = alpha), Offset(innerLeft, top), Size(edgeMaskWidth, bandHeight))
                drawRect(rightColor.copy(alpha = alpha), Offset(innerLeft + innerWidth - edgeMaskWidth, top), Size(edgeMaskWidth, bandHeight))
            }
        }

        // Finish the continuous metal bezel edges after the stripes; do not
        // repaint its full rectangle here, or the animated field would be hidden.
        drawRect(brightMetal.copy(alpha = 0.95f), Offset.Zero, Size(size.width, 1.0.dp.toPx()))
        drawRect(innerMetal, Offset(0f, size.height - 1.5.dp.toPx()), Size(size.width, 1.5.dp.toPx()))
        drawRect(brightMetal.copy(alpha = 0.9f), Offset.Zero, Size(1.0.dp.toPx(), size.height))
        drawRect(innerMetal, Offset(size.width - 1.5.dp.toPx(), 0f), Size(1.5.dp.toPx(), size.height))
        // Fine inner lip adds depth around the complete assembly, not between rows.
        drawRect(midMetal.copy(alpha = 0.85f), Offset(frame - 1.dp.toPx(), frame - 1.dp.toPx()),
            Size(innerWidth + 2.dp.toPx(), 0.7.dp.toPx()))
        drawRect(darkMetal, Offset(frame - 1.dp.toPx(), size.height - frame),
            Size(innerWidth + 2.dp.toPx(), 0.7.dp.toPx()))
        drawRect(darkMetal.copy(alpha = 0.8f), Offset(innerLeft, innerTop), Size(innerWidth, 0.6.dp.toPx()))
        drawRect(darkMetal.copy(alpha = 0.8f), Offset(innerLeft, innerTop), Size(0.6.dp.toPx(), innerHeight))

        if (!active) {
            drawCircle(color = Muted.copy(alpha = 0.25f), radius = 4.dp.toPx(),
                center = Offset(size.width / 2, size.height / 2), style = Stroke(width = 1.dp.toPx()))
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
