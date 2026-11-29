import sqlite3

db_path = r"C:\Users\Administrator\Windows-Copilot-API-restart-fix\.copilot_state\task_memory.db"
conn = sqlite3.connect(db_path)

row = conn.execute("SELECT conversation_id, turn_index, model, question, context, focus, advice, created_at FROM consultation_turns WHERE conversation_id LIKE '%cbed%'").fetchone()

with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\round1_recovered.md", "w", encoding="utf-8") as f:
    f.write(f"# ROUND 1 RECOVERED CONSULTATION\n\n")
    f.write(f"- Conversation ID: {row[0]}\n")
    f.write(f"- Turn Index: {row[1]}\n")
    f.write(f"- Model: {row[2]}\n")
    f.write(f"- Focus: {row[5]}\n")
    f.write(f"- Created At: {row[7]}\n\n")
    f.write(f"## Question\n\n{row[3]}\n\n")
    f.write(f"## Context\n\n{row[4]}\n\n")
    f.write(f"## Advice / Technical Analysis\n\n{row[6]}\n")

print("Saved round1_recovered.md successfully!")
