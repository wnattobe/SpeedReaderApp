import sqlite3

conn = sqlite3.connect(r'C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\v5_db.sqlite')
rows = conn.execute("SELECT bookUri, pageIndex, length(text) FROM page_cache").fetchall()
print("Page count in page_cache:", len(rows))
total_text = ""
for r in conn.execute("SELECT text FROM page_cache WHERE text IS NOT NULL"):
    total_text += " " + r[0]

words = total_text.split()
print("Total words in page_cache:", len(words))

# Also check books titles
books = conn.execute("SELECT title, format, totalWords FROM books").fetchall()
for b in books[:10]:
    print("Book:", b)
