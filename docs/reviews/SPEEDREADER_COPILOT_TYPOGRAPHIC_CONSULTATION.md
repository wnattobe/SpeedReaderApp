# SPEEDREADER — COPILOT MCP TYPOGRAPHIC CONSULTATION REPORT
**Frontier AI Consultation Record: Deep Strategy E Evaluation & Final Typographic Architecture**

- **Project:** `SpeedReaderApp` (`com.speedreader.app`)
- **Workspace:** `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp`
- **MCP Host:** Copilot MCP Gateway (`copilot-fix-consultant`) via JSON-RPC 2.0 over STDIO
- **Gateway Endpoint:** `http://127.0.0.1:8000/v1`
- **Target Device Profile:** Samsung Galaxy S20 FE 4G (`SM-G780G`), Android 13, $1080 \times 2400$, 480 dpi ($360\text{dp} \times 800\text{dp}$, density = $3.0$)
- **Preferred Reasoning Model:** `gpt-5.6-sol-reasoning` (GPT Sol Thinking)
- **Consultation Date:** November 12, 2026
- **Status:** Complete & Independently Verified (Production Source Code Preserved 100% Intact)

---

## 1. COPILOT MCP INFRASTRUCTURE & MODEL VERIFICATION

Before commencing the substantive typographic evaluation, the Copilot MCP transport, bridge endpoints, and available reasoning models were independently verified through the layered health check tools.

### 1.1 Layered Bridge Health Verification (`copilot_bridge_status`)
- **Layer 1 — Bridge Liveness:** `http://127.0.0.1:8000/v1` — Reachable (Round-trip latency: 20.0 ms).
- **Layer 2 — Gateway Browser Readiness:** Browser state `ready`, persistent Playwright profile active.
- **Layer 3 — Upstream Models & Priority:** Configured default: `gpt-5.6-sol-reasoning`. Model priority: `gpt-5.6-sol-reasoning`, `gpt-5.6-sol-fast`, `copilot-reasoning`.
- **Layer 4 — MCP Transport & Concurrency:** JSON-RPC 2.0 STDIO transport verified. Active conversation locks: 0. Timeout policy: 300s normal, 300s max extended.
- **Layer 5 — Consultation Health:** Status: `HEALTHY (READY FOR CONSULTATION)`.

### 1.2 Model Roster Inspection (`copilot_list_models`)
The Copilot bridge confirmed the availability of 6 models:
1. `copilot` (Auto mode)
2. `copilot-auto` (Auto response mode)
3. `copilot-fast` (Quick mode)
4. `copilot-reasoning` (Copilot Think deeper mode)
5. `gpt-5.6-sol-fast` (GPT-5.6 Sol Quick mode)
6. `gpt-5.6-sol-reasoning` *(Default for copilot_consult)* — **Selected and verified for all subsequent reasoning turns.**

---

## 2. RECOVERED ROUND 1 CONTEXT (SESSION `consult-cbed93ccef58`)

The previous consultation session was interrupted by a local gateway process restart and subsequent mutex lock. The substantive technical output from Round 1 was recovered in full from `task_memory.db`:

- **Session Identifier:** `consult-cbed93ccef58` (Turn 1)
- **Model Used:** `copilot-reasoning`
- **Output Size:** 19,071 characters (~4,024 tokens)
- **Key Empirical Discovery:** In Single Word mode, **81.2% of font-scaling events** on the Samsung Galaxy S20 FE were caused by the asymmetric right-tail of words exceeding the 492px half-width from the stationary crimson marker ($X=540\text{px}$), *not* because the word exceeded the 984px safe container width.
- **Core Principle Established:** The current RSVP engine treats exact Optimal Recognition Point (ORP ~35%) placement as an unyielding invariant over font-size stability. When a 13+ letter Turkish agglutinative word is anchored at its ORP, the 65% right tail exceeds 492px, triggering an unnecessary font dip (e.g., $44\text{sp} \rightarrow 38\text{sp} \rightarrow 44\text{sp}$).
- **Round 1 Architectural Recommendation:** Allow bounded anchor adjustments ($\pm 1$ or $\pm 2$ glyphs) or dead-zone slack before scaling font; reduce chunk word count in multi-word modes before reducing font size; apply quantized tiers for true outliers.

---

## 3. ROUND 2 CONSULTATION — DEEP STRATEGY E EVALUATION

A fresh Copilot MCP session was established to prevent mutex-lock contention, pinned strictly to `gpt-5.6-sol-reasoning`.

