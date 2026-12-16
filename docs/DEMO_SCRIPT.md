# Technical demo video: script and shot list (target 2:30–3:00)

Use only real footage of the app on the Redmi Note 13 Pro+. Record the phone screen with `adb shell screenrecord` (or the phone’s built-in recorder), and film the board with a second camera. Put the clips side by side, and add captions. Do not use simulated output. If something fails on camera, keep it in and show the retry.

**Props:** two boards printed or shown on a laptop, made with `python3 bench/make_board.py`:
- `fixtures/boards/board_clear.png`
- `fixtures/boards/board_cover_12627.png`

Also bring a strip of matte paper to use as a mask, and a second board with the platform for 12627 changed to 12, made with `--rows`.

| t | Shot | Voice-over (approx.) | Caption |
|---|---|---|---|
| 0:00 | Board on a wall; phone camera zoomed on "12627", then panning right | "When you zoom in on your train number, the platform slides off screen. Pan across, and it's easy to land on the row above." | Zoom shows one end of the row at a time |
| 0:15 | App home screen; type 12627; readback "1 2 6 2 7" | "RowSaathi starts with the five digits you care about." | Train number, read back digit by digit |
| 0:25 | Airplane mode toggled ON in quick settings | "Everything runs on the phone. The app doesn't even have network permission." | Offline: camera + vibrate permissions only |
| 0:35 | **Cover the 12627 platform with paper; the 4 above stays visible.** Tap Scan | "First, the most important case. My platform is covered, and the row above shows a 4." | Covered platform, neighbour visible |
| 0:45 | Phone says "Platform unclear. Scan again."; reject haptic | "It refuses. A 4 is legible, but it belongs to a different train." | Refusal instead of a wrong row |
| 0:55 | Remove the mask; tap Scan; overlay boxes; "Hold steady … 1 of 3 … 2 of 3"; "Checking the row on its own…" | "Three separate frames must agree. Then it cuts out my row, using only the train-number positions, and reads it again with the neighbours removed." | 3 frames agree → isolated reread |
| 1:15 | Result: pulse, spoken "Board shows train 1 2 6 2 7, platform 6", enlarged strip | | The strip is the real camera pixels |
| 1:25 | Swap to a board where the platform changes (6 → 12) mid-scan | "If the display changes during the check, it starts over instead of mixing two states." | Display changed → scan again |
| 1:40 | Reorder the rows / change the target to 12672 | "Change the train or reorder the rows. The answer follows the train, not a position." | Judges can change any pair |
| 1:55 | Screen capture: `docs/EXPERIMENTS.md` table | "We tested this on 120 held-out cases on this phone. A naive reader gave 48 wrong platforms. RowSaathi gave zero, and refused all 60 unsafe cases." | A 48 wrong → D 0 observed (synthetic) |
| 2:15 | The "honest result" slide | "One honest finding: the isolated reread hasn't yet caught anything the three-frame check missed. Real glare and LED boards are where it should matter, so that's our next test." | Negative result reported |
| 2:30 | Latency overlay / debug line | "OCR takes about 150 milliseconds a frame on this phone." | OCR p50 150 ms, p95 280 ms |
| 2:40 | End card | "RowSaathi reads the row you asked for, and tells you when it can't." | github.com/Jdsb06/rowsaathi |
