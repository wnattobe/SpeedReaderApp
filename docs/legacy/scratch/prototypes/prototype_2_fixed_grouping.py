"""
SpeedReader Typography Prototype 2: Fixed Base Font + Adaptive Grouping
Preserves base font size (44sp) by dynamically splitting multi-word chunks
before touching font scale.
"""

from typing import List, Tuple

class FixedBaseFontAdaptiveGroupingEngine:
    def __init__(self, screen_w_px=1080.0, margin_dp=16.0, density=3.0, base_font_sp=44.0, max_safe_w_px=984.0):
        self.screen_w_px = screen_w_px
        self.safe_margin_px = margin_dp * density # 48px
        self.marker_x_px = screen_w_px / 2.0 # 540px
        self.half_w_px = self.marker_x_px - self.safe_margin_px # 492px
        self.base_font_sp = base_font_sp
        self.max_safe_w_px = max_safe_w_px

    def plan_and_fit(self, words: List[str], measure_func) -> Tuple[List[str], float, bool, bool]:
        """
        Takes candidate words for a chunk.
        If chunk exceeds safe bounds at 44sp, decomposes chunk into smaller sub-group (e.g. 3 -> 2 -> 1).
        Only if a single word still exceeds max_safe_w_px does it scale font down.
        Returns: (rendered_words, final_sp, was_split, was_scaled)
        """
        curr_words = list(words)
        was_split = False

        while len(curr_words) > 1:
            text = " ".join(curr_words)
            anchor_x, total_w = measure_func(text, self.base_font_sp)
            max_extent = max(anchor_x, total_w - anchor_x)

            if max_extent <= self.half_w_px and total_w <= self.max_safe_w_px:
                # Fits perfectly at 44sp
                return curr_words, self.base_font_sp, was_split, False

            # Exceeds bounds: pop last word to reduce group width
            curr_words.pop()
            was_split = True

        # Now curr_words has 1 word
        single_text = curr_words[0]
        anchor_x, total_w = measure_func(single_text, self.base_font_sp)

        # In single word, if total_w fits inside safe screen width (984px), keep 44sp!
        if total_w <= self.max_safe_w_px:
            return curr_words, self.base_font_sp, was_split, False

        # True overflow word: scale minimally to fit total safe width
        scale = (self.max_safe_w_px * 0.98) / total_w
        fitted_sp = max(13.0, min(self.base_font_sp, self.base_font_sp * scale))
        return curr_words, fitted_sp, was_split, True

if __name__ == "__main__":
    def dummy_measure(text, sp):
        # approx 70px per char at 44sp
        w = len(text) * 70.0 * (sp / 44.0)
        ax = w * 0.35
        return ax, w

    engine = FixedBaseFontAdaptiveGroupingEngine()
    words = ["Osmanlı", "ordusu", "zedelenmişti"]
    res_words, sp, split, scaled = engine.plan_and_fit(words, dummy_measure)
    print(f"Prototype 2: words={res_words}, sp={sp}sp, was_split={split}, was_scaled={scaled}")
