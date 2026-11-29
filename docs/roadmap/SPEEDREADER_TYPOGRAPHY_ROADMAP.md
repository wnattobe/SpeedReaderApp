# SPEEDREADER — TYPOGRAPHIC STABILITY & HYBRID ARCHITECTURE ROADMAP
**Definitive Engineering Recommendation, Component Architecture & Phased Implementation Plan**

- **Project:** `SpeedReaderApp` (`com.speedreader.app`)
- **Workspace:** `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp`
- **Consulting Authority:** Copilot MCP (`gpt-5.6-sol-reasoning` — GPT Sol Thinking)
- **Empirical Validation:** 15,284-word Turkish Multi-Mode Benchmark
- **Target Delivery:** Future Milestone Engineering Implementation
- **Current Status:** Research, Benchmarks & Prototypes Complete (Production Code Preserved Intact)
- **Date:** November 12, 2026

---

## 1. THE DEFINITIVE ARCHITECTURAL RECOMMENDATION

Among the five evaluated alternatives:
1. `KEEP CURRENT IMPLEMENTATION`
2. `IMPLEMENT FIXED BASE FONT + ADAPTIVE GROUPING` (Variant B)
3. `IMPLEMENT HYBRID STRATEGY E` (Variant C)
4. `IMPLEMENT HYBRID STRATEGY E WITHOUT FOCAL SHIFT` (Variant D)
5. `CONTINUE EXPERIMENTAL PROTOTYPING`

The definitive engineering choice is:

$$\Large\mathbf{IMPLEMENT\ HYBRID\ STRATEGY\ E\ WITHOUT\ FOCAL\ SHIFT\ (Variant\ D)}$$

---

## 2. EVIDENCE-BACKED JUSTIFICATION

This decision is founded on congruent, independent conclusions from both frontier reasoning (`gpt-5.6-sol-reasoning`) and empirical corpus analysis (15,284 words):

### 2.1 Why Variant A (Current Scaling) Must Be Replaced
- **Catastrophic Grouped-Mode Instability:** In Two-Word, Three-Word, and Smart Group modes, between **$78.5\%$ and $95.3\%$ of all consecutive chunk transitions change font size**.
- **Root Cause Misalignment:** Current logic attempts to compensate for excessive multi-word chunk widths by continuously resizing typography. It uses the renderer to fix bad grouping decisions.

### 2.2 Why Variant C (Hybrid with Focal Shift) is Formally Rejected
- **Inability to Solve Multi-Word Overflow:** Shifting the anchor $+1$ or $+2$ glyphs reclaims at most $60\text{px} - 120\text{px}$. A 3-word Turkish group at 44sp measures $1,400\text{px}+$, exceeding the screen by $400\text{px}+$. Focal shifting reduces font flutter by only a negligible fraction ($62\% - 88\%$ flutter persists).
- **Perceptual Ocular Penalty:** Focal shifting introduces up to $404\text{px}$ (mean $15.4\text{px}$) of anchor displacement, forcing the reader's eye to chase the fixation point during 400+ WPM reading. In Turkish, shifting to the right places the focus on suffix morphemes rather than the lexical root.

### 2.3 Why Variant B (Fixed Base Font) is Not Selected for Production
- **Semantic Degradation:** Variant B achieves $99.6\%$ font preservation by aggressively dismantling 2-word and 3-word groups into single words. It games the typography metric by destroying the defining value of multi-word reading modes.

### 2.4 Why Variant D (Without Focal Shift) is the Superior Engineering Solution
- **Dramatic Flutter Reduction:** Crushes consecutive font changes from **$80.25\%$ down to $7.86\%$** in Smart Group mode, and from **$95.26\%$ down to $4.28\%$** in Three-Word mode ($90\% - 95\%$ reduction in visual instability).
- **High Base Font Preservation:** Retains $44\text{sp}$ in **$96.0\% - 97.8\%$** of all presentations.
- **Zero Focal Anchor Displacement:** Canonical ORP is strictly preserved with **$0.0\text{px}$ ocular alignment error**.
- **Balanced Trade-Off:** Retains multi-word groupings whenever they fit; steps down to $40\text{sp}$ or $36\text{sp}$ quantized tiers when doing so keeps the phrase intact; and splits groups only when geometric containment strictly requires it.

