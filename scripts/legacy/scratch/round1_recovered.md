# ROUND 1 RECOVERED CONSULTATION

- Conversation ID: consult-cbed93ccef58
- Turn Index: 1
- Model: copilot-reasoning
- Focus: architecture
- Created At: 1794402650.7092564

## Question

Round 1: Architectural Review of RSVP Adaptive Font Sizing & Stability

Please provide an independent engineering assessment on:

A. Current Adaptive Font Sizing:
1. Is the current fitting algorithm unnecessarily reducing font size?
2. Is the asymmetric right-tail problem correctly identified?
3. Is strict ORP (~35%) anchoring unnecessarily rigid if a +1 or +2 char shift toward center could keep font size stable at 100%?
4. Can we utilize safe margins (e.g., a dead zone) without moving the stationary marker?
5. Which parts of the current layout pipeline should remain unchanged?

B. Fixed Base Font + Adaptive Grouping:
- In multi-word modes, would preserving 44sp and dynamically reducing chunk word count (splitting wide phrases) eliminate font flutter? What are the trade-offs?

C. Segment-Level Font Locking:
- Would locking font size across a sentence or paragraph produce visual stability, or force sentences down to the size of the longest word?

D. Quantized Font-Size Tiers:
- Would discrete tiers (100%, 92%, 85%, 78% floor) reduce perceived instability or introduce noticeable jumps?

Synthesize from:
1. Android/Compose engineering (TextMeasurer, recomposition, frame budget).
2. Typography and visual perception (size discrimination thresholds, baseline jitter).
3. Reading science (foveal/parafoveal span, OVP/ORP tolerance, cognitive fatigue).

## Context

Target: SpeedReaderApp (com.speedreader.app) on Samsung Galaxy S20 FE (1080x2400, density=3.0, screenWidth=360dp, safeMargin=16dp -> safeWidth=328dp/984px, markerX=180dp/540px, halfWidth=164dp/492px). Base font: 44sp (Roboto Medium, char width ~70px).

Current logic (RsvpScreen.kt & RsvpChunk.kt):
- Text measured via TextMeasurer at requested font size (44sp).
- maxExtentPx = max(anchorCenterX, totalWidth - anchorCenterX).
- If maxExtentPx > halfWidthPx (492px):
    scale = (halfWidthPx * 0.98) / maxExtentPx
    fittedFontSize = (requested * scale).coerceIn(13f, requested)

Issue:
- In Single Word & Smart Group, font dips and returns (44sp -> 39sp -> 44sp) on long Turkish words (13+ chars).
- In 2-word & 3-word modes, 70-97% of transitions scale because 3 words (~20 chars) cannot fit 492px half-width at 44sp.
- In 500-word corpus test: 81.2% of single-word scaling events were triggered NOT by total width > 984px, but because the stationary marker is at X=540px and the word's ORP (~35% from left) created a long right tail (>492px) while left side had >200px empty space.

## Advice / Technical Analysis

## Independent assessment

**Overall verdict:** The current implementation is mathematically consistent with a strict fixed-ORP constraint, but that constraint is too rigid for the available width. The algorithm is not randomly undersizing text. It is optimizing the wrong invariant: **exact ORP placement is being treated as more important than font-size stability**, even when a tiny anchor adjustment would preserve 44sp.

The strongest architecture is:

1. Keep the marker and drawing coordinate fixed.
2. Allow a bounded shift in the selected anchor position, preferably within ±1 glyph and exceptionally ±2.
3. Preserve 44sp whenever the complete chunk fits within safe bounds under that tolerance.
4. In multi-word modes, reduce grouping before reducing font size.
5. Use quantized fallback tiers with hysteresis only for true outliers.

I found no matching repository files in the connected Microsoft 365 search, so the code-specific conclusions below are based on the supplied logic, measurements, and corpus results rather than independently inspected source.

---

# A. Current adaptive font sizing

## 1. Is it unnecessarily reducing font size?

