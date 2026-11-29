### Copilot Advisory (Model: `gpt-5.6-sol-reasoning`)

## Final decision

**IMPLEMENT HYBRID STRATEGY E WITHOUT FOCAL SHIFT (Variant D).**

Based on the 15,284-word benchmark you supplied, D has the best architectural tradeoff. I would **not** choose B despite its superior typography metrics, and I would **reject C as the production strategy**.

The benchmark materially strengthens the Round 2 conclusion: **group formation is the dominant problem in multi-word modes, not ORP placement.** Focal shifting attacks the wrong dimension when the chunk itself is hundreds of pixels too wide.

The external evidence is directionally consistent with preserving a stable focal location in RSVP, although it does **not** prove that your particular Variant D maximizes comprehension. RSVP is conventionally presented around a stable location/anchor, and font/crowding characteristics can substantially affect RSVP performance. citeturn2search13turn2search15

---

# 1. First, challenge what the benchmark actually proves

The numbers are compelling, but I would not call them UX validation yet.

### A. This is primarily a geometry simulation

You demonstrated large improvements in:

- scaling frequency,
- base-font preservation,
- consecutive font changes,
- focal displacement,
- computational cost.

You have **not**, from the evidence supplied, demonstrated:

- comprehension,
- subjective comfort,
- fixation stability,
- reading speed retention,
- whether splitting phrases damages semantic processing,
- whether 44→40sp transitions are actually worse than chunk transitions.

That distinction matters.

The benchmark establishes:

> D produces a much more geometrically stable RSVP sequence under this workload.

It does **not** yet establish:

> Users comprehend Turkish fastest/best using D.

Those should be separate claims.

---

### B. Verify that simulated measurement exactly matches Compose

This is my biggest technical qualification.

If the benchmark estimated width from average glyph widths, character categories, "optical units," or anything other than the production shaping/layout path, its absolute percentages may diverge from the application.

The authoritative acceptance test should eventually run candidate chunks through the same effective:

- Roboto Medium resource/version,
- `FontWeight`,
- `fontSize`,
- `letterSpacing`,
- density/fontScale,
- Compose/Text layout implementation,
- Turkish Unicode input,
- ORP segmentation/rendering

used in production.

Text geometry cannot safely be inferred from character count. Research also shows RSVP performance can differ substantially between fonts and their crowding characteristics. citeturn2search15

So I consider your **relative result extremely strong**, but exact percentages should only be regarded as production-equivalent if the benchmark shares production measurement semantics.

---

### C. `ConsecutiveChanges` needs a precise definition

This metric is extremely persuasive, but potentially deceptive if the variants produce different numbers of displayed frames.

B and D deliberately regroup chunks. Consequently, the denominator and presentation sequence may change.

For example, splitting:

`[three words]`

into:

`[two words] [one word]`

adds an RSVP presentation event.

That could reduce the percentage of *font-changing transitions* while increasing:

- number of flashes,
- total session duration,
- cognitive segmentation,
- timing boundaries.

Therefore I would additionally record:

**font-tier transitions per 1,000 source words**

rather than only per displayed chunk.

Also measure:

**display chunks / 1,000 source words**

That prevents regrouping from winning partly because it changed the denominator.

---

### D. Equal-WPM semantics need examination

If WPM is based on source words, regrouping changes the duration available per visual presentation.

A three-word chunk and three one-word chunks are not cognitively equivalent simply because both contain three words.

Variant B could have excellent geometric metrics while quietly degrading the defining benefit of Smart/Three-Word modes.

This is precisely why I do **not** recommend B despite its numerical victory.

---

### E. One device is insufficient for universal constants

The Samsung Galaxy S20 FE configuration strongly validates D for the stated geometry:

`1080px / density 3 / 44sp / 984px safe width`

It does not validate `24px`, 44/40/36/32sp, or grouping thresholds universally.

Production policy needs to operate on:

**measured available geometry**, not an S20 FE constant.

---

# 2. Variant-by-variant review

## Variant A: CURRENT ADAPTIVE SCALING

Its Single Word performance isn't catastrophic:

- 97.21% base preservation
- 5.48% consecutive changes.

But grouped-mode behavior is unacceptable if the reported metric corresponds to visible typography changes:

**Smart**
- 45.13% base preservation
- 80.25% consecutive changes

**Three-Word**
- 23.50% base preservation
- 95.26% consecutive changes

That tells us something architectural.

