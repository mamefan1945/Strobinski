# Real-instrument pitch reference corpus

This corpus is used by the GitHub Actions JVM test to exercise the production Kotlin `YinPitchDetector` with real duduk, kaval, and oud performances. The test uses the production analysis geometry: 48 kHz mono input, four-sample box averaging to 12 kHz, 2,048-sample windows, and 1,024-sample hops.

## Sample layout

Place WAV files in these directories:

```
tools/pitch-reference/samples/
  duduk/
  kaval/
  oud/
```

The current checked-in starter set contains two duduk recordings, one Macedonian kaval recording, and one Turkish oud recording. A second Balkan kaval recording is listed below but is not required for the test; adding it expands coverage.

| Instrument | Recording | Creator | License | Source |
|---|---|---|---|---|
| Duduk | Duduk.wav (C duduk performance) | juskiddink | CC BY 4.0 | https://freesound.org/people/juskiddink/sounds/180004/ |
| Duduk | Duduk 3.wav (Bb duduk performance) | juskiddink | CC BY 4.0 | https://freesound.org/people/juskiddink/sounds/184267/ |
| Kaval | Kaval Play 01.wav (Macedonian kaval) | cms4f | CC0 | https://freesound.org/people/cms4f/sounds/159141/ |
| Kaval | Balkan Kaval solo.wav | EKVelika | CC0 | https://freesound.org/people/EKVelika/sounds/325111/ |
| Oud | oud.wav (Turkish oud performance) | xserra | CC BY 4.0 | https://freesound.org/people/xserra/sounds/115399/ |

Freesound requires an account to download original files. Use original WAV files rather than compressed preview streams. Preserve creator and source attribution for CC BY 4.0 recordings when redistributing them. The kaval recordings are marked CC0 on their source pages. Check each source page before redistribution because licensing is controlled by the uploader.

## GitHub Actions

The Android CI workflow sets `STROBINSKI_PITCH_CORPUS` to this directory before running `gradle testDebugUnitTest`. The corpus test therefore runs automatically on pushes to `main`, pull requests targeting `main`, and manual workflow dispatches. The WAVs are test data only; they are not packaged into the Android app or APK.

To run only this test locally from the repository root:

```bash
STROBINSKI_PITCH_CORPUS="$PWD/tools/pitch-reference/samples" \
  ./gradlew :app:testDebugUnitTest --tests '*RecordedPitchCorpusTest'
```

On Windows PowerShell:

```powershell
$env:STROBINSKI_PITCH_CORPUS = "$PWD/tools/pitch-reference/samples"
.\gradlew :app:testDebugUnitTest --tests '*RecordedPitchCorpusTest'
```

The test prints per-recording active-window and detection coverage, then lists each automatically segmented note-like event with its start/end time, duration class (short under 250 ms, medium under 800 ms, or sustained), median detected frequency, and 95th-percentile pitch spread around that event's median. It retains short events rather than filtering them out. Events are split at silence/detection gaps or pitch jumps greater than 75 cents; the boundary is a practical segmentation heuristic, not annotated note ground truth. The JVM test includes a small 16-bit PCM WAV reader because Java Sound is not available on Android's unit-test compile classpath. It requires usable estimates and at least one event from each file, plus at least one file under each instrument directory.

## Interpretation and limitations

These are real musical performances, not isolated calibrated reference tones. They contain changing notes, vibrato, attacks, decays, breath noise, and room sound. The event segmentation is inferred from the detector output: a gap or a pitch change over 75 cents starts a new event. Vibrato wider than that threshold can split one performed note, while close adjacent notes can be merged. Durations are therefore approximate and include the analysis-window/hop timing. The per-event spread measures pitch-track variation, not error against the musician's intended note. This corpus is a real-world detector robustness/segmentation test, not a cents-accuracy certification. For a true cents-error and note-boundary benchmark, add separately annotated excerpts with independently measured fundamental frequency and exact time ranges.

For a true cents-error benchmark, add separately annotated excerpts with independently measured fundamental frequency and exact time ranges. Do not infer ground truth from a duduk's key designation or a melodic recording's filename.
