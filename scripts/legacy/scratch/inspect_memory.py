import sqlite3

db_path = r"C:\Users\Administrator\Windows-Copilot-API-restart-fix\.copilot_state\task_memory.db"
conn = sqlite3.connect(db_path)

turns = conn.execute("SELECT conversation_id, turn_index, model, question, focus, advice, created_at FROM consultation_turns WHERE conversation_id LIKE '%cbed%'").fetchall()
print(f"Found {len(turns)} turns for cbed:")
for t in turns:
    print("Conv ID:", t[0])
    print("Turn index:", t[1])
    print("Model:", t[2])
    print("Question len:", len(t[3]) if t[3] else 0)
    print("Focus:", t[4])
    print("Advice len:", len(t[5]) if t[5] else 0)
    print("Created at:", t[6])
    print("Advice preview:\n", t[5][:500] if t[5] else "")
