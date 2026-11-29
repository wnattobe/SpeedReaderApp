# SpeedReader — RSVP Feature Logic Handoff

> **Purpose of this document:** A complete, source-accurate description of how the RSVP (Rapid
> Serial Visual Presentation) speed-reading feature works, written so another AI can review the
> design for **logic errors and possible improvements**. Everything below was extracted directly
> from the source files listed. Code identifiers are kept verbatim (settings values are Turkish
> UI strings — translations are given inline).

---

## 1. What the feature does

The user opens a book (EPUB or PDF) in RSVP mode. Words of the document are presented one group
at a time in the center of the screen, at a configurable speed (100–1000 WPM). A stationary
vertical focus marker sits at the horizontal center; the "ORP" (Optimal Recognition Point) glyph
of each group — or a chosen optical-center glyph in group modes — is aligned exactly onto this
marker, so the eye never has to move. Playback is word-index-driven: the engine holds a single
integer `currentWordIndex` into the parsed document and advances it over time.

User-visible settings:

| Setting | Values (Turkish UI strings) | Meaning |
|---|---|---|
| WPM | 100..1000 slider | Base words-per-minute |
| Chunk mode (`rsvpChunkModeFlow`) | `Tek Kelime`, `İkili`, `Üçlü`, `Akıllı Grup` | 1 / 2 / 3 words / "Smart Group" (variable 1–3 words, ≤18 chars) |
| Alignment mode (`rsvpAlignmentModeFlow`) | `Öbek merkezi`, `Odak harfi` | "Group center" (visual glyph nearest the group's optical center) vs. "Focus char" (deterministic ORP anchor) |
| Smart pause (`rsvpSmartPauseLevelFlow`) | `Kapalı`, `Hafif`, `Normal`, `Belirgin` | Extra delay on punctuation (off / light / normal / strong) |
| Long word delay (`rsvpLongWordDelayFlow`) | bool | Extra delay proportional to word length |
| Paragraph delay (`rsvpParagraphDelayFlow`) | `Kapalı`, `Kısa`, `Normal`, `Uzun` | Extra pause after paragraph end (off / 1.5× / 2.5× / 4.0× base delay) |
| Font size mode (`rsvpFontSizeModeFlow`) | `Manuel`, `Otomatik Sığdır` | Manual 16–80 sp, or "Auto Fit" (page-locked computed size) |
| Font family / bionic level / skip amount | … | Styling and ±N skip buttons |

---

## 2. File map

```
app/src/main/java/com/speedreader/app/
├─ domain/model/ParsedDocument.kt          # flat word list, binary-search lookup, normalized() removes index gaps
├─ domain/rsvp/
│  ├─ SpeedReadingEngine.kt                # playback loop, state, plan gating (597 lines)
│  ├─ EngineConfig.kt                      # immutable per-step snapshot of WPM / pauses / chunk mode
│  ├─ RsvpPlaybackTiming.kt                # RsvpClock, RsvpGroupTiming (leftover-time model)
│  ├─ RsvpChunk.kt                         # RsvpChunk, anchors (ORP), RsvpChunkManager (chunking + optical centering)
│  ├─ SmartPauseCalculator.kt              # per-word delay multipliers
│  ├─ ORPCalculator.kt                     # single-word ORP index rule
│  ├─ RsvpTypography.kt                    # page plans, auto-fit font size math
│  └─ ReadingTimeEstimator.kt              # remaining-time / finish-time estimate
├─ presentation/rsvp/
│  ├─ RsvpScreen.kt                        # Compose UI, per-page typography planning, marker, controls (1158 lines)
│  └─ RsvpViewModel.kt                     # document loading, settings wiring, progress saving
└─ presentation/reader/PaginationEngine.kt # EPUB pagination (defines "pages" for EPUB)

Tests: app/src/test/.../domain/rsvp/ (SmartPauseCalculatorTest, RsvpGroupTimingTest,
RsvpLayoutAndChunkingTest, SpeedReadingEngineTimingTest, ReadingTimeEstimatorTest, ReadingProgressTest,
RsvpIndexingAndSeekTest)
```

---

## 3. Data model

`ParsedDocument`:

- `sections: List<ParsedSection>` — each section has `words: List<ParsedWord>` where every word
  carries a **global index** (`globalIndex`) into the whole document. For PDF, `sectionIndex` /
  `sourcePage` is the real PDF page; for EPUB it is a chapter index and `sourcePage = -1`.
- `totalWords: Int`, `paragraphEndWordIndices: Set<Int>` — set of global indices whose word ends a
  paragraph (used for paragraph delays and for chunk boundaries).
- `getWordAt(index)` resolves the flat index by binary-style scan over sections (linear search over
  sections, index into the section's word list).

So the whole book is a contiguous global word array `[0, totalWords)`. Note there can be **gaps**
between sections' word ranges (or empty sections); `getWordAt` returns `null` for indices inside a
gap.

---

## 4. Chunking — `RsvpChunkManager.computeChunk(document, startIndex, chunkMode)`

A `RsvpChunk(startIndex, words, endExclusiveIndex)` is the group displayed for one step. The next
step starts at `endExclusiveIndex`. All modes except `Tek Kelime` refuse to cross sentence or
paragraph boundaries (checked via `paragraphEndWordIndices` and `isSentenceEnding`, a regex
`.*[.!?…]["'’‘”»)\]}]*$` plus a Turkish abbreviation whitelist: dr., prof., vb., vs., sn., …).

- **`Tek Kelime` (single word):** chunk = exactly one word, `endExclusiveIndex = startIndex + 1`.
- **`İkili` / `Üçlü` (fixed 2/3):** accumulate words until target size; break early if the word just
  added ends a sentence or paragraph (note: the boundary word itself *is included* in the chunk).
- **`Akıllı Grup` (Smart Group):**
  1. If the first word is ≥11 letters, ends a sentence, or is a paragraph end → display it **alone**.
  2. Otherwise greedily add words while total chars (incl. spaces) ≤ **18** and word count ≤ **3**.
  3. Break if the previous word was a clause end (`, ; : — –` + optional closing quotes) and the
     group already has ≥2 words; break after adding a sentence-ending word or a paragraph-end word.
- Degenerate inputs (empty doc, index out of range, blank word) fall back to a single-word chunk.

---

## 5. Timing model

### 5.1 Per-step duration — `SpeedReadingEngine.chunkDisplayDurationMs`

```
baseDelayMs = 60_000 / WPM            (Long, truncated)
for each word i in chunk:
    mult = SmartPauseCalculator.getDelayMultiplier(word, nextWord, pauseLevel, longWordDelay, paraLevel)
    finalDelay += max(baseDelayMs, baseDelayMs * mult)   // mult ≥ 1 always, so effectively baseDelayMs * mult
if any word of the chunk is in paragraphEndWordIndices:
    finalDelay += baseDelayMs * getParagraphDelayMultiplier(paraLevel)   // 1.5 / 2.5 / 4.0, 0 if Kapalı
```

`SmartPauseCalculator.getDelayMultiplier` (punctuation is detected on the token with trailing
closing quotes/brackets trimmed, so `geldi."` counts as `geldi.`):

- ellipsis: +0.35 / +0.70 / +1.15 (Hafif / Normal / Belirgin)
- sentence end `. ! ?` (unless decimal like "3.14" or abbreviation: dr, prof, doç, vb, vs, örn, bkz, sn, sf, no, etc.):
  +0.30 / +0.65 / +1.10
- clause end `, ؛`: +0.12 / +0.25 / +0.45
- clause end `; : — –`: +0.20 / +0.40 / +0.70
- long-word extra (only if enabled), based on letters+digits count: ≤5 → 0; 6–9 → +0.08·(len−5);
  10–14 → +0.32 + 0.04·(len−9); >14 → +0.52
- total multiplier clamped to **[1.0, 3.5]**.

So a chunk's duration = sum of per-word durations (a 3-word group displays ≈ 3× as long as a single
word). This is deliberate: it keeps the effective words-per-minute consistent across chunk modes.

### 5.2 The leftover-time model — `RsvpGroupTiming` (no coroutines, virtual-clock testable)

State: `contentKey` (identity of displayed group: `documentGeneration + startIndex +
endExclusiveIndex + chunkMode`), `timingKey` (the 4 timing settings), `durationMs`, `remainingMs`,
`segmentStartMs`, `segmentRunning`.

- `startSegment(contentKey, timingKey, fullDuration)`:
  - **New group** → `remaining = fullDuration` (fresh display).
  - **Same group, same timing** → `freezeSegment()` first (subtract elapsed wall time), then keep
    the remaining budget. This is how *cache-only typography plan updates* and loop restarts do not
    restart or lengthen the display.
  - **Same group, changed timing (e.g. WPM slider)** → keep the *fraction* of the group already
    consumed (`fraction = remaining_old / duration_old`), then `remaining = fraction × duration_new`.
    The reader stays mid-group and the leftover is rescaled, not restarted and not skipped.
- `freezeSegment()`: subtracts `now − segmentStartMs` (clamped) from `remaining`; idempotent.
- `reset()`: forgets the group (used on seek / document change / chunk-mode change) so the next
  group gets its full duration.
- Clock is `System.nanoTime()/1e6` in production (monotonic; wall-clock changes never distort
  display), injectable virtual clock in tests.

### 5.3 The playback loop — `SpeedReadingEngine.play()`

Engine state: `document`, `documentGeneration` (incremented on `setDocument`/`clearDocument`),
`currentWordIndex: StateFlow<Int>`, `currentChunk`, `currentWord`, `isPlaying`, `waitingForPlan`,
`currentPdfPage`, `currentSectionTitle`, cached `typographyPlans`, `readingJob`, two **conflated**
channels `settingsChanged` and `plansChanged`.

```
play():
  if index >= totalWords → restart from 0
  if readingJob active → return (idempotent)
  isPlaying = true
  launch on playbackScope (Dispatchers.Default + SupervisorJob), loop while active && isPlaying:
    1. if needsPlanFor(index) && !hasPlanCoverage(index) → awaitPlanCoverage(index); continue
    2. updateCurrentWord()  → recomputes chunk for the current index (see 5.4); null → pause
    3. contentKey = (generation, chunkStart, chunkEnd, chunkMode)
       fullDelay = chunkDisplayDurationMs(...)
       displayMs = groupTiming.startSegment(contentKey, stepTiming, fullDelay)
    4. if displayMs > 0:
         elapsed = withTimeoutOrNull(displayMs) { settingsChanged.receive() } == null
         groupTiming.freezeSegment()
         if (!elapsed) continue      // a setting/seek/plan signal arrived → loop re-reads state
       else: freezeSegment()  (zero-length group, e.g. all-multiplier edge case)
    5. if document changed or index changed meanwhile → continue
    6. next = chunk.endExclusiveIndex
       if next >= totalWords → index = totalWords; pause; break
       if needsPlanFor(next) && !hasPlanCoverage(next) → awaitPlanCoverage(next); continue   // page boundary
       index = next
```

Interruption semantics:

- `applySettings(...)`, `setWpm(...)`, `seekTo(...)`, `setTypographyPlans(...)` (when the displayed
  chunk actually changed), `pause()` all `trySend` into `settingsChanged` / `plansChanged`
  (conflated ⇒ at most one pending signal; the loop drains one per step).
- **`seekTo(i)`**: clamps `i` to `[0, totalWords−1]`, `groupTiming.reset()` (new group gets full
  duration), recomputes chunk, and — if playing — signals so the running wait is cut short and the
  new chunk starts immediately. Playback continues after seek (skip buttons, sliders).
- **`skipWords(±n)`** = `seekTo(index ± n)`; **`seekToPreviousSentence`** scans backwards from
  `index−2` for a word ending in `. ! ?` and seeks to `thatIndex + 1` (0 if none found);
  **`seekToNextSentence`** scans forward from `index` for such a word and seeks to `i + 1`
  (`totalWords − 1` if none found).
- **`pause()`**: freezes leftover time first (so resume continues the same group with its remaining
  budget), `isPlaying = false`, cancels and nulls `readingJob`, signals both channels.
- **`play()` at end of document** restarts from index 0 (button is never "dead").
- Chunk-mode change (`applySettings`) clears `typographyPlans` and `groupTiming.reset()` because
  chunk identity changes shape.
- Document change (`setDocument`) bumps `documentGeneration` (part of `contentKey`), resets plans
  and timing, sets the start index.

### 5.4 `updateCurrentWord()` — chunk resolution and context

1. Finds the section containing the current index (scan over `sections` by word ranges) → updates
   `currentPdfPage` (real page for PDF) and `currentSectionTitle`.
2. Picks the cached page plan whose `pageRange` contains the index. If a planned chunk covers the
   index but does not start at it (e.g. playback resumed mid-group after process death), it builds
   a **trimmed chunk**: same `endExclusiveIndex`, words dropped from the front
   (`planned.words.drop(index − planned.startIndex)`). Otherwise falls back to
   `RsvpChunkManager.computeChunk(doc, index, chunkMode)`.
3. Sets `currentChunk` and synthesizes `currentWord = ParsedWord(chunk.text, chunk.startIndex)`
   (UI consumes `currentChunk.words` normally; `currentWord` is a fallback).

### 5.5 Typography plan gating (Auto Fit mode only)

The UI (§7) computes, per *page*, a `RsvpPageTypographyPlan(pageRange, fontSizeSp, chunks,
fontSizeLimiters)`. The engine only knows:

- `setTypographyPlans(plans)` — cache. If the plan list is unchanged, no-op. If the *displayed*
  chunk changed as a result, signal `settingsChanged` (re-time the new group); a cache-only update
  (next page finished in background) must **not** restart the active group — `contentKey` equality
  in `RsvpGroupTiming` guarantees that.
- `setPagePlanRequirement(required, pageRanges)` — declares which pages the UI actually plans.
  `needsPlanFor(i)` = required ∧ i inside a declared range. `hasPlanCoverage(i)` = some plan's range
  contains i **and** one of its chunks contains i.
- `awaitPlanCoverage(index)`: sets `waitingForPlan = true`, loops on `plansChanged.receive()` until
  covered / paused / cancelled, then clears the flag. Playback *holds* on the current group at page
  boundaries instead of advancing into unplanned text (no words are silently skipped while the
  background planner works; UI shows "Sayfa hazırlanıyor…").

If font-size mode is not "Otomatik Sığdır", the UI calls
`setPagePlanRequirement(false, [])` + `setTypographyPlans([])` and chunks come straight from
`computeChunk`.

---

## 6. ORP / focal anchoring — what sits on the marker

`RsvpChunkManager.determineAnchor(words, chunkMode, orpCalculator)` returns an `RsvpAnchor` whose
`focalGlyph(startIndex, endExclusive, selectedCharacter)` identifies the grapheme cluster to place
on the marker.

- **Single word** (or mode `Tek Kelime`): `ORPCalculator.calculateORPIndex(word)`:
  considers only letters/digits (leading quotes ignored); rule by clean length: 1–2 → 0, 3–5 → 1,
  6–7 → 2, 8–9 → 3, 10–13 → 4, >13 → 4 (capped). Mapped back to the raw string index. This rule is
  intentionally preserved unchanged.
- **3-word groups**: middle-word ORP is preferred **iff** it is within 2 chars (weighted) of the
  optical center; otherwise the optical result wins. (`WordSpan` anchor.)
- **All multi-word groups**: **Optical Group Centering V2** (`findOpticalFocalIndex`):
  - Each character gets a width weight: `i ı l j f t r ! ' . : , ; | 1 → 0.55`, `m w M W % @ O Q D G B → 1.35`,
    space → 0.55, others → 1.0.
  - Computes running optical positions, visible bounds `[L, R]`, center `C = (L+R)/2`.
  - Eligible candidates = non-whitespace chars, excluding *boundary punctuation* (punctuation with
    whitespace on either side, e.g. sentence-ending dots and opening/closing quotes at word edges).
  - Cost = `|glyphCenter − C| − 0.75·(isWordORP) + 0.5·(non-alphanumeric)`; minimum wins.
- Whitespace safety: `findSafeNonWhitespaceOffset` expands left/right to the nearest visible glyph.
- Grapheme safety: `getGraphemeClusterLength` uses `java.text.BreakIterator` so combining marks,
  decomposed Turkish diacritics, and surrogate pairs are never split.
- **Alignment mode "Öbek merkezi" (group center)**: the UI additionally *measures* the rendered
  string and picks the visible glyph whose bounding-box center is nearest to the visual center of
  the whole phrase (`nearestVisibleGlyphToCenter`), overriding the analytic anchor. In "Odak harfi"
  mode the deterministic anchor above is used directly.
- Placement: `textStartX = markerXPx − focalGlyphCenterPx` (measured from the actual text layout via
  `anchorCenterX`), **no edge clamping** — the marker always shows the true focal glyph even if the
  group overflows the viewport edges (manual mode shows an "use Auto Fit" hint instead).

Bionic text (`BionicTextBuilder`, levels 30/50/70 %) bolds the first fraction of each word; the
focal glyph range is additionally colored `#FF5252` (red). The annotated string is built from the
**joined** chunk text, so anchor indices are char offsets in the joined string (single spaces
between words).

---

## 7. UI layer — `RsvpScreen.kt`

### 7.1 Page ranges
- **PDF:** one range per section (`sections[i].words` span). Each section = a real PDF page.
- **EPUB:** ranges from `dynamicPages` (PaginationEngine pagination at the current *reader* font
  size — RSVP reuses those page boundaries for its plan cache and page counter). Fallback:
  single range or ~250-word pseudo-pages for the page counter.

### 7.2 Auto Fit planning (runs only in `Otomatik Sığdır` mode)
`LaunchedEffect(document, pageRanges, currentPageRange, chunkMode, alignmentMode, fontFamily,
boxWidthPx, boxHeightPx, density, fontScale, bionicLevel, fontSizeMode)`:

1. `setPagePlanRequirement(true, pageRanges)`; seed the engine with already-computed plans.
2. Under `repeatOnLifecycle(STARTED)`: plan the **current page and the next page** (prefetch),
   discard stale cached plans, and for each missing plan call
   `measureRsvpPagePlan(...)` **on `Dispatchers.Default`** (never on the UI thread):
   - Walk the page with `computeChunk`; for each playback group enumerate **every contiguous
     sub-range** of its words (`RsvpSubgroupPlanner.contiguousRanges`) and measure each candidate
     layout **once** at the reference size (80 sp) with the real font/bionic styling
     (`rememberTextMeasurer` on a background thread context). Measurements memoized per sub-range.
   - `RsvpTypographyCalculator.calculatePagePlan(...)`:
     - Page-locked single font size: lower bound = every **individual word** must fit between the
       marker and the viewport edges (asymmetric extents: `marker − padding` left,
       `viewport − padding − marker` right) and vertically; solved as the largest scale that fits
       all constraints, times a safety factor (0.99 in session mode, 1.0 in plan mode).
     - Readability minimum 16 sp is *advisory*: a very long token may push the size below it
       (down to 1 sp) rather than clip text.
     - Oversized multi-word playback groups are **split at word boundaries**: at the chosen size,
       greedily place the largest fitting contiguous candidate (single-word fallback guaranteed to
       exist). The displayed chunk sequence therefore still covers every word exactly once —
       `RsvpPageTypographyPlan`'s `init` requires chunks to tile the page range contiguously.
     - `fontSizeLimiters`: the words that prevented a larger size (UI debugging/feedback).
   - Result stored in `pagePlans` (a `mutableStateMapOf` keyed by page start index) and pushed to
     the engine via `setTypographyPlans`. Stale results (revision changed mid-computation) are
     dropped. Planning failure is logged, not crashed; playback keeps waiting.
3. When font mode is manual, all of this is disabled (`requirement false`, plans cleared) and
   `computeChunk` output is displayed directly at the manual size.

### 7.3 Rendering the current group
- `chunkWords` = `currentChunk.words` (fallback: split `currentWord.text`).
- Anchor computed with `determineAnchor`, then optionally overridden by measured center
  (alignment mode). Annotated string built with bionic bolding + red focal glyph.
- A synchronous `textMeasurer.measure` gives the exact layout; `Layout` places the single-line Text
  at `startX = markerX − anchorCenterX` and vertically at `startY = centerY − firstBaseline × 0.55`
  (optical vertical centering).
- The red focus marker is a separate foreground `Column` at zIndex 10 — two 2.5×16 dp ticks above
  and below a dynamically scaled gap (`max(68 dp, fontSize × 1.55)` capped at 160 dp), invariant to
  word changes.
- In Auto Fit the displayed size comes from `currentPagePlan.fontSizeSp`; `autoFitFontSize` is also
  used for the marker gap and settings readout.

### 7.4 Lifecycle / controls / session tracking
- `DisposableEffect(Unit)`: on dispose → `engine.pause()` + `saveProgress()`.
- Lifecycle observer: `ON_PAUSE` → pause session tracker, and pause the engine **unless the
  activity is changing configuration** (rotation keeps playing since the ViewModel survives).
  `ON_RESUME` → resume tracker.
- Screen tap: toggles controls; showing controls also pauses the engine.
- 3 s after play starts the controls auto-hide; page/section indicator flashes for 1.5 s on page
  change.
- Reading-time estimate (`ReadingTimeEstimator`): recomputed only when the index bucket
  (`index / 50`) or relevant settings change and controls are visible. It walks remaining words and
  applies the *same* multipliers as the engine (sentence/clause/long-word/paragraph), so the
  estimate matches the real pacing. Shows remaining minutes + wall-clock finish time.
- WPM slider + presets (200–800); position slider seeks by fraction of the document; sentence skip
  buttons; ±`skipAmount` (default 10) word buttons.
- Progress persistence (`RsvpViewModel.saveProgress`, called from `onCleared` and screen dispose):
  snapshot of engine/VM state taken synchronously; DB write launched on the **app-lifetime scope**
  (viewModelScope would be cancelled before the write). PDF → `(currentPdfPage / totalPages)`;
  EPUB → `(index / totalWords)`; writes `lastReadPosition` / PDF progress into Room (`BookDao`).
- `RsvpViewModel.init`: `combine` of the five RSVP setting flows → `engine.applySettings(...)`;
  `fontSizeFlow` re-paginates EPUB `dynamicPages`.
- `loadDocument` is guarded against double-load (rotation re-runs `LaunchedEffect(Unit)`); EPUB
  parsed by `EpubParser`, everything else by `PdfParser` (OCR-capable, expensive); start index comes
  from navigation arg `startIndex` (deep link "continue reading") or the book's saved position.

---

## 8. Design invariants the implementation tries to guarantee

1. **No word is ever skipped or displayed twice during normal playback** — the loop only advances
   to `chunk.endExclusiveIndex`, and plan gating holds instead of advancing into unplanned pages.
2. **Total display time of a group never grows** due to interruptions — leftover-time model with
   monotonic clock; cache-only plan updates do not restart groups; timing changes rescale.
3. **Pause/resume continues mid-group** — freeze on pause, restart with the same contentKey keeps
   the remaining budget.
4. **Chunk modes never cross sentence/paragraph boundaries** (except the boundary word itself).
5. **Effective WPM is chunk-mode independent** — multi-word groups are displayed proportionally
   longer (sum of per-word durations).
6. **The focal glyph is always a real visible grapheme cluster** — whitespace/abbreviation/grapheme
   safety and measured (not estimated) placement.
7. **One font size per page** in Auto Fit, computed from measured (80 sp reference) layouts with
   per-word lower bounds, splitting oversized groups instead of shrinking the page.
8. **Engine is UI-agnostic and virtual-clock testable** — timing math lives in plain Kotlin classes
   with unit tests (`RsvpGroupTimingTest`, `SpeedReadingEngineTimingTest`, …).
9. **Document indices are gap-free after parsing** — `ParsedDocument.normalized()` is applied by
   both parsers, so a chunk's `endExclusiveIndex − startIndex` always equals `words.size`, which
   `RsvpChunk.init` now enforces.

---

## 9. Suspected weak points / open questions for the review

These are observations the maintainer wants double-checked — they are *not* confirmed bugs:

> **Update (fixes applied):** items **1**, **3** and **6** are addressed in the current code.
> `SpeedReadingEngine` reads one immutable `EngineConfig` snapshot per playback step, play/pause
> are serialized, and the loop always restores the stopped state in `finally`; both parsers return
> `ParsedDocument.normalized()`, so lookups no longer hit gaps and `RsvpChunk` rejects a chunk whose
> span differs from its word count; sentence seek now shares the chunker's boundary rule
> (`isSentenceEnding` + paragraph ends + abbreviation whitelist) and no longer starts from
> `index − 2`. Regression tests live in `RsvpIndexingAndSeekTest`. Item **8** is hardened the same
> way (a failed step leaves a stopped, restartable engine). Items 2, 4, 5, 7, 9, 10 remain open.
> Ayrıntılı değişiklik kaydı: `SPEEDREADER_RSVP_FIXES_UPDATE.md`.

1. **Threading:** `SpeedReadingEngine` fields (`wpm`, `typographyPlans`, `document`, …) are mutated
   from the ViewModel's combine collector (main thread) and read/written inside the playback loop
   (`Dispatchers.Default`) with **no synchronization**; correctness relies on conflated channels
   serializing the loop's reactions. Is there a race window (e.g. settings read in step 3 after an
   index read in step 1, `setTypographyPlans` list swap during `updateCurrentWord`)?
