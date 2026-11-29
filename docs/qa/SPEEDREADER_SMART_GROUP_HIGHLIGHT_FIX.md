# SpeedReader — Smart Group RSVP ORP Highlight & Unified Anchor Fix

## 1. Executive Summary

This engineering document records the diagnosis, architecture, implementation, and verification of the RSVP focus alignment and focal glyph highlight fix for the Android **SpeedReader** application (`com.speedreader.app`).

### Problem Statement
In Single Word RSVP mode (e.g. `"kendine"`), the Optimal Recognition Point (ORP) character `'n'` was visibly highlighted in crimson (`0xFFFF5252`) and precisely aligned with the stationary crimson focus marker ticks ($X = \text{boxWidth} / 2$).

However, in Smart Group RSVP mode (e.g. `"kendine kıkırdar."`), previous behavior displayed both crimson ticks, but all text appeared in plain white—the focal character was completely unhighlighted, leaving the reader with no focal anchor point within the multi-word group.

---

## 2. Root Cause Analysis

### A. The Disjoint Styling Logic in `RsvpScreen.kt`
In `RsvpScreen.kt`, `buildRsvpAnnotatedString` previously contained the following conditional check:
```kotlin
// PREVIOUS FLAWED IMPLEMENTATION:
if (anchor is RsvpAnchor.OrpChar && joinedText.isNotEmpty()) {
    val idx = anchor.charIndex.coerceIn(0, joinedText.length - 1)
    if (!joinedText[idx].isWhitespace()) {
        addStyle(SpanStyle(color = orpColor), idx, idx + 1)
    }
}
```
Because Smart Group mode generates `RsvpAnchor.MultiWord` (or `RsvpAnchor.WordSpan` for 3-word chunks), `anchor is RsvpAnchor.OrpChar` evaluated to `false`. Consequently, no `SpanStyle` was applied, rendering all characters in default white.

### B. Divergent Positioning vs Highlighting Source of Truth
Previously, anchor character index calculation and text layout bounding box calculations were bifurcated:
- `determineAnchor` computed character offsets, but different anchor classes exposed different fields (`charIndex`, `startChar`, `ranges`, `middleOrpIndex`).
- `anchorCenterX` in `RsvpScreen.kt` relied on heuristics like `findNearestVisibleGlyphToMidpoint` or manual midpoint searches, which could drift by 1–2 characters from what was actually highlighted.
- Non-BMP characters (surrogate pairs) or decomposed Unicode characters (NFD combining marks like `c` + `\u0327` for `ç`) risked being split by naive 1-char indexing (`idx + 1`).

---

## 3. Architecture: The Unified Focal Glyph Model

To guarantee mathematical consistency between what is highlighted and what is aligned to the stationary ticks, a single source of truth was introduced: `RsvpFocalGlyph`.

### 1. `RsvpFocalGlyph` Data Definition
```kotlin
data class RsvpFocalGlyph(
    val startIndex: Int,
    val endExclusive: Int,
    val selectedCharacter: String = ""
)
```

### 2. Universal Anchor Integration
Every variant of `RsvpAnchor` now guarantees access to `val focalGlyph: RsvpFocalGlyph`:
- `RsvpAnchor.OrpChar(charIndex, focalGlyph)`
- `RsvpAnchor.WordSpan(startChar, endCharExclusive, orpCharIndex, focalGlyph)`
- `RsvpAnchor.MultiWord(candidateOrps, ranges, selectedFocalIndex, focalGlyph)`
- `RsvpAnchor.GroupCenter(focalGlyph = RsvpFocalGlyph(0, 0, ""))`

### 3. Unified Rendering Pipeline
1. **Annotation Pipeline (`buildRsvpAnnotatedString`)**:
   Instead of checking for `OrpChar`, the function targets `anchor.focalGlyph` regardless of whether the chunk is Single Word, Smart Group, Two-Word, or Three-Word:
   ```kotlin
   val glyph = anchor.focalGlyph
   if (glyph.startIndex in joinedText.indices &&
       glyph.endExclusive <= joinedText.length &&
       glyph.startIndex < glyph.endExclusive
   ) {
       val focalSlice = joinedText.substring(glyph.startIndex, glyph.endExclusive)
       if (focalSlice.isNotBlank()) {
           addStyle(
               style = SpanStyle(color = orpColor),
               start = glyph.startIndex,
               end = glyph.endExclusive
           )
       }
   }
   ```
2. **Layout Alignment Pipeline (`anchorCenterX`)**:
   The bounding box center of `anchor.focalGlyph` is derived directly from Compose `TextLayoutResult`:
   ```kotlin
   val glyph = anchor.focalGlyph
   if (glyph.startIndex in 0 until layoutResult.layoutInput.text.length) {
       val boxA = layoutResult.getBoundingBox(glyph.startIndex)
       val lastUnit = (glyph.endExclusive - 1).coerceIn(glyph.startIndex, layoutResult.layoutInput.text.length - 1)
       val boxB = layoutResult.getBoundingBox(lastUnit)
       return (minOf(boxA.left, boxB.left) + maxOf(boxA.right, boxB.right)) / 2f
   }
   ```
3. **Unicode Grapheme Boundary Guarantee**:
   `BreakIterator.getCharacterInstance()` is used in `RsvpChunkManager.getGraphemeClusterLength` to prevent splitting surrogate pairs or decomposed Turkish combining marks.
4. **Blank/Empty Token Fallback**:
   If words list is empty or joined text is blank, `determineAnchor` immediately returns `RsvpAnchor.GroupCenter` with safe zero coordinates, preventing out-of-bounds exceptions.

---

## 4. Modified Files

| File | Changes Made |
|---|---|
| [`RsvpChunk.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/rsvp/RsvpChunk.kt) | Added `RsvpFocalGlyph`; updated `RsvpAnchor` hierarchy; added `getGraphemeClusterLength`; unified anchor calculation in `determineAnchor`; added blank/empty checks. |
| [`RsvpScreen.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpScreen.kt) | Removed `if (anchor is RsvpAnchor.OrpChar)` restriction in `buildRsvpAnnotatedString`; aligned `anchorCenterX` to use `anchor.focalGlyph` bounding box; cleaned obsolete helpers. |
| [`RsvpLayoutAndChunkingTest.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/test/java/com/speedreader/app/domain/rsvp/RsvpLayoutAndChunkingTest.kt) | Added 12 new comprehensive unit test cases covering single word, smart group, surrogate pairs, NFD combining marks, blank tokens, punctuation tokens, numeric tokens, and quoted strings. |

---

## 5. Verification Summary

- **Unit Tests**: 74 unit tests in `com.speedreader.app.domain.rsvp` and related suites passed (100% pass rate).
- **External Independent Consultation**: Claude Sonnet 5.5 high via Arena MCP reviewed architecture in Round 1 and verified edge-case safety in Round 2 (Status: PASS).
- **Independent Code Auditor**: Verified zero regressions, read-only safety, and edge-case resilience (Status: PASS).
- **Physical Device QA**: Verified on Samsung Galaxy S20 FE (`RF8T31E6J1J`) with 16 captured frames across Smart Group, Two-Word, Three-Word, Single-Word, and Seek operations. Ticks remained stationary ($X = 540\text{ px}$) and focal character `'n'` in `"kendine kıkırdar."` was detected with 100% crimson pixel verification.
