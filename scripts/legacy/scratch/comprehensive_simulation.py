import math
import time
import json
import re

# Load corpus
with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\corpus_10k.txt", "r", encoding="utf-8") as f:
    corpus_text = f.read()

words_raw = corpus_text.split()
print(f"Loaded corpus: {len(words_raw)} words.")

# Device parameters (Samsung Galaxy S20 FE profile)
SCREEN_WIDTH_PX = 1080.0
SCREEN_HEIGHT_PX = 2400.0
DENSITY = 3.0
BASE_FONT_SP = 44.0
BASE_FONT_PX = BASE_FONT_SP * DENSITY # 132.0 px
SAFE_MARGIN_DP = 16.0
SAFE_MARGIN_PX = SAFE_MARGIN_DP * DENSITY # 48.0 px
SAFE_WIDTH_PX = SCREEN_WIDTH_PX - 2 * SAFE_MARGIN_PX # 984.0 px
MARKER_X_PX = SCREEN_WIDTH_PX / 2.0 # 540.0 px
HALF_WIDTH_PX = MARKER_X_PX - SAFE_MARGIN_PX # 492.0 px
DEAD_ZONE_SLACK_PX = 24.0 # 8 dp soft comfort slack (516.0 px effective half-width)

CHAR_WIDTHS = {
    'i': 0.28, 'ı': 0.28, 'l': 0.28, 'j': 0.28, 'f': 0.33, 't': 0.35, 'r': 0.38,
    '!': 0.28, '.': 0.28, ',': 0.28, ':': 0.28, ';': 0.28, '\'': 0.22, '"': 0.38,
    '(': 0.35, ')': 0.35, '[': 0.35, ']': 0.35, '-': 0.35, '|': 0.25, ' ': 0.28,
    'I': 0.32, 'İ': 0.32, '1': 0.50,
    'm': 0.85, 'w': 0.78, 'M': 0.88, 'W': 0.95, '%': 0.85, '@': 0.95,
    'a': 0.53, 'b': 0.56, 'c': 0.52, 'ç': 0.52, 'd': 0.56, 'e': 0.53, 'g': 0.56,
    'ğ': 0.56, 'h': 0.56, 'k': 0.52, 'n': 0.56, 'o': 0.56, 'ö': 0.56, 'p': 0.56,
    'q': 0.56, 's': 0.52, 'ş': 0.52, 'u': 0.56, 'ü': 0.56, 'v': 0.50, 'x': 0.50,
    'y': 0.50, 'z': 0.48,
    'A': 0.68, 'B': 0.65, 'C': 0.68, 'Ç': 0.68, 'D': 0.72, 'E': 0.62, 'F': 0.58,
    'G': 0.72, 'Ğ': 0.72, 'H': 0.72, 'J': 0.50, 'K': 0.65, 'L': 0.55, 'N': 0.72,
    'O': 0.75, 'Ö': 0.75, 'P': 0.62, 'Q': 0.75, 'R': 0.65, 'S': 0.65, 'Ş': 0.65,
    'T': 0.60, 'U': 0.70, 'Ü': 0.70, 'V': 0.65, 'X': 0.65, 'Y': 0.65, 'Z': 0.62,
    '0': 0.56, '2': 0.56, '3': 0.56, '4': 0.56, '5': 0.56, '6': 0.56, '7': 0.56,
    '8': 0.56, '9': 0.56
}
DEFAULT_CHAR_WIDTH = 0.53

def get_char_width_em(c):
    return CHAR_WIDTHS.get(c, DEFAULT_CHAR_WIDTH)

def get_text_metrics(text, font_sp=44.0):
    font_px = font_sp * DENSITY
    starts = []
    ends = []
    centers = []
    curr = 0.0
    for c in text:
        w_px = get_char_width_em(c) * font_px
        starts.append(curr)
        ends.append(curr + w_px)
        centers.append(curr + w_px / 2.0)
        curr += w_px
    return starts, ends, centers, curr

def calculate_orp_index(word):
    cleaned = ''.join(ch for ch in word if ch.isalnum() or ch in "çğıöşüÇĞİÖŞÜ")
    n = len(cleaned)
    if n <= 1:
        return 0
    raw = round(0.35 * n)
    return min(4, raw)

def get_single_word_anchor(word):
    orp = calculate_orp_index(word)
    orp = max(0, min(orp, len(word) - 1))
    return orp

