Fix the 4 critical bugs below without breaking the existing architecture or saved user reading positions. Add the corresponding unit/UI tests and verify that all tests pass:

### 1. Auto Fit timeout hidden advancement & seek deadlock
- Update `SpeedReadingEngine.kt` (`runPlaybackLoop`, `awaitPlanCoverage`, `seekTo`, `setTypographyPlans`) together with the render gate in `RsvpScreen.kt`.
- Have the engine publish the active chunk alongside its display state (`planned`, `waiting`, `fallback`).
- Scope plan waits and results to a document + position revision; ensure `seekTo()` immediately cancels any stale wait.
- When a plan times out, ensure `RsvpScreen` renders the existing fallback display before playback resumes; indices must never advance through hidden text.
- Extend `SpeedReadingEngineTimingTest` with tests for: seeking during a plan wait, stale plan arrival after document replacement, and pause/resume at a timeout. Add a screen-level test verifying fallback text is visible before its index advances.

### 2. Words-read calculation in statistics (`ReadingSessionTracker.kt`)
- Fix `wordsRead = abs(endIndex - startIndex)` in `finishSession()`. Forward/backward scrubs and seeks must not count as words read; track actually completed exposures instead.
- Prevent `isPlaying` during plan waits (`waiting` state) from skewing reading time and session statistics.

### 3. Performance: synchronous ETA scan in composition & per-frame Guide weights
- Move `ReadingTimeEstimator` work out of Compose composition (precompute/cache cumulative costs off the main thread when loading the document or changing timing settings so lookups are O(1)).
- Remove per-frame weight recomputation in `ReadingGuide.kt` (`cursorAt`); cache cumulative weights inside `ReadingGuidePlan`.

### 4. Grapheme safety & wrapped-word splitting
- Make `ORPCalculator.calculateORPIndex()`, `RsvpChunkManager.determineAnchor()`, and `RsvpScreen.nearestVisibleGlyphToCenter()` grapheme-safe so they never split UTF-16 surrogate pairs, emojis, or decomposed Turkish characters.
- Fix `ReadingGuidePlanBuilder` so a single token wrapped across visual lines is mapped to its canonical token ID and not counted as two separate words.

### 5. Documentation (Known Issues & Future Roadmap)
Update the existing roadmap/issues file in the repo, or create `docs/KNOWN_ISSUES_AND_ROADMAP.md` if none exists, organizing the deferred items under two sections:
- **Known Issues / Technical Debt (Short-Term):**
  - Abbreviation and punctuation inconsistency between the chunker and `SmartPauseCalculator` (`örn.`, `av.`, `3.14.`) -> Shared immutable boundary analysis model alongside `ParsedDocument`.
  - Unifying timing policy across `SpeedReadingEngine`, `ReadingTimeEstimator`, and `ReadingGuide`.
  - `PdfTextReflow.buildParagraphs()` hyphen-rejoining edge cases and page-only vs. full-book extraction discrepancies.
- **Future Enhancements (Mid/Long-Term):**
  - Dynamic-programming phrase-aware Smart Group scoring (preserving pairs like `12 km`, `bir kitap`, and respecting clause breaks).
  - Context-sensitive dwell times (numeric density, unfamiliar terms, combined sentence/paragraph hold calibration).
  - Session-level adaptive pacing (personalization) backed by reliable exposure and comprehension signals.

Keep changes clean and modular, and provide a summary of modified files and test results at the end.
Modernize the app's visual design and reading ergonomics without altering the core playback engine, timing logic, or breaking existing tests.

First inspect the screens, theme/color system, and typography setup under `presentation/`, then implement the following improvements:

1. **Reading-First Minimalism (RSVP & Line Reader):**
  - Smoothly fade out distracting top/bottom chrome when playback starts, and restore controls with a single tap.
  - Refine the RSVP fixation marker and ORP highlight with comfortable, high-legibility contrast ratios (WCAG AA+) across all themes (light, dark, sepia/AMOLED if present).
  - Consolidate WPM, remaining time (ETA), and reading progress into a clean, glanceable bottom bar.

2. **Ergonomic Controls & Micro-Interactions:**
- Align speed +/-, previous/next sentence, and play/pause controls for comfortable one-handed thumb reach.
  - Streamline the settings bottom sheet/panel so frequently adjusted options (chunk mode, pause intensity, Auto Fit) are quick to access with immediate visual feedback.

3. **Library & Statistics Screens:**
- Improve book card hierarchy with clearer progress indicators, format badges (EPUB/PDF), and a prominent resume action.
  - Standardize spacing, corner radii, and Material 3 color roles in a single theme layer for visual consistency.

Start with a brief plan listing the files you will modify, then apply the changes and verify that the build and all unit/UI tests pass.