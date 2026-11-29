# Changelog

This project did not have a prior changelog in `docs/` when this file was created. The current Android metadata reports version `1.0` (`versionCode` 1); release entries below are documentation-only and do not change the Android metadata. Dates are omitted until a release is cut.

## [1.2.0] — Unreleased

### Changed
- RSVP playback rhythm is now independent of background typography preparation: adding or refreshing a page plan no longer restarts the active group's display time.
- Auto Fit playback waits at a page whose plan is not ready yet instead of advancing through invisible text; the reader shows an explicit "Sayfa hazırlanıyor…" state.
- Display timing is deadline/remaining-duration based on a monotonic clock. Pausing preserves the leftover time of the active group, and a WPM change rescales that leftover time to the new pace instead of restarting or skipping the group.
- Sentence and clause pauses now use the same quote/bracket-normalized token, so `«geldi,»`, `"geldi,"` and `'geldi;'` pause like unquoted punctuation. Coefficients and abbreviation/decimal handling are unchanged.
- The page planner measures each contiguous subgroup once (the full-group layout is reused as the group's own measurement), removing the duplicate original-group measurement.
- A page-plan preparation failure is logged and keeps the explicit waiting state instead of crashing the reader or rendering an unplanned fallback layout.

### Preserved
- Page-locked Auto Fit, oversized-group splitting, exact token/punctuation preservation, manual font size, both focal alignment modes, bionic typography, existing WPM and punctuation coefficients, background page preparation, pause/resume and seek.

### Verification
- `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon` succeeded: 14 suites, 117 tests, no failures/errors/skips; lint completed with 35 warnings and 6 informational findings.
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (29,638,337 bytes; SHA-256 `6fd318657c28d9766d81263e4ed383e6b6b6868f632db710936fabf5220c8f6e`).
- Samsung S22 playback rhythm, page-boundary waiting, pause/resume feel and quoted-punctuation timing are **NOT VERIFIED**; no ADB or Mobile-MCP tests were run.

## [1.1.0] — Unreleased

### Changed
- RSVP Auto Fit now prioritizes the largest page font size supported by the individual words on that page, splitting oversized multi-word playback groups at word boundaries before shrinking the page size.
- Plans record the word groups that limit a page's font size, while preserving source tokens and punctuation.

### Verification
- `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon` succeeded: 12 suites, 96 tests, no failures/errors/skips; lint completed with 34 warnings and 6 informational findings.
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (29,385,265 bytes; SHA-256 `fef3bcb1281201411d0312a550698c7b41a7483618203477ed7e97afb642a7c1`).
- Samsung S22 visual and ergonomic verification has not been performed.
