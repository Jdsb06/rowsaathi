# Round 2 tracker

Deadline: **2026-12-20 23:59 IST** (portal: https://iqoobuilderscup.reskilll.com/portal/). Internal target: all five links ready by **Dec 20 18:00 IST**.

Round 2 scoring (official site): technical merit and feasibility 35 · innovation 20 · business viability 20 · phone readiness 15 · presentation on the team video 10. At least two evaluators score each entry.

| Task | Priority | Status (2026-12-17 01:15 IST) | Acceptance criteria |
|---|---|---|---|
| Private GitHub repository | P0 | Done | `Jdsb06/rowsaathi` private, no secrets tracked |
| Android project | P0 | Done | debug + signed release build |
| CameraX preview | P0 | Done on emulator; phone live check pending | Preview on the Redmi |
| Offline OCR | P0 | Done; on-phone replay OCR p50 150 ms | Words + boxes on a real board in airplane mode |
| Spatial matching | P0 | Done, 18 tests | Correct row; refuses ambiguity |
| Isolated rereading | P0 | Done (deskewed, upscaled) | Strip from ID boxes only |
| Temporal verification | P1 | Done | 3 frames; change ⇒ refuse |
| Audio / haptics / refusal | P1 | Code done; phone check pending | Offline voice + pulse; refusal text |
| Experimental evaluation | P1 | Done: 3 held-out runs on the phone | `docs/EXPERIMENTS.md` |
| Live-camera measurements | P1 | **Morning, needs owner** | tap→result p50/p95, PSS, cold start, airplane mode |
| Demo video | P0 | Script ready (`docs/DEMO_SCRIPT.md`) | Real footage incl. refusal |
| Team video (solo) | P0 | Script ready (`docs/TEAM_VIDEO_SCRIPT.md`) | 60–120 s |
| Pitch deck | P0 | Draft, 11 slides (Claude artifact) | Real screenshots added after the live session |
| Prototype release (APK) | P0 | Signed APK built (28.3 MB) | Public download link verified while signed out |
| Judge access to repo | P0 | **Owner decision**: private for now | Grant evaluator access, or go public with owner's yes |
| AI credits / mentor | — | Unknown | Ask owner; draft email if not received |
| Round 2 submission | P0 | Pending | Five links submitted, receipt saved |

## Morning live session (about 30 min, owner + phone)
1. Show `fixtures/boards/demo_1_clear.png` full-screen on the laptop, or print `demo_boards_print.pdf`.
2. Install the latest build (no prompt now), and check that the preview shows the board.
3. Scan 12627 on the clear board: expect platform 6, a pulse and the voice.
4. Cover platform 6 with paper (or use `demo_2`): expect "Platform unclear".
5. Scan with the airplane-mode toggle on.
6. Measure 10 cold starts, 30 warm scans (tap→result log `RowSaathiMetrics`) and `dumpsys meminfo` during scanning.
7. Record the phone screen with `adb shell screenrecord /sdcard/demo.mp4` (built in, up to 3 min a clip; scrcpy is not installed and would need sudo).