### 3.1 Session Metadata
- **Request ID:** `req-consult-d561a432`
- **Conversation ID:** `consult-6750925d2135` (Turn 1)
- **Upstream Thread:** `416f23ae-f2c5-4d41-a0c4-0c98b93d0232`
- **Target Model:** `gpt-5.6-sol-reasoning`
- **Elapsed Wall Duration:** 56.23 seconds (Backend Turnaround: 56.04s)
- **Prompt Tokens (Local Proxy):** ~1,098
- **Response Tokens (Local Proxy):** ~2,898 (15,466 characters)
- **Error Status:** `isError = False`

### 3.2 Evaluation of the 5 Strategy E Components

GPT Sol Thinking was asked to critically challenge the five proposed stages of Hybrid Strategy E:
1. `+24px Dead Zone Slack`
2. `Overflow-Aware Focal Shift (+1 / +2 characters)`
3. `Width-Capped Grouping (13.5 optical units)`
4. `Quantized Font-Size Tiers (44, 40, 36, 32sp)`
5. `Extreme Long-Word Fallback`

#### Finding 1: The +24px Dead Zone is a "Soft Comfort Boundary", Not a Display Invariant
`gpt-5.6-sol-reasoning` performed the exact geometric derivation:
- Screen width = $1080\text{px}$, Safe margins = $48\text{px}$, Nominal safe interval = $[48\text{px}, 1032\text{px}]$.
- Marker = $540\text{px}$, Nominal half-extent = $492\text{px}$.
- If an extent of $516\text{px}$ is permitted ($492 + 24$), the right edge reaches $540 + 516 = 1056\text{px}$.
- This consumes $24\text{px}$ of the $48\text{px}$ margin, leaving only $1080 - 1056 = 24\text{px} = 8\text{dp}$ to the physical screen bezel.
- **Verdict:** Geometrically safe for flat viewports, but must be defined as `softSlack = min(configuredSlack, actualAvailableSlack)` in `dp`, resolved dynamically from window insets, rather than an unyielding hard-coded constant.

#### Finding 2: Focal Shifting Swaps Font Instability for Visual Target Instability
`gpt-5.6-sol-reasoning` delivered a major pushback against Round 1's recommendation of focal shifting:
- While moving the anchor $+1$ or $+2$ glyphs reclaims tens of pixels geometrically, it breaks the core invariant of RSVP reading: **a stationary lexical anchor**.
- At 400+ WPM (150 ms per chunk), varying the fixation point across chunks (`ORP` $\rightarrow$ `ORP+1` $\rightarrow$ `ORP` $\rightarrow$ `ORP+2`) forces ocular micro-adjustments and perceptual instability.
- In agglutinative languages like Turkish, shifting the anchor to the right places the focus onto grammatical suffix morphemes rather than the lexical root, which can impair lexical access.
- **Verdict:** Demote focal shifting. Do not use it as a normal fitting mechanism.

#### Finding 3: Adaptive Grouping is the True Architectural Remedy for Multi-Word Flutter
- In multi-word and Smart modes, width overflow is created by **group composition**, not typography.
- Compensating for a 3-word chunk that is $1400\text{px}$ wide by shrinking font size to $24\text{sp}$ solves the symptom, not the cause.
- Regrouping ($3 \text{ words} \rightarrow 2 + 1$) completely preserves 44sp typography, canonical ORP, and visual comfort.
- **Verdict:** Promote adaptive regrouping to the primary strategy for all multi-word presentations.

#### Finding 4: Reject 13.5 "Optical Units" as Authoritative Threshold
- Optical unit heuristics (e.g. counting weighted characters) cannot account for proportional kerning, ligature shaping, or Compose font metrics.
- Compose's `TextMeasurer` is already synchronous, fast, and authoritative.
- **Verdict:** Optical units may only serve as an inexpensive preliminary candidate filter; `TextMeasurer` must remain the sole layout authority.

#### Finding 5: Quantized Tiers Require State Hysteresis to Prevent Flutter
- Moving from continuous scaling ($44 \rightarrow 42.1 \rightarrow 39.4 \rightarrow 44\text{sp}$) to discrete tiers ($44, 40, 36, 32\text{sp}$) eliminates subtle pulsation, but jumping between $44\text{sp}$ and $32\text{sp}$ can still feel jarring.
- Tiers must be managed as **state machines with hysteresis**: immediate step-down on overflow for safety, but requiring multiple consecutive safe frames before stepping back up to $44\text{sp}$.

### 3.3 Round 2 Revised Architectural Ordering
GPT Sol Thinking recommended revising Strategy E's pipeline to:
$$\text{Measure} \longrightarrow \text{Regroup} \longrightarrow \text{Bounded Margin Slack} \longrightarrow \text{Quantized Tiers (Hysteresis)} \longrightarrow \text{Exceptional Long-Word Fallback}$$

---

## 4. ROUND 3 CONSULTATION — INDEPENDENT FINAL REVIEW

