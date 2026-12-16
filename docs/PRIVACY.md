# Privacy

- Camera permission only, requested at runtime. No location, storage, contacts, microphone or network permission is requested by app code (library-merged permissions are audited in the release checklist).
- Frames, OCR text and crops are held in memory only for the current scan, never written to disk or gallery, never uploaded by RowSaathi. Leaving the screen stops analysis.
- `allowBackup=false` and data-extraction rules exclude everything.
- ML Kit runs inference on device. The SDK's manifest asks for INTERNET to send optional usage metrics. **RowSaathi removes the INTERNET and ACCESS_NETWORK_STATE permissions** (ADR-011), so the installed app cannot open network connections. Release APK permissions: CAMERA, VIBRATE.
