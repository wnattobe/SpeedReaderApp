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

client = StdioMCPClient()
try:
    print("1. Handshake...")
    _, init_resp = client.send_request("initialize", {
        "protocolVersion": "2024-11-05",
        "capabilities": {},
        "clientInfo": {"name": "AntigravityVerifier", "version": "1.0"},
    })
    client.send_notification("notifications/initialized")
    print("Handshake OK.")

    print("\n2. Discover tools...")
    _, tools_resp = client.send_request("tools/list")
    tools = [t["name"] for t in tools_resp["result"]["tools"]]
    print("Tools:", tools)

    print("\n3. Check copilot_bridge_status...")
    _, status_resp = client.send_request("tools/call", {
        "name": "copilot_bridge_status",
        "arguments": {"timeout": 5.0},
    })
    print("Bridge Status Result:")
    print(status_resp["result"]["content"][0]["text"])

    print("\n4. Check copilot_list_models...")
    _, models_resp = client.send_request("tools/call", {
        "name": "copilot_list_models",
        "arguments": {},
    })
    print("Models Result:")
    print(models_resp["result"]["content"][0]["text"])

finally:
    client.close()
