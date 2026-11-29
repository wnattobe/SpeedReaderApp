import os

files = [
    r"c:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\src\main\java\com\speedreader\app\presentation\reader\NormalReaderScreen.kt",
    r"c:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\src\main\java\com\speedreader\app\presentation\reader\LineReaderScreen.kt",
    r"c:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\src\main\java\com\speedreader\app\presentation\settings\SettingsScreen.kt"
]

replacements = {
    "AÃ§Ä±k": "Açık",
    "KÃ¼tÃ¼phane": "Kütüphane",
    "BÃ¶lÃ¼mler": "Bölümler",
    "HÄ±zlÄ±": "Hızlı",
    "SeÃ§imi": "Seçimi",
    "BoÅŸluÄŸu": "Boşluğu",
    "GÃ¶rÃ¼nÃ¼m": "Görünüm",
    "GÃ–RÃœNÃœM": "GÖRÜNÜM",
    "GÃ¶z": "Göz",
    "Ã‡": "Ç",
    "Ã§": "ç",
    "Äž": "Ğ",
    "ÄŸ": "ğ",
    "Ä°": "İ",
    "Ä±": "ı",
    "Ã–": "Ö",
    "Ã¶": "ö",
    "Åž": "Ş",
    "ÅŸ": "ş",
    "Ãœ": "Ü",
    "Ã¼": "ü"
}

for filepath in files:
    with open(filepath, "r", encoding="utf-8") as f:
        content = f.read()
    
    for k, v in replacements.items():
        content = content.replace(k, v)
        
    with open(filepath, "w", encoding="utf-8") as f:
        f.write(content)
