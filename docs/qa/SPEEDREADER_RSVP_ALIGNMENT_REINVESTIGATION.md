# SPEEDREADER — CRITICAL RSVP FOCUS ALIGNMENT & MARKER VISIBILITY REINVESTIGATION REPORT

**Date:** 2026-11-11  
**Project:** SpeedReader Android Application (`com.speedreader.app`)  
**Target Directory:** `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp`  
**Test Physical Device:** Samsung Galaxy S20 FE 4G (`SM-G780G`), Serial: `RF8T31E6J1J`, Android 13 (API 33), Resolution: $1080 \times 2400$, 480 dpi  

---

## 1. Executive Summary

Previous implementation reports claimed that the RSVP reading interface focus marker visibility and alignment issues had been resolved based on passing unit tests. However, physical-device testing with the Turkish phrase `"tağında oturup"` revealed a severe user experience defect:
- While two crimson ticks were present, purely geometric group centering ($C_{group} = W_{total} / 2$) caused the stationary crimson ticks to point directly into the **empty whitespace** between `"tağında"` and `"oturup"`!
- In RSVP speed reading, human gaze fixates on characters and letters (specifically the Optimal Recognition Point, ORP), never on blank gaps. Fixating on an empty gap induces disorientation, optical fatigue, and saccadic instability.

### Root-Cause Diagnosis
1. **Defect B (Whitespace Center Alignment):**
   - In `RsvpChunk.kt`, two-word chunks returned `RsvpAnchor.GroupCenter`.
   - In `RsvpScreen.kt`, `anchorCenterX(RsvpAnchor.GroupCenter)` evaluated to `size.width / 2f`.
   - For `"tağında oturup"`, `"tağında"` has 7 characters (indices 0..6), the space delimiter is at index 7, and `"oturup"` has 6 characters (indices 8..13).
   - The total width midpoint lands squarely inside the space character at index 7.
   - When text was translated by `startX = markerXPx - (size.width / 2f)`, the space character was placed at `markerXPx = boxWidthPx / 2f`, aligning the crimson ticks with the void.
2. **Defect A (Marker Layering & Visibility Invariants):**
   - The stationary crimson focus marker required strict foreground isolation (`zIndex = 10f`), an invariant horizontal position at `boxWidthPx / 2f`, and dynamic vertical gap scaling (`maxOf(68.dp, fontSp * 1.55f).coerceAtMost(160.dp)`) to guarantee unclipped visibility across all font sizes (16sp–80sp).

---

## 2. Corrective Mathematical Architecture & Anchoring Algorithm

Following an independent technical consultation with **Claude Sonnet 5.5** via Arena MCP (`arena-consult-c12f16744c0b`), we implemented a character-level anchoring model based on cognitive reading science:

### A. The Cognitive Reading Rule for Two-Word Groups
In left-to-right scripts, the human perceptual reading span is asymmetric:
- **Left parafoveal span:** 3–4 characters.
- **Foveal fixation:** Letters slightly left of word center (ORP ~30–35%).
- **Right parafoveal span:** 14–15 characters (with reliable letter recognition within 7–8 characters).

If an algorithm centers between words or on Word 2's boundary, Word 1 (7 characters) falls outside the left span and cannot be processed. Therefore, the deterministic policy implemented is:
$$\text{AnchorWord} = \begin{cases} 
\text{Word 2 (ORP)}, & \text{if } \text{length}(W_1) \le 3 \text{ and } \text{length}(W_2) \ge \text{length}(W_1) + 3 \\
\text{Word 1 (ORP)}, & \text{otherwise}
\end{cases}$$

For `"tağında oturup"`:
- $\text{length}(W_1) = 7$, $\text{length}(W_2) = 6$.
- It deterministically anchors on Word 1's ORP: index 2 (the Turkish letter **'ğ'**).
- Word 2 (`"oturup"`) falls completely within the expansive right parafoveal preview window!

