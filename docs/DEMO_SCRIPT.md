# Technical demo video: script and shot list (target 2:30–2:50)

Use only real footage of the app on the Redmi Note 13 Pro+. Record the screen with `adb shell screenrecord --time-limit 180 /sdcard/demo.mp4` and, if you can, film the phone and board with a second camera. Put the clips side by side and add captions. If something fails on camera, keep it and show the retry.

**Numbers:** every figure comes from `README.md` and `bench/results/`, the same as the deck. If a later run changes one, change it here too.

**Before recording:** install the final build. Do Not Disturb on, airplane mode on, media volume about 70%, brightness up, no light reflecting on the laptop screen (glare made the app refuse in earlier takes). Hold the phone upright about 40 cm from the laptop, and show the boards full screen from `fixtures/boards/`:

- `demo_2_covered_pf_12627.png`: the platform for 12627 is covered, and 12672 above it shows 4
- `demo_1_clear.png`: 12627 is on platform 6
- `demo_3_pf_changed_to_12.png`: 12627 is now on platform 12
- `demo_4_reordered.png`: the same trains in a different order

| t | Shot | Voice-over | Caption |
|---|---|---|---|
| 0:00 | New Delhi board photo, full screen, held for five seconds | "Your train leaves in six minutes. You've forgotten your glasses. You're on 1 2 3 9 2. Which platform?" | Which platform is 12392? |
| 0:10 | Zoom to the row, outline it | "Platform 8. If you said 14, you read the row above. So did we: our own answer key had five of six trains wrong." | 8, not 14 |
| 0:22 | Type 12627; the app reads it back | "RowSaathi asks for your train number first. So the phone doesn't have to understand the whole board. It only has to check one row." | Read back digit by digit |
| 0:34 | Quick settings: airplane mode on. App info: permissions | "Everything runs on the phone. The app has no internet permission, so no photo can leave it." | Camera and vibrate only |
| 0:44 | Board `demo_2`. Tap Scan board | "First, the case that matters most. My platform is covered, and the row above shows a 4." | My platform is covered |
| 0:54 | Amber card, the app's voice, three short vibrations | *(let "Platform unclear. Scan again." be heard)* "It refuses. That 4 belongs to a different train." | No guess |
| 1:05 | Board `demo_1`. Tap Scan board; the checks count up | "Now it's uncovered. Three frames have to agree, and then my row is read again on its own." | 3 checks, then a second look |
| 1:16 | Big 6, the app's voice, two long vibrations | *(let the answer be heard)* "Six. You can see it, hear it and feel it." | Tap to answer: 0.6–1.4 s on a clear board |
| 1:26 | Board `demo_3`, then `demo_4` | "Change the platform and the answer changes. Move the rows and it still follows my train." | Follows the train, not the position |
| 1:40 | Switch to हिंदी; scan `demo_1` again | "The same answer in Hindi." *(let the app's voice be heard)* | See the Hindi note below |
| 1:52 | Real Indian LED board | Use version A or B below | See below |
| 2:08 | Results slide from the deck | "On computer-made boards, picking the nearest number gave 143 wrong platforms in 360 cases. RowSaathi gave 0. On real board photos it gave 0 wrong in 78 scans, but we also used those photos for tuning." | Evidence, not a guarantee |
| 2:24 | To camera or the limits slide | "You still have to find the board and aim the phone. It doesn't guide you to the platform, and it doesn't replace staff." | Limits |
| 2:33 | Closing card | "It's free for passengers, and built for train travel apps to license. RowSaathi reads the row you asked for, and tells you when it can't." | RowSaathi · Team jdsb · iQOO Builders Cup 2026 |

## Real LED board

Show the photo of a real LED board (`r7_crop`, a Wikimedia Commons photo) full screen on the laptop. **Hold the phone sideways** (landscape): upright, the board is too small in the frame. Keep any refusals on camera. Say: "This is a real Indian station board, shown on a laptop. Held sideways it answers about half the time and refuses the rest. In our tests it has never given a wrong platform here. We also used these photos to tune it, and a real station is still to be tried." Caption: "Photo of a real board, shown on a laptop. Not held out from tuning."

## Hindi shot

Keep it only if the Hindi answer is heard correctly on this phone: on 19 December the offline Hindi voice spoke the refusals, but no Hindi scan had reached an answer yet, so check it before recording. Expected lines, from `docs/HINDI_FOR_APPROVAL.md`, still waiting for Jashan's approval:

- Answer: "बोर्ड पर ट्रेन एक दो छह दो सात, प्लेटफ़ॉर्म छह दिख रहा है।"
- Refusal: "प्लेटफ़ॉर्म साफ़ नहीं है। दोबारा स्कैन करें।"

The caption must match what the app actually says. If Hindi isn't ready, cut this shot and don't mention it.

## Before you upload

- Every number matches README.md and the deck.
- While a board photo is on screen, show its credit. For New Delhi: "Photo: Ravi Dwivedi, CC BY-SA 4.0, cropped". Credits for the other photos are in `docs/ATTRIBUTION.md`.
- The "second look" line at 1:05 still describes how the final build works.