---

## 3. WHAT REMAINS UNCHANGED IN PRODUCTION RSVP

The following proven production components must remain 100% invariant during future implementation:
1. **Stationary Crimson Focus Marker:** Fixed at the horizontal center ($X = W / 2 = 540\text{px}$ on S20 FE). Guaranteed to render on top of all text layers ($z\text{-index} = 10\text{f}$).
2. **Canonical ORP Calculation Algorithm:** Single-word ORP index ($\approx 35\%$ from word start, capped at index 4) remains the visual fixation standard.
3. **Preferred Base Typography:** Default $44\text{sp}$ (Roboto Medium) remains the primary reading target.
4. **Nominal Comfort Margins:** $16\text{dp}$ ($48\text{px}$) safe margins remain the baseline comfort boundary.
5. **Synchronous Pre-Measurement Pipeline:** Zero-frame layout lag via Compose `TextMeasurer` is strictly preserved.

---

## 4. TARGET ARCHITECTURAL DECOUPLING

In accordance with GPT Sol Thinking's architectural guidance, adaptive decisions will be decoupled from the UI Composable into five modular domain and presentation components:

```mermaid
flowchart TD
    Doc[ParsedDocument Stream] --> GP[1. GroupPlanner\nTokenization & Chunk Boundaries]
    GP --> TGE[2. TextGeometryEvaluator\nTextMeasurer Authority]
    TGE --> TP[3. TypographyPolicy\nTiers & Soft Slack]
    TP <--> PSS[4. PresentationStabilityState\nHysteresis & Frame Memory]
    PSS --> RR[5. RsvpRenderer\nStateless Paint at Fixed Marker]
```

### Component Roles & Responsibilities

1. **`GroupPlanner` (Domain Layer):**
   - Owns tokenization, sentence punctuation boundaries, and candidate grouping.
   - Responsible for splitting oversized groups ($3 \rightarrow 2 + 1$ or $2 \rightarrow 1 + 1$) based on linguistic affinity.
   - Does *not* perform pixel arithmetic or depend on Compose classes.

2. **`TextGeometryEvaluator` (Presentation Layer):**
   - The **single authoritative source of truth** for layout geometry.
   - Interfaces directly with Compose `TextMeasurer`.
   - Evaluates:
     - `hardFits`: Total width $\le \text{usableScreenWidth}$ ($984\text{px}$).
     - `softFits`: Maximum extent from anchor $\le \text{halfWidth} + \text{softSlack}$ ($516\text{px}$).

3. **`TypographyPolicy` (Domain/Presentation Bridge):**
   - Manages discrete typographic states:
     - `TIER_44` ($100\%$ — Preferred)
     - `TIER_40` ($90.9\%$ — Comfortable)
     - `TIER_36` ($81.8\%$ — Compact)
     - `TIER_32` ($72.7\%$ — Emergency Floor)
     - `DYNAMIC_EXTREME` (Pathological $>70$-character words)

4. **`PresentationStabilityState` (Presentation Memory):**
   - Maintains cross-frame hysteresis to prevent flicker:
     - Current active tier.
     - Streak counter of safe frames.
     - Cooldown requirement ($N=3$ frames) before stepping up to a larger font tier.

5. **`RsvpRenderer` (Composable Layer):**
   - Pure stateless layout function.
   - Receives pre-resolved `(chunkText, fontSizeSp, anchorX, startX, startY)`.
   - Places the pre-measured text in a single layout pass. Contains zero adaptive decision logic.

---

## 5. PHASED IMPLEMENTATION ROADMAP

