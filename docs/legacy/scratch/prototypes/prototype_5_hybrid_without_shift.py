"""
SpeedReader Typography Prototype 5: Hybrid Strategy E WITHOUT Focal Shifting (Variant D)
Architecturally recommended variant by GPT-5.6 Sol Thinking.
Components:
1. Canonical ORP strictly preserved (0.0px focal error, zero anchor displacement).
2. Bounded Soft Slack (+24px slack = 516px half-width).
3. Adaptive Regrouping in multi-word / Smart modes (split oversized chunks before scaling).
4. Quantized Fallback Tiers (44, 40, 36, 32) with Hysteresis State.
5. Dynamic Extreme Long-Word Fallback for true outliers (>984px safe width).
"""

from typing import List, Tuple

class HybridWithoutFocalShiftEngine:
    TIERS = [44.0, 40.0, 36.0, 32.0]

    def __init__(self, screen_w_px=1080.0, safe_margin_px=48.0, slack_px=24.0, hysteresis_cooldown=3):
        self.screen_w_px = screen_w_px
        self.safe_margin_px = safe_margin_px
        self.marker_x_px = screen_w_px / 2.0 # 540.0
        self.half_w_px = self.marker_x_px - safe_margin_px # 492.0
        self.effective_half_w_px = self.half_w_px + slack_px # 516.0
        self.max_safe_w_px = screen_w_px - 2 * safe_margin_px # 984.0

        # State memory for hysteresis
        self.current_tier = 44.0
        self.safe_frames_streak = 0
        self.cooldown = hysteresis_cooldown

    def process_chunk(self, words: List[str], measure_func) -> Tuple[List[str], float, bool, bool]:
        """
        Processes a presentation chunk:
        1. If multi-word exceeds capacity, regroups (splits).
        2. Measures with canonical ORP.
        3. If fits in soft-slack (516px), retains 44sp.
        4. If fails, applies quantized tier (40, 36, 32) with hysteresis.
        5. If single word exceeds 984px, applies dynamic fit.
        Returns: (rendered_words, final_sp, was_split, was_scaled)
        """
        curr_words = list(words)
        was_split = False

        # Step 1: Adaptive regrouping for multi-word
        while len(curr_words) > 1:
            text = " ".join(curr_words)
            ax, total_w = measure_func(text, 44.0)
            max_extent = max(ax, total_w - ax)
            if max_extent <= self.effective_half_w_px and total_w <= self.max_safe_w_px:
                # Group fits safely
                break
            # Regroup: pop last word
            curr_words.pop()
            was_split = True

        # Rendered text and canonical anchor
        text = " ".join(curr_words)
        ax, total_w = measure_func(text, 44.0)
        max_extent = max(ax, total_w - ax)

        # Step 2: Check soft slack at 44sp
        if max_extent <= self.effective_half_w_px:
            # Headroom available: can step up if in cooldown
            if self.current_tier < 44.0:
                self.safe_frames_streak += 1
                if self.safe_frames_streak >= self.cooldown:
                    self.current_tier = 44.0
                    self.safe_frames_streak = 0
            else:
                self.safe_frames_streak = 0
            return curr_words, self.current_tier, was_split, (self.current_tier < 44.0)

        # Step 3: Quantized Tiers with Hysteresis
        chosen_tier = 32.0
        for tier in [40.0, 36.0, 32.0]:
            t_ax, t_total_w = measure_func(text, tier)
            t_extent = max(t_ax, t_total_w - t_ax)
            if t_extent <= self.effective_half_w_px and t_total_w <= self.max_safe_w_px:
                chosen_tier = tier
                break

        # Immediate step-down for safety
        self.current_tier = chosen_tier
        self.safe_frames_streak = 0

        # Step 4: True outlier extreme long word fallback
        if total_w > self.max_safe_w_px:
            scale = (self.max_safe_w_px * 0.98) / total_w
            fallback_sp = max(13.0, min(32.0, 32.0 * scale))
            return curr_words, fallback_sp, was_split, True

        return curr_words, self.current_tier, was_split, True

if __name__ == "__main__":
    def dummy_measure(text, sp):
        w = len(text) * 70.0 * (sp / 44.0)
        ax = w * 0.35
        return ax, w

    engine = HybridWithoutFocalShiftEngine()
    test_stream = [
        ["Osmanlı", "ordusu", "zedelenmişti"],
        ["her", "tarafta"],
        ["muvaffakiyetsizleştiricileştiriveremeyebileceklerimizdenmişsinizcesine"],
        ["kısa", "ve", "net"],
        ["bir", "başka", "cümle"]
    ]
    for chunk in test_stream:
        w_res, sp, split, scaled = engine.process_chunk(chunk, dummy_measure)
        print(f"Chunk: {w_res} -> sp={sp}sp (split={split}, scaled={scaled})")
