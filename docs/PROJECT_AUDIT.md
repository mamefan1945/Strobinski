# Strobinski project audit

Audit date: 2026-12-12
Audited branch: `main`
Audited commit: `cad1184d979c7467722793e219362c8e8e9e8857`
CI: Android workflow run #203 completed successfully (unit tests and debug APK build).

This file is the project feature ledger. Check it before proposing enhancements; do not suggest features marked implemented unless the proposal is specifically to improve, validate, or repair them.

## Implemented

- Seven radial strobe zones matching the reference pattern: a four-sector center disk plus six equal-width annuli with 8, 16, 32, 64, 128, and 256 alternating sectors; upper-half display mask and dial calibration scale.
- Normal mode (all rings share fundamental pitch error) and Harmonic mode (up to seven independently measured spectral partials; unavailable partials are not inferred).
- YIN pitch detection on a 12 kHz decimated signal, using the original 48 kHz stream for harmonic FFT analysis.
- Pitch confidence/RMS gating, median pitch stabilization, octave-jump rejection unless a high-confidence new note is detected, and short dropout hold.
- Automatic microphone start when the tuner screen opens; microphone permission handling; selectable audio input device; keep-screen-on while listening.
- Detected note, frequency, cents deviation, confidence, and a rolling pitch-history graph.
- Freeze control (holds the detected pitch, pitch history, and strobe animation).
- Adjustable A4 reference pitch (400–480 Hz in 0.1 Hz increments).
- Equal, Just C, and Pythagorean C temperaments.
- Adjustable sensitivity, in-tune tolerance, strobe damping, and functional stripe-density control (2–8 scaling around the original default density).
- Tone generator with sine, square, triangle, and sawtooth waveforms; 20 Hz–12 kHz range; volume and harmonic-content controls; built-in synthetic YIN self-test.
- Instrument catalog and presets for Armenian duduk, banjo, bass guitar, Bulgarian kaval, cello, flute, guitar, mandolin, piano, Turkish ney, Turkish oud, viola, and violin.
- Automatic/manual string selection and instrument-specific note/fingering/keyboard/fretboard/peg visuals.
- Portrait and landscape layouts, gear-based settings entry, and saved preferences for instrument, preset, reference pitch, temperament, sensitivity, tolerance, stripe density, damping, input device name, and harmonic mode.
- Adaptive launcher icon resources replaced with a PNG-based foreground/monochrome asset. Build succeeds; actual launcher rendering still needs device confirmation.

## Automated test coverage present

- `YinPitchDetectorTest`: concert A, low bass, harmonic-dominant fundamental detection, instrument ranges, silence/noise rejection, confidence, and pitch-stabilizer octave-spike/new-note behavior.
- `HarmonicAnalyzerTest`: seven independent partials, inharmonic partials, and analysis above 6 kHz / configurable ceiling.
- `InstrumentCatalogTest`: instrument ordering, tuning presets, note ranges, and fallback selections.
- CI run #203 passed the unit-test and debug-APK build workflow. Fixes are in commit `4c7b566`; the corresponding CI run is #212 (pending at audit update time).

No UI instrumentation tests or physical microphone/speaker/device-routing tests were found in this audit. Synthetic detector tests do not establish real-world microphone accuracy.

## Resolved defects (2026-12-12)

1. **Stripe density:** the 2–8 setting now scales marker counts on all seven rings; the default value 4 preserves the original 256, 128, 64, 32, 16, 8, 4 pattern.
2. **Freeze:** while frozen, the animation frame loop no longer advances strobe phases; pitch estimate and history updates remain gated as before.
3. **Tone generator lifecycle:** opening the tone generator stops microphone capture from both the tuner screen and Settings; dismissing it restarts listening when microphone permission is available.
4. **Temperament/cents agreement:** strobe, cents readout, and instrument string targets now share `TuningTemperament.targetFrequency`.

Automated tests were added for density scaling and temperament target-frequency calculations. CI status for the fix commit is recorded below.

## Remaining defects / incomplete behavior

1. **Pitch history is basic.** It is a rolling 80-sample frequency trace without a time axis, cents/target reference, or clear-history control.
3. **Harmonic diagnostics are limited.** Harmonic mode drives the seven rings, but the individual measured partial frequencies/strengths are not exposed as a diagnostic readout.
4. **Device verification remains outstanding.** Portrait/landscape fit, adaptive launcher rendering, microphone input selection, and actual acoustic tuning accuracy require testing on the target phone and real instruments.

