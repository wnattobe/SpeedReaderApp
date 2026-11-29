# 📖 Speedy Reader — Kapsamlı Program Özellikleri ve Teknik Dokümantasyon

> **Belge Sürümü:** 1.0  
> **Tarih:** 18 Ekim 2026  
> **Uygulama Adı:** Speedy Reader (`com.speedreader.app`)  
> **Platform:** Android (Min SDK: 26 - Android 8.0, Target/Compile SDK: 34 - Android 14)  
> **Mimari:** Modern Android Clean Architecture, MVVM, Jetpack Compose, Kotlin Coroutines/Flow, Room DB, Hilt DI

---

## 1. Programın Tanıtımı ve Temel Amacı

**Speedy Reader**, kullanıcıların okuma hızlarını ve kavrama yeteneklerini bilimsel hızlı okuma teknikleri ve nörolojik göz egzersizleriyle geliştirmek amacıyla tasarlanmış yeni nesil bir Android uygulamasıdır. 

### Çözmeye Çalıştığı Temel Sorunlar:
1. **İç Seslendirme (Subvocalization) ve Göz Sıçramaları (Saccades):** Geleneksel okumada gözler kelimeden kelimeye atlarken ve zihin kelimeleri içten seslendirirken ciddi zaman kaybedilir.
2. **Sabit Format Kısıtlamaları:** PDF ve EPUB gibi yaygın e-kitap ve belge formatlarının hem akıcı yeniden akıtılabilir (reflowable) metin olarak hem de orijinal görsel/mizanpaj düzeninde esnek şekilde okunamaması.
3. **Görme Alanı Darlığı:** Okuyucuların odak noktalarını genişletememesi ve periferik (çevresel) görüş alanını yeterince kullanamaması.
4. **Veri ve İlerleme Kayıpları:** Uzun kitaplarda ve çoklu okuma oturumlarında hangi konumda kalındığının ve gerçek okuma hızının (WPM) takip edilememesi.

Uygulama, Jetpack Compose ile sıfırdan inşa edilmiş minimalist, akıcı ve dikkat dağıtmayan (distraction-free) bir kullanıcı deneyimi sunar.

---

## 2. Genel Özellik Listesi

- 📚 **Çoklu Belge ve Format Desteği:** EPUB e-kitapları ve PDF belgelerini içe aktarma, metin katmanlarını ayıklama.
- 🖼️ **Gelişmiş Kapak Çıkarma (Cover Extraction Pipeline):** EPUB 3 (`properties="cover-image"`), EPUB 2 (`meta name="cover"`, `<reference type="cover">`), manifest ID taraması ve PDF ilk sayfa rasterizasyonu ile yüksek kaliteli kapaklar oluşturma.
- ⚡ **RSVP (Rapid Serial Visual Presentation) Hızlı Okuma Motoru:** Tek bir odak noktasında kelimeleri art arda gösterme, Optimal Recognition Point (ORP) kırmızı odak harfi vurgusu.
- 🧠 **Akıllı Duraklama & Gecikme Algoritmaları:** Noktalama işaretlerinde akıllı bekleme, uzun kelimelerde gecikme, paragraf sonu beklemesi ve dinamik kelime gruplama (Chunking).
- 🧬 **Biyonik Okuma (Bionic Reading):** Kelimelerin ilk harflerini/hecelerini yapay odaklama amacıyla kalınlaştırma (%30, %50, %70 veya kapalı).
- 📄 **Klasik ve Akıcı Metin Okuyucu (Reflowable Normal Reader):** Font boyutu ve ekran boyutuna duyarlı dinamik sayfalama motoru (`PaginationEngine`), içindekiler tablosu (TOC), tema ve tipografi kontrolleri.
- 🎯 **Satır Okuyucu (Line Reader) & Göz Rehberi (Eye Guide):** Sayfada satır satır ilerleyen veya gözü yönlendiren ritmik hareketli odak çubuğu / odak noktası.
- 🔍 **Orijinal Sayfa Görünümü (Original Page View):**
  - **PDF:** Sayfa mizanpajını, vektörleri ve görselleri birebir koruyan `PdfRenderer` motoru, `PdfGeometryExtractor` ile sayfa içi kelime koordinatlarının çıkarılması.
  - **EPUB:** WebView tabanlı, CSS çok sütunlu (`column-width: 100vw`) orijinal HTML/CSS/resim gösterimi ve arka plan sayfa hesaplama motoru.
- 👁️ **9 Kapsamlı Göz Egzersizi Modülü:** Çevresel görüş, genişlik artırma, takistoskop, kelime ve ifade flaşlama, sabitleme, sakkad sıçrama ve görsel arama egzersizleri.
- 📖 **Egzersizlerde Kitap İçeriği Kullanımı (`ExerciseContentProvider`):** Dahili metinlerin yanı sıra kütüphanedeki gerçek PDF/EPUB kitaplarının belirli sayfalarından veya bölümlerinden içerik çekerek antrenman yapabilme.
- 📊 **Detaylı Okuma İstatistikleri & Seri Takibi (Streaks):** Günlük/haftalık/aylık okuma süreleri, okunan kelime sayısı, efektif WPM hızı ve okuma serisi gün takibi.
- 🗄️ **Kişisel Kütüphane ve İlerleme Yönetimi:** Grid, List ve Large görünüm modları, başlığa göre arama, sayfa ve yüzde bazlı hassas ilerleme kaydı, geçmişi sıfırlama.
- 🤖 **ML Kit OCR Entegrasyonu:** Taranmış (metin katmanı olmayan) PDF sayfalarında isteğe bağlı yerel optik karakter tanıma ve SQLite tabanlı `ocr_cache` mekanizması.

---

## 3. Kullanıcı Arayüzü ve Kullanım Kılavuzu

