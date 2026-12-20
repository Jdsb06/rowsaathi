# RowSaathi

**Your train leaves in six minutes, and you can't read the station board. Type your train number, point your phone at the board, and hear your platform.**

RowSaathi is an offline Android app. If it can't be sure, it says "scan again" instead of guessing.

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

## Results (all measured)

Raw result files are in `bench/results/`. The synthetic tests can be re-run from this repo. The real-photo replay needs the Wikimedia Commons photos, which are credited but not stored here, and the phone scans of the LED photo are recorded in [docs/DECISIONS.md](docs/DECISIONS.md) (ADR-020, ADR-021).

| Test | Correct | Wrong platforms | Must-refuse cases refused |
|---|---|---|---|
| Held-out synthetic boards, phone, runs v2–v4 (3 × 120 cases, each run once on a frozen build) | 173 / 180 | **0** | 180 / 180 |
| Same 360 cases, naive "nearest number" reader (A) | 175 / 180 | 143 | 42 / 180 |
| Held-out v6 after the Indian-layout rules (emulator, 120 cases) | 59 / 60 | **0** | 60 / 60 |
| Live camera, board on a laptop screen, Redmi Note 13 Pro+ (70 scans) | 47 / 55 | **0** | 15 / 15 |
| Same cases re-run on the merged build (LED reader + Hindi), emulator, 120 cases (test9; the same cases as test8) | 58 / 60 | **0** | 60 / 60 |
| Real Indian LED-board photos, Wikimedia Commons, 4 cropped photos, 26 trains × 3 frame sizes (78 scans), LED reader on. **Also used to tune the rules: not a held-out result** | 39 / 78 | **0** | 543 / 543 scans of numbers not on the board (answered: 0) |
| Same photos with the LED reader off | 5 / 78 | **0** | (not applicable: 73 scans refused, none wrong) |
| Phone (Redmi), one real LED photo full-screen on a laptop, train 14208, 25 scans in two sessions on 19 Dec. Same photo as used for tuning; not an accuracy figure | 5 / 25 (sideways 5 / 16, upright 0 / 9) | **0** | the train is on the board; the other 20 scans were refusals |

Speed on the Redmi Note 13 Pro+ (landscape build, 1280×720 analysis): tap to spoken answer p50 621 ms, p95 1045 ms; cold start median 876 ms; memory while scanning 182–195 MB with no growth. Details: [docs/EXPERIMENTS.md](docs/EXPERIMENTS.md), [docs/PERFORMANCE_REPORT.md](docs/PERFORMANCE_REPORT.md).

**Known limits, stated plainly:**
- Real LED boards: after ADR-021 the app answers some of them (39 of 78 scans on four real photos, none wrong) and refuses the rest. Those photos were also used to tune the rules, and the answer rate varies by board: New Delhi gave 3 of 18, Howrah none. No real station board has been tried yet ([docs/STATION_TEST_PLAN.md](docs/STATION_TEST_PLAN.md)).
- **Hold the phone sideways for a wide LED board.** Upright, the board gets at most 1080 px across the frame; sideways it gets up to 1920. On the phone, upright scans of a real LED photo answered 0 of 9 (all refused); sideways answered 5 of 16 and refused the rest. The UI stays portrait, and the app's framing hint says "hold the phone sideways".
- Portrait mode on the phone, clear boards on a laptop screen (19 Dec, before the LED reader): tap to result 0.64–2.4 s (9 of 10 under 1.4 s), 10 of 10 right, covered board 5 of 5 refused. The merged build adds a per-frame decision step (about 0.1–0.3 s on the phone); its clear-board latency has not been re-measured.
- Boards are read in English only (the boards print Latin `TRAIN` / `PF`). The app itself speaks and shows English or हिंदी (switch at the top of the screen). Hindi speech needs an offline Hindi voice installed on the phone; without one the app says so on screen and shows text only (seen on the emulator, which has none). On the Redmi the offline Hindi voice spoke the refusal cues, and on 20 Dec, with the signed release APK in airplane mode, the owner heard it speak the platform (6) in Hindi as well as in English (heard by ear, not recorded in the logs). Hindi wording is waiting for review: [docs/HINDI_FOR_APPROVAL.md](docs/HINDI_FOR_APPROVAL.md).

## Accessibility

- Huge high-contrast answer card (mint for an answer, amber for a refusal), readable at arm's length.
- Every spoken line also appears as on-screen text, for people who can't hear it.
- Distinct vibration patterns: found (two long), unclear (three short), not visible (one short).
- TalkBack announces the result card as soon as it appears; all controls are labelled.
- At 200% system font size the controls scroll and stay reachable, in English and Hindi (checked on the emulator on 20 Dec; not yet on the phone). Portrait, one-handed; the train number stays visible while typing.

## Implementation

| Stage | Where | Tests |
|---|---|---|
| CameraX preview + analysis (keep only latest frame, one OCR in flight, 2× zoom toggle) | `capture/CameraSession.kt` | phone |
| Bundled ML Kit Latin OCR with per-character boxes; merged LED cells split by exact patterns only | `ocr/MlKitReader.kt`, `core/TokenSplit.kt` | unit |
| Spatial matcher: header aliases, tilt-corrected rows, A/D flags, platform 1–25 | `core/PairMatcher.kt` | unit + property + real-OCR replay |
| Three-frame consensus, display-change detection | `core/Consensus.kt` | unit |
| Isolated strip reread (ID-derived band, deskew, upscale) | `core/StripCheck.kt` | unit |
| LED boards: find the row from the typed number, reread digits with our own 72k-weight model trained only on generated LED strips (ADR-021) | `core/LedBoard.kt`, `core/LedNet.kt`, `assets/lednet.bin`; training in `ml/` | unit + real-photo replay + emulator bench |
| Scan state machine, 4 s deadline; frames decided on one worker thread | `core/ScanController.kt`, `ui/MainActivity.kt` | unit |
| English / हिंदी screens and spoken lines; digits spoken one by one | `i18n/Lines.kt`, `res/values-hi/` | unit (parity, no platform before a verified read) |
| Offline TTS, haptic patterns, TalkBack, result card | `ui/` | phone |

75 JVM unit tests (`./gradlew testDebugUnitTest`; one of them, the real-photo LED replay, is skipped unless you supply the photos), instrumented benches in `app/src/androidTest` (synthetic replay, envelope sweep, real photos). CI runs unit tests and a debug build on every push. The real-photo LED replay (`bench/led_replay.sh`) needs photos that are not in the repo. Every design decision and the evidence for it is in [docs/DECISIONS.md](docs/DECISIONS.md) (ADR-001 to ADR-021).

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