## Suggested next work (in order)

1. Validate pitch accuracy with recorded/known-frequency signals and real instruments, including low fundamentals and harmonic-dominant timbres.
2. Verify portrait/landscape layout and launcher icon on the target Android device.
3. Consider genuinely new capabilities such as user-defined tunings or richer harmonic diagnostics only after the above validation.

## Resolved layout issue (2026-12-13)

- **Landscape layout parity:** removed the extra compact String Guidance panel that appeared only in landscape; the instrument visual remains in the left column, leaving the dial the available vertical space.

## Resolved layout issue (2026-12-13)

- **Pitch-history layout stability:** the chart now reserves a fixed-height slot from first composition and shows an idle baseline until samples arrive, so the portrait dial does not jump when history becomes available.

## Resolved layout issue (2026-12-13)

- **Landscape pitch-history sizing:** the graph is a slim 22dp strip with an 11dp trace, distinct from the large dial; portrait retains its fixed 38dp history slot.

## Resolved layout issue (2026-12-13)

- **Landscape pitch-history placement:** the slim 22dp pitch-history strip sits in the left column beneath the instrument visual, not above the strobe dial.

## Maintenance rule

Before recommending an enhancement, compare it with the Implemented and Defects sections above and with the current `main` branch. Do not re-propose implemented capabilities as new features. Treat this ledger as a snapshot and update it after subsequent commits.


## Resolved visual issue (2026-12-13)

- **Pitch-history grid frame:** the pitch-history plot now sits inside a subtle bordered panel with horizontal and vertical grid lines; its idle baseline and live trace remain visible. The fixed layout slot is slightly taller to accommodate the frame without shifting the dial after samples arrive.


## Kaval fingering visual update (2026-12-13)

- Replaced the cropped source-chart image in the compact D-kaval instrument visual with the approved dot-only arrangement: seven front-hole dots in a vertical line and a same-size thumb dot above-left.
- The visual uses a bundled D-kaval fingering table transcribed from Zhivko Vasilev's chart. Runtime display is entirely offline: no PDF download, PDF renderer, cache file, or network request.
- Seven front-hole states are stored top-to-bottom, followed by the rear thumb-hole state. Display semantics: white=open, exactly half white/half black=half-covered, black=covered.
- The kaval body and fipple are not drawn.


## Kaval fingering display correction (2026-12-13)

- Fixed sharp/flat Unicode normalization before matching the detected note to the D-kaval chart's note list.
- Reworked vertical-hole alignment detection to cluster marker centers with a tolerance for PDF rasterization/antialiasing; the prior exact-coordinate grouping could reject all eight markers and display no fingering.


## Kaval fingering data bundled offline (2026-12-13)

- Replaced runtime PDF download/rendering and image-component detection with an in-app fingering-state table.
- Each chart entry stores the seven front-hole states plus the rear thumb-hole state; Compose draws the eight dots directly from those stored states.
- The app no longer depends on the reference PDF, internet access, PDF rendering, or cache contents to display D-kaval fingerings.


## Kaval dot spacing correction (2026-12-13)

- Reduced the dot radius in the compact seven-front-hole layout so adjacent markers remain visually separate within the fixed-height chart.


## Kaval fingering layout revision (2026-12-13)

- Changed the seven front-hole markers from a vertical column to a horizontal row, restoring larger, clearly separated markers; the rear thumb-hole marker remains above-left of the first front hole.


## Resolved startup configuration defect (2026-12-13)

- **Saved sensitivity was not applied on startup:** the Settings slider restored its saved value, but the audio engine retained its hard-coded 65% default until the slider was moved. Added a lifecycle effect that applies the current sensitivity to the engine on initial composition and whenever it changes. This keeps the displayed/persisted setting and actual detector threshold in sync.


## Resolved audio error-reporting defect (2026-12-13)

- **Microphone errors were silently suppressed:** the capture thread posted an error callback guarded by `running.get()`, then immediately cleared that flag in `finally`. By the time the main-thread callback ran, the guard was false, so initialization and read failures never reached the UI. The callback now reports errors when the capture loop catches them while still running; intentional stops remain excluded by the catch-side guard.


