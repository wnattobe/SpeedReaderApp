# SpeedReaderApp — Özellik Envanteri

**Tarih:** 21 Ekim 2026  
**Amaç:** Kaynak kodunda bulunan özellikleri, sahip dosyalarını ve doğrulama durumunu tek yerde toplamak. “Kodda mevcut” ile “bu turda test edildi” farklı anlamlardır.

## Durum anahtarı

- **Kodda mevcut:** Kaynakta işlevin bir uygulama yolu bulunuyor; her cihazda sorunsuz olduğu anlamına gelmez.
- **Kısmi / riskli:** Akış var ama davranış tamamlanmamış veya kaynakta sınırlılık görülüyor.
- **Planlı / görünmüyor:** Bu kaynak taramasında uygulanmış yolu bulunmadı.
- **Bu turda test edildi:** Bu görevde çalıştırılan otomatik kontrol kanıt sağlar; salt kod okumak bununla aynı değildir.

## 1. Arayüz ve navigasyon

| Özellik | Dosya | Durum / not |
|---|---|---|
| Compose tabanlı uygulama başlangıcı ve tema | `presentation/MainActivity.kt`, `SpeedReaderApplication.kt` | Kodda mevcut |
| Alt menü: Kitaplık, Okunanlar, Egzersizler, Ayarlar | `presentation/main/MainScreen.kt` | Kodda mevcut; ayrı iç `NavHost` kullanıyor |
| Kütüphane grid/liste görünümü | `presentation/library/LibraryScreen.kt`, `SettingsRepository.kt` | Grid/List tercihi DataStore'da |
| Kitap başlığına göre arama | `LibraryScreen.kt`, `LibraryViewModel.kt` | Büyük/küçük harfe duyarsız |
| Sıralama seçenekleri | `LibraryScreen.kt` | Son okunan, başlık A-Z, ilerleme |
| Okunanlar ekranı | `MainScreen.kt` → `LibraryScreen(filterMode="Recent")` | Kodda mevcut |
| Okuyucudan kitaplığa dönüş | `NormalReaderScreen.kt`, `PdfOriginalPageScreen.kt`, `Navigation.kt` | Dönüş eylemleri kök `Main` rotasına gider; orijinal okuyucular URI parametreli kök rotalara ayrıldı. UI/cihaz testi bekliyor. |
| Kök ve iç gezinme grafikleri | `presentation/navigation/Navigation.kt`, `presentation/main/MainScreen.kt` | İki controller korunur; kök okuyucu rotası açıkça tanımlıdır. |

## 2. İçe aktarma ve kütüphane

| Özellik | Dosya | Durum / not |
|---|---|---|
| Tek PDF/EPUB dosyası seçme | `LibraryScreen.kt` | Android SAF `OpenDocument` |
| Klasör tarayarak kitap ekleme | `LibraryScreen.kt`, `LibraryViewModel.kt` | Alt dizinlere özyinelemeli iner |
| URI için kalıcı okuma izni alma | `LibraryViewModel.kt` | Deneniyor; başarısızlık UI'ya aktarılmıyor |
| Kitap metadatasını Room'a kaydetme | `LibraryViewModel.kt`, `BookDao.kt`, `BookEntity.kt` | URI çakışmasında metadatalar güncellenir ve okuma ilerlemesi korunur; Room Android regresyon testi eklendi (bu turda cihazda çalıştırılmadı). |
| Kitap kapağı çıkarma/cache | `domain/usecase/CoverExtractor.kt`, `AdvancedEpubCoverExtractor.kt` | PDF ilk sayfa render; EPUB metadata/fallback |
| İlerleme yüzdesini kartta gösterme | `BookEntity.kt`, `BookCardComponents.kt`, `LibraryScreen.kt` | Kodda mevcut; PDF RSVP yazım çakışması var |
| İlerlemeyi sıfırlama | `LibraryScreen.kt`, `LibraryViewModel.kt`, `BookDao.kt` | Onay penceresi mevcut; oturum analitiğini silmez |
| Kitabı silme | `LibraryViewModel.deleteBook`, `BookDao.deleteBookByUri` | **Kısmi:** UI eylemine bağlanmamış; önbellek temizliği yok |
| İçe aktarma hatalarını açıklama | `LibraryViewModel.kt` | **Eksik:** çoğunlukla sadece `printStackTrace()` |

## 3. Belge ayrıştırma ve sunum

