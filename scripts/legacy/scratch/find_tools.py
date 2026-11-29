import re

with open(r'C:\Users\Administrator\Windows-Copilot-API-restart-fix\server\mcp_server.py', 'r', encoding='utf-8') as f:
    text = f.read()

tools = re.findall(r'"name":\s*"([^"]+)"', text)
print("Tools in mcp_server.py:", tools)
