# Experiment: does an isolated reread reduce wrong platform announcements?

**Question.** Does removing neighbouring rows before a second recognition pass reduce incorrect platform announcements without causing excessive refusals?

## Conditions (paired: all decide on the same recognised frames)
| | Pipeline |
|---|---|
| A | exact train ID anywhere + nearest platform-looking number to its right, first frame only (no gates) |
| B | strict geometry (headers, column bands, same-row PF, time check), first frame only |
| C | B + three separate agreeing frames (≥250 ms apart, ≤1.6 s, stable geometry, change ⇒ refuse) |
| D | C + isolated strip reread (the product) |

Every frame is recognised **once** with the real bundled ML Kit recogniser on the device; D additionally recognises one strip. Implementation: `app/src/androidTest/java/org/rowsaathi/ReplayBench.kt`.

## Data
Synthetic, wholly fictional boards rendered on device (`SyntheticBoard.kt`) and passed through a camera simulator (`FrameSim.kt`: hand-shake jitter, keystone/rotation, contrast loss + noise, blur). Ground truth is fixed when the case is generated, before recognition. Categories:

- **Answerable (60):** clear 15, near-neighbour IDs 10, low contrast 8, perspective 8, motion blur 5, small text 6, decoy numbers 4, LED-style flicker 4.
- **Must refuse (60):** covered PF with neighbours visible 12, missing PF 6, decoy number between rows 10, target absent (near-miss ID present) 8, partially covered ID 6, duplicate target 6, platform changes mid-scan 8, PF header cropped 4.

Outcomes per case and pipeline: `correct`, `wrong` (any answer ≠ truth, including answering a must-refuse case), `false_refusal`, `correct_refusal`.

## Limitations (read before quoting any number)
- Rendered boards are far easier than a real LED panel or a printed board under glare. These results test the **decision logic** against controlled hazards; they are not field accuracy.
- Cases within a category share a generator, so they are not independent samples of the world. Zero observed wrong answers in n trials is not zero risk (rule of three: ~3/n upper bound only under independence, which does not hold here).
- The same recogniser reads frame and strip, so correlated misreads can pass both (unit test `correlatedErrorSurvivesBothReadsDocumentedLimitation`).
- Emulator OCR latency (software x86) is not representative; device numbers are reported separately.

## Results

### Dev set (35 cases, emulator, used for tuning)
Run r1 (before ADR-007/008) and r2 (after). Raw CSVs in `bench/results/`.

| run | pipe | correct / answerable | wrong (all 35) | false refusals | correct refusals / must-refuse | mean OCR calls |
|---|---|---|---|---|---|---|
| r2 | A | 17/17 | **14** | 0 | 4/18 | 1.00 |
| r2 | B | 17/17 | 2 | 0 | 16/18 | 1.00 |
| r2 | C | 17/17 | 0 | 0 | 18/18 | 4.40 |
| r2 | D | 17/17 | 0 | 0 | 18/18 | 4.89 |

r1 vs r2: the strip initially refused tilted and small-text boards (a pure cost); deskew+upscale removed those refusals. In r2, C and D never disagree on the dev set: **the strip has not yet shown an accuracy gain over three-frame consensus on these synthetic hazards**; it costs ~0.5 extra OCR calls per scan. B's two wrong answers are mid-scan display changes, which single-frame reading cannot detect.

### Test set (120 cases, frozen config, Redmi Note 13 Pro+ 5G, Android 16)

Two held-out runs on the phone, each with seeds never used for tuning. The decision code (`core/`) is identical in both: only the **case generator** changed between v1 and v2.

**v1 (seed base 5000, commit in `bench/results/FROZEN_CONFIG_COMMIT`)**: C and D 57/60 correct, **3 "wrong"**, 3 false refusals, 57/60 correct refusals. Audit: all three "wrong" answers were `duplicate_target` cases where the generator appended the duplicate row *below the board edge*. We dumped those frames from the phone and confirmed it. The visible board showed the target once, so the app read what was visible. These are labelling errors in the generator, not pipeline errors. We keep v1 unedited in `bench/results/test-redmi-note13proplus.csv` and fixed the generator for v2 (ADR-010).

**v2 (seed base 9000, generator fixed, commit in `bench/results/FROZEN_CONFIG_COMMIT_v2`)**: raw CSV in `bench/results/test2-redmi-note13proplus.csv`.

| pipe | correct / 60 answerable | wrong answers (all 120) | false refusals | correct refusals / 60 | precision | mean OCR calls | OCR ms per decision p50 / p95 |
|---|---|---|---|---|---|---|---|
| A naive | 58 | **48** | 0 | 14 | 58/106 | 1.00 | 150 / 281 |
| B strict geometry | 57 | **8** | 3 | 52 | 57/65 | 1.00 | 150 / 281 |
| C + 3-frame consensus | 59 | **0** | 1 | 60 | 59/59 | 4.42 | 652 / 1432 |
| D + isolated reread | 59 | **0** | 1 | 60 | 59/59 | 4.91 | 681 / 1465 |

