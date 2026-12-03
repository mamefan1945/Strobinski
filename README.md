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
