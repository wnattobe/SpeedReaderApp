with open(r'C:\Users\Administrator\Windows-Copilot-API-restart-fix\server\mcp_server.py', 'r', encoding='utf-8') as f:
    lines = f.readlines()

for i in range(745, 820):
    print(f"{i+1}: {lines[i]}", end='')
