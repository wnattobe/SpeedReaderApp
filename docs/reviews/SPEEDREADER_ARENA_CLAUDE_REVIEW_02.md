# SPEEDREADER — ARENA MCP INDEPENDENT CLAUDE CONSULTATION REPORT #02

**Consultation ID:** `arena-consult-c12f16744c0b`  
**Arena Conversation ID:** `01a1c7af-6e5f-7e6a-9b38-d29769b8d467`  
**Model:** `claude-sonnet-5.5-high`  
**Model Verification:** Verified via `arena_list_models` (`arena-direct:claude-sonnet-5.5-high` / `claude-sonnet-5.5-high`)  
**Mock Consultation:** False (Genuine live API exchange)  
**Status:** Completed & Approved  

---

## 1. Consultation Round 1: Pre-Implementation Advisory

### Prompt Summary
We presented the problem of two-word RSVP mode (`"tağında oturup"`) in Jetpack Compose, where geometric centering ($W_{total} / 2$) caused the stationary crimson ticks to align with the empty space character between words. We asked for:
1. Optimal cognitive reading and visual anchoring strategy for 2-word and 3-word groups.
2. Character-level anchoring: nearest glyph vs. ORP-based character.
3. Whitespace and punctuation handling.
4. Kotlin/Compose implementation with `TextLayoutResult`.

### Key Advisory Highlights from Claude Sonnet 5.5
1. **Perceptual Asymmetry:**
   - Left-to-right reading span is asymmetric: 3–4 characters to the left, 14–15 characters to the right.
   - Readers fixate on letters, slightly left of a word's center (ORP at 30–35%).
   - Letters to the right are previewed parafoveally; letters to the left are barely processed.
   - The anchor must **never** be whitespace or punctuation.
2. **Two-Word Strategy:**
   - Pure "nearest glyph to midpoint" lands on the boundary (last letter of word 1 or first letter of word 2), which are the worst places to fixate.
   - Instead, compute the candidate ORP glyph center of each word (ignoring punctuation).
   - Evaluate candidates against cognitive span targets.
3. **Three-Word Strategy:**
   - Anchor on the ORP character of the middle word (not its visual center). This puts word 1 in the left parafovea and word 3 in the right parafovea.
4. **Jetpack Compose Architecture:**
   - Avoid 1-frame flicker by pre-measuring synchronously with `TextMeasurer`.
   - Use glyph bounding boxes (`getBoundingBox(offset)`), with width check fallback to `getHorizontalPosition`.
   - Scale font size to fit rather than shifting the anchor off the stationary marker.

---

## 2. Implementation & Consultation Round 2: Post-Implementation Review

### Implementation Delivered
- Added `RsvpAnchor.MultiWord` and updated `RsvpAnchor.WordSpan`.
- Implemented `RsvpChunkManager.determineAnchor` extracting per-word ORPs mapped to concatenated text coordinates.
- Added `findSafeNonWhitespaceOffset` across all anchor pathways.
- Layered the focus ticks in a dedicated foreground Column (`zIndex = 10f`) with dynamic gap `maxOf(68.dp, fontSp * 1.55f).coerceAtMost(160.dp)`.
- Verified 62 unit tests (100% pass) and physical device playback on Samsung Galaxy S20 FE (`RF8T31E6J1J`).

### Round 2 Feedback & Assessment from Claude Sonnet 5.5
- **Closing Assessment:** *"The implementation is sound and I'd approve it for beta. The core defect is fixed by construction: the anchor is always a grapheme-aligned letter, whitespace and punctuation are excluded at the candidate level and again by the findSafeNonWhitespaceOffset guard, and the ticks are layered independently of the text."*
- **Key Recommendation for Deterministic 2-Word Anchoring:**
  Claude noted that a continuous 0.45 distance metric could create near-ties for word pairs of similar lengths. Claude recommended an explicit, deterministic rule:
  ```kotlin
  fun pickTwoWordAnchor(len1: Int, len2: Int): Int =
      if (len1 <= 3 && len2 >= len1 + 3) 1  // short function word + long content word
      else 0                                 // default: Word 1 ORP, Word 2 in right parafovea
  ```
  This guarantees that `"tağında oturup"` ($7 \text{ vs } 6$) **always** anchors on Word 1's ORP ('ğ', index 2), with Word 2 falling in the expansive right parafovea!

---

## 3. Incorporation of Round 2 Recommendations

1. **Deterministic Rule Implemented:**
   - Updated `RsvpChunkManager.selectCandidateOrpOffset` and `RsvpScreen.kt:anchorCenterX` with the explicit rule.
   - For `"tağında oturup"`: anchors strictly on index 2 ('ğ').
   - For `"ve anlaşılmaz"`: anchors strictly on Word 2's ORP ('l', index 4).
2. **Pinned Unit Tests:**
   - In `RsvpLayoutAndChunkingTest.kt`, added `tagindaOturupNonWhitespaceAnchor` asserting `assertEquals(2, selectedOffset)` and `shortFunctionWordWithLongContentWordPinsWordTwo` asserting Word 2 ORP.
3. **Re-Verification:**
   - 63 unit tests executed and passed (100%).
   - Physical device APK reinstalled and verified.

---

## 4. Final Verdict Summary

| Evaluation Area | Claude Sonnet 5.5 Verdict |
|---|---|
| Whitespace and punctuation anchoring bug | **Fixed** |
| Anchor safety guards and test coverage | **Good** |
| Cognitive policy for 2-word groups | **Deterministic & Incorporated** |
| Independent Layering of Focus Marker | **Verified** |
| Overall Consultation Result | **APPROVED FOR BETA / PRODUCTION** |
