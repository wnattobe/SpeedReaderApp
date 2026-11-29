import sqlite3

try:
    conn = sqlite3.connect('v5_db.sqlite')
    cursor = conn.cursor()
    cursor.execute("SELECT sql FROM sqlite_master WHERE type='table';")
    for row in cursor.fetchall():
        if row[0]:
            print(row[0])
    cursor.execute("PRAGMA user_version;")
    print('Version:', cursor.fetchone()[0])
except Exception as e:
    print('Error:', e)
