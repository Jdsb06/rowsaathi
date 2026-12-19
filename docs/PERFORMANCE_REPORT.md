# Performance report

All numbers are measured, with the device, build and sample size given. Targets from the proposal are listed separately and are **not** results.

## Device: Redmi Note 13 Pro+ 5G (23090RA98I), Android 16, debug build
| Metric | Measured | n | Source |
|---|---|---|---|
| Warm full-frame OCR, 1280×720 synthetic camera frames | p50 **150 ms**, p95 **280 ms** | 728 calls | ReplayBench test2 |
| OCR time per verified decision (pipeline D, excl. 250 ms frame spacing) | p50 681 ms, p95 1465 ms | 120 cases | ReplayBench test2 |
| Extra OCR calls for the strip reread | +0.49 calls/scan | 120 cases | C vs D |

A live scan cannot finish faster than three frames at ≥200 ms spacing plus one strip read. The expected best case is therefore about 0.6 s of capture plus about 0.5 s of OCR. Measured on the live camera (landscape build, board on a laptop screen, 47 answered scans): p50 621 ms, p95 1045 ms, slowest 2894 ms (`bench/results/live-laptop-screen-redmi.log`).

## Emulator (API 36 x86_64, software rendering) — not representative
Warm OCR p50 ≈ 460 ms, p95 ≈ 570 ms (n = 212). These numbers are only for comparing runs on the same host.

## Targets (from the proposal)
| Target | Status |
|---|---|
| Cold preview start ≤ 2.5 s | app start on the phone: median 876 ms (`am start` TotalTime, debug build); time to first preview frame not measured separately |
| Warm OCR p95 ≤ 350 ms | **met in replay on phone: 280 ms** (live p95 not measured separately) |
| Clear scan p95 ≤ 3 s | **met live: 1045 ms** (landscape build, 47 answered scans) |
| Peak PSS < 250 MiB | **met: 181.7–194.5 MB** while scanning, 5 scans (debug build, no board in view) |
| ≥ 48/60 correct clear scans | replay 59/60 answerable (synthetic, v2); live 47/55 |
| 0 wrong announcements | replay 0/360 (synthetic, v2–v4); live 0/70 (laptop screen) |
| Offline operation | bundled model, and the release APK has no INTERNET permission; a recorded airplane-mode run is still pending |

## Live app on the phone, no board in view (2026-12-17 09:53 IST, debug build)

Redmi Note 13 Pro+ 5G, Android 16, USB-powered, battery 85%. The camera faced a dark surface, so every scan correctly ended in `retry:FRAMING` at the 4 s deadline. This measures startup, memory and frame throughput. It does not measure recognition.

| metric | value |
|---|---|
| cold start (`am start -S -W`, TotalTime), 9 runs | 676–974 ms, median 876 ms |
| frames accepted per 4 s scan (gate ≥200 ms, one OCR call in flight) | 18–20 (about 4.75/s) |
| memory while scanning (`dumpsys meminfo` TOTAL PSS), 5 scans | 181.7–194.5 MB, no upward trend |
| Java heap during scanning | about 17 MB |
| deadline accuracy (tap → refusal) | 4052–4071 ms for a 4000 ms deadline |

The release build has not been measured yet. Installing it over the debug build needs an uninstall, because the two builds are signed with different keys. Tap→result figures with a board in view are in the table below.

## Live portrait and sideways, Redmi Note 13 Pro+, 19 Dec 2026 (debug builds, board on a laptop screen, about 50 cm)

| Build | Scenario | Result | Tap to result | Source |
|---|---|---|---|---|
| ADR-017/018, portrait | Clear board, 5 scans | 5 / 5 right, 0 wrong | 643–1365 ms | `bench/results/live/portrait-adr018-redmi.log` |
| same | Reordered rows, 5 scans | 5 / 5 right, 0 wrong | 687–2371 ms | same |
| same | Platform covered, 5 scans | 5 / 5 refused | about 4.06 s (the deadline) | same |
| ADR-021 (LED), held sideways | Real LED photo `r7_crop`, 5 scans | 3 right, 2 refused, 0 wrong | 1.6–1.9 s | ADR-021 |
| merged build (LED + Hindi), held sideways | same photo, train 14208, 11 scans | 2 right (both English), 9 refused, 0 wrong | 1.4 and 2.0 s for the two answers; `decide` step 106–295 ms per scan | `RowSaathiMetrics` log, ADR-020 |

The merged build adds a per-frame decision on a worker thread (the log's `decide` figure). A latency batch on clear synthetic boards has not been re-run on the merged build.