2. **`updateCurrentWord` trimming:** resuming mid-page inside a planned chunk drops leading words
   but keeps `endExclusiveIndex`, so a partially-elapsed group shows fewer words — is the duration
   math for the trimmed chunk (`chunkDisplayDurationMs` over remaining words only) consistent with
   what was already displayed before the restart?
3. **Sentence seek edges:** `seekToPreviousSentence` searches from `index − 2`; with chunk groups
   the "previous sentence" may land inside the currently displayed group. `seekToNextSentence`
   scans from the current index, so pressing it at the last word of a sentence seeks to the word
   *after* the already-displayed boundary word. Both default to index 0 / last word when no
   punctuation exists.
4. **`chunkDisplayDurationMs` paragraph detection:** adds the paragraph delay once if *any* word of
   the chunk is a paragraph-end word — for multi-word chunks spanning the boundary the pause is
   attached to the whole group; is that the intended UX?
5. **Estimator vs. engine drift:** `ReadingTimeEstimator` adds the paragraph multiplier per
   paragraph-end word, the engine adds it once per chunk containing one. With 3-word chunks the two
   should agree, but boundary/duplicate counting is worth verifying.
6. **`getWordAt` gaps:** document sections may have index gaps; a chunk computed across a gap would
   include `null` words silently dropped (`?: continue` in the duration loop, `mapNotNull` in the
   planner) — can this produce chunks whose `words.size < endExclusiveIndex − startIndex` and break
   the "tiles exactly" invariant?
