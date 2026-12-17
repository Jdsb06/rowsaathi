# Station field test plan

A short, safe test of RowSaathi on real departure boards. One person, about 45 minutes, at a station you can reach easily.

## Before you go
- **Permission.** Photography and filming at Indian Railways stations may need permission. Ask at the Station Manager's or Station Superintendent's office first, say what the test is (a student accessibility app that reads the departure board, nothing is uploaded), and follow what they say. If they say no, don't test. Carry your college ID.
- **Phone.** Charge it to 100%. Install the release APK. Turn on Airplane mode (the app is offline; this also proves it). Turn on Do Not Disturb. Set media volume to about 70%.
- **What to bring.** Earphones (to hear the app in noise), a notebook or the sheet below, and a power bank.

## Safety rules (non-negotiable)
- Stay at least 2 m behind the yellow line. Never test on a platform edge or while a train is arriving.
- Stand where you don't block walkways, stairs or doors. Step aside for anyone.
- Don't follow the app's answer to board a train. Check with the board or staff as usual.

## Privacy
- Point the camera at the board only. If you record the screen, keep strangers' faces out of the frame, and blur any that appear before sharing.
- Record the phone screen (screen recording) rather than filming the station with a second camera where possible.
- RowSaathi stores nothing and uploads nothing. Your notes should hold only train numbers, platforms, times and conditions.

## The test (about 30 scans)
1. Stand where the main departure board is readable, about 4–8 m away.
2. Pick 10 trains shown on the board. For each, write the train number and the platform you can see (this is the truth).
3. For each train: type the number, tap Scan, hold steady up to 4 s. Write down what the app said: platform N, or which "could not" message. Do each train three times: 1× zoom, 2× zoom, and from a different angle.
4. Note conditions: LED or LCD board, day or night, glare, distance, crowd noise.
5. If the board changes while you scan (new platform or a train scrolls off), note it. That's exactly the case the app should refuse.

## What to log

| # | Train | Board PF | App said | Zoom | Distance | Board type | Light | Notes |
|---|---|---|---|---|---|---|---|---|
| 1 | | | | 1× / 2× | m | LED / LCD | day / night / glare | |

## What counts
- **Wrong answer:** the app announced a platform that differs from the board. This is the number that matters; it must be 0. If it ever happens, note everything about that scan.
- **Correct:** the app announced the platform shown on the board.
- **Refusal:** the app said it could not read safely. Refusals are expected on real LED boards (see below); note the message.

## What to expect
Tests on Wikimedia Commons photos of real Indian boards (docs/EXPERIMENTS.md) show RowSaathi now understands the common layouts (TRAIN NO. / TRAIN NAME / EXP. TIME / A/D / PF NO.) and the merged cells LED boards produce, with no wrong answers. But it often refuses when rows are packed tightly or LED digits are misread. Expect many refusals. Using 2× zoom and standing so 4–6 rows fill the screen should help. Report results honestly, refusals included.

## After
Copy your sheet into `bench/results/field-<station>-<date>.md`, with counts of correct, wrong and refused. Don't add photos of people.
