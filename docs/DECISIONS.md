# Architecture decisions

Dated, short ADRs. Newest last. Each records what we chose, why, and what would make us revisit it.

## ADR-001 · Single-module native Kotlin app with Android Views (2026-12-16)
- **Choice:** one `:app` Gradle module, one Activity, XML Views + `PreviewView`. Pure-Kotlin decision logic in `org.rowsaathi.core` with no Android types, so it is JVM-unit-testable and replayable.
- **Why:** four build days, one developer. Compose and multi-module add build time and surface without changing what the judges can verify. The risky part is the matcher, not the UI.
- **Revisit if:** the UI work becomes the bottleneck.

## ADR-002 · Toolchain pins (2026-12-16)
- AGP **9.5.3** (latest stable on Google Maven on 2026-12-16; its documented minimum Gradle is 9.6.0) with built-in Kotlin support, Gradle **9.6.0** (wrapper SHA-256 pinned), JDK 25 host, Java/Kotlin target 17.
- compileSdk/targetSdk **36**, minSdk **26** (ML Kit needs ≥21/23; 26 gives adaptive icons and keeps the test matrix small).
- CameraX **1.7.0**, ML Kit `com.google.mlkit:text-recognition` **16.0.1** (bundled model). AndroidX libraries pinned one minor behind latest to avoid compileSdk 37 requirements.
- **Revisit if:** a dependency forces compileSdk 37, or the finale phone needs a different minSdk.

## ADR-003 · Bundled ML Kit Latin recogniser, not the Play-Services variant (2026-12-16)
- **Choice:** `com.google.mlkit:text-recognition` (model inside the APK, ~+4–5 MB per ABI) instead of `play-services-mlkit-text-recognition` (downloaded model).
- **Why:** the app must work on first launch in airplane mode. The downloaded variant can fail until Play Services fetches the model.
- **Caveat:** ML Kit is a proprietary Google SDK under the ML Kit terms; it may send usage metrics. "Offline inference" ≠ "zero network traffic" (see PRIVACY.md).

## ADR-004 · Landscape-locked scanning screen, 16:9 streams, FIT_CENTER preview (2026-12-16)
- **Choice:** the Activity is landscape; Preview and ImageAnalysis use the same 16:9 resolution selector (~1280×720) and the preview is FIT_CENTER.
- **Why:** boards are wide; landscape puts more pixels across the row. With matching aspect ratios and no cropping, analysis-image coordinates map to the screen with one scale + offset, which keeps the overlay honest (what we draw is exactly what OCR saw).
- **Revisit if:** user testing shows portrait is needed (then map through CameraX `CoordinateTransform`).

## ADR-005 · Gated analysis: one OCR call in flight, ≥200 ms between accepted frames (2026-12-16)
- **Choice:** `STRATEGY_KEEP_ONLY_LATEST`; frames arriving while OCR is busy or <200 ms after the last accepted frame are closed immediately without converting to bitmaps. Upright bitmaps are only produced when the strip reread needs them.
- **Why:** bounded CPU and memory, and the three frames used for consensus are genuinely separate in time.

## ADR-006 · Project location and repository (2026-12-16)
- The brief named `…/Hackathons/iqoo/`; that folder does not exist. Research files live in `…/Hackathons/iqoo_hackathon/` (proposal PDF, decision record, prompts, final review). The repo is a dedicated subfolder `iqoo_hackathon/RowSaathi`; the research folder itself is **not** versioned and none of the private prompts/reviews are committed.
- GitHub: private `Jdsb06/rowsaathi`. Licence: all rights reserved until the team decides (see LICENSE).