7. **UI re-planning triggers:** `pagePlans` is keyed only by page start; changing alignment mode /
   font scale invalidates via `revision` comparison, but `rsvpFontSizeSp` (manual size) is
   intentionally *not* a key — confirm Auto Fit never accidentally uses a stale plan after a mode
   round-trip (Manuel → Otomatik).
8. **`play()` idempotency vs. seek:** `if (readingJob?.isActive == true) return` — pressing play
   while already playing is a no-op, but seek-based resumption relies on the channels; confirm no
   path leaves `isPlaying = true` with a dead loop (e.g. exception inside the loop body).
9. **Performance:** `measureRsvpPagePlan` measures every contiguous sub-range of every group
   (O(n²) measurements per page for n-word groups, each a text layout at 80 sp) on a background
   dispatcher, with `yield()` between groups — is this acceptable on long pages / low-end devices,
   and is the 64-entry text measurer cache thrashing?
10. **Auto-restart at document end:** `play()` restarts from 0 when finished — intended UX decision,
    but it also silently resets `groupTiming` and replays paragraph 1.

---

## 10. Environment facts for the reviewer

- Language/framework: **Kotlin + Jetpack Compose**, Hilt DI, Room (BookDao), coroutines/Flow.
- Android app (`app/` module), min/target SDK defined in `app/build.gradle.kts`.
- All tests are JVM unit tests under `app/src/test/`, using the injectable `RsvpClock` and
  `playbackScope` constructor for deterministic timing tests.
- Turkish string constants (settings names, punctuation rules) are load-bearing in code — do not
  rename them without updating `SettingsRepository` defaults and the settings UI.