Per hazard (correct + correct refusal):

| category | A | B | C | D |
|---|---|---|---|---|
| covered PF, neighbours visible (12) | 0 | 12 | 12 | 12 |
| decoy number between rows (10) | 0 | 10 | 10 | 10 |
| platform changes mid-scan (8) | 0 | 0 | 8 | 8 |
| duplicate target (6) | 0 | 6 | 6 | 6 |
| missing PF (6) | 0 | 6 | 6 | 6 |
| PF header cropped (4) | 0 | 4 | 4 | 4 |
| low contrast (8) | 7 | 6 | 8 | 8 |
| near-neighbour IDs (10) | 9 | 9 | 9 | 9 |
| all other categories | all pass | all pass | all pass | all pass |

**v3 (seed base 13000, after the header-alias change, commit in `bench/results/FROZEN_CONFIG_COMMIT_v3`)**, run with the phone locked and dozing, so OCR was slower (p50 234 ms, p95 301 ms):

| pipe | correct / 60 | wrong (all 120) | false refusals | correct refusals / 60 | mean OCR calls |
|---|---|---|---|---|---|
| A | 59 | 47 | 0 | 14 | 1.00 |
| B | 57 | 8 | 3 | 52 | 1.00 |
| C | 58 | 0 | 2 | 60 | 4.43 |
| D | 58 | 0 | 2 | 60 | 4.92 |

The result matches v2: no wrong answers from C or D, and C and D never disagree.

**v4 (seed base 17000, config after ADR-012, `FROZEN_CONFIG_COMMIT_v4`)**, plus a paired rerun of the same seeds on the v3 config:

| pipe | correct / 60 | wrong (all 120) | false refusals | correct refusals / 60 | mean OCR calls |
|---|---|---|---|---|---|
| A | 58 | 48 | 0 | 14 | 1.00 |
| B | 56 | 8 | 4 | 52 | 1.00 |
| C | 56 | 0 | 4 | 60 | 4.56 |
| D | 56 | 0 | 4 | 60 | 5.03 |

The old and new configs produced identical tables on these seeds. The 4 false refusals (2 low contrast, 1 clear, 1 decoy) all ran out of time before three frames agreed.

**Across all held-out runs on the phone (v2, v3, v4; 360 cases):** C and D gave **0 wrong platforms**, refused **180/180** must-refuse cases and answered **173/180** answerable cases (96%). A gave 143 wrong answers. C and D never disagreed.

### Operating envelope (clear boards, D, 10 trials per setting, phone)

`bench/results/sweep-v4-redmi-note13proplus.csv`, after ADR-012. The pre-fix sweep is kept as `sweep-redmi-note13proplus.csv`.

| digit height in frame (px) | 8.2 | 9.6 | 10.3 | 10.9 | 11.6 | 12.3+ |
|---|---|---|---|---|---|---|
| outcome | refused | 10/10 | refused | refused | 10/10 | 10/10 |

| tilt | 0–5° | 7° |
|---|---|---|
| outcome | 10/10 correct at every step | refused (SKEWED) |

Below about 12 px digit height, header detection is unreliable and the app refuses. It does not answer wrongly. In practice that means: move closer or zoom. No wrong answer occurred anywhere in the sweep.

**v5 (seed base 21000, after ADR-014):** A 59/60 correct, 47 wrong. B 59/60, 8 wrong. C 58/60, **0 wrong**, 60/60 refusals. D 57/60, **0 wrong**, 60/60 refusals. This is the first held-out case where C and D differ: D refused one board that C answered correctly.

## Live camera tests (real optics, Redmi Note 13 Pro+, 2026-12-17)

**Setup:** the demo boards were shown full-screen on a laptop display, with the phone propped about 50 cm away at an angle, in indoor light. Scans were triggered over adb, 5.5 s apart, with no human touching the phone. Raw log: `bench/results/live-laptop-screen-redmi.log`. The truth for each board was known in advance.

| board | truth | scans | correct answers | wrong answers | refusals |
|---|---|---|---|---|---|
| clear (3 rows) | 6 | 20 | 15 | 0 | 5 (3 strip mismatch, 1 framing, 1 platform unclear) |
| platform 6 covered, neighbours visible | refuse | 15 | — | **0** | 15 (14 platform unclear, 1 framing) |
| rows reordered | 6 | 10 | 10 | 0 | 0 |
| five rows | 6 | 10 | 10 | 0 | 0 |
| 12627 now on platform 12 | 12 | 15 | 12 (all "12") | 0 | 3 (framing) |
| **total** | | **70** | **47 / 55 answerable (85%)** | **0** | **15 / 15 must-refuse** |