## Follow-up audit findings (2026-12-13)

The first source audit also identified items that should not be silently treated as verified:

- **Piano key highlight range:** the 88-key preset is supported by the tuner, but the piano visual currently draws only the fixed C3–B4 two-octave window. Notes outside that window cannot be highlighted. The visual should follow the detected note or provide a navigable range.
- **D-kaval fingering data:** the offline table has structural validation (eight O/H/C symbols per entry), but its musical transcription has not been independently verified against the source chart. A5, A#5, and F#6 occur more than once; `lastOrNull` silently selects the later entry. Resolve these ambiguities before treating every fingering as authoritative.

These are tracked as unresolved correctness/visual issues, not as completed work.


## Kaval half-hole visual correction (2026-12-13)

- Half-covered front and thumb holes are drawn as an exact 50/50 white-and-black split; the previous grey fill has been removed.


## Kaval support-hole representation (2026-12-13)

- Added an explicit `S` state to the bundled eight-marker fingering encoding: seven front-hole positions plus the rear thumb position.
- `S` renders as a diagonally hatched covered support marker. It is not an additional hole and is a display/holding annotation only; detected pitch remains the audio detector's result.
- Added the support symbol to the on-screen legend.
- **Still outstanding:** the source chart's individual support annotations have not yet been mapped into the note table, and the existing note transcription/duplicate-note ambiguity remains unverified. Do not treat the table as authoritative until that source-to-data pass is completed.


## Kaval support-state build repair (2026-12-13)

- Fixed the CI compilation failure by adding the missing `SUPPORT` enum state and mapping the `S` encoding to it.
- Fingering validation now enforces exactly seven front-hole states plus one thumb state. Support (`S`) is accepted only in the seven front positions; the thumb remains O/H/C.
- The support rendering remains a visual holding annotation only and does not alter pitch detection.
- **Still outstanding:** the source chart's support annotations have not yet been transcribed into individual fingering entries; the musical table and duplicate-note/register selection still require verification.


## Kaval duplicate-note safety correction (2026-12-13)

- Removed the arbitrary `lastOrNull` selection for repeated note names. The visual now shows a clear multiple-pattern message instead of presenting one register-section fingering as if it were uniquely correct.
- This prevents a misleading fingering display but does **not** complete the source transcription. The chart's repeated-note alternatives still need explicit register/alternative handling, and individual support-hole annotations have not yet been mapped into the bundled data.
- Do not describe the D-kaval fingering table as fully verified until each chart entry and support annotation has been checked against the source.

## Kaval duplicate-pattern display update (2026-12-13)

- When a detected note has multiple entries in the bundled D-kaval table, the instrument visual now renders every matching fingering simultaneously as separately labeled patterns instead of showing an ambiguity message.
- Each pattern includes its own seven front-hole states and thumb marker. Unique-note behavior is unchanged.
- The multiple entries are shown as stored; their register/source-chart correctness and support annotations remain unverified.


## Bulgarian D-kaval source-chart verification (2026-12-13)