## ADR-007 · Strip reread is deskewed, upscaled and padded (2026-12-17)
- **Finding (dev run r1, emulator):** an axis-aligned strip at native resolution caused false refusals: tilted boards made the platform end leave the band (`strip_unsafe`), and isolated single digits in small strips were missed by OCR; strips under 32 px high crashed ML Kit (minimum input size).
- **Choice:** the band is still centred on the train ID and sized only from train-ID evidence, but it is rotated by the **header** baseline angle (not the platform position), upscaled so digits are ≈40 px tall (×1–3), and padded with board background sampled from the inter-row gap. The crop is clipped to the band so no neighbouring row can leak in.
- **Invariant kept:** the candidate platform box is only checked for containment; it never moves, rotates or resizes the strip (unit-tested).

## ADR-008 · Frames where the target is not seen skip consensus instead of clearing it (2026-12-17)
- **Finding (dev r1):** with LED-style blank refresh frames, a strict "any miss clears the streak" rule never reached three votes (flicker case refused).
- **Choice:** frames rejected as `NO_TEXT` or `TARGET_NOT_FOUND` neither vote nor clear; the 1.6 s window still bounds the streak. Frames that *see* the target but fail a check (PF missing/ambiguous, clipped, skewed…) still clear it, and a different platform for the same train anywhere in the scan still ends it as "display changed".
- **Risk accepted:** a briefly occluded target row can bridge a streak; votes are never fused across frames, so every vote is still a complete pair from one frame.

## ADR-009 · Experimental protocol freeze (2026-12-17)
- Configuration tuned only on the **dev** seeds (base 1000, 35 cases). The **test** set (base 5000, 120 cases: 60 answerable, 60 must-refuse) is generated from different seeds and run once on the frozen commit recorded in `bench/results/FROZEN_CONFIG_COMMIT`. Any later change to the core requires a new seed base and is reported as a new run.

## ADR-010 · Bench generator v2 (2026-12-17)
- Audit of test v1 found that injected duplicate rows could fall below the board edge, so cases were labelled "must refuse" while the visible board showed the target once. v2 inserts the duplicate at a random position among the existing rows and caps the row count so every row is fully on the board. v1 results are kept unedited. v2 used a new seed base (9000). The decision code did not change between v1 and v2.

## ADR-011 · No network permission in the APK; release signing outside the repo (2026-12-17)
- ML Kit's manifest merges `INTERNET` and `ACCESS_NETWORK_STATE` for optional usage logging. RowSaathi needs neither, so the app manifest removes both with `tools:node="remove"`. The release APK's only permissions are CAMERA and VIBRATE (checked with `aapt2 dump permissions`). The app is therefore offline by construction, not just by policy. An emulator smoke run with the permissions removed (launch, scan, timeout path) showed no crash.
- The release keystore and its passwords are in `~/.rowsaathi/` (mode 600), outside the repository. Gradle reads them from `keystore.properties` there, or from the path in `$ROWSAATHI_SIGNING`. Without that file, `assembleRelease` produces an unsigned APK.
- The release APK ships arm64-v8a and armeabi-v7a only: 28.3 MB, down from 54 MB for the debug universal build.

## ADR-012 · Tilt handled along the header line; limit widened to about 6° (2026-12-17)
- **Finding (envelope sweep, `SweepBench`, phone):** every board tilted 3° or more was refused as SKEWED (limit 0.05 ≈ 2.9°), which is a small hand tilt. Widening the limit alone exposed a real bug: the matcher treated as "body" only tokens below the *lowest* header box. On a tilted board, the first row's train ID at the raised end sits above that line, so the first row vanished (TARGET_NOT_FOUND, caught by a new unit test).
- **Choice:** a token is body if its centre lies more than 0.9 header-heights below the header line, evaluated at the token's own x using the header slope. The slope limit is now 0.105 (≈6°).
- **Evidence:** the sweep went from 0–2.5° correct and 3°+ refused, to 0–5° correct (10/10 each) and 7° refused, with no wrong answers at any setting. The held-out v4 run (new seed base 17000) gave identical results with the old config and the new one (paired): neither changed any outcome on the standard case mix, and both gave 0 wrong answers.
- **Not changed:** text-size floor. Boards whose digits are about 11 px or less in the 1280×720 frame often fail at header detection (HEADERS_MISSING) and are refused, never answered wrongly.