Tap to spoken result, for successful reads (n = 47): **p50 621 ms, p95 1045 ms**, minimum 568 ms, maximum 2894 ms.

An earlier live batch, before ADR-014, logged 41 scans on answerable boards: 17 reads, 21 STRIP_UNSAFE and 3 framing refusals. That batch did not log which platform was read, so its reads are not counted as correct.

**Honest reading:** a laptop screen is not a station board. There is no glare from the sky, no LED dot matrix and no distance. On real optics the isolated reread has so far added only refusals (3 strip mismatches in batch 2). It has not caught a wrong answer that three-frame agreement missed.

### What this does and does not show
1. **Strict geometry removes most wrong-row answers.** A borrows a neighbouring row's platform in every covered-PF case (12/12 wrong). B refuses all of them.
2. **Three-frame consensus removes the rest in this test set.** All 8 of B's remaining wrong answers are mid-scan display changes, which a single frame cannot detect. Consensus also recovers two low-contrast frames that B refused.
3. **The isolated reread showed no incremental benefit here.** C and D never disagree in either test run or in dev r2. It costs about 0.5 extra OCR calls per scan (about 30 ms at p50). Our hypothesis was that the reread catches wrong-row associations that survive geometry and consensus. These synthetic hazards did not produce any such case, so **we have no evidence yet that the reread improves reliability**. We keep it because it is cheap, and because the failure mode it guards against comes from real optics, which rendered boards do not reproduce: glare, LED segment bleed between rows, OCR merging tokens across lines. Testing that is the priority for real-board trials.
4. With 0 wrong answers in 120 correlated synthetic cases, a rough independent-trial bound (rule of three) would be under 2.5%, but these cases are **not** independent draws from real stations. Do not read this as a field error rate.
5. The single false refusal (near_ids-8) refused in all of B, C and D. A refusal costs the user a rescan, never a wrong platform.

## Test v6: after ADR-015 (Indian board layouts), seed base 25000, emulator

Frozen commit: `bench/results/FROZEN_CONFIG_COMMIT_v6`. Run on the API 36 emulator (the phone was off USB), same bundled ML Kit model. Summary: `bench/results/test6-emulator.summary.txt`.

| Pipeline | Correct (of 60 answerable) | Wrong answers | Correct refusals (of 60) |
|---|---|---|---|
| A nearest number | 59 | 47 | 14 |
| B single-frame geometry | 58 | 8 | 52 |
| C + 3-frame agreement | 59 | **0** | 60 |
| D + strip reread (app) | 59 | **0** | 60 |

## Real station-board photos (separate from the synthetic experiment)

Eight Wikimedia Commons photos of real Indian boards (credits in ATTRIBUTION.md). Four were legible enough to label by eye: Lucknow (9 trains), Delhi Jn (10), New Delhi (6), Howrah (2, one illegible and labelled must-refuse): 27 cases. Each photo is fitted into the 1280×720 analysis frame with small jitter (`RealPhotoBench`, emulator). Results files: `bench/results/real/`.

| | Before ADR-015 | After ADR-015 |
|---|---|---|
| Single first frame (B): correct / wrong | 0 / 0 | 3 / 0 |
| Full app pipeline (D): correct / wrong | 0 / 0 | 0 / 0 |
| Recorded real frames replayed on every labelled train (221 pairs, `RealOcrReplay`): correct / wrong | 0 / 0 | 36 / 0 |

Not a single wrong platform on real boards, before or after. But the full pipeline still refuses every real photo. Why: LED digits misread (`04340` → `S4348`), rows so tight that the isolated reread can't separate them, and two boards whose headers aren't recognised. This is the main open limitation, and the reason for the station field test.

## Test v7: after ADR-017 (neutral PF_MISSING frames), seed base 29000, emulator

| Pipeline | Correct (of 60) | Wrong answers | Correct refusals (of 60) |
|---|---|---|---|
| A | 60 | 46 | 14 |
| B | 59 | 8 | 52 |
| C | 59 | **0** | 60 |
| D (app) | 57 | **0** | 60 |

C vs D: the reread vetoed two correct answers (low_contrast-1, small_text-0). Summary: `bench/results/test7-emulator.summary.txt`.

## Live check after ADR-017/018, Redmi Note 13 Pro+, portrait debug build (2026-12-19 11:39 IST)
Board on a laptop screen, phone about 50 cm away, 5 scans per board. Log: `bench/results/live/portrait-adr018-redmi.log`.

