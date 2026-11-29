import json
import os
import subprocess
import sys
import time
from pathlib import Path

PYTHON_EXE = r"C:\Users\Administrator\Windows-Copilot-API-restart-fix\.venv\Scripts\python.exe"
SERVER_SCRIPT = r"C:\Users\Administrator\Windows-Copilot-API-restart-fix\server\mcp_server.py"
PROJECT_ROOT = r"C:\Users\Administrator\Windows-Copilot-API-restart-fix"

class StdioMCPClient:
    def __init__(self):
        env = os.environ.copy()
        env["PYTHONPATH"] = PROJECT_ROOT
        env["COPILOT_BRIDGE_URL"] = "http://127.0.0.1:8000/v1"
        env["COPILOT_DEFAULT_MODEL"] = "gpt-5.6-sol-reasoning"
        env["COPILOT_MODEL_PRIORITY"] = "gpt-5.6-sol-reasoning,gpt-5.6-sol-fast,copilot-reasoning"
        env["COPILOT_DEFAULT_TIMEOUT"] = "300"
        env["COPILOT_MAX_CONSULT_TIMEOUT"] = "300"
        env["COPILOT_MCP_SCOPE"] = "antigravity-local-session"
        env["PYTHONIOENCODING"] = "utf-8"
        env["PYTHONUTF8"] = "1"

        self.proc = subprocess.Popen(
            [PYTHON_EXE, SERVER_SCRIPT],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            encoding="utf-8",
            bufsize=1,
            cwd=PROJECT_ROOT,
            env=env,
        )
        self._msg_id = 0

    def send_request(self, method, params=None):
        self._msg_id += 1
        req_id = self._msg_id
        req = {
            "jsonrpc": "2.0",
            "id": req_id,
            "method": method,
            "params": params or {},
        }
        self.proc.stdin.write(json.dumps(req) + "\n")
        self.proc.stdin.flush()

        while True:
            line = self.proc.stdout.readline()
            if not line:
                raise RuntimeError("MCP server closed connection prematurely.")
            line = line.strip()
            if not line:
                continue
            resp = json.loads(line)
            if resp.get("id") == req_id:
                return req_id, resp

    def send_notification(self, method, params=None):
        notif = {
            "jsonrpc": "2.0",
            "method": method,
            "params": params or {},
        }
        self.proc.stdin.write(json.dumps(notif) + "\n")
        self.proc.stdin.flush()

    def close(self):
        try:
            self.proc.stdin.close()
            self.proc.terminate()
            self.proc.wait(timeout=3.0)
        except Exception:
            try:
                self.proc.kill()
            except Exception:
                pass