The current implementation is using **typography to compensate for grouping decisions**.

The pipeline effectively becomes:

`GroupPlanner creates oversized chunk → renderer shrinks it`

That is backwards.

If GroupPlanner controls the source of the width pressure, it should reduce that pressure before downstream typography is destabilized.

### Verdict

**Reject as the long-term architecture.**

---

# 3. Variant C: interesting experiment, failed architecture

C is the clearest loser from an architectural perspective.

Its Single Word results initially make focal shift look appealing:

- 99.30% base preservation
- 1.39% consecutive changes.

If we only tested Single Word, C would deserve serious consideration.

But multi-word results expose the flaw:

**Smart**

`41.67% scaled / 62.07% consecutive changes`

**Three-Word**

`69.69% scaled / 88.82% consecutive changes`

So focal shifting improves placement when the problem is **asymmetric distribution around ORP**, but cannot solve a chunk whose **total intrinsic width exceeds the viewport capacity**.

That's mathematically expected.

For a hypothetical 1,400px rendered chunk against 984px available width, translating the anchor cannot eliminate the underlying ~416px total-width excess.

Translation changes:

`where the content lies`

It doesn't change:

`how wide the content is`.

And C pays another cost:

> Smart MeanFocalDisp = 15.4px, Max = 404.6px.

I would investigate that **404.6px maximum independently**.

A policy described as "+1/+2 characters" producing a 404.6px focal displacement is suspicious enough to warrant scrutiny of the metric, implementation, or fallback behavior. It doesn't necessarily mean the benchmark is wrong, but it needs explanation before that branch could ship.

Stable focal positioning is also consistent with the fundamental design of conventional ORP-style RSVP systems. citeturn2search13turn2search14

### Verdict

**Reject focal shifting from the production fitting pipeline.**

Don't merely move it later. Given these results, I would remove it from the normal algorithm entirely and retain it only as experimental code/feature-flag material if further human testing is planned.

---

# 4. Variant B: numerical winner, semantic risk

This is the fascinating one.

B produces remarkable numbers.

### Smart

- 99.23% base preservation
- 1.51% consecutive changes

### Three-Word

- 99.51% base preservation
- 0.94% consecutive changes

Purely optimizing:

`font stability + font size`

would make B the obvious winner.

But B achieves that partly by changing the unit of presentation.

That's not a harmless implementation detail.

If the user's chosen mode is:

> Three-Word

and the engine regularly converts it into:

> One-Word / One-Word / One-Word

then the system has optimized away part of the requested behavior.

Similarly, Smart Group presumably exists because phrase-level presentation has some intended value. Aggressive regrouping risks degenerating it toward Single Word mode.

So B risks **metric gaming by collapsing semantic chunking**.

There is also a broader architectural smell:

> "Never scale" becomes a hard global objective.

It shouldn't be.

44sp is a presentation preference. Semantic grouping is also a presentation preference. Neither deserves absolute priority over the other.

### Verdict

**Do not select B as production architecture.**

But retain it as an experimental/reference configuration, because it defines a valuable approximate upper bound on achievable typography stability.

---

# 5. Variant D wins because it compromises in the correct dimension

D gives:

### Smart

- 95.99% base preservation
- 7.86% consecutive changes
- 1.1px mean reported focal displacement

versus A:

- 45.13%
- 80.25%

### Three-Word

D:

- 97.79% base preservation
- 4.28% consecutive changes

versus A:

- 23.50%
- 95.26%

Those aren't marginal optimizations.

They imply the overwhelming majority of A's grouped-mode instability can be avoided **without adopting aggressive focal manipulation or B's near-absolute commitment to 44sp**.

And D retains an important escape valve that B largely refuses:

> modest font reduction when preserving the group is preferable.

That's exactly the correct engineering tradeoff.

### The important interpretation

D does **not** win because "96% is nearly 100%."

D wins because it allows three competing objectives to remain soft constraints:

1. preserve canonical ORP,
2. preserve meaningful grouping,
3. preserve 44sp where reasonably possible.

Then hard geometry decides when one must yield.

That is a much healthier architecture than declaring any one of them sacred.

---

# 6. Chunk splitting vs scaling vs focal displacement

I'd establish this priority explicitly.

## First: preserve canonical focal anchor

A stable visual location is foundational to conventional RSVP presentation. citeturn2search13turn2search14

Given C's lackluster grouped-mode result, there's no numerical reason here to pay anchor-instability cost.

