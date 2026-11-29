"""
SpeedReader Typography Prototype 3: Quantized Fallback Tiers with Hysteresis
Replaces decimal floating-point font fluctuations with stable discrete tiers.
"""

from typing import List, Tuple

class QuantizedFallbackTiersEngine:
    TIERS = [44.0, 40.0, 36.0, 32.0]

    def __init__(self, half_w_px=492.0, max_safe_w_px=984.0, hysteresis_cooldown_frames=3):
        self.half_w_px = half_w_px
        self.max_safe_w_px = max_safe_w_px
        self.current_tier = 44.0
        self.frames_at_current = 0
        self.cooldown = hysteresis_cooldown_frames

    def fit(self, text: str, measure_func) -> Tuple[float, int, bool]:
        """
        Determines the quantized tier for the chunk.
        Uses hysteresis to prevent rapid flutter between consecutive groups.
        Returns: (fitted_sp, tier_index, tier_changed)
        """
        chosen_tier = 32.0
        for tier in self.TIERS:
            ax, total_w = measure_func(text, tier)
            max_extent = max(ax, total_w - ax)
            if max_extent <= self.half_w_px and total_w <= self.max_safe_w_px:
                chosen_tier = tier
                break

        # Check hysteresis
        changed = False
        if chosen_tier != self.current_tier:
            # If stepping down: immediate drop allowed for safety
            if chosen_tier < self.current_tier:
                self.current_tier = chosen_tier
                self.frames_at_current = 0
                changed = True
            else:
                # If stepping up: require cooldown frames of headroom
                self.frames_at_current += 1
                if self.frames_at_current >= self.cooldown:
                    self.current_tier = chosen_tier
                    self.frames_at_current = 0
                    changed = True
        else:
            self.frames_at_current += 1

        tier_idx = self.TIERS.index(self.current_tier) if self.current_tier in self.TIERS else -1
        return self.current_tier, tier_idx, changed

if __name__ == "__main__":
    def dummy_measure(text, sp):
        w = len(text) * 70.0 * (sp / 44.0)
        ax = w * 0.35
        return ax, w

    engine = QuantizedFallbackTiersEngine()
    for w in ["kısa", "birazcıkdahauzun", "olağanüstüuzunluktabirörnek", "kısa", "kısa"]:
        sp, idx, ch = engine.fit(w, dummy_measure)
        print(f"Word: '{w[:10]}...' -> Tier {idx}: {sp}sp (changed={ch})")
