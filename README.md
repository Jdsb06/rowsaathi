<p align="center"><img src="docs/img/banner.jpg" alt="RowSaathi. It reads your row. Or it tells you it can't." width="100%"></p>

<h3 align="center">Type your train number. Point at the station board. Hear your platform, or an honest "scan again".</h3>

<p align="center">
<a href="https://github.com/Jdsb06/rowsaathi/actions/workflows/ci.yml"><img src="https://github.com/Jdsb06/rowsaathi/actions/workflows/ci.yml/badge.svg" alt="CI status"></a>
<img src="https://img.shields.io/badge/internet_permission-none-74E5BD?labelColor=102035" alt="Internet permission: none">
<img src="https://img.shields.io/badge/wrong_platforms-0_of_360_test_cases-74E5BD?labelColor=102035" alt="0 wrong platforms in 360 computer-made test cases">
<img src="https://img.shields.io/badge/Android-8.0%2B-FFD266?labelColor=102035" alt="Android 8.0 or newer">
</p>

<p align="center">
<b><a href="https://github.com/Jdsb06/rowsaathi/releases/tag/v0.1.0">⬇ Download the app</a></b> ·
<b><a href="#try-to-break-it-2-minutes">Try to break it</a></b> ·
<b><a href="#the-proof">See the proof</a></b> ·
<b><a href="#what-youre-probably-asking">Your questions, answered</a></b>
</p>

<p align="center"><sub>iQOO Builders Cup 2026 · Open Innovation · Round 2 prototype · Team <code>jdsb</code> (solo)</sub></p>

---

## Your train leaves in six minutes

You've forgotten your glasses. You're on **12392**. Which platform?