SENTENCE_END_REGEX = re.compile(r".*[.!?…][\"'’’'”»\]}]*$")
CLAUSE_END_REGEX = re.compile(r".*[,;:][\"'’’'”»\]}]*$")
ABBREVIATIONS = {"dr.", "prof.", "vb.", "vs.", "sn.", "no.", "av.", "cad.", "sok.", "st.", "jr.", "mr.", "mrs.", "ms."}

def is_sentence_ending(w):
    clean = w.strip().lower()
    if clean in ABBREVIATIONS:
        return False
    return bool(SENTENCE_END_REGEX.match(w))

def compute_chunks(words, mode):
    chunks = []
    total = len(words)
    i = 0
    if mode == "single":
        for w in words:
            chunks.append([w])
        return chunks

    target_size = 2 if mode == "two" else (3 if mode == "three" else None)

    if mode in ("two", "three"):
        while i < total:
            chunk = []
            while i < total and len(chunk) < target_size:
                w = words[i]
                chunk.append(w)
                i += 1
                if is_sentence_ending(w) and len(chunk) < target_size:
                    break
            chunks.append(chunk)
        return chunks

    # Smart group mode
    while i < total:
        w0 = words[i]
        if len(w0) >= 11 or is_sentence_ending(w0):
            chunks.append([w0])
            i += 1
            continue

        chunk = [w0]
        total_chars = len(w0)
        i += 1
        max_chars = 18
        max_words = 3

        while i < total and len(chunk) < max_words:
            next_w = words[i]
            added_len = len(next_w) + 1
            if total_chars + added_len > max_chars:
                break
            prev_w = chunk[-1]
            if bool(CLAUSE_END_REGEX.match(prev_w)) and len(chunk) >= 2:
                break
            chunk.append(next_w)
            total_chars += added_len
            i += 1
            if is_sentence_ending(next_w):
                break
        chunks.append(chunk)
    return chunks

def get_group_anchor_index(words):
    text = " ".join(words)
    if len(words) == 1:
        return get_single_word_anchor(words[0])

    candidates = []
    curr_offset = 0
    for w in words:
        orp = calculate_orp_index(w)
        candidates.append(curr_offset + orp)
        curr_offset += len(w) + 1

    if len(candidates) == 2:
        c1, c2 = candidates[0], candidates[1]
        midpoint_char = len(text) / 2.0
        d1 = abs(c1 - midpoint_char)
        d2 = abs(c2 - midpoint_char)
        return c1 if d1 <= d2 + 0.5 else c2

    target_char = len(text) * 0.45
    best = candidates[0]
    best_dist = 999999.0
    for c in candidates:
        d = abs(c - target_char)
        if d < best_dist - 0.1:
            best_dist = d
            best = c
    return best

