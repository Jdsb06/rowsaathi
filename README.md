# RowSaathi

**An offline Android app that tells you which platform the station board shows for your train, and says "I'm not sure" instead of guessing.**

iQOO Builders Cup 2026 (India) · Open Innovation · Round 2 prototype · Team `jdsb`

## The problem

On an Indian departure board, the train number is at the left edge and the platform at the right. With low vision, poor light, a crowd or a language barrier, it is easy to land on the neighbouring row: `12672 … 4` instead of `12627 … 6`. A wrong platform is worse than no answer, because the traveller walks off confidently in the wrong direction.

## What RowSaathi does

1. Type your five-digit train number. The app reads it back digit by digit.
2. Point the phone at the board and tap **Scan board**.
3. On-device ML Kit OCR reads every word and where it sits.
4. **Geometry, not "nearest number":** the train number must be in the TRAIN column, and exactly one platform must be on the same row (tilt-corrected) in the PF column.
5. **Three frames must agree** on the same pair, from the same place on the board.
6. **Isolated reread:** the row is cut out using only the train-number positions (the platform never steers the crop), enlarged, and read again without its neighbours.
7. Only if everything agrees does it answer: a full-screen high-contrast card shows the platform, the app speaks "Board shows train 1 2 6 2 7, platform 6", and the phone gives two long vibrations. Otherwise it says why it can't answer ("Platform unclear. Scan again.") with a different vibration, and announces no number.

It reads what the board shows now. It doesn't predict platforms, doesn't use any railway feed, and doesn't replace staff.

## Results (all measured, all reproducible from this repo)

| Test | Correct | Wrong platforms | Must-refuse cases refused |
|---|---|---|---|
| Held-out synthetic boards, phone, runs v2–v4 (3 × 120 cases, each run once on a frozen build) | 173 / 180 | **0** | 180 / 180 |
| Same 360 cases, naive "nearest number" reader (A) | 175 / 180 | 143 | 42 / 180 |
| Held-out v6 after the Indian-layout rules (emulator, 120 cases) | 59 / 60 | **0** | 60 / 60 |
| Live camera, board on a laptop screen, Redmi Note 13 Pro+ (70 scans) | 47 / 55 | **0** | 15 / 15 |
| Real Indian board photos, Wikimedia Commons (27 cases) | 0 / 26 (refuses) | **0** | 1 / 1 |

Speed on the Redmi Note 13 Pro+ (landscape build, 1280×720 analysis): tap to spoken answer p50 621 ms, p95 1045 ms; cold start median 876 ms; memory while scanning 182–195 MB with no growth. Details: [docs/EXPERIMENTS.md](docs/EXPERIMENTS.md), [docs/PERFORMANCE_REPORT.md](docs/PERFORMANCE_REPORT.md).

**Known limits, stated plainly:**
- Real LED boards: the app now understands their layouts (merged cells like `22:45A2`, `TRAIN NO.`/`TRAIN NAME`, `PF No.`, A/D flags), but it still refuses on the photos tested, because LED digits get misread and rows are packed too tightly for the isolated reread. It never gave a wrong platform on them. A station field test is planned ([docs/STATION_TEST_PLAN.md](docs/STATION_TEST_PLAN.md)).
- Portrait mode (Dec 19) uses 1920×1080 analysis; its latency on the phone is still to be measured.
- Boards are read in English only (the boards print Latin `TRAIN` / `PF`). The app itself speaks and shows English or हिंदी (switch at the top of the screen). Hindi speech needs an offline Hindi voice installed on the phone; without one the app says so on screen and shows text only. Hindi wording is waiting for review: [docs/HINDI_FOR_APPROVAL.md](docs/HINDI_FOR_APPROVAL.md).

## Accessibility

- Huge high-contrast answer card (mint for an answer, amber for a refusal), readable at arm's length.
- Every spoken line also appears as on-screen text, for people who can't hear it.
- Distinct vibration patterns: found (two long), unclear (three short), not visible (one short).
- TalkBack announces the result card as soon as it appears; all controls are labelled.
- Works at 200% system font size; portrait, one-handed; the train number stays visible while typing.

## Implementation

| Stage | Where | Tests |
|---|---|---|
| CameraX preview + analysis (keep only latest frame, one OCR in flight, 2× zoom toggle) | `capture/CameraSession.kt` | phone |
| Bundled ML Kit Latin OCR with per-character boxes; merged LED cells split by exact patterns only | `ocr/MlKitReader.kt`, `core/TokenSplit.kt` | unit |
| Spatial matcher: header aliases, tilt-corrected rows, A/D flags, platform 1–25 | `core/PairMatcher.kt` | unit + property + real-OCR replay |
| Three-frame consensus, display-change detection | `core/Consensus.kt` | unit |
| Isolated strip reread (ID-derived band, deskew, upscale) | `core/StripCheck.kt` | unit |
| Scan state machine, 4 s deadline | `core/ScanController.kt` | unit |
| Offline TTS, haptic patterns, TalkBack, result card | `ui/` | phone |

52 JVM unit tests (`./gradlew testDebugUnitTest`), instrumented benches in `app/src/androidTest` (synthetic replay, envelope sweep, real photos). CI runs unit tests and a debug build on every push. Every design decision and the evidence for it is in [docs/DECISIONS.md](docs/DECISIONS.md) (ADR-001 to ADR-017).

## Build

Requirements: JDK 17+ (tested with JDK 25), Android SDK platform 36 + build-tools 36.0.0. Gradle 9.6.0 comes from the wrapper.

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Min Android 8.0 (API 26). If your network has broken IPv6 routes, prefix Gradle with `GRADLE_OPTS=-Djava.net.preferIPv4Stack=true`.

## Privacy

Camera and vibration are the only permissions. The app has no network permission at all (ADR-011), so it can't upload anything. Frames stay in memory for the current scan only. See [docs/PRIVACY.md](docs/PRIVACY.md).

## Stack

Kotlin · single Activity, Android Views · CameraX 1.7.0 · ML Kit Text Recognition v2 (bundled Latin) 16.0.1 · Android TextToSpeech · Vibrator waveforms. No backend, no account. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## License

All rights reserved for now (see [LICENSE](LICENSE)). Third-party components and the test photos keep their own licences, listed in [docs/ATTRIBUTION.md](docs/ATTRIBUTION.md).
