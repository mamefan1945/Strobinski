# Strobinski

A precision-first stroboscopic tuner for Android.

Strobinski is being built around a dedicated real-time audio pipeline and a true cents-driven strobe display. The initial implementation uses native Kotlin, Android AudioRecord, and a YIN-family fundamental estimator. It is designed to work offline.

## Engineering principles

- Fundamental-frequency estimation rather than selecting the loudest FFT peak.
- Confidence-gated tracking to avoid octave errors and unstable readings.
- Overlapped analysis windows for responsive updates.
- Strobe motion proportional to measured cents deviation.
- Reference pitch calibration and chromatic note naming.
- Automated DSP unit tests and Android CI builds.

## Build

The GitHub Actions workflow builds and tests the debug APK on pushes to main and pull requests.

## Status

Early development. Accuracy targets are validation goals, not certified measurements. Results depend on the phone microphone, acoustic environment, instrument, and signal level.

## Persistent debug signing (install updates over the previous build)

The debug APK is signed with one persistent Android debug keystore so every main-branch build can update the previously installed Strobinski app without uninstalling it.

For GitHub Actions, add this repository Actions secret:

- Name: `ANDROID_DEBUG_KEYSTORE_BASE64`
- Value: the complete single-line Base64 contents of `Strobinski-debug-keystore-base64.txt`

The generated keystore is also supplied as `Strobinski-debug.keystore`. Keep it backed up securely. Do not regenerate it after distributing APKs: a different signing key cannot update an existing installation.

Keystore details:
- Alias: `androiddebugkey`
- Store/key password: `android` (standard Android debug-key credentials)
- SHA-1: `AF:89:71:21:56:B1:C3:42:C8:42:BA:C7:00:67:A8:AC:7A:5F:3F:79`

After adding the secret, rerun the Android CI workflow. Push and manual workflow builds require the secret; pull-request builds can still run with a temporary debug key because GitHub does not expose repository secrets to forked PRs.

Build verification: the Android CI workflow runs unit tests before assembling the debug APK.
CI verification includes the independent partial-frequency analyzer tests.

## Web tuner

A separate browser-based tuner now lives in [`web/`](web/). It uses the browser microphone and a local JavaScript YIN detector, with a strobe display, note/frequency/cents readout, adjustable A4 reference, and an offline-capable PWA shell. The web client is independent of the Android app; its DSP and instrument/temperament data are not yet shared with Android. See [`web/README.md`](web/README.md). GitHub Actions validates the web assets and deploys the site to GitHub Pages on pushes to `main` that change `web/` or its workflow. To publish, enable GitHub Pages in repository Settings → Pages with source **GitHub Actions**, then add the repository Actions variable `STROBINSKI_PAGES_ENABLED=true`. The web validation job runs regardless; the deploy job stays skipped until that variable is set.
