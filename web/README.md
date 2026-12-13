# Strobinski Web

A separate browser tuner that lives alongside the Android app. It does not alter or replace the Android application.

## Run locally

Serve this directory over localhost (microphone access requires a secure context):

```bash
cd web
python3 -m http.server 8000
```

Open http://localhost:8000. On a phone, use the deployed HTTPS GitHub Pages URL.

## Current scope

- Browser microphone capture through Web Audio.
- Local YIN fundamental-frequency estimation (40–1000 Hz).
- Chromatic note name, frequency, cents deviation, and adjustable A4 reference.
- Three concentric strobe bands and adjustable in-tune tolerance.
- Installable/offline-capable PWA shell.

Audio remains in the browser; no recording or telemetry is sent to a server.

## Accuracy and limitations

This is an initial independent JavaScript implementation, not yet a shared Kotlin DSP core. Browser audio hardware, sample rates, operating-system processing, and scheduling differ from Android. The web tuner currently uses equal temperament and does not yet share the Android instrument catalog, temperaments, harmonic mode, or instrument visuals. Validate it against the same reference corpus before treating its readings as equivalent to Android.

The web build workflow checks JavaScript syntax and required app files. GitHub Pages deployment is enabled by the separate workflow; the repository's Pages source must be set to GitHub Actions in repository settings if it is not already.

## Publish with GitHub Pages

1. In repository Settings → Pages, choose **GitHub Actions** as the build and deployment source.
2. In Settings → Secrets and variables → Actions → Variables, create `STROBINSKI_PAGES_ENABLED` with value `true`.
3. Push a change under `web/` or run the **Web Tuner CI and Deploy** workflow manually. The deploy job is gated by that variable so normal web validation can still run while Pages is disabled.

If validation succeeds but deployment is skipped, verify that the variable is under **Variables** (not Secrets), its name is exactly `STROBINSKI_PAGES_ENABLED`, and its value is lowercase `true`. Then rerun the workflow.
