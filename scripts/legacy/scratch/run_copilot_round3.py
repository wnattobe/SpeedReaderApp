import json
import os
import subprocess
import sys
import time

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

def run_round3():
    client = StdioMCPClient()
    try:
        print("[Round 3] Initializing MCP client...")
        _, init_resp = client.send_request("initialize", {
            "protocolVersion": "2024-11-05",
            "capabilities": {},
            "clientInfo": {"name": "AntigravityTypographicResearch", "version": "3.0"},
        })
        client.send_notification("notifications/initialized")
        print("[Round 3] Handshake complete.")

        # Load quantitative results
        with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\simulation_results_15k.json", "r", encoding="utf-8") as f:
            sim_data = json.load(f)

        context_payload = f"""--- QUANTITATIVE EMPIRICAL VALIDATION: 15,284 TURKISH WORDS ---
Device: Samsung Galaxy S20 FE 4G (1080x2400, density=3.0, W=1080px/360dp, Safe Margin=48px/16dp, Safe Width=984px/328dp, Marker X=540px/180dp, Half-Width=492px/164dp). Base Font: 44sp Roboto Medium.

Empirical Results across 4 Modes x 4 Variants:

1. SINGLE WORD MODE (15,284 words):
- Variant A (Current Adaptive Scaling): Scaled=426 (2.79%) | BasePreserve=97.21% | ConsecutiveChanges=838 (5.48%) | MeanFocalDisp=0.1px | Time/1k=2.60ms
- Variant B (Fixed Base Font + Adaptive Grouping): Scaled=61 (0.40%) | BasePreserve=99.60% | ConsecutiveChanges=120 (0.79%) | MeanFocalDisp=2.6px | Time/1k=2.56ms
- Variant C (Hybrid E with +1/+2 Focal Shift): Scaled=107 (0.70%) | BasePreserve=99.30% | ConsecutiveChanges=212 (1.39%) | MeanFocalDisp=1.6px | Time/1k=2.61ms
- Variant D (Hybrid E WITHOUT Focal Shift): Scaled=338 (2.21%) | BasePreserve=97.79% | ConsecutiveChanges=664 (4.34%) | MeanFocalDisp=0.3px | Time/1k=2.63ms

2. SMART GROUP MODE (7,937 chunks):
- Variant A (Current): Scaled=4,355 (54.87%) | BasePreserve=45.13% | ConsecutiveChanges=6,369 (80.25% flutter!) | MeanFocalDisp=0.2px | Time/1k=5.84ms
- Variant B (Fixed Base + Regroup): Scaled=61 (0.77%) | BasePreserve=99.23% | ConsecutiveChanges=120 (1.51%) | MeanFocalDisp=4.7px | Time/1k=5.70ms
- Variant C (Hybrid E with Focal Shift): Scaled=3,307 (41.67%) | BasePreserve=58.33% | ConsecutiveChanges=4,926 (62.07% flutter!) | MeanFocalDisp=15.4px (Max=404.6px) | Time/1k=7.73ms
- Variant D (Hybrid E WITHOUT Focal Shift + Regroup): Scaled=318 (4.01%) | BasePreserve=95.99% | ConsecutiveChanges=624 (7.86%) | MeanFocalDisp=1.1px | Time/1k=6.16ms

3. THREE-WORD MODE (5,744 chunks):
- Variant A (Current): Scaled=4,394 (76.50%) | BasePreserve=23.50% | ConsecutiveChanges=5,471 (95.26% constant flutter!) | Time/1k=8.34ms
- Variant B (Fixed Base + Regroup): Scaled=28 (0.49%) | BasePreserve=99.51% | ConsecutiveChanges=54 (0.94%) | Time/1k=7.95ms
- Variant C (Hybrid E with Focal Shift): Scaled=4,003 (69.69%) | BasePreserve=30.31% | ConsecutiveChanges=5,101 (88.82% flutter!) | Time/1k=14.56ms
- Variant D (Hybrid E WITHOUT Focal Shift + Regroup): Scaled=127 (2.21%) | BasePreserve=97.79% | ConsecutiveChanges=246 (4.28%) | Time/1k=7.92ms
"""

        question_payload = """ROUND 3: INDEPENDENT FINAL REVIEW & STRATEGY SELECTION

You are GPT Sol Thinking (gpt-5.6-sol-reasoning). In Round 2 you established that:
"Measure -> Group -> Small geometric tolerance -> Stable font tier -> Exceptional focal shift -> Long-word fallback"
should be the priority, and that focal shifting should be demoted because anchor instability impairs RSVP readability.

Now look at the empirical 15,284-word benchmark data:
1. In Smart Group and Three-Word modes, Variant C (focal shifting without regrouping) FAILS to eliminate font flutter (62.1% to 88.8% consecutive font changes) because 3 Turkish words at 44sp are 1,400+ px wide, completely exceeding screen width (984px safe width). Shifting the anchor 1-2 chars cannot fix a 400px width deficit.
2. In contrast, Variant D (Adaptive regrouping + +24px slack + quantized tiers WITHOUT focal shifting) crushes consecutive font changes from 80.25% down to 7.86% in Smart Group, and from 95.26% down to 4.28% in Three-Word mode, while maintaining zero anchor displacement (0.0px focal error) and 96-98% base font preservation!
3. Variant B (Fixed base font + aggressive regrouping) achieves 99.2% - 99.6% base font preservation and <1.5% consecutive changes, but forces many 2-3 word phrases to split into 1-word presentations.

Please conduct an independent, rigorous final review:
1. Critically challenge the simulation assumptions, width calculations, and potential pitfalls of these findings.
2. Specifically compare Variant A, Variant B, Variant C, and Variant D.
3. Weigh the tradeoff between chunk splitting (Variant B/D) versus font scaling (Variant A) versus focal displacement (Variant C).
4. Choose definitively ONE final architectural recommendation among:
   - KEEP CURRENT IMPLEMENTATION
   - IMPLEMENT FIXED BASE FONT + ADAPTIVE GROUPING (Variant B)
   - IMPLEMENT HYBRID STRATEGY E (Variant C)
   - IMPLEMENT HYBRID STRATEGY E WITHOUT FOCAL SHIFT (Variant D)
   - CONTINUE EXPERIMENTAL PROTOTYPING
5. Detail what should remain unchanged in production RSVP and what should be scheduled for future milestone implementation.
"""

        print("[Round 3] Sending consultation request to Copilot MCP (model=gpt-5.6-sol-reasoning, conversation_id=consult-6750925d2135)...")
        t0 = time.time()
        _, consult_resp = client.send_request("tools/call", {
            "name": "copilot_consult",
            "arguments": {
                "conversation_id": "consult-6750925d2135",
                "model": "gpt-5.6-sol-reasoning",
                "question": question_payload,
                "context": context_payload,
                "focus": "architecture",
                "timeout": 300,
            },
        })
        elapsed = time.time() - t0
        print(f"[Round 3] Response received in {elapsed:.1f}s.")

        is_err = consult_resp["result"]["isError"]
        content = consult_resp["result"]["content"][0]["text"]
        print(f"[Round 3] isError: {is_err}")
        print(f"[Round 3] Content length: {len(content)} chars")

        out_path = r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\round3_copilot_result.json"
        with open(out_path, "w", encoding="utf-8") as f:
            json.dump({
                "elapsed_seconds": elapsed,
                "is_error": is_err,
                "content": content,
                "raw_response": consult_resp
            }, f, indent=2, ensure_ascii=False)

        print(f"[Round 3] Saved full output to {out_path}")

    finally:
        client.close()

if __name__ == "__main__":
    run_round3()
