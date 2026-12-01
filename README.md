# 🚀 SpeedReader

**Read books faster** — a Rapid Serial Visual Presentation (RSVP) reader for Android that flashes words one at a time at a fixed focal point.

## ✨ Highlights

- ⚡ **RSVP speed reading** — words flash one by one, you read without moving your eyes
- 🔤 **Auto Fit** — page font size fits automatically, oversized words split cleanly at word boundaries
- 🎯 **Focal alignment** — page-locked and dual focal modes
- 📖 **PDF & EPUB books** — open and read your own files
- 🧠 **Bionic reading** — highlighted word beginnings boost comprehension
- ⏱️ **Training & stats** — speed drills, exposure/reading-time statistics
- 👁️ **OCR** — extract text from images with ML Kit

---

**SpeedReader** is a **Jetpack Compose** Android app designed for **high-speed reading**. It shows book text one word at a time at a fixed focus point so you can read far faster than line-by-line.

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Architecture:** MVVM + Clean Architecture (data / domain / presentation)

## Features

- **RSVP reader** — words shown one at a time; adjustable speed (WPM), pause/resume, seek.
- **Auto Fit** — automatically picks the largest page font size supported by the words, splitting oversized multi-word groups at word boundaries.
- **Focal alignment** — page-locked and dual focal alignment modes.
- **Bionic typography** — highlights word beginnings to support reading.
- **Punctuation pauses** — sentence, comma and bracket-aware pauses (quote-normalized).
- **Reading statistics** — exposure/reading-time stats.
- **Training** — speed-reading drills and strategies.
- **Library** — manage books from device storage.
- **File formats** — `PDF` (PDFBox), `EPUB` (epublib), HTML-to-text parsing (jsoup).
- **OCR** — text recognition from images via ML Kit.
- **Persistence** — Room database + DataStore (preferences).

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language | Kotlin 1.9.24, JVM 17 |
| UI | Jetpack Compose (BOM 2024.02.00), Material 3, Navigation Compose, Coil |
| Architecture | Hilt (DI), KSP, MVVM + Clean Architecture |
| Data | Room 2.6.1, DataStore Preferences, DocumentFile |
| Parsers | pdfbox-android, epublib-core, jsoup |
| OCR | ML Kit Text Recognition 19.0.1 |
| Tests | JUnit 4, kotlinx-coroutines-test, Espresso, Compose UI Test |

## Requirements

- Android SDK — `compileSdk 34`, `minSdk 26`, `targetSdk 34`
- JDK 17

## Build & Test

```bash
# Build (debug)
./gradlew :app:assembleDebug

# Unit tests
./gradlew :app:testDebugUnitTest

# Lint
./gradlew :app:lintDebug

# All in one
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

> For isolated device tests (keeps existing on-device library data), add a `.devicecheck` package suffix to the debug build:
>
> ```bash
> ./gradlew :app:connectedDebugAndroidTest -PisolatedDeviceTests=true
> ```

## Project Structure

```
app/src/main/java/com/speedreader/app/
├── data/            # Data layer: local, parser, repository
├── domain/          # Domain layer: model, parser, reader, rsvp, statistics, training, usecase
├── di/              # Hilt modules
└── presentation/    # UI: dashboard, library, reader, rsvp, settings, statistics, training
```

## Documentation

All docs live under `docs/` — see [`docs/INDEX.md`](docs/INDEX.md) to get started.

- [`docs/CHANGELOG.md`](docs/CHANGELOG.md) — version changes
- [`docs/FEATURE_INVENTORY.md`](docs/FEATURE_INVENTORY.md) — feature inventory
- [`docs/QA_REPORT.md`](docs/QA_REPORT.md) — QA/test report
- [`docs/IMPLEMENTATION_REPORT.md`](docs/IMPLEMENTATION_REPORT.md) — implementation report

## License

No license information is included.