Following the execution of the 15,284-word empirical benchmark, the quantitative data was submitted back to `gpt-5.6-sol-reasoning` in session `consult-6750925d2135` (Turn 2) for an unconstrained, independent architectural critique.

### 4.1 Session Metadata
- **Request ID:** `req-consult-f65b261a`
- **Conversation ID:** `consult-6750925d2135` (Turn 2)
- **Target Model:** `gpt-5.6-sol-reasoning`
- **Elapsed Wall Duration:** 62.82 seconds (Backend Turnaround: 62.62s)
- **Prompt Tokens (Local Proxy):** ~5,108
- **Response Tokens (Local Proxy):** ~3,518 (19,102 characters)
- **Error Status:** `isError = False`

### 4.2 Critical Examination of the Quantitative Benchmark

`gpt-5.6-sol-reasoning` critically evaluated the empirical simulation data:
1. **Simulation vs. UX Validation:** The simulation proves **geometric stability**, not necessarily maximum reading comprehension. Semantic phrase boundaries must not be destroyed solely to preserve 44sp.
2. **The Failure of Variant C (Focal Shift):**
   - In Smart Mode, Variant C still suffered **62.07% consecutive font changes**.
   - In Three-Word Mode, Variant C suffered **88.82% consecutive font changes**.
   - *Mathematical Reason:* Shifting an anchor $+1$ or $+2$ characters reclaims only $60\text{px} - 120\text{px}$. A 3-word Turkish group at 44sp is over $1,400\text{px}$ wide ($416\text{px}$ wider than the screen). Translation cannot fix an intrinsic width deficit.
   - Furthermore, Variant C introduced an unacceptable **mean focal error of $15.4\text{px}$ (max $404.6\text{px}$)**, causing severe visual jitter.
3. **The Risk of Variant B (Fixed Base Font + Aggressive Regrouping):**
   - While Variant B achieved $99.6\%$ base preservation and $<1\%$ font flutter, it achieved this by repeatedly collapsing 2-word and 3-word chunks into single words.
   - This "games the metric" by degrading multi-word presentation modes into single-word reading, destroying the semantic value of phrase reading.
4. **The Superiority of Variant D (Hybrid without Focal Shift):**
   - Reduces Smart Mode consecutive font changes from **$80.25\%$ down to $7.86\%$** ($90.2\%$ reduction in font flutter).
   - Reduces Three-Word consecutive font changes from **$95.26\%$ down to $4.28\%$** ($95.5\%$ reduction in font flutter).
   - Preserves base font size in **$96.0\% - 97.8\%$** of all chunks.
   - Preserves canonical ORP with **$0.0\text{px}$ anchor displacement error**.
   - Keeps semantic multi-word groups together whenever they fit, using $40\text{sp}$ or $36\text{sp}$ fallback tiers rather than aggressively destroying the phrase.

### 4.3 Definitive Recommendation & Scorecard

| Variant | Typography Stability | Grouping Integrity | Focal Anchor Stability | Architectural Verdict |
|---|:---:|:---:|:---:|:---:|
| **Variant A (Current Scaling)** | Poor in grouped modes (80-95% flutter) | High (never splits) | Exact ($0\text{px}$ error) | **REJECT** |
| **Variant B (Fixed Base + Regroup)** | Near Perfect (99.5% at 44sp) | **Weakest** (frequently collapses) | Exact ($0\text{px}$ error) | Experimental Bound Only |
| **Variant C (Hybrid + Focal Shift)** | Poor in grouped modes (62-88% flutter) | High | **Worst** (up to $404\text{px}$ displacement) | **REJECT** |
| **Variant D (Hybrid WITHOUT Focal Shift)** | **Very High** (96-98% at 44sp, <8% changes) | **Balanced** (preserves groups) | **Exact ($0\text{px}$ error)** | **SELECT (WINNER)** |

**FINAL DECISION FROM GPT SOL THINKING:**
> **IMPLEMENT HYBRID STRATEGY E WITHOUT FOCAL SHIFT (Variant D).**
> *"The dominant grouped-mode failure is excessive chunk width. Fix the chunk boundary rather than moving the reader's focal anchor or repeatedly resizing the typography."*

---

## 5. SUMMARY OF ARCHITECTURAL DELIVERABLES

The Copilot MCP consultations with `gpt-5.6-sol-reasoning` have definitively resolved the research questions:
1. Dead-zone slack ($+24\text{px}$) is approved as a dynamic soft-comfort margin.
2. Focal shifting is formally rejected from production RSVP.
3. Adaptive regrouping is established as the primary solution for multi-word modes.
4. Quantized tiers ($44, 40, 36, 32\text{sp}$) with state hysteresis are approved for residual outliers.
5. All production RSVP components (stationary crimson marker, canonical ORP, 44sp default) remain unchanged.