## ADR-013 · 2× digital zoom toggle (2026-12-17)
- **Why:** the envelope sweep shows refusals when digits are below about 12 px in the 1280×720 frame. That is likely for a board several metres away. CameraX zoom crops the sensor for preview and analysis together, so OCR sees larger digits.
- **Choice:** one large toggle, 1× or 2× (clamped to the camera's range). Changing zoom mid-scan restarts the scan, so frames from two zoom levels never mix. Rebinding the camera resets to 1×. Checked on the emulator: no crash, preview zooms. The live effect on a real board is still to be measured.

## ADR-014 · Strip band height 1.0× the ID height (was 0.8×); screen kept awake while in front (2026-12-17)
- **Finding (first live scans, board shown on a laptop screen and viewed at an angle):** the isolated reread refused good boards about half the time (STRIP_UNSAFE). Diagnostics showed the platform digit sat 3–4 px above the band at the far end of the row, because of perspective. In the first live batch, 21 of 41 logged scans on answerable boards ended this way.
- **Choice:** half-height = min(1.0 × ID height, 0.45 × row gap), up from 0.8 × ID height. The band is still derived only from the train ID and the header slope. The neighbour-intrusion check and the row-gap cap are unchanged.
- **Also:** `FLAG_KEEP_SCREEN_ON` while the activity is resumed, because the phone locking mid-test broke a scan batch. It's released in onPause.
- **Evidence:** live batch 2 (70 scans) gave 0 STRIP_UNSAFE and 0 wrong answers. The new held-out synthetic run v5 (seed 21000) still gave 0 wrong for C and D.

## ADR-015 · Real Indian board layouts (2026-12-17)
- **Finding (Wikimedia Commons photos of real boards at Lucknow, Delhi Jn, New Delhi and Howrah; 27 labelled train/platform pairs; emulator, same bundled ML Kit model as the phone):** before this change every case was refused, mostly HEADERS_MISSING / HEADERS_DUPLICATED, with 0 wrong. Causes found in the recognised text:
  1. LED boards draw adjacent cells so tightly that ML Kit returns them as one word: `22:45A2` (time, arrival/departure flag, platform), `ADPFNo` (two headers), `D06`.
  2. Headers read `Train No. | Train Name | Exp.Time | A/D | PF No.`: two TRAIN headers, a TIME header with a prefix, and "PF No.".
  3. Rows nearly touch: the gap between row centres is about 1.1× the recognised box height (our limit was 1.4×).
  4. Platform numbers are centred under "PF No.", not left-aligned, and an A/D flag column sits just left of them.
- **Choices:**
  - `TokenSplit` splits a word only when it exactly matches a known merged-cell pattern and ML Kit gave a box for every character; each part keeps its own character boxes. Anything else is left whole, so an unknown format is refused, not guessed.
  - Headers: `TRAIN` followed by `NO`/`NUMBER` is the train-number header and `TRAIN NAME` bounds that column; `…TIME` words up to 8 letters are time headers; `PFNO`/`PLATFORMNO` are platform headers.
  - A lone `A`/`D` is never a platform. When an A/D header sits between TIME and PF, the PF column's left tolerance is narrowed so the flags stay outside it. A cell may start anywhere under the PF header's width.
  - `06` is platform 6. Platform numbers above 25 are refused: no Indian station has more than 23 platforms, and LED fonts make OCR read `06` as `86`.
  - Row gap limit 1.0× box height (was 1.4×): rows are refused only when their boxes overlap. Row assignment tolerance is unchanged (≤ 0.32 × gap).
  - Strip band may reach the neighbour's box edge, not past it (the neighbour-intrusion check is unchanged), and the far PF glyph may poke out of the band by up to 0.2 × its height. The strip still comes only from train IDs and the header slope; it is a veto and cannot change an answer.
- **Evidence:**
  - Unit tests: 11 new, 51 in total, all passing (merged cells, Lucknow-style board, leading zero, implausible platform, flags, duplicate headers without "No.").
  - `RealOcrReplay`: the 27 recorded real frames, each checked against every labelled train on its board (221 pairs), give 36 correct, **0 wrong**, 185 refused (was 0 correct, 0 wrong).
  - `RealPhotoBench` full pipeline on the same photos: single first frame 3/27 correct, 0 wrong; full pipeline (3-frame agreement + strip reread) 0 correct, **0 wrong**, 27 refused. The remaining blockers are LED digit misreads (`04340` read as `S4348`), touching rows that defeat the isolated reread, and the New Delhi/Howrah boards' headers not being read at all.
  - Held-out synthetic regression v6 (new seed base 25000, 120 cases, emulator, frozen commit in `bench/results/FROZEN_CONFIG_COMMIT_v6`): full pipeline D 59/60 correct, **0 wrong**, 60/60 must-refuse cases refused (v5 on the phone: 57/60, 0 wrong, 60/60). The rules did not loosen safety on the synthetic set.
- **Honest status:** RowSaathi now understands real Indian board layouts and stays safe on them, but on these photos it does not yet give answers through the full pipeline. A live field test is planned (docs/STATION_TEST_PLAN.md).

## ADR-016 · Portrait orientation (2026-12-19)
- **Why:** people hold a phone upright, and one-handed use matters for the people RowSaathi is for. The landscape lock was there to give the camera a wide view of a wide board.
- **Choice:** portrait lock. The camera preview takes the top half of the screen and the controls sit below it. The analysis resolution goes up from 1280×720 to 1920×1080, so the upright frame is 1080 px wide, and a board filling the width keeps about the digit size it had before.
- **To measure:** tap-to-result latency at 1080p on the Redmi (OCR has 2.25× the pixels). All synthetic benches still use 1280×720 frames, so their results are unaffected.
- **Also:** the metrics log now lists the matcher's reject counts for each scan, so live refusals can be diagnosed.

## ADR-017 · A frame with an unread platform cell neither votes nor clears (2026-12-19)
- **Finding (Redmi, portrait build, board on a laptop screen at night):** clear and reordered boards often ended "Platform unclear". Per-scan reject counts showed only PF_MISSING, for example 8 matched frames of 18 but never 3 in a row. OCR intermittently drops the lone platform digit (likely glare on the screen); each such frame reset the streak. The same board images through the photo bench read correctly every time.
- **Choice:** PF_MISSING joins NO_TEXT and TARGET_NOT_FOUND as a neutral frame (ADR-008). Votes are still complete pairs from single frames within the 1.6 s window, and any different platform still ends the scan. A board whose platform is never visible still never agrees (new unit test).
- **Evidence:** held-out v7 (new seed base 29000, emulator, 120 cases): D 57/60 correct, **0 wrong**, 60/60 must-refuse refused; covered_pf 12/12 and missing_pf 6/6 refused. The live effect on the phone is still to be measured.
- **Also:** the reread vetoed 2 correct answers in v7 (low contrast, small text). Across all 755 replayed cases it has vetoed 3 correct answers and caught 0 wrong ones.

## ADR-018 · Live aiming cues only after a repeated rejection (2026-12-19)
- **Before:** a spoken framing cue fired on the first rejected frame for a few framing reasons, so one noisy OCR frame could trigger speech, and there was no cue when the train or the platform digit kept failing.
- **Choice:** `CueGate` speaks a cue only when the same rejection repeats on 3 consecutive frames (about 0.6 s), never repeats the same cue in a scan, and keeps cues 1.5 s apart. New cues: train not found ("move the phone slowly over the TRAIN column"), platform digit unreadable ("zoom in, or tilt slightly to avoid glare"), rows hard to separate ("zoom in on your row"). Cues never contain a digit or tell the user to walk (unit test).
- **Evidence:** 4 new unit tests (56 total pass). Live effect on the phone is still to be checked.

## ADR-019 · Analysis follows the phone's physical rotation (2026-12-19)
- **Finding:** live scans of real Indian board photos on a laptop (Redmi, portrait, about 50 cm): 0 correct, 0 wrong, 25/25 refused. 1× gave HEADERS_MISSING (r2, r3, r8) and TARGET_NOT_FOUND (r7); 2× clipped the PF column off the portrait frame. In portrait a wide board spans at most 1080 px of the frame.
- **Choice:** the UI stays portrait, but ImageAnalysis targetRotation follows an OrientationEventListener, so holding the phone sideways gives upright frames with up to 1920 px across the board. The framing cue now says "For a wide board, hold the phone sideways." The debug box overlay is not rotated in that pose.
- **Evidence so far:** emulator RealPhotoBench with the board fitted to 650, 1150 and 2300 px width: 0 answers and 0 wrong at every size (single-frame correct 1, 2 and 0). Bigger frames alone do not make ML Kit read these LED boards; resolution is not the only limit. Live sideways check on the phone is done (2026-12-19, Redmi, `r7_crop` full-screen on a laptop, debug build with the LED path, ADR-021): sideways 3 of 5 scans right (train 14208, platform 6), 2 refused; upright 0 of 9 right, 9 refused; **0 wrong in 14 scans**. One train on one photo that was also used for tuning, so this shows sideways works on a phone, not how accurate it is.

## ADR-020 · English / हिंदी switch, with the safety rule tested in both languages (2026-12-19)
- **Choice:** a two-button language switch (AppCompat per-app locale, remembered, follows the phone until chosen). Every screen string has a `values-hi` twin. All spoken and status sentences come from `i18n/Lines.kt`, which `core/` does not know about: `CueGate` still decides *when* to speak, `Lines` decides the words (its cue table is tested against `CueGate.cueFor`). Digits are spoken as words one at a time (`एक दो छह`, `one two six`), so no engine reads "12672" as a number.
- **Voice:** only an installed offline voice of the chosen language is used. No Hindi voice: a notice on screen, text only, never Hindi text through an English voice. TalkBack users keep TalkBack's own voice.
- **Safety rule, tested (`NoPlatformBeforeReadTest`, English and Hindi):** the platform enters a sentence only through `Lines.read`. Across every reject, every retry reason and four failed-scan scripts on the real `ScanController`, nothing shown or said names the platform; the verified read does.
- **Large text:** at font scale 1.3 and up the controls get two thirds of the screen and scroll. Not yet checked on a device.
- **Phone check (Redmi, release-candidate debug build, `r7_crop` full-screen, held sideways, 2026-12-19):** no crash and **0 wrong in 11 scans**. English: 6 scans, 2 answered (14208 → platform 6), 4 refused, English voice. Hindi: 5 scans, 0 answered, 5 refused, offline Hindi voice (`hi-in-x-hia`) used for the cues. **Not tested on a phone: the Hindi voice speaking a platform**, because no Hindi scan reached an answer. The spoken wording was not captured in the logs in either language. One train on one photo, so this is a smoke test, not an accuracy figure.

## ADR-021 · LED boards: find the row from the typed number, reread digits with our own small model (2026-12-19)
- **Finding:** on real LED boards ML Kit reads slashed zeros as `8` or `S` (`04340` → `84348`, `14033` → `14833`, platform `06` → `86`), and often cannot read the small painted headings ("TRAIN NO.", "PF NO."). The header-based matcher (ADR-015) then refuses before it looks at any row. Image clean-up before OCR (`LedPrep`, kept as an opt-in bench option) did not help: 0 right and 0 wrong in every setting tried.
- **Choice:** when the header-based matcher refuses for a reason LED lettering can cause, `LedBoard` tries instead:
  1. finds the column of train numbers (no headings needed) and the row whose number can be the typed one, allowing only the confusions LED zeros and ones are known to cause;
  2. measures the board's tilt from neighbouring words, and refuses if the tilt's uncertainty could reach the next row;
  3. rereads the train number and the platform from the camera pixels with `LedNet`, our own 72k-weight reader trained **only on generated LED strips** (`ml/synth.py`, `ml/train.py`; no real photos are used for training);
  4. answers only if ML Kit and `LedNet` agree on the train number **and** the platform, with confidence ≥ 0.80. Disagreement, an unlit line across the digits, or the same train on two rows is a refusal.
  If both the header matcher and the LED path read a board and give different platforms, the frame is refused. The three-frame agreement (ADR-008) still applies; LED rows skip the separate strip reread because every agreeing frame was already reread from pixels.
- **Model:** 12,000 training steps on CPU (about 52 minutes). Exactly-right rate on 1,500 fresh generated strips (seed 4242, not seen in training): **94.1%** (the earlier checkpoint first shipped on this branch: 88.7%). This is a measure on generated strips only, not on real boards.
- **Evidence so far:**
  - Unit tests: 9 new LED tests (slashed-zero board without headings, every tilt never answers from another row, look-alike number not on the board, missing platform, readers disagree, unlit line, platforms 10 vs 18, same train twice), 66 in total, all passing with the final model.
  - `RealOcrReplay` (text-only path, 221 pairs from 27 recorded frames, with the corrected New Delhi labels): 36 correct, **0 wrong**, 185 refused, unchanged.
  - Full LED path on real photos (`bench/led_replay.sh`, final model, seed 1): 12 photos, 216 simulated-camera frames recorded on the emulator (3 frame sizes, 6 frames each), then replayed on the JVM. **These photos were also used to tune the rules, so this is not a held-out result.**
    - Trains on the board (26 trains from the four cropped photos, at 3 sizes = 78 scans): **39 right, 0 wrong, 39 refused**. With the LED path off: 5 right, 0 wrong, 73 refused.
    - By photo, LED path on (off): `r3_crop` 19/27 (5), `r7_crop` 17/30 (0), `r8_crop` 3/18 (0), `r2_crop` 0/3 (0).
    - Numbers with no platform to give (not on the board, or shown without one): 543 scans, **0 answered**, with the LED path on or off.
    - The uncropped photos were tried only with numbers that are not on the board. Matching averaged 2 ms per frame on a laptop JVM, without OCR; this is not a phone figure.
  - Emulator benchmark test8 (120 generated cases, `bench/results/test8-emulator.csv`): **58/60 correct, 0 wrong, 60/60 must-refuse cases refused** (test7: 57/60, 0 wrong, 60/60).
  - Found by test8: one regex in `LedBoard` (`[:]`) compiled on the JVM but threw `PatternSyntaxException` on Android, so the class could not load on any device. JVM tests could not show it. Fixed in 68b2811 by writing `:?`.
  - Phone (Redmi, debug build at e4b957c, `r7_crop` on a laptop screen), no crash and **0 wrong** in 14 scans:
    - Held upright: 0 right, 9 refused (8 scans in the first session, 1 in the second).
    - Held sideways: **3 right** (train 14208, platform 6; 1.6 to 1.9 s from tap to answer), 2 refused. The refusals came first; in the first of them the photo was not full-screen.
    - This is one train on one photo that was also used for tuning. It shows the path works on a phone; it is not an accuracy figure. A real LED board at a station has not been tried.
  - Release candidate (LED + Hindi merged, e808cce): emulator test9 (120 generated cases, `bench/results/test9-emulator.csv`): **58/60 correct, 0 wrong, 60/60 must-refuse cases refused**; real-photo replay unchanged (39 right, 0 wrong, 39 refused; 543 absent-number scans, 0 answered). 75 unit tests pass.
- **Answer key fix:** five of six New Delhi (`r8`) labels in `truth.csv` had the platform of a neighbouring row. Corrected: 12218→3, 12566→14, 12392→8, 12459→1, 12449→3. Those cases were refused before and after, so no earlier published number changes.
- **Not claimed:** the real-photo numbers from development were measured on the same photos used to tune the rules, so they are not a held-out result. New Delhi (`r8`) answers only 3 of 18 scans and Howrah (`r2`) none.
