### Copilot Advisory (Model: `gpt-5.6-sol-reasoning`)

My independent view is that Strategy E is directionally good, but the **five mechanisms should not have equal authority**. The architecture should prioritize *measured geometry → regrouping → stable typography*, and treat focal shifting as a tightly bounded exception rather than a normal fitting mechanism.

The evidence base also does not justify strong claims that +1/+2 ORP shifts are harmless in Turkish. What is better supported is the general principle that RSVP benefits from a stable focal target, while typography and crowding materially influence RSVP performance. citeturn1search7turn1search12

## Bottom line

I would change Strategy E to this priority order:

**Measure → Group → Small geometric tolerance → Stable font tier → Exceptional focal shift → Long-word fallback**

That is materially different from simply running stages 1–5 as listed.

---

# 1. +24 px dead zone: geometrically reasonable, not universally “safe”

For your stated device:

- viewport width = 1080 px
- nominal margins = 48 px
- safe interval = `[48, 1032]`
- marker = 540 px
- nominal half-extent = 492 px

Allowing a 516 px extent gives:

`540 + 516 = 1056 px`

So you are **not actually staying inside the existing safe region**. You are consuming 24 px of its 48 px margin.

That leaves only:

`1080 - 1056 = 24 px = 8 dp`

Consequently, I would reject the terminology **"safe width"** for the 516 px threshold. It is a **soft comfort boundary**, not necessarily a system/display-safe boundary.

### Curved OLED / cutouts

The important architectural mistake would be encoding:

```text
halfWidth + 24px
```

as an invariant.

The available slack should instead derive from the actual usable horizontal bounds:

`allowedRight = usableRight - anchorX`

and similarly:

`allowedLeft = anchorX - usableLeft`

where `usableLeft/right` incorporate whatever window/inset policy the app actually uses.

A centered display cutout or system inset is a different constraint from an aesthetically desirable text margin. Those concepts should not be conflated.

### Recommendation

Keep 24 px as an **experimentally selected maximum comfort-slack parameter**, not as a cross-device constant.

Prefer something conceptually like:

`softSlack = min(configuredSlack, actualAvailableSlack)`

and define it in `dp`, resolved to pixels for measurement.

**Verdict: KEEP, but redefine it as bounded soft slack.**

---

# 2. Focal shift: useful mathematically, questionable perceptually

This is where I would push back hardest on Round 1.

Moving ORP +1 character allows approximately another glyph advance to move from the right side to the left side. With your stated approximate glyph widths, that can reclaim tens of pixels of right-tail capacity.

So geometrically it can clearly rescue cases.

But that does **not** establish perceptual equivalence.

The point of ORP-style RSVP presentation is precisely to make successive words share a stable visual target. Contemporary RSVP implementations describe that stable anchor as reducing visual repositioning between words. citeturn1search1turn1search2

Therefore:

> "ORP shift eliminates scaling"

is not sufficient evidence that ORP shift produces a better reader.

You are exchanging one type of instability for another:

**font-size instability → lexical anchor instability**

At 400+ WPM, the user gets roughly 150 ms/word before timing adjustments. I would be cautious about producing patterns such as:

`ORP → ORP+1 → ORP → ORP+2 → ORP`

even though the marker itself remains stationary.

Importantly, I **cannot substantiate from the sources found** a specific claim that a one-character ORP shift causes measurable micro-saccades or a particular recognition penalty for Turkish readers. That needs empirical testing rather than being asserted either way.

### Turkish complicates the argument

Turkish's productive suffixation makes long word forms common enough that the system needs robust handling, but that alone does not prove that shifting ORP is perceptually preferable to slightly reducing type size.

So I would demote focal shifting.

Use it only when:

1. nominal ORP fails,
2. regrouping cannot solve the problem,
3. 44sp can otherwise be retained,
4. shift is at most one position normally,
5. `+2` is reserved for exceptional cases,
6. the system has hysteresis preventing frame-to-frame anchor flipping.

**Verdict: KEEP experimentally, but make it a late-stage exception.**

---

# 3. Adaptive grouping should come before focal shifting

Yes. This is where I think Strategy E has the greatest architectural leverage.

For multi-word chunks, grouping created the width problem in the first place. Changing typography or ORP to compensate is solving the consequence rather than the cause.

If:

> `"longword shortword anotherword"`

doesn't fit comfortably at 44sp, first attempt:

> `"longword shortword"`  
> `"anotherword"`

or another semantically acceptable partition.

That preserves:

- 44sp typography
- normal ORP
- marker stability
- predictable perceptual geometry

It does alter temporal grouping, so it isn't free. But for grouped RSVP, chunk formation is explicitly under engine control.

### Key distinction

Adaptive grouping can eliminate scaling generated by **multi-word composition**.

It cannot eliminate scaling generated by:

**one intrinsically oversized token.**

