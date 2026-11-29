with open(r'C:\Users\Administrator\Windows-Copilot-API-restart-fix\tests\e2e_mcp_runner.py', 'r', encoding='utf-8') as f:
    lines = f.readlines()

for i in range(120, min(240, len(lines))):
    print(lines[i], end='')