### 3.1. Ana Ekran Gezinmesi (Alt Gezinme Çubuğu - Bottom Navigation)
Uygulama 4 ana sekmeden oluşur:
1. **Kitaplık (Library):** Eklenen tüm kitapları gösterir. Arama çubuğu, görünüm değiştirme butonu ve yeni dosya/klasör ekleme FAB (Floating Action Button) menüsü içerir.
2. **Okunanlar (Recent Books):** İlerlemesi %0'dan büyük olan, aktif olarak okunan kitapları ilerleme yüzdesine göre sıralı listeler.
3. **Egzersizler (Exercises):** 9 farklı göz antrenmanı modülünü kategorize edilmiş kartlar halinde sunar.
4. **Ayarlar (Settings):** Uygulama genelindeki okuma parametreleri, tema, görünüm modları ve OCR yapılandırmalarını barındırır.

### 3.2. Ekran Akışı ve Kullanım Senaryoları
```mermaid
graph TD
    A[MainScreen] -->|Alt Sekme| B[Kitaplık / Okunanlar]
    A -->|Alt Sekme| C[Göz Egzersizleri]
    A -->|Alt Sekme| D[Genel Ayarlar]
    
    B -->|Kitaba Tıkla| E[NormalReaderScreen]
    E -->|Görünüm Seçeneği: Orijinal PDF| F[PdfOriginalPageScreen]
    E -->|Görünüm Seçeneği: Orijinal EPUB| G[EpubOriginalPageScreen]
    E -->|Hızlı Oku Butonu| H[RsvpScreen]
    E -->|Satır Okuma Butonu| I[LineReaderScreen: Line]
    E -->|Göz Rehberi Butonu| J[LineReaderScreen: EyeGuide]
    
    C -->|Egzersiz Seç| K[ExerciseSetupScreen]
    K -->|Kaynak Seç: Kitap| L[BookPickerScreen]
    K -->|Başlat| M[ActiveExerciseScreen]
    
    D -->|İstatistikleri Gör| N[StatisticsScreen]
```

---

## 4. Her Özelliğin Ayrıntılı Açıklaması

### 4.1. RSVP (Rapid Serial Visual Presentation) Hızlı Okuma Motoru
- **Özellik Adı:** Kelime Grubu / RSVP Modu
- **Amacı:** Göz hareketlerini (saccades) tamamen sıfırlayarak tek bir noktada yüksek hızda okuma sağlamak.
- **İşlevi:** Belgedeki kelimeleri kullanıcının belirlediği hızda (100–1000 WPM) tek bir odak kutusunda gösterir. Kelimenin Optimal Tanıma Noktası'nı (ORP) hesaplar ve bu harfi kırmızı renkle işaretleyerek ekranın tam merkezine sabitler.
- **Kullanımı:** Okuyucu ekranında alt menüdeki "Hızlı Oku" butonuna basılarak açılır. Ekrana tek dokunuş duraklatır/oynatır. Slider ile hız ve metin konumu anında değiştirilebilir. Cümle atlama ve N kelime geri/ileri sarma butonları mevcuttur.
- **Çalışma Mantığı:**
  - `ORPCalculator.kt` kelime uzunluğuna göre ORP indeksini hesaplar (uzun kelimelerde merkezin hafif soluna çeker).
  - Özel Compose `Layout` bileşeni, kırmızı ORP karakterini ekran yatay merkezine kilitler; sol kısım sola doğru uzar, sağ kısım sağa doğru uzar.
  - `SmartPauseCalculator.kt` noktalama işaretlerinde (`. , ! ? ...`) ve 10+ harfli kelimelerde otomatik duraklama katsayısı uygular.
- **Girdiler ve Çıktılar:**
  - *Girdi:* Belge URI'si, başlangıç kelime indeksi, WPM, duraklama ayarları, Bionic seviyesi.
  - *Çıktı:* Ekrana yansıtılan görsel kelime akışı, veritabanına kaydedilen `lastReadPosition` ve okuma oturumu kaydı.
