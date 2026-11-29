"""
SpeedReader Typography Prototype 4: Hybrid Strategy E with Focal Shifting
Components:
1. +24px Soft Slack (516px half-width).
2. Overflow-Aware Focal Shift (+1 / +2 characters) if total_w <= 984px.
3. Quantized tiers (44, 40, 36, 32).
4. Extreme long word fallback.
"""

from typing import List, Tuple

class HybridWithFocalShiftEngine:
    TIERS = [44.0, 40.0, 36.0, 32.0]

    def __init__(self, screen_w_px=1080.0, safe_margin_px=48.0, slack_px=24.0):
        self.screen_w_px = screen_w_px
        self.safe_margin_px = safe_margin_px
        self.marker_x_px = screen_w_px / 2.0 # 540.0
        self.half_w_px = self.marker_x_px - safe_margin_px # 492.0
        self.effective_half_w_px = self.half_w_px + slack_px # 516.0
        self.max_safe_w_px = screen_w_px - 2 * safe_margin_px # 984.0

    def fit_and_align(self, text: str, canonical_orp: int, measure_func):
        """
        Attempts:
        1. 44sp with canonical ORP within effective_half_w_px (516px).
        2. If fails but total_w <= 984px, shifts anchor +1 or +2 characters.
        3. If still fails, tries quantized tiers (40, 36, 32).
        4. If 32sp still violates hard safe width, dynamic scale.
        """
        # Step 1: Canonical ORP at 44sp
        ax, total_w, centers = measure_func(text, 44.0, canonical_orp)
        max_extent = max(ax, total_w - ax)

        if max_extent <= self.effective_half_w_px:
            return 44.0, canonical_orp, 0, False

        # Step 2: Focal shift (+1 or +2) if total width fits screen
        if total_w <= self.max_safe_w_px:
            for shift in [1, 2]:
                cand_idx = canonical_orp + shift
                if cand_idx < len(text) and text[cand_idx] != ' ':
                    c_ax = centers[cand_idx]
                    c_extent = max(c_ax, total_w - c_ax)
                    if c_extent <= self.effective_half_w_px:
                        return 44.0, cand_idx, shift, False

        # Step 3: Quantized Tiers
        for tier in [40.0, 36.0, 32.0]:
            t_ax, t_total_w, t_centers = measure_func(text, tier, canonical_orp)
            t_extent = max(t_ax, t_total_w - t_ax)
            if t_extent <= self.effective_half_w_px:
                return tier, canonical_orp, 0, True

        # Step 4: Dynamic extreme fallback
        scale = (self.max_safe_w_px * 0.98) / total_w
        fallback_sp = max(13.0, min(32.0, 32.0 * scale))
        return fallback_sp, canonical_orp, 0, True

if __name__ == "__main__":
    def dummy_measure(text, sp, orp):
        w = len(text) * 70.0 * (sp / 44.0)
        centers = [(i + 0.5) * (w / len(text)) for i in range(len(text))]
        ax = centers[orp]
        return ax, w, centers

    engine = HybridWithFocalShiftEngine()
    word = "kitaplarından"
    orp = 4
    sp, chosen_orp, shift, scaled = engine.fit_and_align(word, orp, dummy_measure)
    print(f"Prototype 4: sp={sp}sp, chosen_orp={chosen_orp} (shift=+{shift}), scaled={scaled}")