| Özellik | Dosya | Durum / not |
|---|---|---|
| PDF metin katmanı çıkarma | `data/parser/PdfParser.kt` | PDFBox; sayfa başına section ve kelime indeksi |
| İsteğe bağlı PDF OCR fallback | `PdfParser.kt`, `PdfOcrService.kt` | ML Kit Latin tanıma; ayar varsayılan kapalı |
| OCR cache | `PdfParser.kt`, `OcrCacheEntity.kt`, `BookDao.kt` | URI son segmenti ve boyut tabanlı parmak izi |
| EPUB metin çıkarma | `data/parser/EpubParser.kt` | epublib + Jsoup; spine/HTML öğeleri |
| PDF sayfa render | `PdfViewer.kt`, `PdfOriginalPageViewModel.kt` | Android `PdfRenderer` |
| PDF render ön yükleme/cache | `PdfOriginalPageViewModel.kt` | 5 öğeli LRU cache, mutex/generation kontrolü |
| PDF kelime/satır geometri çıkarımı | `data/parser/PdfGeometryExtractor.kt`, `domain/model/PdfGeometry.kt` | Kodda mevcut; karmaşık sütunlarda sınırlı |
| EPUB orijinal HTML/CSS görünümü | `EpubOriginalPageScreen.kt`, `EpubOriginalPageViewModel.kt` | WebView ve arka plan sayfalama |
| Dinamik EPUB metin sayfalama | `presentation/reader/PaginationEngine.kt` | Font boyutuna göre karakter kapasitesi tahmini; gerçek layout ölçümü değil |
| PDF metin sayfalama | `PaginationEngine.kt` | PDF section/sayfa başına reader page |
| Kapakları asenkron çıkarma | `LibraryViewModel.kt`, `BookPickerViewModel.kt` | Kodda mevcut; başarısızlıkta yeniden deneme sınırlı |

## 4. Okuma modları

| Özellik | Dosya | Durum / not |
|---|---|---|
| Klasik metin okuma | `NormalReaderScreen.kt`, `NormalReaderViewModel.kt` | Kodda mevcut |
| RSVP hızlı okuma | `RsvpScreen.kt`, `RsvpViewModel.kt`, `domain/rsvp/SpeedReadingEngine.kt`, `di/AppModule.kt` | Motor ViewModel kapsamındadır; belge değişiminde döngüyü durdurup durumu temizler ve ikinci okuma döngüsünü engeller. |
| ORP odak indeksi | `domain/rsvp/ORPCalculator.kt` | Kodda mevcut; bu turdaki testlerde ORP yok |
| Noktalama temelli akıllı duraklama | `domain/rsvp/SmartPauseCalculator.kt` | Kodda mevcut |
| Uzun kelime gecikmesi | `SmartPauseCalculator.kt`, `SettingsRepository.kt` | Kodda mevcut |
| Tek/çoklu kelime gruplama | `SpeedReadingEngine.kt`, `RsvpScreen.kt` | Tek, ikili, üçlü, akıllı grup |
| Oynat/duraklat ve kelime/cümle atlama | `RsvpScreen.kt`, `SpeedReadingEngine.kt` | Kodda mevcut |
| Biyonik okuma vurgusu | `presentation/utils/BionicTextBuilder.kt` ve okuyucu ekranları | Kodda mevcut |
| Satır okuyucu | `LineReaderScreen.kt` | Kodda mevcut |
| Eye Guide | `LineReaderScreen.kt`, `PdfOriginalPageScreen.kt` | Rehber animasyonu; gerçek kamera göz takibi değil |
| Tema/yazı tipi/boyut/aralık/hizalama | `SettingsRepository.kt`, okuyucu ekranları | Çoğu mevcut; bazı tercihler merkezi Settings ekranında düzenlenemiyor |
| Vurgu rengi | `SettingsScreen.kt`, `SettingsRepository.kt`, okuyucu ekranları | Kodda mevcut |
| PDF/EPUB otomatik, metin, orijinal görünüm | `SettingsScreen.kt`, `NormalReaderViewModel.kt` | Kodda mevcut |
| TTS sesli okuma | Önceki doküman: planlı | Bu incelemede senkronize TTS motoru görünmedi |
| Sözlük/çeviri | Önceki doküman: planlı | Bu incelemede sözlük bağlantısı görünmedi |

## 5. Göz egzersizleri

Egzersiz türleri `domain/training/ExerciseDomain.kt`, stratejiler `domain/training/strategy/` içinde. Kartlar `presentation/training/EyeTrainingHomeScreen.kt` ekranında.

