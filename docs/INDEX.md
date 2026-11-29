# SpeedReader — Doküman Dizini

Proje kökü temizlendi; tüm `.md` dosyaları ve ekran görüntüleri bu klasör altında toplandı.

## Klasörler

| Klasör | İçerik |
| --- | --- |
| `docs/` (kök) | Ana dokümanlar: audit, changelog, roadmap, QA raporu, feature envanteri, uygulama raporu |
| `docs/product/` | Ürün tanımı: özellik listeleri, yönetici özeti, pazar araştırması, proje denetimi |
| `docs/qa/` | QA/test raporları, cihaz doğrulamaları, hata düzeltme raporları |
| `docs/reviews/` | Dış model/araç incelemeleri (Claude, Kimi, Copilot, Arena karşılaştırmaları) |
| `docs/research/` | Tipografi ve optik ortalama araştırmaları, prototip raporları |
| `docs/roadmap/` | Geliştirme ve tipografi yol haritaları |
| `docs/impl/` | Uygulama detayları ve RSVP mantığı devir (handoff) dokümanları |
| `docs/screenshots/` | Tüm ekran görüntüleri klasörleri (QA, marker, optical centering, guide shot'ları) |
| `docs/legacy/` | Eski deneme çıktıları (JSON/MD verileri) — kod değil, kayıt amaçlı |

## Kök dokümanlar

- `APP_AUDIT_REPORT.md` — uygulama denetimi
- `CHANGELOG.md` — sürüm değişiklikleri
- `DEVELOPMENT_ROADMAP.md` — yol haritası
- `FEATURE_INVENTORY.md` — özellik envanteri
- `IMPLEMENTATION_REPORT.md` — uygulama raporu
- `QA_REPORT.md` — QA raporu
- `UPDATE_v1.md` — v1 güncelleme notları

## scripts/legacy/

Kökten taşınan tek seferlik/deneme betikleri (silinmedi, sadece arşivlendi):

- `init_project.py`, `init_rsvp.py`, `init_library.py`, `init_parsers.py`, `init_db.py`, `init_final.py`
- `pull_db.py`, `schema.py`, `fix_encoding.py`, `TestJsoup.java`
- `scripts/legacy/scratch/` — simülasyon/analiz betikleri

Bu betikler Gradle derlemesinin parçası değildir; uygulama kodu `app/` altındadır.

## Temizlenenler

Geri dönüşü olmayan silme yerine yedek alındı:
`C:\Users\Administrator\Documents\Projeler\_speedreader_cleanup_backup\junk_*.tar.gz`
(içinde eski `*.log`, `*.txt`, `*.sqlite` dosyaları)