- **İlgili Kaynak Dosyaları:**
  - Presentation: [`RsvpScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpScreen.kt), [`RsvpViewModel.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpViewModel.kt)
  - Domain: [`SpeedReadingEngine.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/rsvp/SpeedReadingEngine.kt), [`ORPCalculator.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/rsvp/ORPCalculator.kt), [`SmartPauseCalculator.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/rsvp/SmartPauseCalculator.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.2. Klasik Metin Okuyucu ve Dinamik Sayfalama (Normal Reader)
- **Özellik Adı:** Sayfalı Metin Okuyucu (Text View)
- **Amacı:** E-kitap ve belgeleri temiz, yeniden boyutlandırılabilir ve sayfa sayfa gezilebilir bir kitap formatında okutmak.
- **İşlevi:** Metni cihaz ekranına ve seçilen font büyüklüğüne göre dinamik sayfalara böler. `HorizontalPager` ile sağa/sola kaydırarak sayfa geçişi sağlar.
- **Kullanımı:** Kitaplıktan bir kitaba tıklandığında (ayarlarda Metin modu seçiliyse) doğrudan bu ekran açılır. Ekrana dokunulduğunda üst ve alt menüler gizlenir/gösterilir.
- **Çalışma Mantığı:**
  - `PaginationEngine.kt`: Ortalama karakter/satır ve satır/sayfa katsayılarını kullanarak metin paragraflarını dengeli sayfalara paylaştırır. Kısa paragrafları birleştirir.
  - Yazı boyutu (Slider 12sp - 40sp), satır aralığı (1.2x - 2.2x), kenar boşlukları ve 8 farklı tema (Açık, Koyu, Sepya, Kitap, Gece Mavisi, OLED, Forest, Sıcak Krem) anlık olarak uygulanır.
  - Biyonik okuma algoritması `BionicTextBuilder.kt` ile metin ekranda çizilirken harflerin ilk kısımları kalınlaştırılır.
- **İlgili Kaynak Dosyaları:**
  - [`NormalReaderScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/NormalReaderScreen.kt), [`NormalReaderViewModel.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/NormalReaderViewModel.kt), [`PaginationEngine.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/PaginationEngine.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.3. Satır Okuyucu (Line Reader) ve Göz Rehberi (Eye Guide)
- **Özellik Adı:** Satır Bazlı Okuma & Odak Noktası Takibi
- **Amacı:** Gözlerin sayfada kaybolmasını önlemek, okuma ritmini sabit tutmak ve dikkat dağınıklığını engellemek.
- **İşlevi:**
  - *Line Reader:* Metin satırlarını seçilen okuma hızına (WPM) göre sırayla yukarıdan aşağıya vurgular (highlight).
  - *Eye Guide:* Satır üzerinde soldan sağa akıcı bir şekilde hareket eden bir odak rehberi / vurgu sunar.
- **Kullanımı:** Okuyucu ekranında alt çubuktaki mod seçici diyalogundan "Satır Bazlı Okuma" veya "Göz Rehberi" seçilerek açılır.
- **Çalışma Mantığı:** `TextLayoutResult` üzerinden satır koordinatları alınır. Compose `withFrameMillis` döngüsüyle animator ölçeğinden bağımsız kesin süre garantili zamanlama işletilir.
- **İlgili Kaynak Dosyaları:**
  - [`LineReaderScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/LineReaderScreen.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.4. Orijinal Sayfa Görünümü: PDF (PdfOriginalPageScreen)
- **Özellik Adı:** PDF Orijinal Sayfa ve Geometri Katmanı
- **Amacı:** Akademik makaleler, tablolar, formüller ve çift sütunlu PDF'leri görsel bütünlüğü bozulmadan okumak.
- **İşlevi:** `PdfRenderer` ile PDF sayfalarını yüksek çözünürlüklü Bitmap olarak çizer. İsteğe bağlı olarak `PdfGeometryExtractor` ile sayfa üzerindeki kelimelerin tam koordinat kutularını çıkarır ve sayfa üzerine satır/kelime vurgulayıcısı yerleştirir.
- **Çalışma Mantığı:**
  - LRU Cache (5 sayfa kapasiteli) ile bellek aşımını (OOM) önler.
  - Çok iş parçacıklı ön yükleme (prefetch) ile aktif sayfa, bir sonraki ve bir önceki sayfa arka planda `renderMutex` korumasıyla hazırlanır.
- **İlgili Kaynak Dosyaları:**
  - [`PdfOriginalPageScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/PdfOriginalPageScreen.kt), [`PdfOriginalPageViewModel.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/PdfOriginalPageViewModel.kt), [`PdfGeometryExtractor.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/data/parser/PdfGeometryExtractor.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.5. Orijinal Sayfa Görünümü: EPUB (EpubOriginalPageScreen)
- **Özellik Adı:** EPUB Orijinal Görünüm ve WebView Sayfalama
- **Amacı:** EPUB e-kitapların orijinal CSS stillerini, gömülü fontlarını ve resim mizanpajını koruyarak sayfa sayfa okuma deneyimi sunmak.
- **İşlevi:** Android `WebView` bileşeni üzerinden sanal bir yerel alan adı (`https://epub.local/`) aracılığıyla EPUB içeriğini yükler.
- **Çalışma Mantığı:**
  - `shouldInterceptRequest` ile EPUB ZIP arşivi içindeki XHTML, CSS, resim ve font kaynakları belleğe alınarak WebView'e beslenir.
  - CSS3 Çok Sütunlu Düzen (`column-width: 100vw; column-gap: 0px; height: 100%`) enjekte edilerek dikey kaydırma yerine yatay sayfalama oluşturulur.
  - `startBackgroundPagination`: Arka planda gizli bir WebView tüm bölümleri gezer, JavaScript ile `scrollWidth / clientWidth` oranını ölçerek kitabın kesin toplam sayfa sayısını hesaplar.
- **İlgili Kaynak Dosyaları:**
  - [`EpubOriginalPageScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/EpubOriginalPageScreen.kt), [`EpubOriginalPageViewModel.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/reader/EpubOriginalPageViewModel.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.6. Göz Egzersizleri Modülü (Eye Training)
- **Özellik Adı:** Bilimsel Göz Egzersizleri ve Görme Alanı Genişletme
- **Amacı:** Göz kaslarını güçlendirmek, görme açısını genişletmek ve hızlı tanıma reflekslerini geliştirmek.
- **Egzersiz Türleri:**
  1. **👁 Peripheral Vision (Çevresel Görüş):** Merkezdeki kelimeye odaklanılırken sağ ve sol kenarlarda beliren kelimeleri görme yeteneğini geliştirir (`PeripheralVisionStrategy.kt`).
  2. **↔ Width Expansion (Genişlik Artırma):** Bir bakışta kavranan kelime grubunu (2'den başlayarak) kademeli olarak genişletir (`WidthExpansionStrategy.kt`).
  3. **⚡ Tachistoscope (Takistoskop):** Kelimeleri milisaniyeler mertebesinde flaşlatarak beyin-göz algı hızını artırır (`TachistoscopeStrategy.kt`).
  4. **⚡ Word Flash:** Tekil kelimeleri yüksek hızda ekranda gösterip gizler (`WordFlashStrategy.kt`).
  5. **⚡ Phrase Flash:** Kısa kelime öbeklerini bütüncül olarak flaşlatır (`PhraseFlashStrategy.kt`).
  6. **🧠 Chunking:** Kelimeleri 2'li, 3'lü bloklar halinde göstererek heceleme/tek tek okuma alışkanlığını kırar (`ChunkingStrategy.kt`).
  7. **🎯 Fixation Training:** Ekranın farklı köşelerinde/noktalarında rastgele beliren kelimelere gözü hızla odaklama (`FixationTrainingStrategy.kt`).
  8. **👀 Saccade Training:** Gözün iki uç nokta arasında kontrollü ve ritmik sıçramalar yapmasını sağlar (`SaccadeTrainingStrategy.kt`).
  9. **🔎 Visual Search (Görsel Arama):** Ekranda çeldirici kelimeler arasında hedef kelimeyi buldurarak algıda seçiciliği ve periferik aramayı test eder (`VisualSearchStrategy.kt`).
- **Kitap Entegrasyonu:**
  - Kullanıcı `BuiltIn` (hazır Türkçe kelime/cümle havuzu `TextCorpus.kt`) veya `BookPickerScreen` üzerinden kütüphanesindeki bir kitabı seçebilir.
  - Kitabın belirli bir sayfasından (PDF) veya bölümünden (EPUB) kelimeler çekilir (`ExerciseContentProvider.kt`).
- **İlgili Kaynak Dosyaları:**
  - Presentation: [`EyeTrainingHomeScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/training/EyeTrainingHomeScreen.kt), [`ExerciseSetupScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/training/ExerciseSetupScreen.kt), [`ActiveExerciseScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/training/ActiveExerciseScreen.kt), [`BookPickerScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/training/BookPickerScreen.kt)
  - Domain & Strategies: [`ExerciseEngine.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/training/ExerciseEngine.kt), [`ExerciseDomain.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/training/ExerciseDomain.kt), [`ExerciseContentProvider.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/training/ExerciseContentProvider.kt), `domain/training/strategy/*`
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.7. Okuma İstatistikleri ve Oturum Takibi (Statistics)
- **Özellik Adı:** Okuma Analitiği ve Alışkanlık Takibi
- **Amacı:** Kullanıcının okuma verimini, hız artışını ve düzenini şeffaf şekilde raporlamak.
- **İşlevi:**
  - Her okuma oturumu (RSVP, LineReader, Orijinal Sayfa) arka planda `ReadingSessionTracker` tarafından izlenir.
  - 10 saniyeden uzun veya 15 kelimeden fazla okunan oturumlar Room veritabanındaki `reading_sessions` tablosuna kaydedilir.
  - Zaman filtreleri: Bugün, Son 7 Gün, Son 30 Gün, Tüm Zamanlar.
  - Raporlanan Metrikler: Toplam okuma süresi (saat/dakika), toplam okunan kelime sayısı, efektif ortalama WPM, mevcut okuma serisi (Current Streak) ve en uzun okuma serisi (Longest Streak).
  - İstenildiğinde istatistik verilerini dönemsel veya tamamen sıfırlama imkanı.
- **İlgili Kaynak Dosyaları:**
  - [`StatisticsScreen.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/statistics/StatisticsScreen.kt), [`StatisticsViewModel.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/presentation/statistics/StatisticsViewModel.kt), [`ReadingSessionTracker.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/statistics/ReadingSessionTracker.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.8. Gelişmiş Kapak Çıkarma (Cover Extraction Pipeline)
- **Özellik Adı:** Akıllı Kapak Ayıklayıcı
- **Amacı:** Kütüphaneye eklenen her belge için yüksek çözünürlüklü kapak resmi oluşturmak, boş veya kırık kapak sorununu çözmek.
- **Çalışma Sırası (Fallback Pipeline):**
  1. *PDF:* `PdfRenderer` ile 1. sayfa 2x çözünürlükte ARGB_8888 bitmap olarak render edilir ve JPEG kaydedilir.
  2. *EPUB (Standart):* `EpubReader.coverImage` doğrudan okunur.
  3. *EPUB (Gelişmiş Fallback - `AdvancedEpubCoverExtractor`):*
     - `META-INF/container.xml` taranarak OPF dosyasının yolu tespit edilir.
     - EPUB 3 standardı: `item[properties*='cover-image']` aranır.
     - EPUB 2 standardı: `meta[name='cover']` veya `meta[property='cover']` ID eşleştirmesi yapılır.
     - OPF Guide: `reference[type='cover']` taranır.
     - Manifest ID: `id='cover'` veya `id='cover-image'` içeren öğeler taranır.
     - Fallback: ZIP içindeki ilk büyük resim dosyası kapak adayı seçilir.
     - Kapak SVG formatındaysa veya kapak HTML sayfası içindeyse Jsoup ile ayrıştırılır.
  4. *Placeholder:* Kapak bulunamazsa kitap başlığının hash koduna göre estetik renkli harf kapağı oluşturulur.
- **İlgili Kaynak Dosyaları:**
  - [`CoverExtractor.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/usecase/CoverExtractor.kt), [`AdvancedEpubCoverExtractor.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/domain/usecase/AdvancedEpubCoverExtractor.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

### 4.9. ML Kit Tabanlı PDF OCR Entegrasyonu
- **Özellik Adı:** Optik Karakter Tanıma (OCR Fallback)
- **Amacı:** Yalnızca taranmış resimlerden oluşan veya metin katmanı hasarlı PDF belgelerini okunabilir metne dönüştürmek.
- **İşlevi:** Sayfada anlamlı metin tespit edilemediğinde (`!isMeaningfulText`), Google ML Kit Text Recognition modeliyle sayfayı tarar. Çıkarılan metin `ocr_cache` SQLite tablosunda sayfa numarası ve dosya parmak iziyle saklanır; tekrar tarama yapılmaz.
- **Önemli Not:** OCR işlemi cihaz kaynaklarını korumak adına varsayılan olarak kapalıdır; Ayarlar ekranından kullanıcı tarafından aktif hale getirilebilir.
- **İlgili Kaynak Dosyaları:**
  - [`PdfOcrService.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/data/parser/PdfOcrService.kt), [`PdfParser.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/data/parser/PdfParser.kt), [`OcrCacheEntity.kt`](file:///c:/Users/Administrator/Documents/Projeler/SpeedReaderApp/app/src/main/java/com/speedreader/app/data/local/OcrCacheEntity.kt)
- **Durumu:** **Uygulanmış ve test edilmiş**

---

## 5. Kullanıcı Girdileri, Çıktılar ve Desteklenen Formatlar

### 5.1. Desteklenen Dosya Formatları
| Format | MIME Türü | Ayrıştırıcı Motor | Desteklenen Modlar |
|---|---|---|---|
| **EPUB (.epub)** | `application/epub+zip` | `EpubLib` + `Jsoup` + `WebView` | Normal Reader, RSVP, Line Reader, Eye Guide, Original EPUB |
| **PDF (.pdf)** | `application/pdf` | `PdfBox-Android` + `PdfRenderer` + `ML Kit OCR` | Normal Reader, RSVP, Line Reader, Eye Guide, Original PDF Page |

### 5.2. Kullanıcı Girdileri
- **Dosya Seçimi:** Android Storage Access Framework (SAF) `OpenDocument` (tek dosya) ve `OpenDocumentTree` (tüm klasörü tarama).
- **Hız (WPM):** 50 - 1000 WPM arası slider veya hızlı seçim butonları (200, 250, 300, 350, 400, 500, 600, 700, 800 WPM).
- **Okuma Konumu:** Slider ile kelime/sayfa bazında anında ileri-geri sarma, cümle atlama butonları.
- **Tipografi:** Font boyutu (12sp - 80sp), satır aralığı (1.2x - 2.2x), paragraf boşluğu (Dar, Normal, Geniş), metin hizalama (Sola, İki Yana).
- **Renk ve Tema:** 8 farklı okuma teması, vurgulama renkleri (Otomatik, Sarı, Mavi, Mor, Yeşil, Turuncu, Kırmızı, Pembe).
- **Egzersiz Parametreleri:** Egzersiz tipi, zorluk seviyesi (Başlangıç, Orta, İleri, Uzman), süre (1 - 5 dakika veya sınırsız), başlangıç WPM değeri ve içerik kaynağı.

### 5.3. Program Çıktıları
- **Görsel Çıktılar:** Jetpack Compose ile render edilmiş pürüzsüz metin ve orijinal sayfa arayüzleri, ORP odaklı RSVP göstergesi, analitik çubuk ve pasta grafikleri.
- **Kayıt Çıktıları:**
  - `speedreader_db` Room veritabanında saklanan kitap metaverileri, son okunan konumlar, sayfa numaraları ve okuma yüzdeleri.
  - `covers/` yerel klasöründe MD5 hash adlarıyla saklanan JPEG kapak görselleri.
  - `ocr_cache` tablosunda saklanan taranmış sayfa metinleri.
  - `reading_sessions` tablosunda saklanan detaylı oturum ve istatistik kayıtları.

---

## 6. Programın Teknik Mimarisi

Uygulama, Google tarafından önerilen **Modern Android Clean Architecture** ve **MVVM (Model-View-ViewModel)** prensiplerine tam uyumlu olarak yapılandırılmıştır.

```
┌─────────────────────────────────────────────────────────────┐
│                    Presentation Katmanı                     │
│  - Jetpack Compose UI (Screens, Components, Theme)          │
│  - ViewModels (StateFlow, SavedStateHandle)                 │
│  - Navigation Compose (Screen Rotaları ve Parametreler)     │
└──────────────────────────────┬──────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                       Domain Katmanı                        │
│  - SpeedReadingEngine, ORPCalculator, SmartPauseCalculator  │
│  - ExerciseEngine, ExerciseStrategy (9 Egzersiz Stratejisi) │
│  - ReadingSessionTracker                                    │
│  - Use Cases (CoverExtractor, AdvancedEpubCoverExtractor)    │
│  - Modeller (Book, ParsedDocument, ExerciseDomain, etc.)    │
└──────────────────────────────┬──────────────────────────────┘
                               │
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                        Data Katmanı                         │
│  - Local: Room Database (BookDao, ReadingSessionDao)        │
│  - Preferences: Jetpack DataStore (SettingsRepository)      │
│  - Parsers: EpubParser, PdfParser, PdfGeometryExtractor     │
│  - Harici Motorlar: PdfBox, EpubLib, ML Kit Text Recognition│
└─────────────────────────────────────────────────────────────┘
```

### Katmanlar Arası İletişim:
- Bağımlılık Enjeksiyonu: **Dagger Hilt** (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@Inject`, `@HiltViewModel`).
- Asenkron Veri Akışı: **Kotlin Coroutines** (`Dispatchers.IO`, `Dispatchers.Default`, `Dispatchers.Main`) ve **Flow/StateFlow**.
- Yaşam Döngüsü Farkındalığı: Jetpack Lifecycle, `DisposableEffect` ve `LifecycleEventObserver` ile ekran arka plana alındığında okuma motorlarının ve oturum sayaçlarının otomatik duraklatılması/kaydedilmesi.

---

## 7. Önemli Dosyaların, Sınıfların ve Fonksiyonların Görevleri

| Dosya / Sınıf | Katman | Temel Sorumluluk ve Önemli Fonksiyonlar |
|---|---|---|
| `SpeedReaderApplication.kt` | App | Hilt'in başlatıldığı ana uygulama sınıfı (`@HiltAndroidApp`). |
| `MainActivity.kt` | Presentation | Tek Activity mimarisi; Jetpack Compose temasını ve `AppNavigation` bileşenini barındırır. |
| `Screen.kt` & `Navigation.kt` | Presentation | Rota tanımları (`Main`, `Library`, `Reader`, `Rsvp`, `LineReader`, `ActiveExercise`, vb.) ve NavHost yapılandırması. |
| `LibraryViewModel.kt` | Presentation | Kitap ekleme (SAF dosya/klasör izni), silme, arama ve kapak çıkarma arka plan görevlerini yönetir. |
| `NormalReaderViewModel.kt` | Presentation | Belgeyi yükler, PDF veya EPUB formatına göre görünüm modunu (Metin veya Orijinal) belirler, ilerlemeyi kaydeder. |
| `RsvpViewModel.kt` | Presentation | `SpeedReadingEngine` ile UI arasındaki köprüdür; ayarları motora iletir, oturum istatistiklerini tetikler. |
| `SpeedReadingEngine.kt` | Domain | RSVP okuma motorunun çekirdeğidir. Coroutine döngüsü içinde kelimeleri gecikme çarpanlarına göre sırayla yayınlar (`play`, `pause`, `seekTo`). |
| `ORPCalculator.kt` | Domain | Kelimenin uzunluğuna göre gözün en rahat algılayacağı Optimal Tanıma Noktası harf indeksini hesaplar (`calculateORPIndex`). |
| `SmartPauseCalculator.kt` | Domain | Noktalama işaretleri, kelime uzunluğu ve paragraf sonlarına göre gecikme katsayılarını hesaplar (`getDelayMultiplier`). |
| `PaginationEngine.kt` | Presentation | Font boyutu ve ekran genişliğine göre ham metni sayfalara böler (`paginate`). |
| `PdfParser.kt` | Data | PdfBox ile PDF metin katmanını okur; gerekirse OCR servisine yönlendirir (`parse`, `extractPageText`). |
| `PdfOcrService.kt` | Data | ML Kit Text Recognition ile PDF sayfa görselinden optik karakter tanıma yapar (`extractTextFromPage`). |
| `EpubParser.kt` | Data | EpubLib ve Jsoup ile EPUB içindeki HTML bölümlerini ayrıştırıp metin ve paragrafları çıkarır (`parse`). |
| `AdvancedEpubCoverExtractor.kt` | Domain | Bozuk veya standart dışı EPUB dosyalarından OPF ve XML manipülasyonuyla kapak resmini kurtarır (`extractCover`). |
| `CoverExtractor.kt` | Domain | PDF ve EPUB kapaklarını ayıklayıp cihaza kaydeder (`extractAndSaveCover`). |
| `ExerciseEngine.kt` | Domain | Göz egzersizlerinin ~60 FPS hızındaki durum makinesini (state machine) ve zamanlayıcısını çalıştırır (`tick`). |
| `ReadingSessionTracker.kt` | Domain | Okuma sürelerini, okunan kelime sayısını ve efektif hızı hesaplayıp Room veritabanına oturum olarak yazar. |
| `SettingsRepository.kt` | Data | Jetpack DataStore Preferences ile tüm kullanıcı tercihlerini reaktif Flow akışları olarak sağlar. |
| `SpeedReaderDatabase.kt` | Data | Room Database tanımı (Sürüm 8); `books`, `ocr_cache`, `reading_sessions` tabloları ve migration'lar. |

---

## 8. Kullanılan Programlama Dilleri, Kütüphaneler ve Bağımlılıklar

- **Dil:** Kotlin (JVM Target: 17, Toolchain: 17)
- **UI Toolkit:** Jetpack Compose (BOM: `2024.02.00`), Material 3 (`androidx.compose.material3:material3`)
- **Bağımlılık Enjeksiyonu (DI):** Google Dagger Hilt `2.51.1` + KSP Compiler
- **Veritabanı (ORM):** AndroidX Room `2.6.1` + Room KTX + KSP
- **Yapılandırma Depolama:** AndroidX DataStore Preferences `1.0.0`
- **PDF Kütüphaneleri:**
  - `com.tom-roush:pdfbox-android:2.0.27.0` (Metin çıkarma ve belge metaverileri)
  - Android Native `android.graphics.pdf.PdfRenderer` (Sayfa görseli oluşturma ve render)
- **EPUB Kütüphanesi:** `nl.siegmann.epublib:epublib-core:3.1` (EPUB arşivi ve bölüm yapısı)
- **HTML / XML Ayrıştırıcı:** `org.jsoup:jsoup:1.17.2` (XHTML temizleme, etiket filtreleme)
- **Yapay Zeka / Makine Öğrenimi:** `com.google.android.gms:play-services-mlkit-text-recognition:19.0.1` (Çevrimdışı OCR)
- **Görsel Yükleme:** `io.coil-kt:coil-compose:2.6.0` (Kapak resimlerinin asenkron yüklenmesi ve önbelleklenmesi)
- **Logging:** `org.slf4j:slf4j-android:1.7.36`

---

## 9. Veri Depolama ve Yapılandırma Yönetimi

### 9.1. SQLite / Room Veritabanı (`speedreader_db` - Sürüm 8)
1. **`books` Tablosu:**
   - `uriString` (TEXT, PK): Android SAF belge URI'si.
   - `title` (TEXT): Kitap/dosya adı.
   - `format` (TEXT): "PDF" veya "EPUB".
   - `lastReadPosition` (INTEGER): Son okunan global kelime indeksi.
   - `totalWords` (INTEGER): Belgedeki toplam kelime sayısı.
   - `progressPercent` (INTEGER): Okuma yüzdesi (0-100).
   - `lastPdfPage` (INTEGER): PDF'te kalınan gerçek sayfa numarası.
   - `totalPdfPages` (INTEGER): PDF toplam sayfa sayısı.

2. **`reading_sessions` Tablosu:**
   - `id` (INTEGER, PK, AutoGenerate): Oturum kimliği.
   - `bookUri`, `bookTitle`, `documentType`, `readingMode`: Oturum bilgileri.
   - `startTimestamp`, `endTimestamp`, `activeDurationMs`: Zaman damgaları ve net aktif okuma süresi.
   - `wordsRead`, `startWordIndex`, `endWordIndex`, `effectiveWpm`, `completed`: Başarım metrikleri.

3. **`ocr_cache` Tablosu:**
   - `bookUri`, `pageNumber`, `sourceFingerprint` (Bileşik PK): Belge ve sayfa kimliği.
   - `extractedText` (TEXT): OCR ile çıkarılan ham metin.

### 9.2. Jetpack DataStore Preferences (`reader_settings`)
- Font büyüklüğü, satır aralığı, paragraf boşluğu, font ailesi, tema seçimi.
- RSVP WPM değeri, RSVP yazı boyutu, akıllı duraklama seviyesi, uzun kelime beklemesi, paragraf beklemesi, chunking modu, atlama miktarı.
- Biyonik okuma seviyesi (`Hiçbiri`, `%30`, `%50`, `%70`).
- PDF ve EPUB varsayılan görünüm modları (`Otomatik`, `Metin`, `Orijinal Sayfa`).
- PDF OCR geri dönüş bayrağı (`enable_pdf_ocr_fallback`).
- Vurgulama rengi tercihi.

---

## 10. İşlem Akışları ve Önemli Algoritmalar

### 10.1. Optimal Recognition Point (ORP) Algoritması
Göz bir kelimeye baktığında kelimenin merkezine değil, hafif soluna odaklandığında kelimeyi en kısa sürede tanır:
- 1-2 harf: 0. indeks
- 3-5 harf: 1. indeks
- 6-7 harf: 2. indeks
- 8-9 harf: 3. indeks
- 10-13 harf: 4. indeks
- 14+ harf: 4. indeks (sınırlandırılmış)

Kelimenin başındaki noktalama ve tırnak işaretleri filtrelenerek sadece alfabetik karakterler üzerinden indeks eşleştirmesi yapılır. Boşluk karakterine asla ORP denk getirilmez.

### 10.2. Akıllı Duraklama (Smart Pause) Çarpanı
```
Temel Bekleme Süresi = (60.000 ms / WPM) * Gruptaki Kelime Sayısı
Nihai Bekleme = Temel Bekleme * Çarpan

Çarpan Hesaplama:
- Nokta (.), Ünlem (!), Soru (?): Seviyeye göre 1.3x - 2.5x (Üç nokta için +0.5x)
- Virgül (,), Noktalı Virgül (;), İki Nokta (:): Cümle sonu gecikmesinin %60'ı
- Uzun Kelimeler (6-9 harf: +0.1x, 10-14 harf: +0.3x, 15+ harf: +0.6x)
- Paragraf Sonu: Seviyeye göre +1.5x - 4.0x ekstra bekleme
```

### 10.3. Dinamik Sayfalama Algoritması (`PaginationEngine`)
1. Ekran parametreleri ve seçilen `fontSizeSp` katsayısı alınır.
2. Paragraf uzunlukları hesaplanır.
3. Bir sayfaya sığabilecek yaklaşık karakter kapasitesi belirlenir.
4. Çok kısa paragraflar sayfa israfını önlemek için birleştirilir; uzun paragraflar uygun cümle sonlarından bölünerek `ReaderPage` nesneleri oluşturulur.

---

## 11. Hata Yönetimi ve Güvenlik Mekanizmaları

1. **Bellek Yönetimi ve OOM Koruması:**
   - PDF render işleminde Bitmap nesneleri doğrudan ekranda tutulmaz; LRU Cache (maksimum 5 sayfa) kullanılır.
   - Sayfa kapatıldığında Bitmap'ler recycle edilir ve `PdfRenderer.Page` kapatılır.
   - OCR işlemlerinde aynı anda sadece tek bir sayfanın işlenmesi `Mutex` kilidi ile garanti edilir.
2. **Kalıcı İzin Yönetimi (Persistable URI Permissions):**
   - Kullanıcı SAF dosya seçiciden bir dosya seçtiğinde `takePersistableUriPermission` çağrılarak cihaz yeniden başlatılsa bile dosya erişim izninin korunması sağlanır.
3. **Arka Plan Yaşam Döngüsü Koruması:**
   - `LifecycleEventObserver` ile okuma ekranları arka plana geçtiğinde Coroutine motoru duraklatılır ve o ana kadarki oturum süresi güvenle veritabanına yazılır.
4. **Veritabanı Göç Güvenliği (Room Migrations):**
   - Sürüm yükseltmelerinde veri kaybını önlemek için açık `Migration` nesneleri (`MIGRATION_5_6`, `MIGRATION_6_7`, `MIGRATION_7_8`) uygulanmıştır.

---

## 12. Kurulum, Yapılandırma ve Programı Başlatma Adımları

### Geliştirme Ortamı Gereksinimleri:
- **Android Studio:** Hedgehog (2023.1.1) veya daha yenisi (Önerilen: Iguana / Jellyfish / Koala).
- **JDK:** OpenJDK 17.
- **Android SDK:** Platform 34 (Android 14), Build Tools 34.0.0.

### Projeyi Derleme ve Çalıştırma:
Windows PowerShell veya komut satırında proje ana dizininde:

```powershell
# Gradle önbelleğini temizleme ve projeyi derleme
.\gradlew.bat assembleDebug

# Birim testleri çalıştırma
.\gradlew.bat testDebugUnitTest

# Cihaz veya emülatör bağlıyken uygulamayı yükleme
.\gradlew.bat installDebug
```

---

## 13. Testler ve Doğrulanmış İşlevler

Projede hem birim testleri (Unit Tests) hem de cihaz üzeri enstrümantasyon testleri (Android Instrumented Tests) mevcuttur:

1. **`ExerciseStrategyTest.kt` (Unit Test):**
   - `testPeripheralVisionProgression`: Çevresel görüş egzersizinde geçen süreye (dtMs) göre 3 kelimeden 5 kelimeye adım adım genişleme ve WPM zamanlama doğrulaması (**Doğrulandı**).
   - `testWidthExpansionProgression`: Genişlik artırma egzersizinde adım ve hedef genişlik döngülerinin doğrulanması (**Doğrulandı**).
   - `testTachistoscopePhases`: Takistoskop egzersizinde SHOW -> HIDE -> INTERVAL faz geçiş sürelerinin doğrulanması (**Doğrulandı**).
2. **`MigrationTest.kt` (Android Test):**
   - `migrate5To8`: Gerçek `v5.db` veritabanı yedeğinin sürüm 8'e yükseltilmesi, tabloların bozulmadan korunması ve veri bütünlüğü testi (**Doğrulandı**).

---

## 14. Bilinen Sorunlar ve Teknik Sınırlamalar

1. **Google Play Services Bağımlılığı (OCR):** ML Kit Text Recognition modeli cihazda Google Play Hizmetleri gerektirir. Google servisleri bulunmayan AOSP/özel ROM cihazlarda OCR çalışmayabilir (uygulama çökmez, boş döner).
2. **Büyük EPUB Kitaplarında İlk Açılış Süresi:** Çok büyük (1000+ sayfa) EPUB dosyalarında arka plandaki WebView sayfalama motorunun (`startBackgroundPagination`) tüm bölümleri taraması 3–6 saniye sürebilir.
3. **PDF Geometri Eşleştirmesi:** Çok karmaşık çok sütunlu veya tablolardan oluşan akademik PDF'lerde, satır okuyucu vurgusu metin akışını bazen sütun yerine yatay hizada takip edebilir.
4. **Android SDK 34 Depolama İzinleri:** Android 13/14 cihazlarda doğrudan dosya yolu yerine SAF URI zorunluluğu nedeniyle dosyalar taşındığında veya yeniden adlandırıldığında URI geçersiz kalabilir.

---

## 15. Henüz Uygulanmamış veya Geliştirilmesi Gereken Özellikler

- ⏳ **Kelime Dağarcığı / Sözlük Entegrasyonu:** Okuma esnasında bilinmeyen bir kelimeye basılı tutulduğunda Türkçe TDK veya çeviri sözlüğü açılması (Planlanmış).
- ⏳ **Sesli Okuma (TTS - Text to Speech):** RSVP akışıyla senkronize şekilde metni seslendiren motor (Henüz uygulanmadı).
- ⏳ **Bulut Eşitleme (Cloud Sync):** Okuma ilerlemesi ve istatistiklerin Google Drive veya Firebase üzerinden cihazlar arasında senkronize edilmesi (Planlanmış).
- ⏳ **Göz Takibi (Eye Tracking Kamera Desteği):** Ön kamera aracılığıyla kullanıcının göz bebeği hareketlerini takip eden biyometrik egzersiz kontrolü (Konsept aşamasında).

---

## 16. Özellik Durum Özeti Tablosu

| Özellik Grubu | Özellik | Durum |
|---|---|---|
| **Belge Ayrıştırma** | EPUB Ayrıştırma ve Metin Çıkarma | Uygulanmış ve test edilmiş |
| | PDF Metin Katmanı Çıkarma | Uygulanmış ve test edilmiş |
| | PDF ML Kit OCR Fallback | Uygulanmış, ancak tam doğrulanmamış (Cihaz/Play Services bağımlı) |
| | Gelişmiş EPUB & PDF Kapak Çıkarma | Uygulanmış ve test edilmiş |
| **Okuma Modları** | RSVP Hızlı Okuma ve ORP Odak Sistemi | Uygulanmış ve test edilmiş |
| | Akıllı Duraklama ve Gecikme Hesaplama | Uygulanmış ve test edilmiş |
| | Biyonik Okuma (Bionic Reading) | Uygulanmış ve test edilmiş |
| | Dinamik Sayfalamalı Normal Okuyucu | Uygulanmış ve test edilmiş |
| | Satır Okuyucu (Line Reader) | Uygulanmış ve test edilmiş |
| | Göz Rehberi (Eye Guide) | Uygulanmış ve test edilmiş |
| | PDF Orijinal Sayfa Görünümü | Uygulanmış ve test edilmiş |
| | EPUB WebView Orijinal Görünüm | Uygulanmış ve test edilmiş |
| **Göz Egzersizleri** | 9 Farklı Egzersiz Stratejisi | Uygulanmış ve test edilmiş |
| | Egzersizlerde Kitap İçeriği Kullanımı | Uygulanmış ve test edilmiş |
| **Analitik & Veri** | Oturum Takibi (ReadingSessionTracker) | Uygulanmış ve test edilmiş |
| | İstatistik Paneli ve Zaman Filtreleri | Uygulanmış ve test edilmiş |
| | Okuma Serisi (Streak) Hesaplama | Uygulanmış ve test edilmiş |
| | Room DB Migration 5 -> 8 | Uygulanmış ve test edilmiş |
| **Gelecek Özellikler**| TTS (Sesli Okuma) | Planlanmış veya henüz uygulanmamış |
| | Bulut Eşitleme (Cloud Sync) | Planlanmış veya henüz uygulanmamış |
| | Ön Kamera Göz Takibi | Planlanmış veya henüz uygulanmamış |