| Board | Read correctly | Wrong | Refused | Tap to result |
|---|---|---|---|---|
| Clear | 5/5 | 0 | 0 | 643–1365 ms |
| Reordered rows | 5/5 | 0 | 0 | 687–2371 ms |
| Platform covered | 0 | 0 | 5/5 | ~4.06 s (deadline) |

Before ADR-017 the same portrait setup read the clear board 2/5 and the reordered board ended "Platform unclear". Frames with an unread platform cell still occur (PF_MISSING 1–3 per scan) but no longer reset agreement. On the covered board the new spoken cue "Platform number not readable. Zoom in, or tilt slightly to avoid glare." appeared on screen and the offline TTS engine played audio during the scan.

## Real board photos shown on a laptop, live on the Redmi (2026-12-19 11:45 IST)
4 Wikimedia Commons boards (r2, r3, r7, r8), 10 trains, 2 scans each at 1× plus 5 at 2×: **0 correct, 0 wrong, 25 refused**. Log: `bench/results/live/real-photos-on-laptop-redmi.log`. Offline board-size sweep on the emulator (650 / 1150 / 2300 px wide): 0 answers, 0 wrong (`bench/results/real/real-w*-emulator.csv`). See ADR-019.

## Test8 and test9: after ADR-021 (LED reader) and the merge with the Hindi switch, emulator

Test8 and test9 use the same 120 generated cases (the bench's `test` set, seed base 5000). Test9 was run on the merged release candidate (commit e808cce). Summaries: `bench/results/test8-emulator.summary.txt`, `bench/results/test9-emulator.summary.txt`.

| Pipeline | Correct (of 60) | Wrong answers | Correct refusals (of 60) |
|---|---|---|---|
| A nearest number | 60 | 46 | 14 |
| B single-frame geometry | 59 | 8 | 52 |
| C + 3-frame agreement | 59 | **0** | 60 |
| D (app, with the LED path) | 58 | **0** | 60 |

Test9 repeats test8's cases, so it checks that the merge changed nothing; it is not a new held-out set.

## Real LED photos through the full LED path (`bench/led_replay.sh`)

12 photos, 216 simulated-camera frames recorded on the emulator (3 frame sizes, 6 frames each), replayed on the JVM through `LedBoard` with the final model. **These photos were also used to tune the rules.** Run on the release candidate (e808cce): trains on the board, 78 scans: 39 right, **0 wrong**, 39 refused. Numbers not on the board, 543 scans: **0 answered**. With the LED path off: 5 right, 0 wrong. By photo (right of scans): `r3_crop` 19 of 27, `r7_crop` 17 of 30, `r8_crop` 3 of 18, `r2_crop` 0 of 3. Full detail in ADR-021.

## Phone smoke test, merged build, 19 Dec 2026 (Redmi, debug build, `r7_crop` full-screen on a laptop, held sideways)

11 scans of train 14208: English 6 scans (2 answered, platform 6, correct; 4 refused), Hindi 5 scans (0 answered, 5 refused). 0 wrong, no crash. English speech used the `en-in` voice and Hindi speech the offline `hi-in` voice. The Hindi spoken platform was not confirmed in this session because no Hindi scan answered. It was confirmed by ear on 20 Dec (see below). Source: `RowSaathiMetrics` and text-to-speech log lines on the phone; the log does not record the spoken words.

## Phone check, signed release APK, 20 Dec 2026 (Redmi, airplane mode, `r7_crop` on a laptop, held sideways)

22 scans of train 14208: 5 answered, all platform 6, **0 wrong**; 17 refused (`bench` log lines from `RowSaathiMetrics`; tap to answer 1.2, 1.9, 3.3, 3.6 and 4.0 s). The owner reports hearing the platform "6" spoken in both English and Hindi, and "scan again" on a covered board in Hindi. The log does not record language or the spoken words, so the Hindi claim rests on the owner's listening.

## Phone check, signed release APK, 20 Dec 2026, afternoon (Redmi, photos of two LED boards on a laptop, held sideways)

Screen-recorded for the demo video. Log: `bench/results/live/release-apk-20dec-redmi.log`. Both photos were also used to tune the rules.

| Photo | Scans | Right | Wrong | Refused |
|---|---|---|---|---|
| Lucknow (`r3_crop`), trains 13237, 12557, 12429 and 19168, platform showing | 11 | 10 | **0** | 1 |
| Lucknow, train 13237 with its platform covered by paper (must refuse) | 3 | not applicable | **0** | 3 |
| Delhi Junction (`r7_crop`), train 14208 | 21 | 0 | **0** | 21 |

With the paper still covering 13237's platform, the app read the row above (19168, platform 7) correctly, so the refusal was about that row and not the whole board. 13 of the Delhi scans were at 2x zoom. Lucknow answers took 1.0 to 3.2 s from tap to result.
