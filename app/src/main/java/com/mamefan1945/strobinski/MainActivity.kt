package com.mamefan1945.strobinski

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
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
import com.mamefan1945.strobinski.instrument.TuningTemperament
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
    var toneDialogOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val preferences = remember { context.getSharedPreferences("strobinski_settings", android.content.Context.MODE_PRIVATE) }
    var frozen by remember { mutableStateOf(false) }
    var harmonicMode by remember { mutableStateOf(preferences.getBoolean("harmonic_mode", false)) }
    var sensitivity by remember { mutableFloatStateOf(preferences.getFloat("sensitivity", 65f)) }
    var inTuneTolerance by remember { mutableFloatStateOf(preferences.getFloat("in_tune_tolerance", 5f)) }
    var stripeDensity by remember { mutableFloatStateOf(preferences.getFloat("stripe_density", 4f)) }
    var strobeDamping by remember { mutableFloatStateOf(preferences.getFloat("strobe_damping", 0.25f)) }
    val pitchHistory = remember { androidx.compose.runtime.mutableStateListOf<Double>() }
    val latestFrozen = rememberUpdatedState(frozen)
    var referenceHz by remember { mutableDoubleStateOf(preferences.getFloat("reference_hz", 440f).toDouble().coerceIn(400.0, 480.0)) }
    var temperament by remember { mutableStateOf(TuningTemperament.entries.firstOrNull { it.name == preferences.getString("temperament", "EQUAL") } ?: TuningTemperament.EQUAL) }
    var selectedInstrumentId by remember { mutableStateOf(InstrumentCatalog.instruments.firstOrNull { it.id == preferences.getString("instrument_id", null) }?.id ?: InstrumentCatalog.instruments.first().id) }
    var selectedPresetId by remember { mutableStateOf((InstrumentCatalog.instrument(selectedInstrumentId).presets.firstOrNull { it.id == preferences.getString("preset_id", null) }
        ?: InstrumentCatalog.instrument(selectedInstrumentId).presets.first()).id) }
    var lockedStringIndex by remember { mutableStateOf<Int?>(null) }
    val selectedInstrument = InstrumentCatalog.instrument(selectedInstrumentId)
    val selectedPreset = InstrumentCatalog.preset(selectedInstrument, selectedPresetId)
    val stringTargets = selectedPreset.strings.mapIndexed { index, label -> Triple(index, label, noteFrequency(label, referenceHz, temperament)) }
    val automaticString = measuredStringMatch(estimate?.takeIf { it.isUsable }?.frequencyHz, stringTargets)
    val activeStringIndex = lockedStringIndex ?: automaticString
    val tuningTargetHz = activeStringIndex?.let { index -> stringTargets.firstOrNull { it.first == index }?.third }
    val latestTuningTargetHz = rememberUpdatedState(tuningTargetHz)
    var phases by remember { mutableStateOf<List<Double?>>(List(7) { 0.0 }) }
    var phaseVelocities by remember { mutableStateOf(List(7) { 0.0 }) }
    var inputDevices by remember { mutableStateOf(readAudioInputs(context)) }
    var selectedInputDeviceId by remember {
        mutableStateOf(preferences.getString("input_device_name", null)?.let { savedName ->
            inputDevices.firstOrNull { it.productName.toString() == savedName }?.id
        })
    }
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val engine = remember {
        AudioPitchEngine(
            onPitch = {
                if (!latestFrozen.value) {
                    estimate = it
                    if (it?.isUsable == true) { pitchHistory.add(it.frequencyHz); while (pitchHistory.size > 80) pitchHistory.removeAt(0) }
                }
            },
            onError = { error = it; running = false }
        )
    }
    androidx.compose.runtime.LaunchedEffect(harmonicMode) {
        preferences.edit().putBoolean("harmonic_mode", harmonicMode).apply()
    }

    // Apply the saved sensitivity as soon as the engine is created, not only
    // after the user moves the slider in Settings.
    androidx.compose.runtime.LaunchedEffect(sensitivity) {
        engine.setSensitivity(sensitivity)
    }

    androidx.compose.runtime.LaunchedEffect(selectedInstrumentId, selectedPresetId, referenceHz, temperament, sensitivity, inTuneTolerance, stripeDensity, strobeDamping) {
        preferences.edit()
            .putString("instrument_id", selectedInstrumentId)
            .putString("preset_id", selectedPresetId)
            .putFloat("reference_hz", referenceHz.toFloat())
            .putString("temperament", temperament.name)
            .putFloat("sensitivity", sensitivity)
            .putFloat("in_tune_tolerance", inTuneTolerance)
            .putFloat("stripe_density", stripeDensity)
            .putFloat("strobe_damping", strobeDamping)
            .apply()
    }

    androidx.compose.runtime.LaunchedEffect(selectedInputDeviceId, inputDevices) {
        val selectedDevice = inputDevices.firstOrNull { it.id == selectedInputDeviceId }
        engine.setInputDevice(selectedDevice)
        preferences.edit().putString("input_device_name", selectedDevice?.productName?.toString()).apply()
    }

    androidx.compose.runtime.LaunchedEffect(selectedInstrument.id) {
        engine.setInstrumentRange(
            selectedInstrument.minFundamentalHz,
            selectedInstrument.maxFundamentalHz,
            selectedInstrument.harmonicCeilingHz
        )
    }

    val openToneGenerator: () -> Unit = {
        if (running) {
            engine.stop()
            running = false
            estimate = null
        }
        toneDialogOpen = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        if (granted) {
            error = null
            running = true
            engine.start()
        } else error = "Microphone permission is required to tune."
    }

    // Automatically begin tuning when this screen opens.
    LaunchedEffect(Unit) {
        if (permissionGranted) {
            error = null
            running = true
            engine.start()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    androidx.compose.runtime.DisposableEffect(running) {
        val window = (context as? ComponentActivity)?.window
        if (running) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { engine.stop() }
    }

    LaunchedEffect(running) {
        var last = 0L
        while (running) {
            withFrameNanos { now ->
                if (last != 0L && !latestFrozen.value) {
                    val dt = ((now - last) / 1_000_000_000.0).coerceIn(0.0, 0.05)
                    val current = estimate
                    if (current?.isUsable == true) {
                        val midi = 69.0 + 12.0 * log2(current.frequencyHz / referenceHz)
                        val targetFundamental = latestTuningTargetHz.value ?: referenceHz * 2.0.pow((midi.roundToInt() - 69) / 12.0 + temperament.offsetCents(midi.roundToInt()) / 1200.0)
                        val partials = current.harmonicFrequenciesHz
                        val nextVelocities = MutableList(7) { 0.0 }
                        val nextPhases = MutableList<Double?>(7) { null }
                        val response = (1.0 - strobeDamping.toDouble()).coerceIn(0.05, 1.0)
                        if (!harmonicMode) {
                            // All seven density rings show the same fundamental pitch error.
                            val rawVelocity = current.frequencyHz - targetFundamental
                            val previousVelocity = phaseVelocities.firstOrNull() ?: 0.0
                            val smoothedVelocity = previousVelocity + (rawVelocity - previousVelocity) * response
                            val previousPhase = phases.firstOrNull() ?: 0.0
                            for (index in 0 until 7) {
                                nextVelocities[index] = smoothedVelocity
                                nextPhases[index] = (previousPhase + smoothedVelocity * dt).mod(2.0)
                            }
                        } else {
                            // Each harmonic ring uses only its independently measured spectral
                            // partial. Missing/weak partials are left stationary, not inferred.
                            (1..7).forEach { harmonic ->
                                val index = harmonic - 1
                                val partial = partials.getOrNull(index)
                                if (partial != null && partial.isFinite()) {
                                    val rawVelocity = partial - harmonic * targetFundamental
                                    val previousVelocity = phaseVelocities.getOrNull(index) ?: 0.0
                                    val smoothedVelocity = previousVelocity + (rawVelocity - previousVelocity) * response
                                    val previousPhase = phases.getOrNull(index) ?: 0.0
                                    nextVelocities[index] = smoothedVelocity
                                    nextPhases[index] = (previousPhase + smoothedVelocity * dt).mod(2.0)
                                }
                            }
                        }
                        phaseVelocities = nextVelocities
                        phases = nextPhases
                    } else {
                        // Fast, deliberately asynchronous idle motion. Alternate
                        // direction and speed so the three bands never read as one belt.
                        // Values are phase units per second; the display wraps every 2 units.
                        val idleSpeeds = listOf(48.0, -62.0, 81.0, -55.0, 72.0, -88.0, 61.0)
                        phases = if (harmonicMode) {
                            phases.mapIndexed { index, phase -> ((phase ?: 0.0) + idleSpeeds[index] * dt).mod(2.0) }
                        } else {
                            val phase = (phases.firstOrNull() ?: 0.0) + idleSpeeds[0] * dt
                            List(7) { phase.mod(2.0) }
                        }
                        phaseVelocities = List(7) { 0.0 }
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
        val target = tuningTargetHz ?: temperament.targetFrequency(referenceHz, midi.roundToInt())
        1200.0 * log2(it / target)
    }
    val usable = estimate?.isUsable == true

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                val landscape = maxWidth > maxHeight
                if (settingsOpen) {
                    SettingsScreen(
                        instrument = selectedInstrument, preset = selectedPreset,
                        onInstrumentSelected = { selectedInstrumentId = it.id; selectedPresetId = it.presets.first().id; lockedStringIndex = null },
                        onPresetSelected = { selectedPresetId = it.id; lockedStringIndex = null },
                        temperament = temperament, onTemperamentSelected = { temperament = it },
                        devices = inputDevices, selectedDeviceId = selectedInputDeviceId,
                        onDeviceSelected = { selectedInputDeviceId = it },
                        onRefreshDevices = { inputDevices = readAudioInputs(context) },
                        referenceHz = referenceHz, onReferenceHzChange = { referenceHz = it.coerceIn(400.0, 480.0) },
                        sensitivity = sensitivity, onSensitivity = { sensitivity = it; engine.setSensitivity(it) },
                        tolerance = inTuneTolerance, onTolerance = { inTuneTolerance = it },
                        stripeDensity = stripeDensity, onStripeDensity = { stripeDensity = it },
                        damping = strobeDamping, onDamping = { strobeDamping = it },
                        onToneGenerator = { openToneGenerator() },
                        onBack = { settingsOpen = false }
                    )
                } else if (landscape) {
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
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                TextButton(onClick = { settingsOpen = true }) { Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Cyan) }
                                TextButton(onClick = { openToneGenerator() }) { Text("TONE  ♪", color = Cyan, fontSize = 10.sp) }
                            }
                            Spacer(Modifier.weight(1f))
                            InstrumentNoteVisual(
                                instrumentId = selectedInstrument.id,
                                presetId = selectedPreset.id,
                                strings = selectedPreset.strings,
                                detectedNote = if (usable) note else null,
                                activeStringIndex = activeStringIndex
                            )
                            PitchHistoryChart(history = pitchHistory, compact = true, landscape = true)
                            Spacer(Modifier.weight(1f))
                            if (error != null) Text(error!!, color = Amber, fontSize = 11.sp)
                        }
                        Column(
                            modifier = Modifier.weight(1.12f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { frozen = !frozen }) {
                                    Text(if (frozen) "UNFREEZE" else "FREEZE", color = if (frozen) Amber else Cyan, fontSize = 9.sp)
                                }
                                StrobeModeButton(harmonicMode = harmonicMode, onToggle = { harmonicMode = !harmonicMode })
                            }
                            Text("A4  ${referenceHz.roundToInt()} Hz", color = Cyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            Spacer(Modifier.height(8.dp))
                            
                            Spacer(Modifier.height(8.dp))
                            StrobeDisplay(
                                phases = if (harmonicMode) phases.reversed() else List(7) { phases.firstOrNull() },
                                active = running,
                                harmonicMode = harmonicMode,
                                detectedNote = if (usable) note else null,
                                detectedFrequency = measured,
                                detectedCents = cents,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                stripeDensity = stripeDensity.roundToInt(),
                                fitHeightFirst = true,
                                cents = cents, toleranceCents = inTuneTolerance
                            )
                            Text(if (usable) "CONFIDENCE ${(estimate!!.confidence * 100).roundToInt()}%" else "NO LOCK", color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            Spacer(Modifier.height(8.dp))
                            Text("STROBE MOTION IS PROPORTIONAL TO PITCH ERROR", color = Muted, fontSize = 8.sp, letterSpacing = 0.7.sp)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(42.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("STROBINSKI", color = White, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp)
                                Text("PRECISION STROBE TUNER", color = Muted, fontSize = 8.sp, letterSpacing = 1.5.sp)
                            }
                            Text("A4 ${referenceHz.roundToInt()} Hz", color = Cyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            TextButton(onClick = { settingsOpen = true }) { Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Cyan) }
                            TextButton(onClick = { openToneGenerator() }) { Text("TONE", color = Cyan, fontSize = 9.sp) }
                        }

                        InstrumentNoteVisual(
                            instrumentId = selectedInstrument.id,
                            presetId = selectedPreset.id,
                            strings = selectedPreset.strings,
                            detectedNote = if (usable) note else null,
                            activeStringIndex = activeStringIndex
                        )

                        PitchHistoryChart(history = pitchHistory, compact = true)

                        Spacer(Modifier.height(2.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { frozen = !frozen }) {
                                Text(if (frozen) "UNFREEZE" else "FREEZE", color = if (frozen) Amber else Cyan, fontSize = 9.sp)
                            }
                            StrobeModeButton(harmonicMode = harmonicMode, onToggle = { harmonicMode = !harmonicMode })
                        }
                        StrobeDisplay(
                            phases = if (harmonicMode) phases.reversed() else List(7) { phases.firstOrNull() },
                            active = running,
                            harmonicMode = harmonicMode,
                            detectedNote = if (usable) note else null,
                            detectedFrequency = measured,
                            detectedCents = cents,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            stripeDensity = stripeDensity.roundToInt(),
                            cents = cents, toleranceCents = inTuneTolerance,
                            fitHeightFirst = false
                        )
                        Text(if (usable) "CONFIDENCE ${(estimate!!.confidence * 100).roundToInt()}%" else "NO LOCK",
                            color = Muted, fontSize = 8.sp, fontFamily = FontFamily.Monospace)
                        if (error != null) {
                            Text(error!!, color = Amber, fontSize = 10.sp, maxLines = 1)
                        }
                        // Listening starts automatically when the tuner opens.
                    }
                }
            }
            if (toneDialogOpen) ToneGeneratorDialog(onDismiss = {
                toneDialogOpen = false
                if (permissionGranted && !running) {
                    error = null
                    running = true
                    engine.start()
                }
            }, referenceHz = referenceHz)
        }
    }
}


