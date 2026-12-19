# Round 2 tracker

Deadline: **2026-12-20 23:59 IST** (portal: https://iqoobuilderscup.reskilll.com/portal/; confirm the time there). Internal target: submit by **21:00 IST**.

Round 2 scoring (official site): technical merit and feasibility 35 · innovation 20 · business viability 20 · phone readiness 15 · presentation on the team video 10.

Status as of 2026-12-20 early morning IST.

| Deliverable / task | Status | Needs the owner? |
|---|---|---|
| App: matcher, consensus, strip reread, LED reader, English/Hindi, offline TTS, haptics | On `main` (merged from `release-candidate`). 75 unit tests pass; emulator test9 58/60, 0 wrong, 60/60 refused; real-photo LED replay 39/78, 0 wrong | No |
| Inclusive UI (big card, vibration patterns, TalkBack, 200% font) | 200% font checked on the emulator in both languages; **not yet on the phone** | Optional: 2 min on the phone |
| Hindi spoken platform | Offline Hindi voice speaks refusals on the Redmi; **a Hindi answer has not yet been heard on the phone** | Yes: scan 14208 sideways in Hindi until it answers |
| Hindi wording | [docs/HINDI_FOR_APPROVAL.md](HINDI_FOR_APPROVAL.md) | Yes: approve or edit |
| GitHub repo | `Jdsb06/rowsaathi`, private; `main` is final | **Make it public just before submitting** (owner's decision, 20 Dec) |
| Prototype link | Signed release APK (CAMERA + VIBRATE only), file name `RowSaathi-<commit>.apk` in `iqoo_hackathon/release/` | Decide where to host: a GitHub Release once the repo is public, or Google Drive "anyone with the link" |
| Technical demo video (2:30–2:50) | Script ready, numbers filled (`docs/DEMO_SCRIPT.md`) | Yes: record (owner) |
| Team video (60–120 s, solo) | Script ready, numbers filled (`docs/TEAM_VIDEO_SCRIPT.md`) | Yes: record (owner) |
| Pitch deck (10 slides) | Claude artifact, evidence and phone slides filled from result files on 20 Dec | Review; export the link or PDF |
| Station field test | Plan ready (`docs/STATION_TEST_PLAN.md`) | Optional: needs station permission |
| Round 2 form | Not submitted | Yes: submit the five links, save the receipt |

## Five links to prepare
1. **Prototype:** the release APK (hosting above).
2. **Demo video.**
3. **Team video (60–120 s).**
4. **Repository:** https://github.com/Jdsb06/rowsaathi (public before submitting).
5. **Pitch deck:** https://claude.ai/artifact/HfXjVshkPsL2qg3qy7zngP (shared so a judge can open it; check in a private window).

Open every link in a private window after the repo is public.

## Say and don't say
Say: "0 wrong in our tests so far", "refuses instead of guessing", "works in airplane mode", "real LED photos: 39 of 78 scans, 0 wrong, tuned on the same photos". Don't say: "100% accurate", "works at every station", "tested with blind users", "no competitor does this", or any real-station result.
