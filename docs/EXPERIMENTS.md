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

### Test set (120 cases, frozen config, phone)
_Pending: run on Redmi Note 13 Pro+._