@androidx.compose.runtime.Composable
private fun InstrumentSelectors(
    instrument: InstrumentProfile,
    preset: TuningPreset,
    onInstrumentSelected: (InstrumentProfile) -> Unit,
    onPresetSelected: (TuningPreset) -> Unit,
    temperament: TuningTemperament,
    onTemperamentSelected: (TuningTemperament) -> Unit,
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
        Text(
            "FUNDAMENTAL ${instrument.minFundamentalHz}–${instrument.maxFundamentalHz.roundToInt()} Hz  •  HARMONICS ≤ ${instrument.harmonicCeilingHz.roundToInt()} Hz",
            modifier = Modifier.fillMaxWidth(),
            color = Muted,
            fontSize = if (compact) 7.sp else 8.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("TEMPERAMENT", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            var temperamentMenuOpen by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { temperamentMenuOpen = true }) {
                    Text(temperament.displayName + "  ▾", color = Cyan, fontSize = if (compact) 10.sp else 12.sp)
                }
                DropdownMenu(expanded = temperamentMenuOpen, onDismissRequest = { temperamentMenuOpen = false }) {
                    TuningTemperament.entries.forEach { option ->
                        DropdownMenuItem(text = { Text(option.displayName) }, onClick = {
                            temperamentMenuOpen = false
                            onTemperamentSelected(option)
                        })
                    }
                }
            }
        }
    }
}
private fun noteFrequency(note: String, referenceHz: Double, temperament: TuningTemperament): Double {
    val match = Regex("^([A-G])(#|b)?(-?\\d+)$").matchEntire(note) ?: return referenceHz
    val semitone = mapOf("C" to 0, "D" to 2, "E" to 4, "F" to 5, "G" to 7, "A" to 9, "B" to 11)
    val accidental = when (match.groupValues[2]) { "#" -> 1; "b" -> -1; else -> 0 }
    val midi = (match.groupValues[3].toInt() + 1) * 12 + semitone.getValue(match.groupValues[1]) + accidental
    return temperament.targetFrequency(referenceHz, midi)
}

