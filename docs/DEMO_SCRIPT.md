# Technical demo video: script and shot list (target 2:30–3:00)

Use only real footage of the app on the Redmi Note 13 Pro+. Record the phone screen with `adb shell screenrecord --time-limit 180 /sdcard/demo.mp4` and, if you can, film the phone and board with a second camera. Put the clips side by side and add captions. Never use simulated output. If something fails on camera, keep it and show the retry.

**Before recording:** Do Not Disturb on, airplane mode on, media volume about 70%, brightness up, no ceiling light reflecting on the laptop screen (glare made the app refuse in earlier takes). Show boards full-screen on the laptop from `fixtures/boards/`:
- `demo_1_clear.png`: 12627 is on platform 6, and 12672 sits on the row above with platform 4
- `demo_2_covered_pf_12627.png`: the platform cell for 12627 is covered
- `demo_3_pf_changed_to_12.png`: 12627 now on platform 12
- `demo_4_reordered.png`: same trains, rows in a different order

Hold the phone upright (portrait) about 40 cm from the screen.

| t | Shot | Voice-over (approx.) | Caption |
|---|---|---|---|
| 0:00 | A real board photo (Lucknow, Commons) zoomed on "12627", then panning right | "When you zoom in on your train number, the platform slides off the screen. Pan across, and it's easy to land on the row above." | Zoom shows one end of the row at a time |
| 0:15 | App home in portrait; type 12627; the number stays big above the keyboard; readback "1 2 6 2 7" | "RowSaathi starts with the five digits you care about." | Read back digit by digit |
| 0:25 | Quick settings: airplane mode ON | "Everything runs on the phone. The app doesn't even have network permission." | Offline: camera + vibrate only |
| 0:35 | Board demo_2 (covered). Tap Scan board | "First, the most important case. My platform is hidden, and the row above shows a 4." | Covered platform, neighbour visible |
| 0:45 | Amber card "Scan again", voice "Platform unclear. Scan again.", three short vibrations | "It refuses. The 4 is easy to read, but it belongs to a different train." | Refusal instead of a wrong row |
| 0:55 | Board demo_1. Tap Scan board. Overlay boxes, "Hold steady… 1 of 3… 2 of 3" | "Three separate frames must agree. Then it cuts out my row using only the train-number positions and reads it again, alone." | 3 frames agree, then an isolated reread |
| 1:10 | Big mint **6**, voice "Board shows train 1 2 6 2 7, platform 6", two long vibrations, the enlarged strip | "About six-tenths of a second from tap to answer." | p50 621 ms on this phone |
| 1:20 | Board demo_3: reads **12** | "Change the board and the answer follows the board. It doesn't remember an old value." | Reads what the board shows now |
| 1:30 | Board demo_4 (reordered): still **6** | "Reorder the rows: the answer follows the train, not a position." | Geometry, not position |
| 1:40 | TalkBack on: card announced; font size 200% screenshot | "For low vision: a huge high-contrast answer, every word on screen, distinct vibrations, and TalkBack." | Accessible by design |
| 1:55 | Results table (README) | "On 360 held-out test cases, a nearest-number reader gave 143 wrong platforms. RowSaathi gave zero and refused every unsafe case. Live on this phone, 70 scans: zero wrong." | 0 wrong platforms in every test |
| 2:15 | Real Indian LED board photos with refusals | "Honest limit: on real LED boards it now understands the layout but still refuses. It has never given a wrong platform there. The station field test is next." | Limit shown, not hidden |
| 2:35 | End card | "RowSaathi reads the row you asked for, and tells you when it can't." | Team jdsb · iQOO Builders Cup 2026 |

Numbers in captions must match README.md on the day of recording. If a later run changes them, update the captions too.