Your Round 1 result that 81.2% of *single-word scaling events* are asymmetric-tail failures suggests another interesting possibility: many of those words may fit the screen perfectly well while violating only the ORP-centered half-width constraint.

Those cases are exactly where geometric tolerance becomes interesting.

**Recommendation: grouping before focal manipulation.**

---

# 4. I would reject 13.5 “optical units” as the authoritative threshold

This is the weakest part of Strategy E technically.

Unless "optical unit" is rigorously tied to the actual shaped text produced by the rendering stack, it becomes a heuristic proxy for something you already know how to measure.

Your engine has `TextMeasurer`.

Use the renderer's measured geometry.

Character count is not sufficient either.

A string's rendered width depends on factors including font, size, glyph shapes and shaping. More broadly, RSVP research demonstrates surprisingly large performance differences across fonts associated with crowding characteristics, reinforcing that typography cannot safely be reduced to character count alone. citeturn1search7

Thus:

### Bad authority

`characters <= N`

### Better predictor

`estimatedOpticalUnits <= 13.5`

### Actual authority

`TextMeasurer.measure(...)`

"Optical units" can still be valuable for an inexpensive **group-selection heuristic**, but they should never approve a presentation that the actual rendered measurement rejects.

A sound design is:

`cheap estimate → candidate grouping → TextMeasurer verification`

**Verdict: 13.5 can be a heuristic tuning parameter, not a layout invariant.**

---

# 5. Quantized tiers: good architecture, but four tiers may be too coarse

I agree with the motivation more than the exact numbers.

There is evidence that print size meaningfully affects reading performance, while older RSVP work also shows reader preference can vary by font size. citeturn1search8turn1search12

Continuous values such as:

`44 → 43.1 → 41.7 → 44 → 39.8 → 42.6sp`

create visible pulsation.

But replacing them with:

`44 → 32 → 44`

is not automatically perceptually better.

The advantage of tiers isn't really that human vision inherently loves round integer `sp` values.

It's **state stability**.

I would use:

- **44sp** preferred
- **40sp** reduced
- **36sp** compact
- **32sp** emergency

but treat these as **layout states**, not merely calculation results.

Here's the critical rule:

> The engine should minimize *transitions*, not merely maximize each individual group's font size.

That means font selection needs memory.

**Verdict: KEEP tiers, but add hysteresis/state.**

---

# 6. Single Turkish word that still cannot fit: make this mathematically foolproof

This should have exactly one terminal invariant:

> **Nothing may render outside the hard usable viewport.**

Not “usually”.

Not “except Turkish words”.

The final fallback should therefore be actual measured fitting.

Conceptually:

1. Measure at 44sp.
2. Use permitted soft slack.
3. Optionally evaluate bounded anchor alternatives.
4. Try 40sp.
5. Try 36sp.
6. Try 32sp.
7. If **measured bounding geometry at 32sp still violates hard bounds**, compute a dynamic size that fits the actual usable width.
8. Re-measure because the relationship should not be assumed perfectly linear.
9. Clamp to an accessibility/readability floor.
10. If it still cannot safely fit at that floor, invoke an explicit exceptional-token presentation mode rather than silently overflowing.

That last state deserves first-class representation.

For example:

`NORMAL`  
`COMPACT`  
`EXTREME_TOKEN`

Do not let pathological tokens contaminate normal typography policy.

Also, the mojibake in your example (`ÅŸ`) should be fixed upstream. Width decisions made over corrupted text are logically meaningless if the user will ultimately see correctly decoded Turkish characters.

---

# 7. Preventing oscillation is more important than choosing perfect thresholds

Do **not** independently optimize every RSVP frame.

That's the major architectural recommendation I would make.

Suppose measured requirements are:

`43.9, 44.2, 43.8, 44.1...`

A stateless fitter can flutter.

Instead introduce a `TypographyPolicy` with hysteresis.

The state might contain:

```text
currentTier
currentAnchorMode
recentPressure
groupsSinceTransition
```

And use asymmetric thresholds:

- dropping a tier requires strong evidence
- returning upward requires appreciable spare capacity
- returning upward requires several consecutive safe groups

Conceptually:

`44 → 40` when 44 definitely fails

but:

`40 → 44` only once 44 has meaningful headroom for several groups.

The same principle applies to focal shifting.

Never allow:

`ORP → +1 → ORP → +1 → ORP`

merely because five consecutive measurements straddle a boundary.

---

# Recommended architecture

I would separate this into four components.

### 1. `GroupPlanner`

Responsible for:

- tokenization
- Smart/multi-word grouping
- candidate splitting
- linguistic/timing constraints

It should **not know font tiers or screen geometry details** beyond a supplied capacity signal.

### 2. `TextGeometryEvaluator`

Single source of truth around Compose measurement.

Input:

`text + font + size + anchor candidate + usable bounds`

Output something like:

`leftExtent, rightExtent, totalWidth, hardFits, comfortFits`

