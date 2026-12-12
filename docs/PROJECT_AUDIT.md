# Strobinski project audit

Audit date: 2026-12-12
Audited branch: `main`
Audited commit: `cad1184d979c7467722793e219362c8e8e9e8857`
CI: Android workflow run #203 completed successfully (unit tests and debug APK build).

This file is the project feature ledger. Check it before proposing enhancements; do not suggest features marked implemented unless the proposal is specifically to improve, validate, or repair them.

## Implemented

- Seven concentric strobe rings, outer-to-inner marker counts 256, 128, 64, 32, 16, 8, 4; upper-half display mask and dial calibration scale.
- Normal mode (all rings share fundamental pitch error) and Harmonic mode (up to seven independently measured spectral partials; unavailable partials are not inferred).
- YIN pitch detection on a 12 kHz decimated signal, using the original 48 kHz stream for harmonic FFT analysis.
- Pitch confidence/RMS gating, median pitch stabilization, octave-jump rejection unless a high-confidence new note is detected, and short dropout hold.
- Automatic microphone start when the tuner screen opens; microphone permission handling; selectable audio input device; keep-screen-on while listening.
- Detected note, frequency, cents deviation, confidence, and a rolling pitch-history graph.
- Freeze control (currently incomplete; see audit findings).
- Adjustable A4 reference pitch (400–480 Hz in 0.1 Hz increments).
- Equal, Just C, and Pythagorean C temperaments.
- Adjustable sensitivity, in-tune tolerance, strobe damping, and stripe-density setting (stripe-density control currently has no effect; see findings).
- Tone generator with sine, square, triangle, and sawtooth waveforms; 20 Hz–12 kHz range; volume and harmonic-content controls; built-in synthetic YIN self-test.
- Instrument catalog and presets for Armenian duduk, banjo, bass guitar, Bulgarian kaval, cello, flute, guitar, mandolin, piano, Turkish ney, Turkish oud, viola, and violin.
- Automatic/manual string selection and instrument-specific note/fingering/keyboard/fretboard/peg visuals.
- Portrait and landscape layouts, gear-based settings entry, and saved preferences for instrument, preset, reference pitch, temperament, sensitivity, tolerance, stripe density, damping, input device name, and harmonic mode.
- Adaptive launcher icon resources replaced with a PNG-based foreground/monochrome asset. Build succeeds; actual launcher rendering still needs device confirmation.

## Automated test coverage present

- `YinPitchDetectorTest`: concert A, low bass, harmonic-dominant fundamental detection, instrument ranges, silence/noise rejection, confidence, and pitch-stabilizer octave-spike/new-note behavior.
- `HarmonicAnalyzerTest`: seven independent partials, inharmonic partials, and analysis above 6 kHz / configurable ceiling.
- `InstrumentCatalogTest`: instrument ordering, tuning presets, note ranges, and fallback selections.
- CI run #203 passed the unit-test and debug-APK build workflow.

No UI instrumentation tests or physical microphone/speaker/device-routing tests were found in this audit. Synthetic detector tests do not establish real-world microphone accuracy.

## Defects / incomplete behavior found

1. **Stripe density is currently a no-op.** The settings value is saved and passed to `StrobeDisplay`, but the display computes fixed ring marker counts (256 through 4) and does not use the parameter.
2. **Freeze is only partial.** It prevents incoming estimates and pitch-history samples from replacing the current estimate, but the frame loop continues advancing strobe phases using that held estimate. It does not freeze the complete dial animation.
3. **Closing the tone generator does not resume tuning.** Opening it stops the audio engine and sets `running=false`; the automatic start effect runs only once when the tuner composable first launches. Dismissing the dialog only closes the dialog.
4. **Temperament/cents mismatch in fallback targeting.** The strobe target calculation applies the selected temperament when no string target is selected, but the displayed cents calculation falls back to an equal-tempered target. This can make the readout and strobe disagree for non-equal temperaments.
5. **User-defined custom tunings are not implemented.** Instrument and tuning choices come from the fixed `InstrumentCatalog`; there is no editor or persistence for user-created presets.
6. **Pitch history is basic.** It is a rolling 80-sample frequency trace without a time axis, cents/target reference, or clear-history control.
7. **Harmonic diagnostics are limited.** Harmonic mode drives the seven rings, but the individual measured partial frequencies/strengths are not exposed as a diagnostic readout.
8. **Device verification remains outstanding.** Portrait/landscape fit, adaptive launcher rendering, microphone input selection, and actual acoustic tuning accuracy require testing on the target phone and real instruments.

## Suggested next work (in order)

1. Fix the four concrete behavior defects above: stripe-density control, true freeze, tuner restart after tone-generator dismissal, and temperament-consistent cents.
2. Add/extend automated tests for temperament target/cents agreement, freeze behavior, stripe-density mapping, and audio-engine lifecycle.
3. Validate pitch accuracy with recorded/known-frequency signals and real instruments, including low fundamentals and harmonic-dominant timbres.
4. Verify portrait/landscape layout and launcher icon on the target Android device.
5. Only then consider genuinely new capabilities such as user-defined tunings or richer harmonic diagnostics.

## Maintenance rule

Before recommending an enhancement, compare it with the Implemented and Defects sections above and with the current `main` branch. Do not re-propose implemented capabilities as new features. Treat this ledger as a snapshot and update it after subsequent commits.