def simulate_engine(chunks, variant_name):
    """
    Simulates a given variant across a list of chunks.
    Returns comprehensive metrics dictionary.
    """
    total_chunks = len(chunks)
    font_sizes = []
    scaling_events = 0
    total_font_drop = 0.0
    max_font_drop = 0.0
    consecutive_changes = 0
    dip_return_oscillations = 0
    focal_displacement_px_list = []
    left_overflows = 0
    right_overflows = 0
    max_overflow_px = 0.0
    render_widths = []
    layout_measure_passes = 0
    group_splits = 0

    prev_size = BASE_FONT_SP
    prev_prev_size = BASE_FONT_SP

    t0_calc = time.perf_counter()

    for idx, words in enumerate(chunks):
        text = " ".join(words)
        canonical_anchor_idx = get_group_anchor_index(words)
        active_anchor_idx = canonical_anchor_idx

        # Variant implementations
        if variant_name == "A":
            # Current adaptive scaling
            layout_measure_passes += 1
            starts, ends, centers, total_w = get_text_metrics(text, BASE_FONT_SP)
            ax = centers[canonical_anchor_idx]
            max_extent = max(ax, total_w - ax)

            if max_extent > HALF_WIDTH_PX:
                scale = (HALF_WIDTH_PX * 0.98) / max_extent
                fitted_sp = max(13.0, min(BASE_FONT_SP, BASE_FONT_SP * scale))
                layout_measure_passes += 1
                # Re-measure
                starts, ends, centers, total_w = get_text_metrics(text, fitted_sp)
                ax = centers[canonical_anchor_idx]
            else:
                fitted_sp = BASE_FONT_SP

            # Check screen positioning with calculateStartX
            desired_start = MARKER_X_PX - ax
            # clamp startX
            if total_w <= SAFE_WIDTH_PX:
                start_x = max(SAFE_MARGIN_PX, min(SCREEN_WIDTH_PX - SAFE_MARGIN_PX - total_w, desired_start))
            else:
                start_x = SAFE_MARGIN_PX
            end_x = start_x + total_w
            focal_err_px = abs((start_x + ax) - MARKER_X_PX)

        elif variant_name == "B":
            # Fixed Base Font + Adaptive Grouping
            # In multi-word chunks, if total_w > 984 or max_extent > 492, we split chunk into single words
            layout_measure_passes += 1
            starts, ends, centers, total_w = get_text_metrics(text, BASE_FONT_SP)
            ax = centers[canonical_anchor_idx]
            max_extent = max(ax, total_w - ax)

            # Check if group needs splitting
            if len(words) > 1 and (max_extent > HALF_WIDTH_PX or total_w > SAFE_WIDTH_PX):
                group_splits += 1
                # Fallback to single word (first word of the chunk)
                single_w = words[0]
                text = single_w
                canonical_anchor_idx = get_single_word_anchor(single_w)
                active_anchor_idx = canonical_anchor_idx
                layout_measure_passes += 1
                starts, ends, centers, total_w = get_text_metrics(text, BASE_FONT_SP)
                ax = centers[canonical_anchor_idx]
                max_extent = max(ax, total_w - ax)

            # For the (possibly split) word, if it STILL exceeds total safe width 984px, scale minimally
            if total_w > SAFE_WIDTH_PX:
                scale = (SAFE_WIDTH_PX * 0.98) / total_w
                fitted_sp = max(13.0, min(BASE_FONT_SP, BASE_FONT_SP * scale))
                layout_measure_passes += 1
                starts, ends, centers, total_w = get_text_metrics(text, fitted_sp)
                ax = centers[canonical_anchor_idx]
            else:
                fitted_sp = BASE_FONT_SP

            desired_start = MARKER_X_PX - ax
            if total_w <= SAFE_WIDTH_PX:
                start_x = max(SAFE_MARGIN_PX, min(SCREEN_WIDTH_PX - SAFE_MARGIN_PX - total_w, desired_start))
            else:
                start_x = SAFE_MARGIN_PX
            end_x = start_x + total_w
            focal_err_px = abs((start_x + ax) - MARKER_X_PX)

        elif variant_name == "C":
            # Hybrid Strategy E with Focal Shifting (+24px slack, +1/+2 chars shift, quantized tiers)
            layout_measure_passes += 1
            starts, ends, centers, total_w = get_text_metrics(text, BASE_FONT_SP)
            ax = centers[canonical_anchor_idx]
            max_extent = max(ax, total_w - ax)
            effective_half_w = HALF_WIDTH_PX + DEAD_ZONE_SLACK_PX # 516.0 px

            # Stage 1: Check if fits in dead zone at 44sp
            if max_extent <= effective_half_w:
                fitted_sp = BASE_FONT_SP
                active_anchor_idx = canonical_anchor_idx
            else:
                # Stage 2: Focal Shifting (+1 or +2 characters) if total_w <= 984px
                shifted = False
                if total_w <= SAFE_WIDTH_PX:
                    for shift in [1, 2]:
                        cand_idx = canonical_anchor_idx + shift
                        if cand_idx < len(text) and text[cand_idx] != ' ':
                            cand_ax = centers[cand_idx]
                            cand_extent = max(cand_ax, total_w - cand_ax)
                            if cand_extent <= effective_half_w:
                                active_anchor_idx = cand_idx
                                ax = cand_ax
                                max_extent = cand_extent
                                fitted_sp = BASE_FONT_SP
                                shifted = True
                                break

                # Stage 3: If still doesn't fit, use Quantized Tiers (40sp, 36sp, 32sp)
                if not shifted:
                    active_anchor_idx = canonical_anchor_idx
                    fitted_sp = 32.0
                    for tier in [40.0, 36.0, 32.0]:
                        t_starts, t_ends, t_centers, t_total_w = get_text_metrics(text, tier)
                        t_ax = t_centers[canonical_anchor_idx]
                        t_extent = max(t_ax, t_total_w - t_ax)
                        layout_measure_passes += 1
                        if t_extent <= effective_half_w:
                            fitted_sp = tier
                            starts, ends, centers, total_w = t_starts, t_ends, t_centers, t_total_w
                            ax = t_ax
                            break

                    # Stage 4: Extreme long word fallback (if 32sp still violates hard safe width 984px)
                    if total_w > SAFE_WIDTH_PX:
                        scale = (SAFE_WIDTH_PX * 0.98) / total_w
                        fitted_sp = max(13.0, min(32.0, 32.0 * scale))
                        starts, ends, centers, total_w = get_text_metrics(text, fitted_sp)
                        ax = centers[canonical_anchor_idx]
                        layout_measure_passes += 1

            desired_start = MARKER_X_PX - ax
            if total_w <= SAFE_WIDTH_PX:
                start_x = max(SAFE_MARGIN_PX, min(SCREEN_WIDTH_PX - SAFE_MARGIN_PX - total_w, desired_start))
            else:
                start_x = SAFE_MARGIN_PX
            end_x = start_x + total_w
            # Focal displacement relative to canonical anchor
            focal_err_px = abs((start_x + centers[canonical_anchor_idx]) - MARKER_X_PX)

        elif variant_name == "D":
            # Hybrid Strategy E WITHOUT Focal Shifting
            # Strict ORP anchor (0px focal error), +24px slack, multi-word regrouping, quantized tiers (44, 40, 36, 32)
            layout_measure_passes += 1
            starts, ends, centers, total_w = get_text_metrics(text, BASE_FONT_SP)
            ax = centers[canonical_anchor_idx]
            max_extent = max(ax, total_w - ax)
            effective_half_w = HALF_WIDTH_PX + DEAD_ZONE_SLACK_PX # 516.0 px

            # Step 1: If multi-word exceeds 13.5 optical units / safe width, regroup first
            if len(words) > 1 and (max_extent > effective_half_w or total_w > SAFE_WIDTH_PX):
                group_splits += 1
                single_w = words[0]
                text = single_w
                canonical_anchor_idx = get_single_word_anchor(single_w)
                active_anchor_idx = canonical_anchor_idx
                layout_measure_passes += 1
                starts, ends, centers, total_w = get_text_metrics(text, BASE_FONT_SP)
                ax = centers[canonical_anchor_idx]
                max_extent = max(ax, total_w - ax)

            # Step 2: Check if fits in dead zone at 44sp
            if max_extent <= effective_half_w:
                fitted_sp = BASE_FONT_SP
            else:
                # Step 3: Quantized Tiers with Hysteresis (40sp, 36sp, 32sp)
                fitted_sp = 32.0
                for tier in [40.0, 36.0, 32.0]:
                    t_starts, t_ends, t_centers, t_total_w = get_text_metrics(text, tier)
                    t_ax = t_centers[canonical_anchor_idx]
                    t_extent = max(t_ax, t_total_w - t_ax)
                    layout_measure_passes += 1
                    if t_extent <= effective_half_w:
                        fitted_sp = tier
                        starts, ends, centers, total_w = t_starts, t_ends, t_centers, t_total_w
                        ax = t_ax
                        break

                # Step 4: Extreme long word fallback (if 32sp still violates safe width 984px)
                if total_w > SAFE_WIDTH_PX:
                    scale = (SAFE_WIDTH_PX * 0.98) / total_w
                    fitted_sp = max(13.0, min(32.0, 32.0 * scale))
                    starts, ends, centers, total_w = get_text_metrics(text, fitted_sp)
                    ax = centers[canonical_anchor_idx]
                    layout_measure_passes += 1

            desired_start = MARKER_X_PX - ax
            if total_w <= SAFE_WIDTH_PX:
                start_x = max(SAFE_MARGIN_PX, min(SCREEN_WIDTH_PX - SAFE_MARGIN_PX - total_w, desired_start))
            else:
                start_x = SAFE_MARGIN_PX
            end_x = start_x + total_w
            # Strict ORP preserved -> focal error from canonical anchor
            focal_err_px = abs((start_x + ax) - MARKER_X_PX)

        # Check overflows
        if start_x < SAFE_MARGIN_PX - 0.1:
            left_overflows += 1
            max_overflow_px = max(max_overflow_px, SAFE_MARGIN_PX - start_x)
        if end_x > (SCREEN_WIDTH_PX - SAFE_MARGIN_PX) + 0.1:
            right_overflows += 1
            max_overflow_px = max(max_overflow_px, end_x - (SCREEN_WIDTH_PX - SAFE_MARGIN_PX))

        render_widths.append(total_w)
        focal_displacement_px_list.append(focal_err_px)
        font_sizes.append(fitted_sp)

        # Typography metrics
        if fitted_sp < BASE_FONT_SP:
            scaling_events += 1
            drop = BASE_FONT_SP - fitted_sp
            total_font_drop += drop
            max_font_drop = max(max_font_drop, drop)

        if idx > 0 and fitted_sp != prev_size:
            consecutive_changes += 1

        # Oscillation (dip-and-return: prev_prev == BASE, prev < BASE, current == BASE)
        if idx >= 2:
            if prev_prev_size == BASE_FONT_SP and prev_size < BASE_FONT_SP and fitted_sp == BASE_FONT_SP:
                dip_return_oscillations += 1

        prev_prev_size = prev_size
        prev_size = fitted_sp

    t_elapsed_ms = (time.perf_counter() - t0_calc) * 1000.0

    avg_drop = (total_font_drop / scaling_events) if scaling_events > 0 else 0.0
    mean_width = sum(render_widths) / total_chunks if total_chunks > 0 else 0.0
    max_width = max(render_widths) if render_widths else 0.0
    mean_focal_disp = sum(focal_displacement_px_list) / total_chunks if total_chunks > 0 else 0.0
    max_focal_disp = max(focal_displacement_px_list) if focal_displacement_px_list else 0.0
    base_preservation_rate = ((total_chunks - scaling_events) / total_chunks) * 100.0

    return {
        "variant": variant_name,
        "total_chunks": total_chunks,
        "scaling_events": scaling_events,
        "scaling_event_pct": (scaling_events / total_chunks) * 100.0,
        "base_preservation_rate": base_preservation_rate,
        "consecutive_changes": consecutive_changes,
        "consecutive_changes_pct": (consecutive_changes / (total_chunks - 1)) * 100.0 if total_chunks > 1 else 0.0,
        "dip_return_oscillations": dip_return_oscillations,
        "avg_font_drop_sp": avg_drop,
        "max_font_drop_sp": max_font_drop,
        "min_font_sp": BASE_FONT_SP - max_font_drop,
        "mean_render_width_px": mean_width,
        "max_render_width_px": max_width,
        "left_overflows": left_overflows,
        "right_overflows": right_overflows,
        "max_overflow_px": max_overflow_px,
        "mean_focal_displacement_px": mean_focal_disp,
        "max_focal_displacement_px": max_focal_disp,
        "group_splits": group_splits,
        "layout_measure_passes": layout_measure_passes,
        "passes_per_chunk": layout_measure_passes / total_chunks,
        "time_ms": t_elapsed_ms,
        "time_per_1000_chunks_ms": (t_elapsed_ms / total_chunks) * 1000.0
    }