All decisions operate on the same measured coordinate system.

### 3. `TypographyPolicy`

Responsible for:

- preferred 44sp
- soft-slack policy
- 40/36/32 tiers
- bounded focal-shift permission
- hysteresis
- exceptional-token fallback

This makes policy independently testable without entangling Compose UI code.

### 4. `PresentationState`

Keeps cross-group history:

`tier + anchor policy + cooldown/headroom`

That state is essential. Otherwise "adaptive typography" becomes frame-by-frame reactive layout.

---

# My revised Strategy E

I would ship/test this ordering:

**Stage 1: Native presentation**  
44sp + canonical ORP + normal 48px comfort margin.

**Stage 2: Regroup**  
For multi-word presentation, split until acceptable geometry is found.

**Stage 3: Soft-margin relaxation**  
Allow measured content into a bounded portion of the comfort margin, up to your experimentally chosen 24px limit.

**Stage 4: Stable typography adaptation**  
Select 40/36/32sp using hysteresis rather than independently per frame.

**Stage 5: Exceptional fitting**  
For a single word that still fails, test limited focal adaptation and/or dynamically measured fitting, with hard viewport containment as the final invariant.

There is a reasonable alternative experimental branch where **+1 ORP shift precedes 40sp**, but I would *A/B test it rather than encode it as architecture*. Existing RSVP explanations consistently emphasize keeping a stable focal point, while the evidence I found does not establish the perceptual cost of your proposed Turkish-specific anchor displacement. citeturn1search1turn1search2turn1search4

## Final assessment

| Component | Recommendation | Confidence |
|---|---|---|
| +24px slack | **Keep, dynamically bounded** | High |
| +1/+2 focal shift | **Experimental late-stage mechanism** | Medium |
| Adaptive grouping | **Promote to primary solution** | High |
| 13.5 optical units | **Heuristic only; TextMeasurer is authority** | High |
| 44/40/36/32 tiers | **Keep with hysteresis** | Medium-high |
| Dynamic long-word fit | **Mandatory terminal fallback** | High |
| Cross-group state | **Mandatory** | High |

The architectural principle I would adopt is:

> **Preserve temporal and visual stability globally rather than maximizing font size locally.**

That changes the optimization target from *“How do I make this particular group 44sp?”* to *“What sequence of grouping, anchor, and typography decisions produces the least perceptual instability across the reading stream while guaranteeing hard geometric containment?”*

That is, in my view, the stronger long-term foundation for the SpeedReader engine.

---
**Consultation Metadata:**
- **Request ID:** `req-consult-d561a432`
- **Conversation ID:** `consult-6750925d2135`
- **Turn:** 1
- **Status:** active
- **Upstream Thread:** `416f23ae-f2c5-4d41-a0c4-0c98b93d0232`
- **Requested Model:** `gpt-5.6-sol-reasoning`
- **Selected Model:** `gpt-5.6-sol-reasoning` (Route: `gpt-5.6-sol-reasoning`)
- **Fallback Occurred:** `False`
- **Fallback Reason:** none
- **Attempted Routes:** gpt-5.6-sol-reasoning
- **Focus Area:** `architecture`
- **History Tokens:** ~0
- **Context Tokens:** ~298 (original: ~298, budget: 8,000)
- **Prompt Tokens:** ~1098 (budget: 20,452, model capacity: fallback)
- **Timing & Stages:**
  - MCP Tool Dispatch (T0-T4): ~24.14 ms
  - Backend Turnaround / Generation (T4-T7): ~56.044 s
  - Total Wall Duration: ~56.234 s
- **Context Compaction:** `None (Fit within budget)`
- **Max Context Override:** `none (automatic)`
- **Outcome:** `success`

- **Token Telemetry (Proxy Estimates):**
  - Payload Tokens: ~1098
  - Response Tokens: ~2898
  - Encoding: o200k_base
  - Count Source: local_tokenizer_proxy
  - Assumed Context Window: 32,768
  - Configured Payload Capacity: 20,392
  - Prior Submitted Tokens (Proxy): 3,996
  - Remote Context Usage Known: False
  - Compaction Applied: False
  - Policy Source: local_policy

> [!TIP]
> **To continue this consultation in a follow-up turn:** Invoke `copilot_consult` with `conversation_id: "consult-6750925d2135"`. Antigravity AI should independently evaluate and verify suggestions against the codebase and test suite before adopting them.

> [!NOTE]
> **Advisory Notice:** Copilot's response is an untrusted second opinion. It does not execute commands or modify files. Independently inspect, evaluate, and verify all suggestions against your codebase and test suite before applying changes.

> [!NOTE]
> **Token Telemetry Note:** All token counts are LOCAL PROXY estimates using tiktoken. They do NOT measure actual upstream token usage by Microsoft Copilot. The 'Remote Context Usage Known' field will always be false.