| Egzersiz | Strateji dosyası | Durum / not |
|---|---|---|
| Peripheral Vision | `PeripheralVisionStrategy.kt` | Kodda mevcut; temel ilerleme birim testi çalıştı |
| Width Expansion | `WidthExpansionStrategy.kt` | Kodda mevcut; temel ilerleme birim testi çalıştı |
| Tachistoscope | `TachistoscopeStrategy.kt` | Kodda mevcut; faz geçişi birim testi çalıştı |
| Chunking | `ChunkingStrategy.kt` | Kodda mevcut; bu turda strateji testi yok |
| Fixation Training | `FixationTrainingStrategy.kt` | Kodda mevcut; bu turda strateji testi yok |
| Saccade Training | `SaccadeTrainingStrategy.kt` | Kodda mevcut; bu turda strateji testi yok |
| Phrase Flash | `PhraseFlashStrategy.kt` | Kodda mevcut; bu turda strateji testi yok |
| Word Flash | `WordFlashStrategy.kt` | Kodda mevcut; bu turda strateji testi yok |
| Visual Search | `VisualSearchStrategy.kt`, `ExerciseEngine.kt`, `ActiveExerciseScreen.kt` | Seçim, tek yanıt, doğru/yanlış sayacı ve geri bildirim bağlandı; strateji regresyonları eklendi. |
| Zorluk ayarları | `ExerciseDomain.kt`, stratejiler | Beginner/Intermediate/Advanced/Expert; tüm kombinasyonlar cihazda doğrulanmadı |
| Yerleşik kelime/cümle havuzu | `domain/training/TextCorpus.kt` | Kodda mevcut |
| Kitaptan egzersiz içeriği | `domain/training/ExerciseContentProvider.kt` | Kodda mevcut; sınırlı sayıda kelime/phrase alır |
| Rastgele kitap konumu | `ExerciseSetupViewModel.kt`, `ExerciseContentProvider.kt` | EPUB spine uzunluğuna göre 0 tabanlı seçim; sayfa/bölüm sınırı bilinmiyorsa uydurma konum oluşturulmaz. |
| Egzersiz sonuç penceresi | `ActiveExerciseScreen.kt` | Süre/adım/WPM; Visual Search sonuç sayıları şu an anlamlı değil |

## 6. Okuma istatistikleri

| Özellik | Dosya | Durum / not |
|---|---|---|
| Okuma oturumu takibi | `domain/statistics/ReadingSessionTracker.kt` | Kitap/mod başına oturum ayrımı sürer; kayıt hatası loglanır. Fire-and-forget DB yazımı nedeniyle tamamlanma garantisi hâlâ yok. |
| Kısa oturum filtreleme | `ReadingSessionTracker.kt` | 10 saniye veya 15 kelime eşiği |
| Toplam kelime ve aktif süre | `StatisticsViewModel.kt`, `StatisticsScreen.kt` | Kodda mevcut |
| Bugün/7 gün/30 gün/tüm zamanlar | `StatisticsViewModel.kt` | Kodda mevcut |
| Modlara göre WPM/grafikler | `StatisticsScreen.kt` | Analitik doğruluğu oturum ölçümüne bağlı |
| Güncel/en uzun okuma serisi | `StatisticsViewModel.calculateStreaks()` | Yerel gün başlangıcıyla hesaplanıyor |
| İstatistikleri dönem bazında sıfırlama | `StatisticsViewModel.kt`, `StatisticsScreen.kt` | 7/30 günlük filtre ve silme pencereleri bugünü kapsayan 7/30 yerel takvim gününe hizalandı; birim sınır testi eklendi. |
| EPUB orijinal görünüm analitiği | `EpubOriginalPageScreen.kt` | Oturum yaşam döngüsü, global sayfa ilerlemesiyle bağlandı; sayfa sayısı kelime sayısının yaklaşık vekilidir. |
| PDF orijinal kelime sayacı | `PdfOriginalPageScreen.kt`, `PdfOriginalPageViewModel.kt` | Önceki sayfa geometrilerinden kelime ofseti toplanır; cihazda gerçek PDF örnekleriyle doğrulanmadı. |

## 7. Ayarlar ve varsayılanlar

`SettingsRepository.kt` tercihler için `reader_settings` DataStore'u kullanır.