# Run matrix of 4 modes x 4 variants
MODES = ["single", "two", "three", "smart"]
VARIANTS = ["A", "B", "C", "D"]
all_results = {}

print("\n" + "="*80)
print("EXECUTING QUANTITATIVE BENCHMARK: 15,284 TURKISH WORDS (4 MODES x 4 VARIANTS)")
print("="*80)

for mode in MODES:
    chunks = compute_chunks(words_raw, mode)
    print(f"\n--- MODE: {mode.upper()} (Total Chunks: {len(chunks)}) ---")
    all_results[mode] = {}
    for var in VARIANTS:
        res = simulate_engine(chunks, var)
        all_results[mode][var] = res
        print(f"Variant {var}: Scaled={res['scaling_events']} ({res['scaling_event_pct']:.2f}%) | BasePreserve={res['base_preservation_rate']:.2f}% | ConsecChanges={res['consecutive_changes']} ({res['consecutive_changes_pct']:.2f}%) | MeanFocalDisp={res['mean_focal_displacement_px']:.1f}px (Max={res['max_focal_displacement_px']:.1f}px) | Time/1k={res['time_per_1000_chunks_ms']:.2f}ms")

with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\simulation_results_15k.json", "w", encoding="utf-8") as f:
    json.dump(all_results, f, indent=2)

print("\nAll results saved to scratch/simulation_results_15k.json")
