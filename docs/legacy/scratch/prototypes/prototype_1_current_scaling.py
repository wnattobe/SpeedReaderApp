"""
SpeedReader Typography Prototype 1: Current Adaptive Scaling (Baseline)
Matches production RsvpScreen.kt & RsvpChunk.kt calculateFittedFontSize logic.
"""

class CurrentAdaptiveScalingEngine:
    def __init__(self, screen_w_px=1080.0, margin_dp=16.0, density=3.0, base_font_sp=44.0, min_font_sp=13.0):
        self.screen_w_px = screen_w_px
        self.safe_margin_px = margin_dp * density # 48px
        self.marker_x_px = screen_w_px / 2.0 # 540px
        self.available_half_w_px = self.marker_x_px - self.safe_margin_px # 492px
        self.base_font_sp = base_font_sp
        self.min_font_sp = min_font_sp
        self.density = density

    def fit_chunk(self, text: str, anchor_x_px: float, total_w_px: float, current_sp: float = 44.0):
        """
        Calculates fitted font size based on maxExtent = max(anchor_x, total_w - anchor_x)
        against available_half_w_px (492px).
        """
        max_extent_px = max(anchor_x_px, total_w_px - anchor_x_px)
        if max_extent_px <= self.available_half_w_px or self.available_half_w_px <= 0.0:
            return current_sp, False, max_extent_px

        scale = (self.available_half_w_px * 0.98) / max_extent_px
        floor = max(10.0, self.min_font_sp)
        fitted_sp = max(floor, min(current_sp, current_sp * scale))
        return fitted_sp, True, max_extent_px

    def compute_start_x(self, anchor_x_px: float, total_w_px: float):
        desired_start_x = self.marker_x_px - anchor_x_px
        safe_w = self.screen_w_px - 2 * self.safe_margin_px
        if total_w_px <= safe_w:
            min_x = self.safe_margin_px
            max_x = self.screen_w_px - self.safe_margin_px - total_w_px
            return max(min_x, min(max_x, desired_start_x))
        else:
            return self.safe_margin_px

if __name__ == "__main__":
    engine = CurrentAdaptiveScalingEngine()
    # Test sample word: "kitaplarindan"
    # anchor_x = 240px, total_w = 750px at 44sp
    fitted_sp, scaled, max_ext = engine.fit_chunk("kitaplarından", 240.0, 750.0, 44.0)
    print(f"Current Scaling: fitted_sp={fitted_sp:.2f}sp, scaled={scaled}, max_ext={max_ext:.1f}px")