Therefore:

**ORP stays fixed.**

---

## Second: preserve intended grouping where it fits

Do not eagerly split merely because a smaller chunk would look aesthetically nicer.

If a three-word group safely fits at 44sp:

**show three words.**

This prevents D from gradually degenerating into B.

---

## Third: regroup truly oversized groups

If the chunk is fundamentally too wide at preferred typography, regrouping addresses the actual cause.

Prefer:

`3 → 2+1`

or:

`3 → 1+2`

over blindly:

`3 → 1+1+1`.

The GroupPlanner should choose the best fitting partition subject to whatever linguistic constraints the product establishes.

---

## Fourth: accept limited quantized scaling

When preserving a useful grouping requires 40sp rather than 44sp, that might be better than destroying the phrase.

That's where D is more defensible than B.

The key optimization target shouldn't be:

`maximize(baseFontPercentage)`

but something closer to:

`minimize visual instability + grouping damage`

subject to:

`hardFit == true`.

---

# 7. I would simplify Strategy E following these results

Round 2 had:

**Measure → Group → tolerance → tier → exceptional focal shift → fallback**

Round 3 evidence gives enough reason to remove one mechanism.

My final production pipeline would be:

### 1. Measure candidate group

Production-equivalent text measurement.

### 2. Accept normal fit

44sp, canonical ORP, normal comfort bounds.

### 3. Allow bounded soft-margin slack

Use available geometry, not unconditional `+24px`.

### 4. Adaptive regrouping

Find the least disruptive partition that can retain near-base typography.

### 5. Quantized typography tier

44 → 40 → 36 → 32, using explicit policy.

### 6. Exceptional single-token fitting

Only irreducible single words reach dynamic sizing.

### 7. Hard containment guarantee

Absolutely no rendering outside hard usable bounds.

There is deliberately **no focal-shifting stage**.

That makes the architecture simpler as well as empirically better.

---

# 8. Component boundaries I would freeze

### `GroupPlanner`

Owns:

- mode semantics
- chunk boundaries
- split candidates
- grouping penalties

It should not perform pixel arithmetic itself.

### `GeometryEvaluator`

Owns:

`TextMeasurer → measured geometry`

and evaluates:

- normal-fit
- soft-fit
- hard-fit

This should be the **only authority** on actual fit.

### `TypographyPolicy`

Owns:

- 44/40/36/32 tiers
- tier transitions
- soft slack policy
- extreme-token policy.

It should consume geometry results rather than directly depend on Compose layout implementation.

### `PresentationStabilityState`

Owns hysteresis:

- current tier
- previous tier
- safe-group streak
- cooldown
- possibly recent capacity pressure.

### Renderer

Should be boring.

It receives already-resolved:

`chunk + size + ORP + position`

and paints it.

**Do not put adaptive decisions back into the Composable.**

That boundary is important for testability and long-term maintainability.

---

# What I would implement now

## Production milestone

Implement **Variant D**, specifically:

**Adaptive grouping + canonical ORP + bounded margin slack + quantized font tiers + hard measured fitting.**

Keep unchanged:

- stationary crimson marker,
- canonical ORP algorithm,
- 44sp as preferred/default typography,
- 16dp nominal comfort margin,
- existing timing semantics unless separately validated,
- Single Word behavior except where the common fitting infrastructure requires changes.

And critically:

**do not introduce focal shifting into production.**

---

# What I would schedule next

### P0: Validate benchmark fidelity

Run the 15,284-word corpus through production-equivalent `TextMeasurer` geometry and verify that D's advantage survives real shaping.

I don't require identical percentages. I would require the large ordering relationship:

**D ≫ A/C in grouped-mode stability.**

---

### P0: Add invariant/property tests

Test properties rather than only test examples:

- rendered content never violates hard bounds,
- grouping never reorders/drops/duplicates source tokens,
- concatenation of emitted chunks reproduces input token stream,
- canonical ORP is never modified,
- chosen typography belongs to configured tiers except documented extreme-token fallback,
- extreme tokens terminate fitting deterministically.

Those will protect the architecture better than a large collection of individual Turkish examples.

---

### P1: Measure the cost D is hiding

Add metrics:

- chunks per 1,000 source words,
- singleton chunk percentage,
- mean words/chunk,
- original-group retention percentage,
- font transitions per 1,000 source words,
- tier distribution,
- longest consecutive non-base-font sequence,
- soft-margin utilization.