def run_round2():
    client = StdioMCPClient()
    try:
        print("[Round 2] Initializing MCP client...")
        _, init_resp = client.send_request("initialize", {
            "protocolVersion": "2024-11-05",
            "capabilities": {},
            "clientInfo": {"name": "AntigravityTypographicResearch", "version": "2.0"},
        })
        client.send_notification("notifications/initialized")
        print("[Round 2] Handshake complete.")

        # Read recovered round 1 summary
        with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\round1_recovered.md", "r", encoding="utf-8") as f:
            round1_content = f.read()

        context_payload = f"""--- PREVIOUS RESEARCH CONTEXT (ROUND 1 RECOVERED) ---
Recovered from consultation session consult-cbed93ccef58:
- Model: copilot-reasoning (Now transitioning to requested frontier reasoning model: gpt-5.6-sol-reasoning)
- Key Finding: 81.2% of single-word scaling events on Samsung Galaxy S20 FE (1080x2400, 360dp, 44sp base font) are caused by the asymmetric right-tail beyond the 492px half-width rather than true screen overflow (984px safe width).
- Key Principle established in Round 1: Exact ORP placement was over-constrained compared to font-size stability. A bounded focal shift (+1/+2 chars) or dead-zone slack can save 44sp.

Target Architecture & Device:
- App: SpeedReaderApp (Android 13, Jetpack Compose, TextMeasurer, density=3.0)
- Viewport: W=1080px (360dp), Safe Margin = 16dp (48px) each side -> Safe Width = 984px (328dp).
- Stationary Crimson Marker: Fixed at X=540px (180dp), halfway.
- Safe Left/Right Extents: [48px .. 1032px]. Available half-width = 492px (164dp).
- Base font: 44sp (Roboto Medium, char width ~65-72px at 3.0 density).
"""

        question_payload = """ROUND 2 CONSULTATION: Deep Evaluation of Strategy E (Five-Stage Hybrid Adaptive Typography)

You are GPT Sol Thinking (gpt-5.6-sol-reasoning). We are conducting an in-depth evaluation of the proposed five-stage "Hybrid Strategy E" for the SpeedReader RSVP Android engine.

The 5 components of Strategy E:
1. +24px Dead Zone Slack: Allow text extent up to 516px (halfWidth 492px + 24px) without scaling, borrowing from the 48px screen margin (reducing margin from 48px to 24px = 8dp).
2. Overflow-Aware Focal Shift (+1 / +2 characters): If the right tail exceeds 516px but total word width <= 984px safe width, shift the anchor glyph 1 or 2 characters to the right of standard ORP (moving text leftward on screen, placing character (ORP+1) or (ORP+2) under the stationary marker).
3. Width-Capped Grouping (in multi-word/Smart modes): If an incoming group exceeds 13.5 optical units (~950px at 44sp), break into smaller chunks (e.g. 2 words or 1 word) BEFORE touching font size.
4. Quantized Font-Size Tiers: Replace continuous decimal scaling (e.g., 41.2sp, 38.7sp) with 4 discrete tiers: Tier 1 (44sp - 100%), Tier 2 (40sp - 91%), Tier 3 (36sp - 82%), Tier 4 (32sp - 73% floor).
5. Extreme Long-Word Handling: For rare monstrous agglutinative Turkish words (e.g., "muvaffakiyetsizleÅŸtiricileÅŸtiriveremeyebileceklerimizdenmiÅŸsinizcesine" - 70+ chars, or 20+ chars), fallback to Tier 4 or dynamic fit.

Please critically evaluate these 5 components. Do not merely rubber-stamp earlier recommendations; challenge them with independent reasoning.

Address these specific technical questions:
1. Is the +24px dead zone mathematically safe across edge-curved OLED displays, status bar cutouts, and reading comfort?
2. Does focal shifting (+1 or +2 characters) improve fitting enough to justify moving away from the optimal recognition point (ORP)? Does shifting the visual anchor cause micro-saccades, cognitive recognition delay, or parafoveal processing penalties in Turkish?
3. Can adaptive grouping alone (breaking multi-word chunks) eliminate most scaling events WITHOUT needing focal shifting?
4. Is 13.5 optical units a valid, robust, and measurable threshold, or is character-based / compose TextMeasurer-based calculation required?
5. Are quantized size tiers (44sp, 40sp, 36sp, 32sp) genuinely better for visual comfort than continuous scaling, or do discrete jumps feel more jarring to the retina during 400+ WPM reading?
6. What is the optimal, foolproof handling when a single Turkish word cannot fit even with all tolerances?
7. How can the engine avoid font-size oscillation (jitter/flutter) between consecutive groups?

Synthesize your evaluation into a clear, rigorous engineering recommendation for the SpeedReader architecture.
"""

        print("[Round 2] Sending consultation request to Copilot MCP (model=gpt-5.6-sol-reasoning)...")
        t0 = time.time()
        _, consult_resp = client.send_request("tools/call", {
            "name": "copilot_consult",
            "arguments": {
                "model": "gpt-5.6-sol-reasoning",
                "question": question_payload,
                "context": context_payload,
                "focus": "architecture",
                "timeout": 300,
            },
        })
        elapsed = time.time() - t0
        print(f"[Round 2] Response received in {elapsed:.1f}s.")

        is_err = consult_resp["result"]["isError"]
        content = consult_resp["result"]["content"][0]["text"]
        print(f"[Round 2] isError: {is_err}")
        print(f"[Round 2] Content length: {len(content)} chars")

        out_path = r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\round2_copilot_result.json"
        with open(out_path, "w", encoding="utf-8") as f:
            json.dump({
                "elapsed_seconds": elapsed,
                "is_error": is_err,
                "content": content,
                "raw_response": consult_resp
            }, f, indent=2, ensure_ascii=False)

        print(f"[Round 2] Saved full output to {out_path}")

    finally:
        client.close()

if __name__ == "__main__":
    run_round2()
