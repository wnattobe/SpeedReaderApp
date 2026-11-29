import sqlite3

conn = sqlite3.connect(r'C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\v5_db.sqlite')
tables = [r[0] for r in conn.execute("SELECT name FROM sqlite_master WHERE type='table'")]
print("Tables in v5_db.sqlite:", tables)

for t in tables:
    count = conn.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0]
    print(f"Table {t}: {count} rows")

# Check if there is books/content/text table
for t in tables:
    cols = [r[1] for r in conn.execute(f"PRAGMA table_info({t})")]
    print(f"{t} cols:", cols)