private fun measuredStringMatch(frequencyHz: Double?, targets: List<Triple<Int, String, Double>>): Int? {
    if (frequencyHz == null || !frequencyHz.isFinite() || frequencyHz <= 0.0) return null
    val closest = targets.minByOrNull { abs(1200.0 * log2(frequencyHz / it.third)) } ?: return null
    val errorCents = abs(1200.0 * log2(frequencyHz / closest.third))
    return closest.first.takeIf { errorCents <= 150.0 }
}

@androidx.compose.runtime.Composable
private fun StringGuidance(
    instrumentId: String,
    strings: List<String>, targetIndex: Int?, guidanceLabel: String, detectedHz: Double?, targetHz: Double?,
    cents: Double?, automatic: Boolean, compact: Boolean = false,
    onSelect: (Int) -> Unit, onAuto: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp))
        .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 5.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(guidanceLabel, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            TextButton(onClick = onAuto) { Text("AUTO", color = if (automatic) Cyan else Muted, fontSize = 10.sp) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            strings.forEachIndexed { index, string ->
                TextButton(onClick = { onSelect(index) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = if (compact) 3.dp else 6.dp, vertical = 0.dp)) {
                    Text(if (strings.size == 1) string else "${strings.size - index}\n$string", color = if (targetIndex == index) Cyan else Muted,
                        fontSize = if (compact) 10.sp else 12.sp,
                        fontWeight = if (targetIndex == index) FontWeight.Bold else FontWeight.Normal,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        val targetName = targetIndex?.let { strings.getOrNull(it) }
        val status = when {
            targetName == null -> if (strings.size == 1) "Play the lowest note to identify it" else "Play an open string to identify it"
            detectedHz == null || targetHz == null -> "${if (strings.size == 1) "Note" else "String"} $targetName • waiting for signal"
            cents == null -> "${if (strings.size == 1) "Note" else "String"} $targetName"
            else -> "${if (strings.size == 1) "Note" else "String"} $targetName   ${"%+.1f¢".format(cents)}   •   ${"%.2f Hz".format(targetHz)}"
        }
        Text(status, Modifier.fillMaxWidth(), color = if (targetIndex == null) Muted else if (cents != null && abs(cents) < 0.5) Cyan else White,
            fontSize = if (compact) 9.sp else 11.sp, fontFamily = FontFamily.Monospace,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (instrumentId == "bulgarian_kaval") {
            TextButton(onClick = {
                context.startActivity(Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://cdn.shopify.com/s/files/1/0991/3476/7439/files/Fingering-Chart-Zhivko-Vasilev.pdf?v=1769376340")
                ))
            }) {
                Text("OPEN D-KAVAL FINGERING CHART ↗", color = Cyan, fontSize = if (compact) 8.sp else 10.sp)
            }
            Text("External reference chart • D kaval", color = Muted, fontSize = 8.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        if (!automatic && targetIndex != null) Text(if (strings.size == 1) "Manual note lock" else "Manual string lock", color = Muted, fontSize = 8.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@androidx.compose.runtime.Composable
private fun PitchAccuracyIndicator(note: String?, cents: Double?, active: Boolean, toleranceCents: Float, showNote: Boolean = true) {
    Column(
        modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showNote) {
            Text(note ?: "—", color = if (active) White else Muted, fontSize = 22.sp,
                fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(5.dp))
        }
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val center = size.width / 2f
            val railHeight = 7.dp.toPx()
            val top = (size.height - railHeight) / 2f
            val halfRange = size.width / 2f
            val greenHalfWidth = halfRange * (toleranceCents.coerceIn(1f, 20f) / 50f)
            drawRoundRect(
                color = Color(0xFF3A4652),
                topLeft = Offset(0f, top),
                size = Size(size.width, railHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(railHeight / 2f)
            )
            drawRoundRect(
                color = Color(0xFF1F9D63),
                topLeft = Offset(center - greenHalfWidth, top),
                size = Size(greenHalfWidth * 2f, railHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(railHeight / 2f)
            )
            if (active && cents != null && cents.isFinite()) {
                val normalized = (cents / 50.0).coerceIn(-1.0, 1.0).toFloat()
                val x = center + normalized * halfRange
                drawLine(Color.White, Offset(x, 1.dp.toPx()), Offset(x, size.height - 1.dp.toPx()),
                    strokeWidth = 3.dp.toPx())
                drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(x, size.height / 2f))
            } else {
                drawLine(Muted, Offset(center, 1.dp.toPx()), Offset(center, size.height - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx())
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("FLAT", color = Muted, fontSize = 8.sp, letterSpacing = 1.sp)
            Text(if (active && cents != null) "%+.1f¢".format(cents) else "±${toleranceCents.roundToInt()}¢ IN TUNE",
                color = if (active && cents != null && abs(cents) <= toleranceCents) Color(0xFF55D995) else Muted,
                fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
            Text("SHARP", color = Muted, fontSize = 8.sp, letterSpacing = 1.sp)
        }
    }
}

private fun readAudioInputs(context: android.content.Context): List<AudioDeviceInfo> {
    val manager = context.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
    return manager.getDevices(AudioManager.GET_DEVICES_INPUTS).sortedBy { it.productName.toString().lowercase() }
}

@androidx.compose.runtime.Composable
private fun AudioInputSelector(
    devices: List<AudioDeviceInfo>,
    selectedId: Int?,
    onSelect: (Int?) -> Unit,
    onRefresh: () -> Unit,
    compact: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = devices.firstOrNull { it.id == selectedId }
    val label = selected?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "System default"
    Row(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = if (compact) 1.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("MIC INPUT", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                TextButton(onClick = { expanded = true }) {
                    Text(label + " ▾", color = Cyan, fontSize = if (compact) 10.sp else 12.sp)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("System default") }, onClick = {
                        expanded = false
                        onSelect(null)
                    })
                    devices.forEach { device ->
                        val name = device.productName.toString().ifBlank { "Input ${device.id}" }
                        DropdownMenuItem(text = { Text(name) }, onClick = {
                            expanded = false
                            onSelect(device.id)
                        })
                    }
                }
            }
            TextButton(onClick = onRefresh) { Text("↻", color = Muted, fontSize = 13.sp) }
        }
    }
}

@androidx.compose.runtime.Composable
private fun TunerControls(
    sensitivity: Float, onSensitivity: (Float) -> Unit,
    tolerance: Float, onTolerance: (Float) -> Unit,
    stripeDensity: Float, onStripeDensity: (Float) -> Unit,
    damping: Float, onDamping: (Float) -> Unit,
    compact: Boolean = false
) {
    Column(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = if (compact) 5.dp else 9.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 3.dp)
    ) {
        Text("TUNER CONTROLS", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sensitivity", color = White, fontSize = if (compact) 9.sp else 11.sp, modifier = Modifier.width(78.dp))
            Slider(value = sensitivity, onValueChange = onSensitivity, valueRange = 10f..100f, modifier = Modifier.weight(1f))
            Text("${sensitivity.roundToInt()}%", color = Cyan, fontSize = 9.sp, modifier = Modifier.width(38.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("In-tune zone", color = White, fontSize = if (compact) 9.sp else 11.sp, modifier = Modifier.width(78.dp))
            Slider(value = tolerance, onValueChange = onTolerance, valueRange = 2f..15f, modifier = Modifier.weight(1f))
            Text("±${tolerance.roundToInt()}¢", color = Cyan, fontSize = 9.sp, modifier = Modifier.width(38.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Stripe density", color = White, fontSize = if (compact) 9.sp else 11.sp, modifier = Modifier.width(78.dp))
            Slider(value = stripeDensity, onValueChange = onStripeDensity, valueRange = 2f..8f, steps = 5, modifier = Modifier.weight(1f))
            Text(stripeDensity.roundToInt().toString(), color = Cyan, fontSize = 9.sp, modifier = Modifier.width(38.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Strobe damping", color = White, fontSize = if (compact) 9.sp else 11.sp, modifier = Modifier.width(78.dp))
            Slider(value = damping, onValueChange = onDamping, valueRange = 0f..0.9f, steps = 8, modifier = Modifier.weight(1f))
            Text("${(damping * 100).roundToInt()}%", color = Cyan, fontSize = 9.sp, modifier = Modifier.width(38.dp))
        }
    }
}

@androidx.compose.runtime.Composable
private fun PitchHistoryChart(history: List<Double>, compact: Boolean, landscape: Boolean = false) {
    // Keep a fixed-height framed plot so the tuner dial never shifts as samples arrive.
    val slotHeight = when { landscape -> 28.dp; compact -> 44.dp; else -> 54.dp }
    val graphHeight = when { landscape -> 12.dp; compact -> 24.dp; else -> 34.dp }
    Column(
        Modifier.fillMaxWidth().height(slotHeight)
            .background(Panel, RoundedCornerShape(5.dp))
            .then(Modifier)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .border(1.dp, Color(0xFF526170), RoundedCornerShape(5.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text("PITCH HISTORY", color = Muted, fontSize = if (landscape) 7.sp else 8.sp, letterSpacing = 1.sp)
        Canvas(Modifier.fillMaxWidth().height(graphHeight)) {
            // Subtle rectangular grid behind the trace.
            val gridColor = Muted.copy(alpha = 0.22f)
            for (i in 1..3) {
                val y = size.height * i / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 0.6.dp.toPx())
            }
            for (i in 1..7) {
                val x = size.width * i / 8f
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 0.6.dp.toPx())
            }
            if (history.size < 2) {
                val y = size.height / 2f
                drawLine(Muted.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                return@Canvas
            }
            val low = history.minOrNull() ?: return@Canvas
            val high = history.maxOrNull() ?: return@Canvas
            val span = (high - low).coerceAtLeast(0.01)
            val points = history.mapIndexed { index, value ->
                Offset(size.width * index / (history.size - 1).toFloat(),
                    size.height * (1f - ((value - low) / span).toFloat()))
            }
            for (i in 0 until points.lastIndex) {
                drawLine(Cyan.copy(alpha = 0.9f), points[i], points[i + 1], strokeWidth = 2.dp.toPx())
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun StrobeModeButton(harmonicMode: Boolean, onToggle: () -> Unit) {
    val ledColor = if (harmonicMode) Color(0xFF42F58D) else Color(0xFF53616D)
    androidx.compose.material3.OutlinedButton(
        onClick = onToggle,
        modifier = Modifier.height(34.dp),
        shape = RoundedCornerShape(9.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp,
            if (harmonicMode) Color(0xFF42F58D) else Color(0xFF526170)),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            containerColor = if (harmonicMode) Color(0xFF10251E) else Color(0xFF111821)),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Canvas(Modifier.width(9.dp).height(9.dp)) {
            if (harmonicMode) drawCircle(ledColor.copy(alpha = 0.28f), radius = size.minDimension * 0.9f, center = center)
            drawCircle(ledColor, radius = size.minDimension * 0.43f, center = center)
        }
        Spacer(Modifier.width(7.dp))
        Text(if (harmonicMode) "HARMONIC" else "NORMAL",
            color = if (harmonicMode) Color(0xFF8FFFB9) else Cyan,
            fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
    }
}

@androidx.compose.runtime.Composable
private fun StrobeDisplay(
    phases: List<Double?>,
    active: Boolean,
    harmonicMode: Boolean,
    detectedNote: String? = null,
    detectedFrequency: Double? = null,
    detectedCents: Double? = null,
    modifier: Modifier = Modifier,
    stripeDensity: Int = 4,
    cents: Double? = null,
    toleranceCents: Float = 5f,
    fitHeightFirst: Boolean = false
) {
    Canvas(modifier.aspectRatio(1f, matchHeightConstraintsFirst = fitHeightFirst).background(Color.Transparent)) {
        val side = minOf(size.width, size.height)
        val cx = size.width / 2f
        val cy = size.height * 0.51f
        val rim = side * 0.035f
        val faceRadius = side * 0.465f
        val darkFace = Color(0xFF263746)
        val brassDark = Color(0xFF604018)
        val brassMid = Color(0xFFB8873E)
        val brassLight = Color(0xFFE8C77C)

        // Machined housing with a substantial brushed-brass bezel.
        drawCircle(Color(0xFF17130E), faceRadius + rim * 1.9f, Offset(cx, cy))
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFF68451F), Color(0xFFE1BC70), Color(0xFF9A682E),
                    Color(0xFFF0D18B), Color(0xFF795027), Color(0xFFD5A95D),
                    Color(0xFF68451F)
                ),
                center = Offset(cx, cy)
            ),
            radius = faceRadius + rim * 1.45f,
            center = Offset(cx, cy),
            style = Stroke(rim * 1.7f)
        )
        // Fine radial grain catches light like directional brushed metal.
        val bezelOuter = faceRadius + rim * 2.30f
        val bezelInner = faceRadius + rim * 0.60f
        for (i in 0 until 240) {
            val angle = Math.PI * 2.0 * i / 240.0
            val x1 = cx + kotlin.math.cos(angle).toFloat() * bezelInner
            val y1 = cy + kotlin.math.sin(angle).toFloat() * bezelInner
            val x2 = cx + kotlin.math.cos(angle).toFloat() * bezelOuter
            val y2 = cy + kotlin.math.sin(angle).toFloat() * bezelOuter
            val grain = if (i % 3 == 0) Color(0xFFFFE5A3).copy(alpha = 0.23f)
                else brassDark.copy(alpha = 0.16f)
            drawLine(grain, Offset(x1, y1), Offset(x2, y2), side * 0.0011f)
        }
        // Dark outer bevel and bright inner machined lip define the brass ring.
        drawCircle(
            Color(0xFF4A3018).copy(alpha = 0.9f),
            faceRadius + rim * 1.45f,
            Offset(cx, cy),
            style = Stroke(rim * 0.12f)
        )
        drawCircle(
            brassLight.copy(alpha = 0.9f),
            faceRadius + rim * 0.55f,
            Offset(cx, cy),
            style = Stroke(rim * 0.22f)
        )
        drawCircle(
            Color(0xFF6C4A24),
            faceRadius,
            Offset(cx, cy),
            style = Stroke(rim * 0.32f)
        )
        drawCircle(darkFace, faceRadius - rim * 0.15f, Offset(cx, cy))

        // Seven equal-width radial zones, matching the reference strobe:
        // a four-sector center, then six annuli with 8, 16, 32, 64, 128,
        // and 256 alternating sectors. The outer edge stays inside the
        // calibration ticks. Phase order remains outer-to-inner (256 to 4).
        val markerCounts = strobeMarkerCounts(stripeDensity)
        val ringExtent = faceRadius * 0.86f
        val bandWidth = ringExtent / 7f
        // Clip the moving strobe artwork to the upper semicircle only.
        val ringClip = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx - faceRadius, cy)
            lineTo(cx - faceRadius, cy - faceRadius)
            lineTo(cx + faceRadius, cy - faceRadius)
            lineTo(cx + faceRadius, cy)
            close()
        }
        clipPath(ringClip) {
            // Six annular rings: outermost 256 sectors down to 8 sectors.
            for (ring in 0 until 6) {
                val radius = ringExtent - (ring + 0.5f) * bandWidth
                val phase = phases.getOrNull(ring) ?: 0.0
                val phaseDegrees = (phase * 360.0).toFloat()
                val markerCount = markerCounts[ring]
                val segmentSweep = 360f / markerCount
                for (i in 0 until markerCount) {
                    val startAngle = -90f + i * segmentSweep + phaseDegrees
                    val color = if (i % 2 == 0) Color.White else Color.Black
                    drawArc(
                        color = color.copy(alpha = if (active && phases.getOrNull(ring) != null) 1f else 0.72f),
                        startAngle = startAngle,
                        sweepAngle = segmentSweep,
                        useCenter = false,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = bandWidth, cap = androidx.compose.ui.graphics.StrokeCap.Butt)
                    )
                }
            }

            // The innermost zone is a true four-sector disk, not a blank
            // dark circle. It shares the seventh (innermost) phase channel.
            val centerPhase = phases.getOrNull(6) ?: 0.0
            val centerPhaseDegrees = (centerPhase * 360.0).toFloat()
            val centerMarkerCount = markerCounts[6]
            val centerSweep = 360f / centerMarkerCount
            for (i in 0 until centerMarkerCount) {
                val startAngle = -90f + i * centerSweep + centerPhaseDegrees
                drawArc(
                    color = (if (i % 2 == 0) Color.White else Color.Black)
                        .copy(alpha = if (active && phases.getOrNull(6) != null) 1f else 0.72f),
                    startAngle = startAngle,
                    sweepAngle = centerSweep,
                    useCenter = true,
                    topLeft = Offset(cx - bandWidth, cy - bandWidth),
                    size = Size(bandWidth * 2f, bandWidth * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Fill
                )
            }
        }

        // Fine radial calibration marks around the upper half of the dial.
        val tickOuter = faceRadius * 0.97f
        for (i in 0..40) {
            val angle = Math.PI + Math.PI * i / 40.0
            val major = i % 4 == 0
            val inner = tickOuter - if (major) side * 0.045f else side * 0.022f
            val x1 = cx + kotlin.math.cos(angle).toFloat() * inner
            val y1 = cy + kotlin.math.sin(angle).toFloat() * inner
            val x2 = cx + kotlin.math.cos(angle).toFloat() * tickOuter
            val y2 = cy + kotlin.math.sin(angle).toFloat() * tickOuter
            drawLine(Color(0xFF9AA6B2), Offset(x1, y1), Offset(x2, y2),
                if (major) side * 0.0045f else side * 0.0022f)
        }

        // Fixed vertical reference and horizontal flat/normal/sharp divider.
        drawLine(Color(0xFFE9E5D9), Offset(cx, cy - faceRadius * 0.99f),
            Offset(cx, cy + faceRadius * 0.12f), side * 0.006f)
        // Linear cents meter is anchored directly to the dial's flat/normal/sharp
        // divider. Its center is the zero point; the marker tracks measured cents.
        val meterY = cy + side * 0.025f
        val meterLeft = cx - faceRadius * 0.91f
        val meterRight = cx + faceRadius * 0.91f
        val meterWidth = meterRight - meterLeft
        val meterHeight = side * 0.018f
        drawRoundRect(Color(0xFF35414D),
            Offset(meterLeft, meterY - meterHeight / 2f),
            Size(meterWidth, meterHeight),
            androidx.compose.ui.geometry.CornerRadius(meterHeight / 2f))
        val inTuneWidth = meterWidth * (toleranceCents.coerceIn(1f, 20f) / 50f)
        drawRoundRect(Color(0xFF1F9D63),
            Offset(cx - inTuneWidth, meterY - meterHeight / 2f),
            Size(inTuneWidth * 2f, meterHeight),
            androidx.compose.ui.geometry.CornerRadius(meterHeight / 2f))
        if (active && cents != null && cents.isFinite()) {
            val markerX = cx + (cents / 50.0).coerceIn(-1.0, 1.0).toFloat() * meterWidth / 2f
            drawLine(Color.White, Offset(markerX, meterY - side * 0.035f),
                Offset(markerX, meterY + side * 0.035f), side * 0.008f)
            drawCircle(Color.White, side * 0.009f, Offset(markerX, meterY))
        } else {
            drawLine(Color(0xFFCBD2D8), Offset(cx, meterY - side * 0.025f),
                Offset(cx, meterY + side * 0.025f), side * 0.004f)
        }

        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(226, 231, 235)
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        val canvas = drawContext.canvas.nativeCanvas
        paint.textSize = side * 0.042f
        listOf("−50", "−25", "0", "+25", "+50").forEachIndexed { index, label ->
            val x = cx - faceRadius * 0.78f + faceRadius * 1.56f * index / 4f
            canvas.drawText(label, x, cy + side * 0.12f, paint)
        }
        paint.textSize = side * 0.052f
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        canvas.drawText("FLAT", cx - faceRadius * 0.70f, cy + side * 0.17f, paint)
        canvas.drawText("SHARP", cx + faceRadius * 0.70f, cy + side * 0.17f, paint)

        // Detected pitch details are consolidated in the lower half of the dial.
        paint.textSize = side * 0.14f
        paint.typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
        canvas.drawText(detectedNote ?: "—", cx, cy + side * 0.285f, paint)
        paint.textSize = side * 0.040f
        paint.typeface = android.graphics.Typeface.create("monospace", android.graphics.Typeface.NORMAL)
        canvas.drawText(detectedFrequency?.let { "%.2f Hz".format(it) } ?: "— Hz", cx, cy + side * 0.335f, paint)
        paint.textSize = side * 0.043f
        paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        paint.color = when {
            detectedCents == null -> android.graphics.Color.rgb(154, 166, 178)
            kotlin.math.abs(detectedCents) <= toleranceCents -> android.graphics.Color.rgb(69, 220, 158)
            else -> android.graphics.Color.rgb(255, 190, 90)
        }
        canvas.drawText(detectedCents?.let { "%+.1f¢".format(it) } ?: "—¢", cx, cy + side * 0.385f, paint)
        paint.color = android.graphics.Color.rgb(226, 231, 235)
        paint.textSize = side * 0.032f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        canvas.drawText(if (!active) "WAITING FOR SIGNAL" else if (harmonicMode) "HARMONIC ANALYSIS" else "LIVE STROBE TUNER",
            cx, cy + side * 0.43f, paint)

        // Clear glass lens over the complete dial: a faint cool tint, broad
        // upper-left studio reflection, and a curved specular glint.
        val lensClip = androidx.compose.ui.graphics.Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(
                cx - faceRadius + rim * 0.12f,
                cy - faceRadius + rim * 0.12f,
                cx + faceRadius - rim * 0.12f,
                cy + faceRadius - rim * 0.12f
            ))
        }
        clipPath(lensClip) {
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to Color.White.copy(alpha = 0.17f),
                    0.48f to Color(0xFFB8D8E8).copy(alpha = 0.055f),
                    1.0f to Color.Transparent,
                    center = Offset(cx - faceRadius * 0.42f, cy - faceRadius * 0.72f),
                    radius = faceRadius * 1.28f
                ),
                radius = faceRadius,
                center = Offset(cx, cy)
            )
            // Broad, unmistakable softbox reflection across the upper-left glass.
            val reflection = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx - faceRadius * 0.82f, cy - faceRadius * 0.48f)
                quadraticTo(
                    cx - faceRadius * 0.70f, cy - faceRadius * 0.94f,
                    cx - faceRadius * 0.20f, cy - faceRadius * 0.91f
                )
                quadraticTo(
                    cx - faceRadius * 0.53f, cy - faceRadius * 0.72f,
                    cx - faceRadius * 0.42f, cy - faceRadius * 0.38f
                )
                quadraticTo(
                    cx - faceRadius * 0.60f, cy - faceRadius * 0.56f,
                    cx - faceRadius * 0.82f, cy - faceRadius * 0.48f
                )
                close()
            }
            drawPath(
                reflection,
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.34f),
                        Color(0xFFD9F1FF).copy(alpha = 0.17f),
                        Color.White.copy(alpha = 0.015f)
                    ),
                    start = Offset(cx - faceRadius, cy - faceRadius),
                    end = Offset(cx + faceRadius * 0.10f, cy - faceRadius * 0.20f)
                )
            )
            // Bright curved edge highlight, like a real convex lens catching light.
            drawArc(
                color = Color.White.copy(alpha = 0.58f),
                startAngle = 225f,
                sweepAngle = 58f,
                useCenter = false,
                topLeft = Offset(cx - faceRadius * 0.91f, cy - faceRadius * 0.91f),
                size = Size(faceRadius * 1.82f, faceRadius * 1.82f),
                style = Stroke(width = side * 0.014f)
            )
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = 225f,
                sweepAngle = 58f,
                useCenter = false,
                topLeft = Offset(cx - faceRadius * 0.83f, cy - faceRadius * 0.83f),
                size = Size(faceRadius * 1.66f, faceRadius * 1.66f),
                style = Stroke(width = side * 0.045f)
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.22f),
            radius = faceRadius - rim * 0.12f,
            center = Offset(cx, cy),
            style = Stroke(width = side * 0.003f)
        )
    }
}

private fun noteName(frequency: Double, referenceHz: Double): String {
    val midi = 69.0 + 12.0 * log2(frequency / referenceHz)
    val names = arrayOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
    val rounded = midi.roundToInt()
    val octave = Math.floorDiv(rounded, 12) - 1
    return names[Math.floorMod(rounded, 12)] + octave
}


@androidx.compose.runtime.Composable
private fun SettingsScreen(
    instrument: InstrumentProfile,
    preset: TuningPreset,
    onInstrumentSelected: (InstrumentProfile) -> Unit,
    onPresetSelected: (TuningPreset) -> Unit,
    temperament: TuningTemperament,
    onTemperamentSelected: (TuningTemperament) -> Unit,
    devices: List<AudioDeviceInfo>,
    selectedDeviceId: Int?,
    onDeviceSelected: (Int?) -> Unit,
    onRefreshDevices: () -> Unit,
    referenceHz: Double,
    onReferenceHzChange: (Double) -> Unit,
    sensitivity: Float,
    onSensitivity: (Float) -> Unit,
    tolerance: Float,
    onTolerance: (Float) -> Unit,
    stripeDensity: Float,
    onStripeDensity: (Float) -> Unit,
    damping: Float,
    onDamping: (Float) -> Unit,
    onToneGenerator: () -> Unit,
    onBack: () -> Unit
) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← BACK TO TUNER", color = Cyan) }
            Spacer(Modifier.weight(1f))
            Text("SETTINGS", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        }
        Spacer(Modifier.height(12.dp))
        InstrumentSelectors(
            instrument = instrument, preset = preset,
            onInstrumentSelected = onInstrumentSelected, onPresetSelected = onPresetSelected,
            temperament = temperament, onTemperamentSelected = onTemperamentSelected
        )
        AudioInputSelector(
            devices = devices, selectedId = selectedDeviceId,
            onSelect = onDeviceSelected, onRefresh = onRefreshDevices
        )
        Spacer(Modifier.height(8.dp))
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
            Text("REFERENCE PITCH", color = Muted, fontSize = 10.sp, letterSpacing = 1.3.sp)
            Text("${referenceHz.roundToInt()} Hz", color = White, fontSize = 24.sp, fontFamily = FontFamily.Monospace)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                androidx.compose.material3.FilledTonalButton(onClick = { onReferenceHzChange(referenceHz - 1.0) }) { Text("−1") }
                androidx.compose.material3.FilledTonalButton(onClick = { onReferenceHzChange(referenceHz - 0.1) }) { Text("−0.1") }
                androidx.compose.material3.FilledTonalButton(onClick = { onReferenceHzChange(referenceHz + 0.1) }) { Text("+0.1") }
                androidx.compose.material3.FilledTonalButton(onClick = { onReferenceHzChange(referenceHz + 1.0) }) { Text("+1") }
            }
        }
        Spacer(Modifier.height(10.dp))
        TunerControls(
            sensitivity = sensitivity, onSensitivity = onSensitivity,
            tolerance = tolerance, onTolerance = onTolerance,
            stripeDensity = stripeDensity, onStripeDensity = onStripeDensity,
            damping = damping, onDamping = onDamping
        )
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.OutlinedButton(onClick = onToneGenerator, modifier = Modifier.fillMaxWidth()) {
            Text("OPEN TONE GENERATOR  ♪", color = Cyan)
        }
        Spacer(Modifier.height(14.dp))
        AboutSection()
        Spacer(Modifier.height(24.dp))
    }
}


@androidx.compose.runtime.Composable
private fun AboutSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val packageInfo = remember {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    val versionName = packageInfo.versionName?.takeIf { it.isNotBlank() } ?: "Unknown"
    val versionCode = if (android.os.Build.VERSION.SDK_INT >= 28) {
        packageInfo.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        packageInfo.versionCode.toLong()
    }

    Column(
        Modifier.fillMaxWidth()
            .background(Panel, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text("ABOUT", color = Muted, fontSize = 10.sp, letterSpacing = 1.3.sp)
        Text("STROBINSKI", color = White, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Text(
            "Precision strobe tuner",
            color = Cyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "Real-time pitch detection with a stroboscopic tuning display, harmonic analysis, and instrument-specific tuning references.",
            color = Muted,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Version", color = Muted, fontSize = 10.sp)
            Text("$versionName ($versionCode)", color = White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}
