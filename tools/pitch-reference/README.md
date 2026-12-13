# Real-instrument pitch reference corpus

This is an **optional local test corpus**, kept outside the Android app and APK. It exercises the production Kotlin `YinPitchDetector` with the production analysis geometry: 48 kHz mono input, four-sample box averaging to 12 kHz, 2,048-sample windows, and 1,024-sample hops.

## Add recordings

Create these directories and place the original WAV files in them:

```
tools/pitch-reference/samples/
  duduk/
  kaval/
  oud/
```

Suggested small starter set (the source pages contain the original WAV downloads):

| Instrument | Recording | Creator | License | Source |
|---|---|---|---|---|
| Duduk | Duduk.wav (C duduk performance) | juskiddink | CC BY 4.0 | https://freesound.org/people/juskiddink/sounds/180004/ |
| Duduk | Duduk 3.wav (Bb duduk performance) | juskiddink | CC BY 4.0 | https://freesound.org/people/juskiddink/sounds/184267/ |
| Kaval | Kaval Play 01.wav (Macedonian kaval) | cms4f | CC0 | https://freesound.org/people/cms4f/sounds/159141/ |
| Kaval | Balkan Kaval solo.wav | EKVelika | CC0 | https://freesound.org/people/EKVelika/sounds/325111/ |
| Oud | oud.wav (Turkish oud performance) | xserra | CC BY 4.0 | https://freesound.org/people/xserra/sounds/115399/ |

Freesound requires an account to download original files. Download the WAV originals, not the compressed preview streams. Preserve the filenames above or rename them freely; the test discovers WAV files recursively. The duduk and oud recordings are attribution-licensed: retain the creator and source information above if redistributing copies. The two kaval recordings are marked CC0 on their source pages. Check each source page again before redistribution because licensing is controlled by the uploader.

**Do not commit the recordings to this repository.** They are large, externally hosted files; keeping them local avoids APK bloat, repository growth, and unclear redistribution of attribution-licensed audio.

## Run

From the repository root:

```bash
STROBINSKI_PITCH_CORPUS="$PWD/tools/pitch-reference/samples" \
  ./gradlew :app:testDebugUnitTest --tests '*RecordedPitchCorpusTest'
```

On Windows PowerShell:

```powershell
$env:STROBINSKI_PITCH_CORPUS = "$PWD/tools/pitch-reference/samples"
.gradlew :app:testDebugUnitTest --tests '*RecordedPitchCorpusTest'
```

The test prints per-recording active-window coverage, detected-window coverage, median detected frequency, and the 95th-percentile spread around that recording's median. It requires usable estimates from each file and at least one file under each instrument directory.

## What these results do and do not mean

These are real musical performances, not isolated calibrated reference tones. The recordings contain changing notes, vibrato, attacks, decays, breath noise, and room sound. Their file names and instrument tunings do **not** provide trustworthy per-window fundamental-frequency ground truth. Therefore this corpus is a real-world detector robustness/smoke test, not a cents-accuracy certification. The reported spread is pitch-track variation within a recording, not error against the musician's intended note.

For a true cents-error benchmark, add separately annotated excerpts with independently measured fundamental frequency and exact time ranges. Do not infer ground truth from a duduk's key designation or a melodic recording's filename.

The test is optional and is skipped when `STROBINSKI_PITCH_CORPUS` is unset, so normal CI and Android builds remain self-contained. It uses Java Sound only in the local JVM unit-test environment; no runtime app dependency is added.