- Reopened and visually inspected the original one-page `docs/Fingering-Chart-Zhivko-Vasilev.pdf` against the bundled table. Transcribed all 38 diagrams in their printed left-to-right order across Low (11), Low Middle (9), High Middle (10), and High (8) registers.
- Corrected the fingering states to match the chart's seven front holes (top-to-bottom) followed by the thumb state. Covered support markings are encoded as `S` in one of the seven existing front-hole positions; the thumb remains independently covered/open as shown.
- Retained separate register labels so repeated pitches can show both source-chart alternatives (notably A5 and F#6) rather than collapsing them.
- This is a source transcription, not a claim that every fingering has been independently acoustically tested. The PDF remains documentation only and is not an app runtime dependency.


## Settings About section (2026-12-13)

- Added an About panel at the bottom of Settings with the Strobinski name, “Precision strobe tuner” descriptor, a concise feature summary, and installed app version name/code.
- Version details are read from Android package metadata, so they follow the installed build rather than a hard-coded display string.


## Build number in installed version (2026-12-13)

- Android CI passes the GitHub Actions run number to Gradle as `buildNumber` when assembling the debug APK.
- The installed app version name now includes that number (for example, `0.1.0 (build 261)`), and the Android `versionCode` uses the same positive build number so successive CI builds have increasing package versions.
- Local builds without the CI property display `0.1.0 (local)` and retain version code 1.
- The Settings About panel reads the generated package version name/code, so it displays the CI build number automatically.


## Gauge glass-lens finish (2026-12-13)

- Added a subtle transparent cool tint, broad upper-left reflection, curved specular highlight, and fine inner glass edge over the complete circular gauge face. The overlay is clipped to the dial so it does not cover the metal bezel or extend outside the gauge.
- The lens is a visual overlay only; live strobe motion, readings, and touch/layout behavior are unchanged.


## Gauge lens visibility adjustment (2026-12-13)

- Increased the glass effect's visibility with a defined softbox reflection in the upper-left quadrant and a brighter curved edge highlight. The first pass was too subtle to read clearly on-device.


## Brushed-brass gauge bezel (2026-12-13)

- Replaced the flat beige/gray bezel strokes with a warm multi-tone brass sweep gradient, subtle radial brushed grain, a dark outer bevel, and a bright inner machined lip.
- The finish is drawn as part of the gauge canvas and scales with the dial.


## Gauge glass lens reverted (2026-12-13)

- Removed the dial-wide cool tint, studio reflection, curved specular highlights, and white inner lens edge. The gauge face is again rendered without a glass overlay.
- The brushed-brass bezel remains in place.

## Pitch detector regression expansion (2026-12-13)

- Added deterministic YIN regression coverage at 27.5, 82.407, 110, 440, and 1760 Hz across three starting phases.
- Each signal includes a DC offset, reduced input amplitude, and seeded low-level noise to exercise realistic capture variation beyond ideal full-scale sine waves.
- The test requires a usable estimate and less than 0.25% relative frequency error.
- This is synthetic-signal validation only; recorded reference tones, real-instrument recordings, and on-device microphone accuracy remain outstanding.

## Real-instrument pitch corpus harness (2026-12-13)

- Added optional JVM test `RecordedPitchCorpusTest` that reads local WAV recordings and sends them through the production `YinPitchDetector` with the same 48 kHz mono input normalization, 4:1 box-average decimation, 12 kHz analysis rate, 2,048-sample windows, and 1,024-sample hop geometry as `AudioPitchEngine`.
- Added `tools/pitch-reference/README.md` and `manifest.csv` with five identified Freesound recordings: two duduk performances (CC BY 4.0), two Macedonian/Balkan kaval performances (CC0), and one Turkish oud performance (CC BY 4.0).
- Four original WAV recordings are checked into `tools/pitch-reference/samples` (two duduk, one kaval, one oud); the fifth suggested Balkan kaval recording remains optional. These are test data only and are not bundled into the APK. The Android CI workflow supplies `STROBINSKI_PITCH_CORPUS` so the corpus test runs on every normal CI test invocation.
- The test reports active-window coverage, usable-detection coverage, median frequency, and 95th-percentile within-recording pitch spread. Because these are melodic performances without independently measured per-window ground truth, the result is a real-world robustness/smoke test, not cents-accuracy certification.
- The test still skips when `STROBINSKI_PITCH_CORPUS` is unset, but Android CI now sets it to the checked-in sample directory, making the real-recording test part of the normal workflow. No Android runtime dependency or app asset was added.
- **CI execution pending:** the workflow has now been configured to execute the corpus test against the four checked-in recordings; inspect the next Actions run for compilation and detector results.



## Real-performance corpus note-event analysis (2026-12-13)

- Expanded `RecordedPitchCorpusTest` from one whole-recording summary into a time-indexed pitch track and automatically segmented note-like events.
- Each event reports start/end time, approximate duration, short/medium/sustained class, median frequency, and 95th-percentile within-event pitch spread. Short events are retained rather than discarded.
- Event boundaries use silence/detection gaps or a pitch jump greater than 75 cents. This tolerates ordinary vibrato but remains heuristic: wide vibrato may split a note, adjacent close notes may merge, and durations include analysis-window timing. It is not note-annotated ground truth.
- Replaced Java Sound WAV decoding with a test-local RIFF/WAVE 16-bit PCM mono/stereo reader. Android's unit-test compile classpath does not expose `javax.sound.sampled`; the previous corpus test failed to compile before executing.
- GitHub Actions run #287 exposed that compile failure. The revised test must be validated by the next CI run; do not mark the real-recording corpus as passing until that run completes.


## Web tuner foundation (2026-12-13)

- Added a separate `web/` browser tuner without changing the Android application module or its DSP implementation.
- Initial browser client includes Web Audio microphone capture, a JavaScript YIN estimator, chromatic note/frequency/cents display, adjustable A4 and in-tune tolerance, and a three-band strobe gauge.
- Added a PWA manifest and service worker for an offline-capable shell.
- Added `.github/workflows/web.yml` to syntax-check JavaScript, verify required assets, and deploy the `web/` directory to GitHub Pages on qualifying pushes to `main`.
- **Known limitation:** the web DSP is currently a separate JavaScript implementation. It does not yet share Kotlin DSP, instrument catalog, tuning presets, temperaments, harmonic analyzer, or instrument visuals with Android. Browser audio capture and tuning accuracy require separate validation against the recorded corpus and real instruments. The first version supports equal temperament and a 40–1000 Hz pitch range.
- **Deployment prerequisite:** the GitHub Actions integration cannot enable Pages for this repository (`Resource not accessible by integration`). Enable Pages manually in repository Settings → Pages with source GitHub Actions, then set repository Actions variable `STROBINSKI_PAGES_ENABLED=true`. Until then, web validation runs and deployment is skipped.


## Browser gauge parity correction (2026-12-13)

- Replaced the browser's three full circular CSS rings and separate readout layout with a canvas rendering modeled on Android's seven-zone gauge: four-sector center, six annuli (256 through 8 sectors), upper-half strobe mask, calibration ticks, cents meter, lower dial readout, and brushed-brass machined bezel.
- Follow-up browser parity fix: normal mode now drives all seven zones from the same phase channel, matching Android's normal-mode behavior. Idle motion is synchronized across zones (the asynchronous idle pattern is used only in Android harmonic mode, which the browser UI does not expose). Negative phase wrapping is normalized to the same 0–2 range as Kotlin.
- Fixed a browser animation lifecycle defect that started additional requestAnimationFrame loops when starting/stopping microphone capture. The render loop now starts once and continues through microphone state changes.
- Browser and Android DSP/catalog parity is still incomplete; these fixes address normal-mode strobe phase behavior and the animation lifecycle, not full application parity.


## Browser port parity work (2026-12-13)

- Added `web/instruments.js`, a browser-side data mirror of Android `InstrumentCatalog` and `TuningTemperament`: all 13 instruments, all currently defined presets, their fundamental/harmonic ranges, and the three temperament offset tables. Preset order and note spellings follow the Android catalog.
- Added `web/dsp.js`, a browser implementation of Android's YIN CMND estimator, three-sample pitch stabilizer with 700 ms dropout hold and octave-spike rejection, and seven independently measured spectral partials.
- Integrated the catalog and DSP into the browser tuner: dynamic instrument/preset selectors, nearest-string/reference-note targeting, temperament-aware target frequency, frequency-range changes, sensitivity threshold, and harmonic tracking. Browser capture requests 48 kHz and uses the Android 4:1 box-average reduction for YIN analysis.
- Added browser settings equivalents for sensitivity, in-tune tolerance, stripe density, strobe damping, temperament, and microphone input selection, with local persistence for tuner preferences.
- Added a browser tone generator with frequency adjustment, A4/A3/A5/C4/E4 presets, sine/square/triangle/sawtooth Fourier synthesis, harmonic-count control, and output-level control.
- Added Node regression tests for common pitch frequencies, silence/range rejection, pitch stabilizer dropout/octave handling, seven independent partials, instrument count/presets, piano 88-key range, and temperament anchoring. The web workflow runs these tests in addition to syntax checks.
- Service-worker cache advanced to v4 and now precaches the catalog and DSP modules.
- **Not complete:** the web app is not yet feature-equivalent to Android. Instrument-specific illustrations (including duduk geometry, oud peg mapping, piano key tracking, string/fret visuals, and the fully verified D-kaval fingering chart), complete Settings presentation, tone-generator self-test, input-device lifecycle behavior, visual parity, and real browser microphone/audio validation remain to be implemented or tested. Do not describe the browser port as complete until these are finished.
- **Isolation constraint:** all application changes for this port are restricted to `web/**`, with CI changes restricted to `.github/workflows/web.yml`. Android source, resources, Gradle configuration, and Android workflow are read-only and must remain unchanged.


## Browser parity expansion (2026-12-13)

- Reorganized the browser screen to follow Android's main-screen/settings separation: instrument/preset/temperament and audio controls live in Settings; the main tuner presents the instrument-specific visual, pitch-history strip, Freeze/Normal/Harmonic controls, and responsive strobe dial. A browser microphone permission/start control remains necessary because browsers require a user gesture before microphone capture.
- Added the offline 38-pattern D-kaval chart transcription to `web/fingerings.js`, including distinct register alternatives for repeated A5 and F#6 patterns, half-hole 50/50 fills, and support marks in the existing seven front-hole positions. Added structural regression coverage for all entries.
- Ported instrument-specific browser visuals: kaval hole chart, duduk body/reed/eight-hole/thumb view, oud 11-peg layout and course mapping, piano key window, flute/ney tube, fretted necks, and string layouts. Detected notes and selected string/course targets drive highlights.
- Expanded Settings to include A4 reference steps and slider, microphone input refresh/selection, instrument/preset selection, sensitivity, tolerance, stripe density, damping, temperament, tone generator entry, and About information.
- Expanded the tone generator to match Android's 20 Hz–12 kHz frequency entry/log slider, A4/A3/A5/C4/E4 presets, ±1/±0.1 Hz steps, sine/square/triangle/sawtooth Fourier partials, 1–31 harmonic control, 0–80% output, and an internal synthetic-signal YIN self-test.
- Aligned pitch-history behavior with Android's rolling 80-frequency trace; matched 21 ms analysis cadence, 4:1 box-average decimation, 48 kHz requested browser audio context (with actual-rate-aware DSP fallback), pitch dropout stabilization, screen wake lock where supported, freeze behavior, harmonic phase dropout, confidence readout, and Android strobe marker density scaling.
- Added landscape split-screen layout, with instrument/history on the left and the strobe gauge on the right. Updated the PWA cache to include all browser DSP/catalog/fingering modules.
- **Validation status:** Node syntax checks and DSP/catalog/fingering regression tests are configured in web CI. They must pass, and the deployment job must complete, before this port is called validated. Real microphone accuracy, physical device routing, and visual comparison on the target phone still require hands-on browser testing.
- **Remaining parity review:** compare actual browser and Android screenshots at the same viewport dimensions; check narrow/short screens; verify browser input selection after permission grant; validate harmonic mode and tone generator by listening; verify all visual note mappings and the D-kaval chart after the live app is exercised.


## Final browser-port validation additions (2026-12-13)

- Added `web/tests/app-smoke.test.js`: boots the browser application in a mocked browser/canvas environment, switches through all 13 instruments and all 50 presets, and verifies each selection renders its instrument SVG. The web workflow runs it with the DSP/catalog tests.
- Runtime verification during implementation: all seven JavaScript files pass syntax compilation; catalog/temperament, 38 D-kaval fingering patterns, eight common YIN frequencies, noisy phase stability, seven independent partials, inharmonic partials, high-frequency ceiling, stabilizer behavior, and marker-density checks all passed (11/11). The browser app smoke harness rendered all 50 presets successfully, including note-driven examples for kaval, duduk, oud, piano, guitar, violin, ney, and flute.
- The service-worker cache is advanced to v9 so existing installations fetch the current tuner code, catalog, DSP, and fingering chart.
- **Still required before declaring the port complete:** GitHub web CI and Pages deployment must succeed; then test on the Pixel browser with microphone permission, each audio input, live pitch response, harmonic mode, Freeze, tone output, and actual portrait/landscape screenshot comparison against Android. Browser microphone permission requires a user gesture, so the web tuner presents a listen control rather than silently opening the microphone.

**Do not change Android.** The entire port remains confined to `web/**`, `.github/workflows/web.yml`, and this audit document. Android Kotlin/Java, resources, Gradle files, and Android CI workflow are unchanged.


## Browser integration hardening (2026-12-13)

- Added low-latency mono capture preferences (48 kHz ideal, 1 channel, interactive AudioContext), with actual sample-rate-aware YIN and harmonic analysis if the browser negotiates another rate.
- Microphone device enumeration failures are now non-fatal; capture errors release the screen wake lock and audio resources. The wake lock is reacquired after the browser tab becomes visible again when supported.
- Tone-generator shutdown is serialized before microphone restart. Opening it from Settings returns to Settings when closed; opening it from the tuner returns to the tuner.
- Refined instrument visuals against Android source: fretted instruments sort strings high-to-low while orchestral strings retain catalog order; non-fretted note markers, duduk body/reed proportions, and the D-kaval chart's single/ambiguous register layouts, labels, hole spacing, half holes, and support hatching follow the Android implementation.
- A runtime smoke pass after these changes successfully booted the web application, rendered all 50 instrument/preset combinations, and rendered eight note-driven instrument cases. The JavaScript source and all three test files passed syntax compilation.
- Service-worker cache advanced to v10 to force existing browser installs onto this code.

The web CI run and Pages deployment are still the release gate. Actual microphone routing, acoustic pitch accuracy on the Pixel, tone output, and final side-by-side Android/browser visual comparison remain device tests, not claims made by the static regression suite.


## Web instrument visual parity fix (2026-12-13)

- **Fretted-string order:** web guitar, bass, mandolin, and banjo visuals now sort strings by descending MIDI pitch, matching Android: highest-pitched string at the top and lowest at the bottom. Catalog indices remain unchanged so fret positions and active highlighting still reference the correct tuning string.
- **Detected-string highlighting:** removed a fallback that attempted to infer a string from the note in the visual renderer. It referenced the block-scoped string list before initialization (a temporal-dead-zone error), which could abort rendering. The web visual now uses the selected tuning-target index supplied by the pitch-matching logic, matching Android's behavior; notes that do not match a tuning string do not falsely highlight one.
- Web-only change; Android source and Android build configuration were not modified.


### Follow-up correction (2026-12-13)

- Guitar presets in the web catalog are explicitly stored low-to-high (E2 through E4). The guitar renderer now reverses that source order directly, guaranteeing E4 at the top and E2 at the bottom.
- Active-string highlighting resolves the detected pitch to a playable string independently of display order. The renderer prefers the nearest string at or below the detected pitch (up to two octaves of fret distance), so fretted notes highlight their source string instead of requiring a near-open-string match. The original catalog index is retained when mapping to the reversed display order.


## Web fretboard parity correction (2026-12-13)

- Restored the browser fretboard for guitar, bass guitar, mandolin, and banjo using the Android neck geometry: wooden headstock/neck, distinct nut, five fret wires, and pitch-ordered strings.
- Matched Android note behavior: only a measured open-string match highlights that string; the detected note is independently marked with a colored dot at each playable matching fret position (frets 0–5).
- Fixed the browser catalog's octave parser, which had an over-escaped digit expression and therefore failed to parse note names into MIDI pitches. This was preventing fretboard note placement.
- Added regression coverage for neck geometry, string ordering, open-string selection, and fretted-note positions. Web CI and public Pages deployment passed in build #143.
- Android source and build configuration were not changed.


## Web setting explanations (2026-12-13)

- Added a small superscript circled “i” beside every Settings and Tone Generator label.
- Each icon opens a native accessible dialog with a plain-language explanation of that specific control; dialogs close by the close control, tapping the backdrop, or the platform's Escape/back behavior.
- Added descriptions for instrument and tuning selection, reference pitch, in-tune tolerance, sensitivity, stripe density, strobe damping, temperament, microphone selection, and all tone-generator controls.
- Regression test verifies every settings/tone label has matching help content and that the dialog UI is wired.
- Web build #149 passed all tests and the public Pages deployment check. Android files remain untouched.


## Browser custom tuning editor (2026-12-13)

- Added per-instrument user-defined tunings to the browser edition. Users can create, name, save, edit, select, and delete tunings; entries persist in browser local storage and are never uploaded.
- The editor accepts 1–12 open-string notes, entered in the same order as the instrument's existing tuning list, with spaces or commas. Turkish Oud is constrained to its six courses to preserve its peg/course mapping. Note names support sharps/flats and are validated against the MIDI pitch range; invalid names, counts, and empty/overlong names are rejected.
- Custom tunings are merged into the existing tuning selector without replacing built-in presets. The selected tuning drives open-string target matching, the displayed note list, and string visuals.
- Guitar, bass, banjo, and mandolin retain the fretboard, nut, frets, open-string highlight, and detected-note fret markers with custom string counts. Cello, viola, and violin retain their instrument string displays. Turkish oud retains its peg layout and additionally shows the custom course notes.
- Wind-instrument fingering charts and note-reference visuals remain instrument-owned and unchanged; custom string tunings are not offered for instruments without strings.
- Added unit and browser-smoke tests for local persistence, editing/deletion, validation, selector integration, and preservation of the fretboard.
- **Web-only:** no Android source, resources, Gradle files, or Android workflows changed. Release remains gated on the web CI and public Pages build verification.


## Browser custom instrument profiles (2026-12-13)

- Added a browser-only Custom Instrument editor. Profiles can be named, saved, edited, selected, and deleted; data persists in local storage on the device.
- String instruments accept 1–12 open strings, each with its own note. A fretted option controls whether the visual shows a neck, nut, five fret wires, and detected-note fret markers. Custom tunings remain separately editable for each custom string profile.
- Wind instruments accept 0–24 finger holes and user-entered note/fingering pairs. Each line uses `NOTE: STATES`, with exactly one state per hole: O=open, C=covered, H=half-covered. The pitch target list is drawn from the entered note patterns; the visual displays the matching hole states.
- Custom wind visuals use the configured hole count and display the stored open/covered/half-covered pattern for the detected note. They do not claim to calculate acoustically correct fingerings from hole geometry; users define the note-to-fingering mapping themselves.
- Custom profiles use a broad generic pitch range. This is a configurable software range, not a calibrated physical model of the instrument.
- Added validation and regression coverage for 1/2/3/7/8/12-string instruments, variable wind-hole counts, pattern state/count validation, local persistence, editing/deletion, and browser visual integration.
- **Web-only:** no Android source, resources, Gradle files, or Android workflows changed.


## Turkish Oud pegbox orientation (2026-12-13)

- Rotated the browser Oud pegbox assembly by -90 degrees around its center, including the peg shafts, tuning buttons, and peg numbers.
- Kept the six course-note labels horizontal and outside the rotated group; active-course highlighting and the documented 11-peg mapping are unchanged.
- Added a browser regression test for the rotation and label orientation. Web-only; Android files remain untouched.


## Installable browser app / PWA (2026-12-13)

- Completed the Progressive Web App install metadata for the browser edition: stable app identity, standalone display mode, scope/start URL, theme/background colors, and 192px/512px app-icon declarations including a maskable icon.
- Replaced the temporary browser-only SVG icon with the exact Android launcher artwork (`app/src/main/res/drawable/ic_launcher_rings.png`), copied unchanged to `web/icon.png`; the web manifest, browser favicon, Apple touch icon, and offline cache all reference that PNG.
- Added a browser-native **INSTALL** action that appears when Chromium offers the `beforeinstallprompt` event and invokes the native install prompt; it hides after installation or dismissal.
- Advanced the service-worker cache to v19 and precached the manifest and launcher icon so the install shell is available offline after its first successful load.
- Added automated regression coverage for manifest metadata, icon declarations, cache assets, and install-prompt wiring.
- This change is isolated to `web/**` and this audit file. Android app source and Android build configuration are untouched.
- Installation requires a supported browser on the secure HTTPS GitHub Pages origin. On Android Chrome, use the page's **INSTALL** control when it appears, or Chrome's menu > **Install app** / **Add to Home screen**. The browser decides when to offer installation; the web app cannot force the prompt.


## Browser tuner accuracy, diagnostics, latency, and piano-range improvements (2026-12-25)

- Optimized browser YIN and FFT paths to reuse typed-array work buffers rather than allocate difference, CMND, FFT, and window buffers on each analysis frame.
- Added measured harmonic-partial diagnostics for all seven partials, including frequency, relative level, and visual level meters. Missing partials remain absent rather than synthesized.
- Reworked pitch history into a 12-second cents-deviation trace with zero reference, current cents/note readout, and CLEAR control.
- Expanded the piano visual to the complete A0–C8 88-key range.
- Added per-analysis DSP execution-time reporting; this is computation time, not microphone-to-display latency.
- Corrected PWA icon metadata to the actual 108×108 source PNG and advanced the service-worker cache to v21.
- Changes remain web-only. Synthetic tests cannot certify acoustic accuracy or physical microphone routing; those require target-device testing.