```
========================================================================================
ROADMAP EXECUTION TIMELINE
========================================================================================
[Milestone P0] Core Architectural Refactoring & Invariant Unit Tests
   ├── Decouple RsvpScreen into GroupPlanner and GeometryEvaluator
   ├── Implement Quantized Tiers (44, 40, 36, 32sp) with Hysteresis
   └── Property-Based Invariant Unit Tests (Zero Hard Overflows)
       │
[Milestone P1] Multi-Device Inset Adaptation & Semantic Metrics
   ├── Replace static 24px with WindowInsetsCompat soft-slack derivation
   ├── Telemetry: Chunks/1,000 words & tier transition frequency
   └── Stress verification across Foldables, Tablets, and 320dp small screens
       │
[Milestone P2] Human User Experience & Reading Comprehension Validation
   ├── Controlled A/B reading testing (Variant A vs. Variant D)
   └── WPM comprehension verification across Turkish speed-reading cohorts
========================================================================================
```

### Milestone P0: Core Architectural Implementation & Invariants (Sprint 1)
- **Objective:** Implement Variant D in the domain/presentation layers with 100% test coverage.
- **Key Tasks:**
  1. Create `domain/rsvp/TypographyPolicy.kt` with quantized tiers and state hysteresis.
  2. Implement `AdaptiveGroupPlanner` to split oversized phrases before font reduction.
  3. Update `RsvpScreen.kt` to delegate pre-measurement to `TextGeometryEvaluator`.
  4. Write invariant property unit tests:
     - *Invariant 1:* Rendered text boundary NEVER exceeds `[safeMarginPx, screenWidth - safeMarginPx]`.
     - *Invariant 2:* Concatenation of all emitted chunks exactly equals the input document text.
     - *Invariant 3:* Focal anchor character index strictly matches canonical ORP.
     - *Invariant 4:* Pathological words (e.g. 70-character tokens) terminate deterministically without ANR or crash.

### Milestone P1: Multi-Device Geometry & Telemetry (Sprint 2)
- **Objective:** Generalize the soft-slack parameter across diverse Android display configurations.
- **Key Tasks:**
  1. Dynamically derive soft slack from system window insets (`WindowInsetsCompat.getInsets(Type.systemBars())`), ensuring curved OLED edges and display cutouts are respected.
  2. Instrument release telemetry to record:
     - Chunks presented per 1,000 source words.
     - Singleton chunk percentage in Smart Group mode.
     - Frequency of $44\text{sp} \rightarrow 40\text{sp}$ tier shifts.
  3. Validate on device matrix:
     - Small screens ($320\text{dp}$ width).
     - Standard screens ($360\text{dp} - 412\text{dp}$).
     - Large screens / Foldables ($600\text{dp}+$ width).

### Milestone P2: Human UX & Reading Comprehension Validation (Sprint 3)
- **Objective:** Validate that geometric stability translates into superior human comprehension.
- **Key Tasks:**
  1. Conduct within-subject reading trials comparing Variant A (baseline) against Variant D.
  2. Measure comprehension quiz scores at 350 WPM, 450 WPM, and 600 WPM on Turkish prose.
  3. Collect subjective ratings on ocular fatigue, visual rhythm, and reading comfort.

---

## 6. FINAL ENGINEERING SUMMARY

Through frontier reasoning consultation with Copilot MCP (`gpt-5.6-sol-reasoning`) and empirical validation over a 15,284-word Turkish corpus, the RSVP typography research task has been decisively completed:
- **Variant D (Hybrid without Focal Shift)** delivers a **$90\% - 95\%$ reduction in font-size flutter** while maintaining $96\% - 98\%$ base font preservation.
- The optical centering engine, canonical ORP, and stationary crimson focus marker remain 100% intact.
- Production source code remains completely unmodified, backed by standalone prototypes, benchmarks, and architectural roadmaps ready for milestone implementation.
