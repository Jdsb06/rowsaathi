# Performance report

All numbers are measured, with the device, build and sample size given. Targets from the proposal are listed separately and are **not** results.

## Device: Redmi Note 13 Pro+ 5G (23090RA98I), Android 16, debug build
| Metric | Measured | n | Source |
|---|---|---|---|
| Warm full-frame OCR, 1280×720 synthetic camera frames | p50 **150 ms**, p95 **280 ms** | 728 calls | ReplayBench test2 |
| OCR time per verified decision (pipeline D, excl. 250 ms frame spacing) | p50 681 ms, p95 1465 ms | 120 cases | ReplayBench test2 |
| Extra OCR calls for the strip reread | +0.49 calls/scan | 120 cases | C vs D |

A live scan cannot finish faster than three frames at ≥200 ms spacing plus one strip read. The expected best case is therefore about 0.6 s of capture plus about 0.5 s of OCR. Tap-to-result on the live camera has not been measured yet; it is pending the live session.

## Emulator (API 36 x86_64, software rendering) — not representative
Warm OCR p50 ≈ 460 ms, p95 ≈ 570 ms (n = 212). These numbers are only for comparing runs on the same host.

## Targets (from the proposal, not yet measured unless noted)
| Target | Status |
|---|---|
| Cold preview start ≤ 2.5 s | emulator `am start` TotalTime 2.48 s (emulator, not phone) |
| Warm OCR p95 ≤ 350 ms | **met in replay on phone: 280 ms** (live camera pending) |
| Clear scan p95 ≤ 3 s | pending (live) |
| Peak PSS < 250 MiB | pending (`dumpsys meminfo`) |
| ≥ 48/60 correct clear scans | replay 59/60 answerable (synthetic); live pending |
| 0 wrong announcements | replay 0/120 (synthetic, v2); live pending |
| Offline operation | bundled model; airplane-mode run pending |