**Yes, relative to the product goal of perceptual stability. No, relative to its present geometry contract.**

The current calculation:

```text
maxExtent = max(leftExtent, rightExtent)
scale = availableHalfWidth / maxExtent
```

is correct only if all three constraints are absolute:

- the selected ORP glyph must remain exactly at the marker;
- the text may not use space beyond either safe boundary;
- translation or alternate anchor selection is forbidden.

Under those rules, an asymmetric chunk must be scaled until its longer side fits. The algorithm has no mechanism for using unused space on the opposite side.

Your corpus result is therefore decisive: **81.2% of single-word scaling events were caused by asymmetric placement rather than total-width overflow.** Those are not intrinsic font-fit failures. They are failures of the strict anchor-placement policy.

A more appropriate fit test is:

```text
Does there exist an allowed anchor adjustment Δ such that:

leftExtent + Δ <= halfWidth
rightExtent - Δ <= halfWidth
```

subject to an allowed anchor range, for example ±1 glyph or a bounded pixel tolerance.

Only when no allowed `Δ` works should font reduction occur.

### Important numerical caveat

The supplied approximation of 70 px per character is too coarse to drive final decisions. Roboto is proportional, Turkish glyphs vary in advance width, and kerning can affect phrase geometry. The production algorithm should use actual glyph-relative measurements from the same `TextLayoutResult` used for drawing.

`TextMeasurer` accounts for layout-affecting inputs and returns a reusable `TextLayoutResult`; changes to text or font size require new layout work rather than merely changing drawing parameters. citeturn1search1turn1search2

---

## 2. Is the asymmetric right-tail problem correctly identified?

**Yes. The evidence supports that diagnosis strongly.**

At an ORP around 35% from the left:

```text
left extent  ≈ 0.35W
right extent ≈ 0.65W
```

With a 492 px half-width, the right-tail constraint starts failing around:

```text
W > 492 / 0.65 ≈ 757 px
```

even though the complete 984 px safe width is not exhausted.

That means words in the approximate range:

```text
757 px < total width <= 984 px
```

can fit at 44sp geometrically, but cannot fit under strict 35% anchoring. This is exactly the class represented by the reported 81.2%.

The important reframing is:

> This is not primarily a text-width problem. It is an anchor-feasibility problem.

ORP alignment exists to provide a repeatable focal target and reduce visual searching, but it is a positioning technique rather than a guarantee that one precise anchor ratio is universally optimal. citeturn1search7turn1search8 Research on RSVP also treats text alignment and presentation speed as configurable display parameters affecting workload, rather than fixed universal constants. citeturn1search11

---

## 3. Is strict 35% ORP anchoring unnecessarily rigid?

**Probably yes. A bounded +1-character shift is the best first intervention; +2 should be treated as an exceptional fallback.**

For a 13-character word:

- 35% corresponds roughly to character index 4 or 5, depending on indexing and rounding.
- Moving one character toward the visual center changes the nominal anchor ratio by roughly 7.7 percentage points.
- Moving two changes it by roughly 15.4 points.

A one-character adjustment can reclaim approximately one glyph advance from the overflowing tail without moving the physical marker.

That trade is likely preferable to a visible `44sp → 39sp → 44sp` sequence because:

- the fixation target remains at the same screen coordinate;
- baseline and marker position remain stable;
- neighboring text changes size less often;
- the user receives a discrete anchor-letter change instead of a whole-word scale change.

However, “+1 or +2 characters is perceptually harmless” is still a hypothesis. The supplied data establishes geometric waste, not the exact perceptual tolerance. Validate it with Turkish material, because suffix-heavy long words are central to the failure pattern.

### Recommended policy

Use the smallest deviation from the canonical ORP that fits:

```text
canonical anchor
→ canonical + 1 glyph
→ canonical - 1 glyph, if relevant
→ canonical + 2 glyphs for long-word outliers
→ quantized font reduction
```

Do not always bias in one direction without checking actual extents. Search a small legal anchor window and choose the candidate minimizing a cost function such as:

```text
cost =
    anchorDeviationPenalty
  + fontReductionPenalty
  + transitionPenalty
```

Give font-size changes a substantially higher penalty than a one-glyph anchor deviation.

---

## 4. Can safe margins be utilized without moving the stationary marker?

**Yes, but the distinction between marker position and text anchor must be explicit.**

The marker can remain fixed at 540 px while the code selects a nearby glyph or point within the word to place under that marker. Physically, the marker does not move. Semantically, the displayed anchor deviates from the canonical ORP.

Two useful mechanisms are available.

### A. Anchor dead zone

Define an acceptable anchor interval around the canonical ORP:

```text
canonicalAnchorPx ± tolerancePx
```

Within that interval, choose the placement that preserves 44sp and keeps the text inside safe bounds.

A glyph-relative dead zone is preferable to a fixed pixel value across font sizes:

```text
tolerance = min(oneGlyphAdvance, configuredDpLimit)
```

### B. Interior safe-bound reserve

The current `0.98` factor reserves about 2% of the 492 px half-width, approximately 9.8 px per side. That is reasonable as a clipping/rounding guard, but it should not be confused with an ORP dead zone.

Keep two different concepts:

- **edge reserve:** prevents clipping and rounding failures;
- **anchor tolerance:** permits slight deviation from canonical ORP.

Do not consume Android system-safe margins casually. Keep the existing 16dp screen inset as a hard UI boundary unless device testing demonstrates that a smaller value remains safe.

---

## 5. Which layout components should remain unchanged?

Keep these invariants:

1. **The marker’s physical X coordinate.**  
   Moving the marker between chunks would recreate focal instability.

2. **The baseline and vertical container geometry.**  
   Font fitting must not change top/bottom alignment or vertically recenter individual chunks.

3. **The safe-area calculation.**  
   `screen width → content width → half-width` should remain the geometry authority.

4. **The use of actual text measurement.**  
   Do not replace `TextMeasurer` with character-count estimates. Compose text layout depends on text, style, density, constraints, locale, and font resolution. citeturn1search1turn1search6

5. **The canonical ORP calculation.**  
   Keep it as the preferred anchor. Add a placement-policy layer after it rather than embedding fitting exceptions into tokenization.

6. **The final draw path.**  
   Measurement, fitting decision, and drawing should use compatible typography inputs. The renderer should not independently recompute a slightly different position.

### Boundary that should change

Separate the current combined responsibility into:

```text
Tokenizer / semantic grouping
        ↓
Canonical ORP selector
        ↓
Placement feasibility solver
        ↓
Font-tier fallback
        ↓
Immutable render model
        ↓
Compose drawing
```

A render model could contain:

```kotlin
data class RsvpLayoutDecision(
    val text: String,
    val anchorOffset: Int,
    val fontTier: FontTier,
    val textOriginX: Float,
    val baselineY: Float,
    val layoutResult: TextLayoutResult
)
```

This prevents token grouping, ORP semantics, geometry fitting, and rendering from becoming one tightly coupled function.

---

# B. Fixed 44sp plus adaptive grouping

## Assessment

**For multi-word modes, preserving 44sp and reducing chunk word count is preferable to scaling 70–97% of transitions.**

If most 2-word and 3-word chunks scale, 44sp is not functioning as the mode’s base size. The effective design is already “variable small text.” That undermines the meaning of the configured font size and creates repeated visual transients.

A width-aware grouping algorithm should:

1. Start with the requested maximum word count.
2. Measure the candidate chunk at 44sp.
3. Apply the permitted anchor-window search.
4. If it does not fit, remove the last word and retry.
5. Emit at least one word.
6. Apply font fallback only if the remaining single word still cannot fit.

This would eliminate most font flutter because normal chunks remain at one physical size.

## Trade-offs

### Advantages

- stable glyph size and baseline;
- easier parafoveal calibration;
- fewer font-size layout variants;
- clearer mode semantics;
- outlier behavior becomes rare and explainable.