![A New Delhi station board. The row for train 12392 is lit and ends at platform 8. The row above it ends at platform 14.](docs/img/row-above.jpg)
<sub>Photo: [New Delhi station board](https://commons.wikimedia.org/wiki/File:Train_status_board_at_New_Delhi_Railway_Station,_India.jpg), Ravi Dwivedi, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), cropped, with highlights added.</sub>

**It's platform 8.** If you said 14, you read the row above.

So did I. In my own answer key for this photo, **five of six trains had the platform from the row above**. I was sitting at a desk, with no train to catch.

The number is at one end of a long row and the platform is at the other, so the eye slips. Now imagine that's your eyesight every day. An estimated [29.2 million people in India](https://web.archive.org/web/20250411072017/https://indiavisionatlasnpcb.aiims.edu/over-all-population/) had moderate or severe vision impairment in 2017.

## The idea: refuse instead of guess

A wrong platform is worse than no answer, because you walk off confidently in the wrong direction. So RowSaathi was built around the refusal.

<p align="center"><img src="docs/img/demo.gif" alt="The platform for train 13237 is covered with paper, and the app says scan again. Uncovered, the app answers platform 6." width="720"></p>
<p align="center"><sub>Two real scans by the release app, cut together from our demo video. First the platform is covered with paper, and the app won't guess, even though it can read the rows around it. Uncovered, it answers.<br>Photo on the laptop: <a href="https://commons.wikimedia.org/wiki/File:Lucknow_NR_railway_station_train_status_board.jpg">Lucknow station board</a>, Ravi Dwivedi, <a href="https://creativecommons.org/licenses/by-sa/4.0/">CC BY-SA 4.0</a>, cropped.</sub></p>

**Every answer comes three ways:** see it (a huge high-contrast card), hear it (an offline voice, English or हिंदी), feel it (a different vibration for an answer and for a refusal).

<p align="center"><img src="docs/img/screens.jpg" alt="Three phone screens: platform 6 in mint, Scan again in amber, and platform 6 in Hindi." width="760"></p>

## Try to break it (2 minutes)

1. Install the APK from [Releases](https://github.com/Jdsb06/rowsaathi/releases/tag/v0.1.0) on any phone with Android 8 or newer. **Turn on airplane mode.**
2. Open a board below full-screen on a laptop. If the screen is very bright, turn it down a little.
3. Type the train number, hold the phone upright, and tap **Scan board**.

| Open this board | Type | It should say |
|---|---|---|
| [1. Clear board](fixtures/boards/demo_1_clear.png) | `12627` | **Platform 6** |
| [2. Platform covered, neighbours showing](fixtures/boards/demo_2_covered_pf_12627.png) | `12627` | **Scan again**, never 4 or 9 |
| [3. Platform changed](fixtures/boards/demo_3_pf_changed_to_12.png) | `12627` | **Platform 12** |
| [4. Rows in a new order](fixtures/boards/demo_4_reordered.png) | `12627` | **Platform 6** |
| Any of them | `12672` | **Platform 4** (a look-alike number, a different row) |

Then use your finger: cover the platform on any board and scan again. For a photo of a wide LED board, hold the phone **sideways**.

## How it decides

![Illustration: the app finds your row on the board, cuts it out, reads it again, and checks that three frames agree.](docs/img/how.jpg)
<sub>Illustration. Photo: Ravi Dwivedi, CC BY-SA 4.0, cropped.</sub>

It never asks "which number is closest?" Every check below can stop the scan.

```mermaid
flowchart LR
  A["📷 Camera frame"] --> B["Read every word<br/>and where it sits"]
  B --> C{"Your exact number,<br/>once on the board?"}
  C -- yes --> D{"Exactly one platform<br/>on the same row?"}
  D -- yes --> E{"Row or digits read again:<br/>same answer?"}
  E -- yes --> F{"Three frames<br/>agree?"}
  F -- yes --> G["✅ Platform 6<br/>see · hear · feel"]
  C -- no --> R["✋ Scan again<br/>no number given"]
  D -- no --> R
  E -- no --> R
  F -- no --> R
  style G fill:#74E5BD,stroke:#74E5BD,color:#060c15
  style R fill:#FFD266,stroke:#FFD266,color:#060c15
```

- **Geometry, not nearness.** The platform must sit on the same tilt-corrected row as your number, in the platform column.
- **A second read.** On ordinary boards the row is cut out, enlarged and read again without its neighbours. On LED boards our own small digit reader (about 72,000 weights, trained only on generated LED digits) must agree with Google's on-device reader.
- **Time.** Three separate frames must agree. If the platform changes mid-scan, it says so and stops. After about four seconds without agreement, it refuses.
- **All of it on the phone.** The app has no internet permission, so a photo can't leave.

## The proof

![On 360 computer-made test cases, picking the nearest number gave 143 wrong platforms. RowSaathi gave 0.](docs/img/proof.jpg)

The same 360 cases, read by the same phone. The only difference is who decides.

| Test | Right answers | Wrong platforms | Unsafe scans refused |
|---|---|---|---|
| Nearest-number reader, computer-made boards | 175 of 180 | **143** of 360 | 42 of 180 |
| **RowSaathi**, the same boards, on a phone | 173 of 180 | **0** of 360 | 180 of 180 |
| **RowSaathi**, live camera, board on a laptop screen | 47 of 55 | **0** of 70 | 15 of 15 |
| **RowSaathi**, photos of real LED boards, replayed on a computer ¹ | 39 of 78 | **0** of 621 | 543 of 543 |
| **RowSaathi** release app, Lucknow LED photo on a laptop, 20 Dec ¹ | 10 of 11 | **0** of 14 | 3 of 3 (platform covered) |

¹ These photos were also used to tune the rules, so new boards may do worse.

### What isn't proven yet

- **No real station yet.** Everything above is computer-made boards, or photos of real boards. The [station test plan](docs/STATION_TEST_PLAN.md) is written.
- **It refuses a lot on hard boards.** By photo: Lucknow 19 of 27, Delhi Junction 17 of 30, New Delhi 3 of 18, Howrah 0 of 3. On the phone, the Delhi photo was answered in 10 of 68 scans over 19 and 20 December. The other 58 were refusals.
- **No sessions with low-vision users yet.** That people lose the row when they zoom in is our hypothesis.
- **Zero wrong is evidence, not a guarantee.** The app says "Board shows…" and asks you to confirm changes with staff.

## What you're probably asking

<details open><summary><b>Isn't this just OCR? Google Lookout reads text too.</b></summary><br>

Reading text gives you every number on the board. The hard part is knowing which one is yours, and staying quiet when you can't be sure. The table above shows the gap: with the same text reading, the simple rule gave 143 wrong platforms and ours gave 0.
</details>

<details><summary><b>Why not use a train app, the help desk or the announcement?</b></summary><br>

Use them when they work. RowSaathi is for when the app has no platform, there's no signal, there's a queue, or you couldn't hear the announcement. It reads what this station's board shows right now. It doesn't predict platforms or replace staff.
</details>

<details><summary><b>It refused half the real photos. Isn't that a failure?</b></summary><br>

It's the main thing to improve, and it's the safe way to fail. A refusal costs you one more scan. A wrong platform can cost you the train. With the LED reader turned off, the same 78 scans gave 5 answers. With it on, they gave 39, still with none wrong.
</details>

<details><summary><b>Who is it for, and can they aim the phone?</b></summary><br>

First, people with low vision who can find the board and aim a phone, but lose the row. It should also help older travellers and anyone without their glasses. Spoken hints help with framing ("hold the phone sideways"). It isn't ready for independent use by blind travellers, and we don't claim it is.
</details>

<details><summary><b>How fast is it on a phone?</b></summary><br>

On a Redmi Note 13 Pro+, clear boards took 0.6 to 2.4 seconds from tap to result, nine of ten under 1.4 s (before the LED reader was added). Answers on the Lucknow LED photo took 1.0 to 3.2 s. A refusal takes about four seconds. Memory stayed at 182–195 MB while scanning. We haven't measured it on an iQOO phone yet. That's the first job at the finale. Details: [performance report](docs/PERFORMANCE_REPORT.md).
</details>

<details><summary><b>How do I know it's really offline?</b></summary><br>

Scan in airplane mode, or ask the APK itself:

```bash
aapt2 dump permissions RowSaathi-7a424ca.apk
```

Camera and vibration are the only phone permissions listed. Frames stay in memory for the current scan only. See [privacy](docs/PRIVACY.md).
</details>

<details><summary><b>Who pays?</b></summary><br>

Passengers never do. The plan is a paid 8-week pilot at one station, hosted by the station or a rail body. If it holds up, train travel apps can license a "Scan the board" button. Scans run on the phone, so more users need no extra servers. We have no station, buyer or partner yet, and that they'd pay is an assumption the pilot would test.
</details>

<details><summary><b>Your own answer key was wrong. Why trust your numbers?</b></summary><br>

We found the mistake, fixed it and [wrote it down](docs/DECISIONS.md). For the 360-case test, the right answers were fixed before any reading, the code was frozen before each run, and the seeds were new. We also published an earlier run where our test generator had a bug. Every raw result is in [`bench/results`](bench/results).
</details>

<details><summary><b>One person built this? What did AI do?</b></summary><br>

Jashandeep Singh Bedi, a computer science student at IIIT Bangalore, working solo. Claude helped with code, tests and documentation, and [that's recorded](docs/AI_USAGE.md). Every number here comes from an actual run.
</details>

## What happens next

```mermaid
flowchart LR
  A["<b>Today</b><br/>Works offline on a phone<br/>0 wrong in our tests"] --> B["<b>Finale</b><br/>Same tests<br/>on the iQOO phone"]
  B --> C["<b>One station</b><br/>8 weeks, a person<br/>checks every scan"]
  C --> D["<b>Two numbers</b><br/>How often it answers<br/>How often it's wrong"]
  D --> E["<b>Then scale</b><br/>Travel apps license<br/>the button"]
  style A fill:#74E5BD,stroke:#74E5BD,color:#060c15
```

We need one station or rail body to host the pilot, and 3–5 low-vision travellers willing to take part.

## Look inside

| If you want to check… | Open |
|---|---|
| The rule that stops a wrong row | [`core/PairMatcher.kt`](app/src/main/java/org/rowsaathi/core/PairMatcher.kt) |
| Three frames must agree | [`core/Consensus.kt`](app/src/main/java/org/rowsaathi/core/Consensus.kt) |
| The second read of the row | [`core/StripCheck.kt`](app/src/main/java/org/rowsaathi/core/StripCheck.kt) |
| The LED reader and how it was trained | [`core/LedBoard.kt`](app/src/main/java/org/rowsaathi/core/LedBoard.kt), [`core/LedNet.kt`](app/src/main/java/org/rowsaathi/core/LedNet.kt), [`ml/`](ml) |
| The only place a platform can enter a spoken sentence | [`i18n/Lines.kt`](app/src/main/java/org/rowsaathi/i18n/Lines.kt) |
| The experiment, its method and its limits | [docs/EXPERIMENTS.md](docs/EXPERIMENTS.md) |
| Why each decision was made (21 records) | [docs/DECISIONS.md](docs/DECISIONS.md) |
| The whole design on one page | [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) |

Kotlin, CameraX, bundled ML Kit, Android's offline voice. No backend and no account. The decision code is plain Kotlin with no Android in it, so it runs in unit tests on a laptop. There are 75 of them, and they run on every push.

<details><summary><b>Accessibility details</b></summary><br>

- Mint means an answer and amber means a refusal, and the words always say which.
- Everything spoken also appears as text. Vibration: two long for found, three short for unclear, one short for not visible.
- TalkBack announces the result card as soon as it appears, and every control is labelled.
- At 200% font size the controls scroll and stay reachable (checked on the emulator, not yet on the phone).
- Hindi speech needs an offline Hindi voice on the phone. Without one, the app says so and shows text. The [Hindi wording](docs/HINDI_FOR_APPROVAL.md) hasn't been reviewed by an outside Hindi speaker yet.
</details>

<details><summary><b>Every test run, including the later ones</b></summary><br>

| Test | Right | Wrong | Must-refuse cases refused |
|---|---|---|---|
| Held-out runs v2–v4, phone, 3 × 120 cases | 173 / 180 | 0 | 180 / 180 |
| v6, after the Indian board layouts, emulator | 59 / 60 | 0 | 60 / 60 |
| test9, final code, emulator (same cases as test8) | 58 / 60 | 0 | 60 / 60 |
| Portrait mode, clear boards on a laptop, phone, 19 Dec | 10 / 10 | 0 | 5 / 5 |
| Delhi LED photo, phone, 19 Dec, train 14208 | 5 / 25 (sideways 5 / 16, upright 0 / 9) | 0 | |
| Delhi LED photo, release app, 20 Dec morning | 5 / 22 | 0 | |
| Delhi LED photo, release app, 20 Dec afternoon (13 scans at 2× zoom) | 0 / 21 | 0 | |
| Lucknow LED photo, release app, 20 Dec | 10 / 11 | 0 | 3 / 3 |

The synthetic tests can be re-run from this repo. The real photos are credited in [ATTRIBUTION](docs/ATTRIBUTION.md) but not stored here, apart from the pictures on this page.
</details>

<details><summary><b>Build it yourself</b></summary><br>

You need JDK 17 or newer, Android SDK platform 36 and build-tools 36.0.0. Gradle comes with the wrapper.

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If your network has broken IPv6 routes, put `GRADLE_OPTS=-Djava.net.preferIPv4Stack=true` in front of the Gradle command.
</details>

## Licence

The code is all rights reserved, with a [grant for the contest's organisers and evaluators](LICENSE). Third-party parts and the board photos keep their own licences, listed in [ATTRIBUTION](docs/ATTRIBUTION.md).

<p align="center"><b>RowSaathi reads your row. Or tells you it can't.</b></p>