| Ayar | Varsayılan / değer | Kullanım durumu |
|---|---|---|
| Tema | Açık | `MainActivity.kt` uygulama temasını buradan alır |
| Normal yazı boyutu | 18sp | Klasik metin ve EPUB sayfalama |
| Yazı ailesi | System | Klasik/satır okuyucu |
| Satır aralığı | 1.5x | Normal okuyucu |
| Paragraf aralığı | Normal | Normal okuyucu |
| Hizalama | Sola Yaslı | Normal okuyucu |
| Kenar boşluğu | Normal | Okuyucu kullanıyor; merkezî ayar kontrolü görünmüyor |
| Kütüphane görünümü | Grid | Kitaplık |
| RSVP WPM | 300 | Motor ve ekran |
| Akıllı duraklama | Normal | RSVP |
| Uzun kelime gecikmesi | Açık | RSVP |
| Paragraf gecikmesi | Normal | Parser’ın kelime tabanlı paragraf sınırlarını kullanır; OCR sınırları belgeye bağlıdır |
| Chunk modu | Tek Kelime | RSVP |
| RSVP atlama miktarı | 10 kelime | Ekran okuyor; merkezi ayar kontrolü görünmüyor |
| RSVP yazı boyutu | 44sp | RSVP, okuma içi kaydırıcı |
| Biyonik okuma | Hiçbiri | Okuyucu modları |
| Vurgu rengi | Otomatik | Satır/PDF orijinal |
| PDF görünümü | Otomatik | Normal/orijinal yönlendirme |
| EPUB görünümü | Otomatik | Metin/orijinal yönlendirme |
| PDF OCR fallback | Kapalı | İsteğe bağlı OCR |

## 8. Veritabanı

| Tablo | Anahtar | Amaç |
|---|---|---|
| `books` | `uriString` | Kitap bilgisi, kelime konumu, yüzde ve PDF sayfa ilerlemesi |
| `reading_sessions` | Otomatik `id` | Okuma modu, süre, kelime sayısı, WPM ve zaman damgaları |
| `ocr_cache` | `bookUri`, `pageNumber`, `sourceFingerprint` | OCR metin önbelleği |

Şema `SpeedReaderDatabase.kt` içinde v8. Tanımlı geçişler 5→6, 6→7, 7→8; `MigrationTest.kt` eski v5 veritabanıyla yükseltmeyi kontrol etmeyi amaçlıyor.

## 9. Test envanteri

| Test | Kapsam | Bu turdaki durum |
|---|---|---|
| `app/src/test/.../ExerciseStrategyTest.kt` | Temel stratejiler + Visual Search yanıt/feedback/az kelime | `:app:testDebugUnitTest` başarılı |
| `app/src/test/.../ReadingProgressTest.kt` | Paragraf sonu sınırı ve yeni belgeye geçiş | `:app:testDebugUnitTest` başarılı |
| `app/src/test/.../CalendarDayRangeTest.kt` | Bugün dahil 7 takvim günü sınırı | `:app:testDebugUnitTest` başarılı |
| `app/src/test/.../PeripheralLayoutCalculatorTest.kt` | Normal/dar/aşırı dar alan yerleşimi | `:app:testDebugUnitTest` başarılı |
| `app/src/androidTest/.../MigrationTest.kt` | v5 taşıma + yeniden taramada ilerleme koruma | Kaynakta var; bu turda cihaz/emülatörde çalıştırılmadı |

Bu turda ` .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` komutu başarıyla tamamlandı. Yeni Visual Search ve RSVP regresyonları dahil 11 yerel birim test çalıştı; yeniden tarama için ayrıca Android instrumentation testi yazıldı fakat cihaz/emülatörde çalıştırılmadı. Rota UI akışları ve gerçek PDF/EPUB/OCR örnekleri fiziksel cihazda doğrulanmadı.

## 10. Kodda görünmeyen / planlı olduğu belirtilenler

`PROGRAM_OZELLIKLERI.md` içinde planlı anlatılan ve bu incelemede uygulama bağlantısı görünmeyen özellikler:

- RSVP ile senkron sesli okuma (TTS)
- Bilinmeyen kelimeye basılı tutarak sözlük/çeviri açma
- Cihazlar arası bulut eşitleme
- Ön kamera üzerinden gerçek göz takibi
- Kullanıcıya açık istatistik dışa aktarma/yedekleme akışı

Öncelik, bu yeni özelliklerden önce gezinme, veri bütünlüğü, oturum analitiği ve Visual Search kusurlarını kapatmak olmalı.
