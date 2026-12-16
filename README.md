# RowSaathi

**Offline Android reader that tells a low-vision passenger which platform a station board shows beside their train, and refuses when the evidence is not good enough.**

iQOO Builders Cup 2026 (India) · Open Innovation · Round 2 prototype · Team `jdsb`

> Status: **work in progress (Round 2 build week, Dec 16–20 2026).** This README only states what is implemented and tested; see [docs/DEVELOPMENT_LOG.md](docs/DEVELOPMENT_LOG.md) for the dated record.

## The problem

On a departures board, the train number is at the left edge and the platform at the right. Someone who needs strong magnification can zoom on `12627` or on the platform column, but not both at once, and panning across can land on the neighbouring row (`12672`, platform 4) instead of the right one (platform 6).

RowSaathi reads one requested row and binds both ends of it, using the phone camera and on-device text recognition only.

## What it does (target design)

1. Enter a five-digit train number (read back digit by digit).
2. Aim at the whole board; the app gives framing cues.
3. Bundled ML Kit OCR reads words and their boxes, fully on device.
4. **Spatial match:** the train ID must sit in the TRAIN column, and exactly one platform token must sit on the same row in the PF column.
5. **Temporal check:** three separate frames must agree on the same pair.
6. **Isolated reread:** a strip is cut using *only the train-number boxes* (the candidate platform never influences the crop) and read again without neighbouring rows.
7. Only if everything agrees: vibrate, show the enlarged source strip, speak “Board shows train 1 2 6 2 7, platform 6”. Otherwise: “Platform unclear. Scan again.”

It describes what the board shows at scan time. It does not predict platforms, does not use any railway feed, and does not replace staff.

## Implementation status

| Stage | Status |
|---|---|
| CameraX preview + analysis (KEEP_ONLY_LATEST, 1 in-flight OCR) | implemented, build-verified |
| Bundled ML Kit Latin OCR, word boxes overlay, latency readout | implemented, build-verified |
| Spatial matcher (strict geometry, no nearest-number fallback) | implemented, 17 unit + property tests |
| Three-frame consensus, display-change detection | implemented, unit-tested |
| Isolated strip reread (ID-derived, deskewed, upscaled) | implemented, unit-tested |
| Scan state machine (4 s deadline, stale callbacks dropped) | implemented, unit-tested |
| Speech (offline voice only) + haptics + refusal states | implemented, build-verified; device check pending |
| Replay experiment (A/B/C/D) | dev set done; frozen test set pending — see [docs/EXPERIMENTS.md](docs/EXPERIMENTS.md) |

## Build

Requirements: JDK 17+ (tested with JDK 25), Android SDK platform 36 + build-tools 36.0.0. Gradle 9.6.0 comes from the wrapper (checksum pinned).

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If your network has broken IPv6 routes, prefix Gradle with `GRADLE_OPTS=-Djava.net.preferIPv4Stack=true`.

## Stack

Kotlin · single Activity, Android Views · CameraX 1.7.0 · ML Kit Text Recognition v2 bundled Latin 16.0.1 · Android TextToSpeech · haptics. No backend, no account, no network needed for recognition. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/DECISIONS.md](docs/DECISIONS.md).

## Privacy

Camera frames are processed in memory on the device and never stored or uploaded by the app. Note that the ML Kit SDK may send its own usage/diagnostic metrics to Google; see [docs/PRIVACY.md](docs/PRIVACY.md).

## License

All rights reserved for now (see [LICENSE](LICENSE)); the open-source licence decision is deferred until after the competition. Third-party components keep their own licences, listed in [docs/ATTRIBUTION.md](docs/ATTRIBUTION.md).