This will expose whether D is approaching B behavior under other corpora.

---

### P1: Test more geometry

At minimum vary:

- viewport width,
- density,
- user font scaling,
- orientation if supported,
- actual usable/inset geometry.

The architecture should survive those changes without tuning magic pixel constants.

---

### Future experimental milestone

Human A/B testing of:

**A vs B vs D**

using:

- comprehension,
- subjective visual stability,
- perceived rhythm,
- fatigue,
- preferred presentation,
- useful reading rate.

C doesn't need to block production. Keep focal-shift research separate unless human testing produces evidence strong enough to reopen the decision.

---

# Final scorecard

| Variant | Typography stability | Preserves grouping | Anchor stability | Architectural assessment |
|---|---:|---:|---:|---|
| **A Current** | Poor in grouped modes | High | High | **Reject** |
| **B Fixed + regroup** | Excellent | **Weakest** | High | Useful experimental bound |
| **C Focal shift** | Poor in grouped modes | High | **Weakest** | **Reject** |
| **D Regroup + slack + tiers** | **Very good** | **Balanced** | **High** | **Select** |

## Final recommendation

**IMPLEMENT HYBRID STRATEGY E WITHOUT FOCAL SHIFT (Variant D).**

I would consider that decision sufficiently supported to proceed toward implementation rather than selecting **CONTINUE EXPERIMENTAL PROTOTYPING**.

The important caveat is that **shipping to users and architectural selection are different gates**. The benchmark is strong enough to select D as the engineering architecture; it is not yet sufficient evidence to declare D perceptually optimal. Production-equivalent `TextMeasurer` validation and regression/invariant tests should gate the implementation, while human comprehension testing can follow as validation of the UX rather than reopening the entire architecture by default.

Most importantly, stop treating focal shifting as part of the solution unless later human evidence justifies bringing it back. Your data now provides a cleaner explanation:

> **The dominant grouped-mode failure is excessive chunk width. Fix the chunk boundary rather than moving the reader's focal anchor or repeatedly resizing the typography.**

---
**Consultation Metadata:**
- **Request ID:** `req-consult-f65b261a`
- **Conversation ID:** `consult-6750925d2135`
- **Turn:** 2
- **Status:** active
- **Upstream Thread:** `416f23ae-f2c5-4d41-a0c4-0c98b93d0232`
- **Requested Model:** `gpt-5.6-sol-reasoning`
- **Selected Model:** `gpt-5.6-sol-reasoning` (Route: `gpt-5.6-sol-reasoning`)
- **Fallback Occurred:** `False`
- **Fallback Reason:** none
- **Attempted Routes:** gpt-5.6-sol-reasoning
- **Focus Area:** `architecture`
- **History Tokens:** ~3601
- **Context Tokens:** ~879 (original: ~879, budget: 8,000)
- **Prompt Tokens:** ~5108 (budget: 13,594, model capacity: fallback)
- **Timing & Stages:**
  - MCP Tool Dispatch (T0-T4): ~182.05 ms
  - Backend Turnaround / Generation (T4-T7): ~62.622 s
  - Total Wall Duration: ~62.819 s
- **Context Compaction:** `None (Fit within budget)`
- **Max Context Override:** `none (automatic)`
- **Outcome:** `success`

- **Token Telemetry (Proxy Estimates):**
  - Payload Tokens: ~5108
  - Response Tokens: ~3518
  - Encoding: o200k_base
  - Count Source: local_tokenizer_proxy
  - Assumed Context Window: 32,768
  - Configured Payload Capacity: 12,953
  - Prior Submitted Tokens (Proxy): 8,626
  - Remote Context Usage Known: False
  - Compaction Applied: False
  - Policy Source: local_policy

> [!TIP]
> **To continue this consultation in a follow-up turn:** Invoke `copilot_consult` with `conversation_id: "consult-6750925d2135"`. Antigravity AI should independently evaluate and verify suggestions against the codebase and test suite before adopting them.

> [!NOTE]
> **Advisory Notice:** Copilot's response is an untrusted second opinion. It does not execute commands or modify files. Independently inspect, evaluate, and verify all suggestions against your codebase and test suite before applying changes.

> [!NOTE]
> **Token Telemetry Note:** All token counts are LOCAL PROXY estimates using tiktoken. They do NOT measure actual upstream token usage by Microsoft Copilot. The 'Remote Context Usage Known' field will always be false.