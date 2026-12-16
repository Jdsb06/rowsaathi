# Privacy

- Camera permission only, requested at runtime. No location, storage, contacts, microphone or network permission is requested by app code (library-merged permissions are audited in the release checklist).
- Frames, OCR text and crops are held in memory only for the current scan, never written to disk or gallery, never uploaded by RowSaathi. Leaving the screen stops analysis.
- `allowBackup=false` and data-extraction rules exclude everything.
- ML Kit runs inference on device. Google's ML Kit terms say the SDK may send usage/performance metrics; we therefore claim **offline recognition**, not zero network traffic.
