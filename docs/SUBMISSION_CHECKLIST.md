# Round 2 tracker

Deadline: **2026-12-20 23:59 IST** (portal: https://iqoobuilderscup.reskilll.com/portal/). Internal target: all five links ready by **Dec 20 18:00 IST**.

Round 2 scoring (official site): technical merit and feasibility 35 · innovation 20 · business viability 20 · phone readiness 15 · presentation on the team video 10.

Status as of 2026-12-19 early morning IST.

| Deliverable / task | Status | Needs the owner? |
|---|---|---|
| App: matcher, consensus, strip reread, offline TTS, haptics | Done, 52 unit tests, CI green | No |
| Inclusive UI (big card, vibration patterns, TalkBack, 200% font) | Done; checked on emulator and phone | No |
| Portrait layout, number visible while typing | Done on emulator; **phone check needs installs approved** | Yes: approve "Install" on the Redmi |
| Real Indian board layouts (ADR-015) | Done; 0 wrong on real photos, still refuses them | No |
| "Platform unclear" refusals on clear live boards (ADR-017) | Fix done, held-out re-check on emulator; **live re-check needs phone** | Yes: phone facing the laptop board |
| GitHub repo | `Jdsb06/rowsaathi`, private, up to date | **Decide**: make public, or add judges as collaborators |
| Prototype link | Signed release APK (28.3 MB, CAMERA+VIBRATE only) rebuilt from the final commit | **Decide**: where to host (GitHub Release on a public repo, or Google Drive "anyone with link") |
| Technical demo video (2:30–3:00) | Script ready (`docs/DEMO_SCRIPT.md`) | Yes: 20 min with phone + laptop; Do Not Disturb + airplane mode on |
| Team video (60–120 s, solo) | Script ready (`docs/TEAM_VIDEO_SCRIPT.md`) | Yes: record yourself |
| Pitch deck (8–10 slides) | Claude artifact, numbers current as of Dec 18 | Review; add portrait screenshots after the phone check |
| Mentor call (Sat 19 Dec 12:30 IST, Sarika Purohit) | Prep doc ready | Yes: attend |
| Station field test | Plan ready (`docs/STATION_TEST_PLAN.md`) | Optional: needs station permission |
| Round 2 form | Not submitted | Yes: submit the five links, save the receipt |

## Phone session for Saturday morning (about 30 min)
1. Plug in the Redmi, unlock it, and approve the "Install" prompt for the latest build.
2. Stand the phone upright about 40 cm from the laptop showing `fixtures/boards/demo_1_clear.png` full screen. Turn off or move any light that reflects on the laptop screen.
3. Claude runs the portrait batch: 5 scans each on clear, covered, changed and reordered boards, and logs latency.
4. Record the demo take (Do Not Disturb + airplane mode on) following `docs/DEMO_SCRIPT.md`.
