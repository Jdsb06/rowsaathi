# Architecture

```mermaid
flowchart LR
  T[Train number<br/>5 digits] --> S
  C[CameraX frame<br/>1920x1080, follows the<br/>phone's rotation] --> O[Bundled ML Kit OCR<br/>words + boxes]
  O --> S{Strict geometry<br/>TRAIN / PF / TIME columns<br/>same tilt-corrected row}
  S -- no headings / LED lettering --> L{LED path: row from the typed number,<br/>digits reread by LedNet from pixels,<br/>must agree with ML Kit}
  L -- pair --> V
  L -- reject --> R
  S -- reject --> R[Refuse:<br/>scan again]
  S -- pair --> V{3 separate frames agree?<br/>platform never changes}
  V -- conflict / timeout --> R
  V -- agreed --> X[Cut strip from train-ID boxes only<br/>deskew, enlarge, reread]
  X -- mismatch --> R
  X -- match --> A[Pulse + offline voice<br/>+ enlarged real strip]
```

```
CameraX Preview ───────────────▶ PreviewView (FIT_CENTER) ◀── BoxOverlay (what OCR saw)
CameraX ImageAnalysis (KEEP_ONLY_LATEST, 1920×1080, rotation follows the phone)
   │  gate: not busy && ≥200 ms since last accepted frame, else close()
   ▼
MlKitReader (bundled Latin, rotation-aware)  →  OcrFrame{w,h,tokens[text,box],ts,ocrMs}
   ▼
core (pure Kotlin, JVM-tested)
   PairMatcher     header layout + exact train ID + same-row PF in PF column  → Candidate | Reject
   LedBoard+LedNet LED boards: row from the typed number, digits reread from pixels (ADR-021)
   Consensus       3 separate frames, same pair, stable geometry, ≤1.6 s     → Agreed | Reset | Changed
   StripCheck      band from train-ID boxes only → crop → 2nd OCR → must agree
   ▼
Output: haptic pulse · enlarged source strip · TTS "Board shows train 1 2 6 2 7, platform 6"
        or refusal "Platform unclear. Scan again."
```

Package layout (`app/src/main/java/org/rowsaathi/`):

| Package | Responsibility | Android types? |
|---|---|---|
| `ui` | Activity, overlay, accessible output | yes |
| `capture` | CameraX binding, frame gating, upright bitmaps | yes |
| `ocr` | ML Kit wrapper → `OcrFrame` | yes |
| `i18n` | English / हिंदी lines; the only place a platform enters a spoken sentence (`Lines.read`) | no |
| `core` | tokens, matcher, consensus, strip geometry, state | **no** (JVM unit tests) |

Data retention: frames, crops and results live only in memory for the active scan; nothing is written to disk; backup is disabled.