Larger print generally supports legibility, while sufficiently small print can increase fixation duration or reduce reading performance. citeturn1search13turn1search15turn1search18

### Costs

- nominal “3-word mode” becomes “up to 3 words”;
- chunk durations or word-rate accounting must be reconsidered;
- semantic phrases may be split;
- chunk length varies more;
- punctuation and phrase boundaries need priority over greedy packing;
- short one-word chunks can create rhythmic irregularity.

### Critical timing issue

If every chunk receives the same display duration, splitting a three-word chunk into two chunks slows the effective word rate. If duration is proportional only to word count, visually complex or long chunks may still be undersupplied with processing time.

Therefore, grouping and timing should be separate policies:

```text
grouping decides what fits;
timing decides how long that content is shown.
```

Do not silently preserve “chunks per minute” while presenting variable words per chunk. User-facing WPM should be based on emitted word count and scheduled durations.

### Recommended hierarchy

For multi-word modes:

```text
44sp + preferred word count
→ 44sp + fewer words
→ allowed anchor adjustment
→ font tier fallback for a single unbreakable word
```

I would place bounded anchor adjustment before or after phrase splitting depending on whether semantic grouping is the stronger product objective. For stability-first behavior, attempt a one-glyph adjustment before splitting, but never shrink an entire phrase merely to retain the requested word count.

---

# C. Segment-level font locking

## Assessment

**It provides stability, but paragraph-level minimum locking is too coarse.**

A naïve implementation:

```text
segment font size = minimum size required by any chunk
```

allows one long word to reduce an entire sentence or paragraph. That replaces temporal flutter with persistent over-reduction.

### Better variants

#### 1. Sentence-balanced tier

Compute layouts for the sentence and choose a tier that fits a high proportion of chunks. Handle rare outliers through anchor adjustment, grouping changes, or outlier-specific fallback.

This creates mostly stable typography without allowing one morphological outlier to dominate the whole sentence.

#### 2. Short rolling lock window

Lock the tier for a bounded sequence, such as the current phrase or several upcoming chunks. Change only at a punctuation boundary.

This reduces rapid alternation but requires lookahead and can make seeking or dynamic speed changes more complex.

#### 3. Epoch locking

Choose a font tier at stable structural boundaries:

- sentence start;
- paragraph start;
- explicit user seek;
- width/configuration change.

This is architecturally cleaner than allowing chunk-by-chunk mutation, but the epoch must stay short enough that one outlier does not penalize large amounts of text.

## Recommendation

Use segment locking only as a **transition-control mechanism**, not as a “minimum over all text” algorithm.

Preferred order:

```text
fixed 44sp through grouping and anchor tolerance
→ quantized fallback tier
→ hold that tier until a natural boundary or recovery condition
```

If adaptive grouping succeeds, segment locking may be unnecessary for most content.

---

# D. Quantized font-size tiers

## Assessment

**Discrete tiers will reduce low-amplitude flutter, but tiers alone do not prevent visible oscillation.**

For 44sp:

- 100% = 44.0sp
- 92% = 40.5sp
- 85% = 37.4sp
- 78% = 34.3sp

The reported 39sp result would become either 40.5sp or 37.4sp, depending on the fit rule.

### Benefits

- finite, testable visual states;
- less one-off variation;
- easier caching and telemetry;
- predictable accessibility behavior;
- simpler regression tests.

### Risks

- an 8% step is not necessarily imperceptible;
- repeated `100 → 92 → 100` remains a visible pulse;
- rounding down to the next tier may shrink more than mathematically necessary;
- a 78% floor does not guarantee fit for arbitrarily long words.

The fluent reading-size range is broad in aggregate vision research, but that does not establish that immediate RSVP size transitions are imperceptible. citeturn1search15 Treat the tier percentages as design candidates requiring device testing, not scientifically proven thresholds.

## Add hysteresis

Use separate thresholds for entering and leaving a tier. For example:

