# Development log

Times are IST.

## 2026-12-16 23:49 → 2026-12-17
- Environment audit: Ubuntu 26.04, JDK 25, 8 cores, 14 GiB RAM, KVM available. No Android SDK installed, no phone attached over adb.
- Installed Android SDK in user space (`~/Android/Sdk`, no sudo): platform 36, build-tools 36.0.0, platform-tools 37.0.3, emulator + API 36 x86_64 image. Note: cmdline-tools 21's new native launcher failed on this network (broken IPv6 route), so cmdline-tools 20.0 (Java sdkmanager) is used with IPv4 preferred.
- Created project (ADR-001…005). First build: `./gradlew assembleDebug` → BUILD SUCCESSFUL (7 m 28 s cold, dependency download included). Debug APK 54.0 MB (all ABIs, unminified).
- Milestone 1 code: CameraX preview + gated analysis → bundled ML Kit → word boxes overlay, exact-match highlight of the target train, OCR latency p50 readout.