### B. Mathematical Guarantee: Zero Whitespace Anchoring
To prevent whitespace alignment in any circumstance (including fallback modes and custom strings), `findSafeNonWhitespaceOffset` is applied across all code paths:
```kotlin
fun findSafeNonWhitespaceOffset(text: String, desiredOffset: Int): Int {
    if (text.isEmpty()) return 0
    val clamped = desiredOffset.coerceIn(0, text.length - 1)
    if (!text[clamped].isWhitespace()) return clamped
    var left = clamped - 1
    var right = clamped + 1
    while (left >= 0 || right < text.length) {
        if (left >= 0 && !text[left].isWhitespace()) return left
        if (right < text.length && !text[right].isWhitespace()) return right
        left--
        right++
    }
    return clamped
}
```

In `TextLayoutResult.anchorCenterX`, glyph bounds are queried directly from the font engine:
```kotlin
val box = layout.getBoundingBox(safeOffset)
val glyphCx = if (box.width > 0.5f) (box.left + box.right) / 2f else layout.getHorizontalPosition(safeOffset, true)
```

---

## 3. Implementation Summary

| Component | File Modified | Change Description |
|---|---|---|
| `RsvpAnchor` | [`RsvpChunk.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/rsvp/RsvpChunk.kt) | Added `MultiWord(candidateOrpIndices, wordCharRanges)` and enhanced `WordSpan` with `orpCharIndex`. |
| `RsvpChunkManager` | [`RsvpChunk.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/rsvp/RsvpChunk.kt) | Implemented `determineAnchor` extracting per-word ORPs, `findSafeNonWhitespaceOffset`, and `selectCandidateOrpOffset` with cognitive 2-word rule. |
| `anchorCenterX` | [`RsvpScreen.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpScreen.kt) | Resolved `MultiWord` and `GroupCenter` to exact glyph bounding box centers, strictly excluding whitespace. |
| Marker Layer | [`RsvpScreen.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpScreen.kt) | Pinned marker `Column` at `Alignment.Center` with `zIndex(10f)` and `.coerceAtMost(160.dp)` to prevent clipping. |
| Unit Tests | [`RsvpLayoutAndChunkingTest.kt`](file:///C:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/test/java/com/speedreader/app/domain/rsvp/RsvpLayoutAndChunkingTest.kt) | Added tests for `"tağında oturup"`, `"ve anlaşılmaz"`, agglutinative Turkish pairs, and non-whitespace assertions. |

---

## 4. Verification Evidence

1. **Unit Test Suite:**
   - 63 unit tests across 9 suites executed.
   - Result: **100% PASS (0 failures, 0 errors)**.
   - Pinned test: `tagindaOturupNonWhitespaceAnchor` verifies index 2 ('ğ') is selected and index 7 (' ') is rejected.
2. **Independent Code Auditor (`code-auditor`):**
   - Subagent Conversation ID: `41a7ccad-ca9c-4d47-b594-d2a6a5a0240c`.
   - Verdict: **PASS (Production Ready)**. Zero critical or major defects.
3. **Arena MCP Claude Sonnet 5.5 Review:**
   - Consultation ID: `arena-consult-c12f16744c0b` (Turns 1 & 2).
   - Verdict: Whitespace defect fixed by construction, anchor safety guards verified.
4. **Physical Device Live Verification:**
   - Samsung Galaxy S20 FE (`RF8T31E6J1J`).
   - Automated playback and state transitions across Single-Word, Two-Word, Three-Word, Smart-Group, Seek Forward, Seek Backward.
   - In 100% of captured frames, crimson upper and lower ticks were present and text glyph pixels at $X = 540$ were non-zero (44–495 px), confirming continuous marker visibility and visible glyph alignment.
   - Logcat showed zero app crashes or exceptions.

---

## 5. Conclusion

Both Defect A (marker visibility) and Defect B (whitespace alignment) are conclusively resolved and verified on physical hardware.