```text
Enter 92% only when 100% exceeds capacity by more than ε.
Return to 100% only at a sentence boundary
or after N consecutive chunks fit with sufficient reserve.
```

This prevents alternating borderline chunks from producing:

```text
100 → 92 → 100 → 92
```

Do not animate font size between tiers during RSVP playback. Font-size changes affect layout, and continuously changing layout-affecting inputs works against `TextMeasurer` cache reuse. citeturn1search2turn1search4 An animation may also create exactly the transient instability the design is trying to eliminate.

---

# Compose and frame-budget considerations

## Measurement strategy

`TextMeasurer` has an internal LRU layout cache, but text and font size are layout-affecting inputs. In RSVP, nearly every chunk has different text, so default caching alone should not be assumed to remove measurement cost. citeturn1search1turn1search2

Recommended architecture:

- precompute the upcoming render decisions when document, mode, width, font scale, locale, or typography changes;
- maintain a small lookahead buffer for streaming or very large documents;
- render the current immutable decision without running a multi-candidate solver on every playback tick;
- invalidate layout decisions on density, font scale, font family/resolver, width, locale, or grouping-policy changes;
- benchmark on the target Samsung device using release builds.

For each candidate chunk, measuring multiple font tiers and multiple anchor options can multiply work quickly. Measure once at the base size where possible and use actual glyph positions to test anchor candidates. Only measure lower tiers if base-size placement is infeasible.

## Recomposition boundary

Playback position should select a precomputed item. It should not cause the entire tokenization and fitting pipeline to rerun.

Keep independently stable:

- controls;
- marker;
- background/container;
- progress display;
- current chunk render state.

Baseline and marker geometry should be constants for the active configuration.

## Failure modes to test

1. Turkish dotted and dotless I, diacritics, punctuation, apostrophes, and uppercase text.
2. Extremely long URLs or unbroken tokens.
3. Font fallback producing metrics different from Roboto Medium.
4. Android font-scale accessibility changes.
5. Width changes from rotation, split screen, or window resizing.
6. Rounding at exactly the edge threshold.
7. Grouping around punctuation and sentence boundaries.
8. Seek/resume into a segment whose font tier was determined using lookahead.
9. Effective WPM after adaptive splitting.
10. A long word followed by short words, specifically checking recovery hysteresis.

---

# Recommended decision

## Proposed priority order

### Single-word and Smart Group

```text
1. Measure at 44sp.
2. Use canonical ORP if it fits.
3. Search a bounded adjacent-anchor window while marker X remains fixed.
4. If total width still cannot fit, choose a quantized lower tier.
5. Hold/recover tier using boundary-aware hysteresis.
```

### Two-word and three-word modes

```text
1. Build the preferred semantic chunk.
2. Attempt 44sp with bounded anchor tolerance.
3. If infeasible, reduce word count and preserve semantic boundaries.
4. Only scale if the remaining single token cannot fit.
5. Apply quantized tiers and explicit oversized-token handling.
```

## What I would not recommend

- retaining continuous per-chunk scaling as the primary mechanism;
- moving the marker itself;
- paragraph-wide minimum font sizing;
- trusting nominal character-width estimates;
- animating between font sizes;
- allowing one large token to determine typography for an entire paragraph;
- treating a mode as fixed “three words per frame” if the hardware geometry makes that state scale on most transitions.

## Final conclusion

The asymmetric-tail diagnosis is correct, and the present algorithm is over-constrained rather than algebraically wrong. The main architectural correction is to introduce a **placement-feasibility layer** between canonical ORP selection and font fallback.

The most robust policy is:

> **Preserve marker and baseline position, tolerate a small ORP deviation, adapt grouping before type size, and reserve quantized font reduction for genuine unbreakable overflows.**

That should materially reduce font flutter without sacrificing the stationary focal cue. The exact ±1/±2 anchor tolerance, tier thresholds, and hysteresis duration should remain configurable until validated through device traces and controlled Turkish reading tests.
