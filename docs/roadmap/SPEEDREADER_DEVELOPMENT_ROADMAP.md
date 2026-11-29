# SpeedReader — Geliştirme Yol Haritası

**Tarih:** 10 Kasım 2026
**Dayanak:** `SPEEDREADER_PROJECT_AUDIT.md` (kanıtlı bulgular) + `SPEEDREADER_PRODUCT_RESEARCH.md` (teknoloji/pazar) + `SPEEDREADER_KIMI_K3_REVIEW.md` (bağımsız inceleme)
**Varsayım:** 1 geliştirici, tam zamanlı. Süreler **kişi-gün** cinsinden ve tahmindir; ölçülmüş değildir.

---

## 1. Puanlama yöntemi

Her iş altı boyutta puanlandı:

| Boyut | Kısaltma | 1 | 3 | 5 |
|---|---|---|---|---|
| **Kullanıcı Değeri** | UV | Kullanıcı fark etmez | Akıcılığı iyileştirir | Ürünü kullanılabilir kılar |
| **Teknik Etki** | TE | Kozmetik | Yerel iyileştirme | Mimari borcu kapatır |
| **Karmaşıklık** | KX | Tek dosya | Birkaç dosya + test | Katmanlar arası refactor |
| **Risk** | RS | Geri alınabilir | Orta, testle sınırlanır | Veri kaybı / kırılma riski |
| **Emek** | EM | Kişi-gün (gerçek sayı) | | |
| **Bağımlılık** | BA | Önce bitmesi gerekenler | | |

**Öncelik puanı:** `P = (UV × 2) + (TE × 2) − KX − RS`

Yüksek `P` = önce yapılmalı. Bu formül, kullanıcı değerini ve teknik etkiyi iki kat ağırlıklandırır; karmaşıklık ve riski cezalandırır. Amaç keyfî bir sayı üretmek değil, **tartışmayı görünür kılmak**: puanı düşük bulduğunuz bir satır varsa, hangi boyutta itiraz ettiğinizi söyleyebilirsiniz.

**Gruplar:**
- **P0 — Kritik Düzeltmeler:** Bunlar olmadan ürün çalışmıyor veya mağazaya çıkamıyor
- **P1 — Yüksek Değer:** Ürünü rekabet edilebilir kılan yapısal işler
- **P2 — Ürün İyileştirmeleri:** Kullanıcının hissettiği, farklılaşma yaratan özellikler
- **P3 — İleri Düzey:** Araç zinciri olgunlaştıktan sonra değerlendirilecek
- **P4 — Uzun Vadeli:** Şimdi yapılmaz; bilinçli olarak ertelenir

---

## 2. P0 — Kritik Düzeltmeler

| ID | İş | UV | TE | KX | RS | EM | BA | P |
|---|---|---|---|---|---|---|---|---|
| **P0-1** | Okuma süresi tahminini O(1)'e indir | 5 | 5 | 3 | 2 | **3** | — | **16** |
| **P0-2** | Line Reader kare döngüsünü faz-ertelemeli hâle getir | 5 | 5 | 3 | 2 | **2** | P0-1 | **16** |
| **P0-3** | Parser hata sınırı + kaynak garantisi | 4 | 5 | 2 | 2 | **2** | — | **15** |
| **P0-4** | Çağrı sayımı tabanlı performans testleri | 3 | 5 | 2 | 1 | **1** | P0-1 | **14** |
| **P0-5** | Mağaza engellerini kaldır (targetSdk 36, imzalama, ikon) | 4 | 2 | 2 | 2 | **2** | P1-5 | **12** |

---

### P0-1 — Okuma süresi tahminini O(1)'e indir

**Sorun:** `RsvpScreen.kt:196-200` ve `ReadingTimeEstimator.kt:52-64` — kelime başına O(N×S) iş + regex tahsisi. Ölçüm: 105.000 kelimede 34-37 ms.

**Yapılacaklar**

1. `ParsedDocument`'e düz ofset dizisi ekle:
   ```kotlin
   private val sectionStarts: IntArray   // bölüm i. kelimenin global indeksi
   fun getWordAt(index: Int): ParsedWord?  // O(log S) ikili arama veya O(1) indeks
   ```
2. `WordTimingIndex` oluştur (belge yüklenince, `Dispatchers.Default`'da bir kez):
   ```kotlin
   class WordTimingIndex(
       private val cumulativeWeight: DoubleArray,  // duraklama çarpanlarının kümülatif toplamı
       val totalWeight: Double
   ) {
       fun remainingMs(current: Int, wpm: Int): Long =
           ((totalWeight - cumulativeWeight[current]) * 60_000.0 / wpm).toLong()
   }
   ```
   Ağırlık = `getDelayMultiplier(...)`. WPM değişimi **O(1)** kalır (çarpmada uygulanır).
3. `SmartPauseCalculator`: `Regex` ve `setOf` → `private companion object` sabitleri.
4. `RsvpScreen`'de `remember(document, currentIndex, ...)` anahtarından `currentIndex`i çıkar; tahmini **dakikada bir** veya `progress` %1 değiştiğinde güncelle.
5. SmartPause ayarı değişince indeksi yeniden kur (kullanıcı etkileşiminde bir kez).

**Kabul kriterleri**

- [ ] 105.000 kelimelik belgede `estimate` çağrısı **< 0,1 ms** (JVM ölçümü)
- [ ] `getWordAt` dokunulan bölüm sayısı **≤ 10** (ikili arama) — testle doğrulanır
- [ ] WPM 200 → 900 değişiminde yeniden hesaplama **< 1 ms**
- [ ] 36 mevcut testin tamamı hâlâ geçiyor

**Risk:** Kümülatif ağırlık, `paragraphEndWordIndices` ve uzun-kelime gecikmesini doğru yansıtmalı. Yanlış kurulursa "kalan süre" sistematik olarak sapar. **Azaltma:** mevcut `estimateRemainingWords`'i referans uygulama olarak koru ve yeni indeksle karşılaştıran bir eşdeğerlik testi yaz (±%0,5 tolerans).

---

### P0-2 — Line Reader kare döngüsünü faz-ertelemeli hâle getir

**Sorun:** `LineReaderScreen.kt:121-127` tahmini `pageProgress`'e bağlı `currentWordIndex` ile anahtarlıyor → **her karede** yeniden hesaplama. `:195-208` her karede `pageProgress` yazıyor. `:306-330` her karede kelime başına `getBoundingBox`.

**Yapılacaklar**

1. `readingEstimate` anahtarını `(document, currentPageIndex)` yap; ilerleme göstergesini ayrı bir `derivedStateOf` ile dakikada bir güncelle.
2. `split(Regex(...))` çağrılarını (`:119`, `:136`, `:191`) `remember(page)` ile önbelleğe al; `Regex`'i `companion object`'e taşı.
3. Kare döngüsünü `withFrameMillis` yerine `Animatable`/`animateFloatAsState` ile kur.
4. Eye Guide noktalarını **sayfa başına bir kez** hesapla; çizimi `Modifier.drawBehind { }` içine al ve `pageProgress`'i orada oku (Compose resmî dokümanı: *Defer reads as long as possible*).

**Kabul kriterleri**

- [ ] Oynatma sırasında `LineReaderScreen` kompozisyon sayısı saniyede **≤ 2** (bugün ~60)
- [ ] Oynatma sırasında kare başına ayırma **< 2 ms**
- [ ] `pageProgress` değişimi Layout/Draw fazında tüketiliyor (Compose layout inspector ile)

**Risk:** `Animatable` ile mevcut WPM-değişimi mantığı (`:199-203`) yeniden yazılmalı; davranış farkı olabilir. **Azaltma:** eski ve yeni `eyeGuideProgress` çıktısını aynı girdilerle karşılaştıran bir birim testi.

---

### P0-3 — Parser hata sınırı + kaynak garantisi

**Sorun:** `PdfParser.kt:41,108` `close()` `finally` içinde değil; OCR hataları yutuluyor; `NormalReaderViewModel.kt:125` ham stack trace yayınlıyor; `LineReaderScreen.kt:269` sonsuz spinner.

**Yapılacaklar**

1. `sealed interface ParseOutcome`:
   ```kotlin
   sealed interface ParseOutcome {
       data class Success(val document: ParsedDocument) : ParseOutcome
       data class Partial(val document: ParsedDocument, val warnings: List<ParseWarning>) : ParseOutcome
       data class Failure(val reason: ParseFailureReason, val cause: Throwable?) : ParseOutcome
   }
   enum class ParseFailureReason { FILE_NOT_FOUND, CORRUPT, ENCRYPTED, UNSUPPORTED_FORMAT, NO_TEXT_FOUND, UNKNOWN }
   ```
2. `PDDocument` için `use { }` veya `try/finally`; her iki ayrıştırma yolunda (`:41-108`, `:127-151`).
3. OCR başarısızlığını `ParseWarning` olarak taşı; kullanıcıya "N sayfada metin tanınamadı" göster.
4. `errorMessage: String?` → `error: ParseFailureReason?`; teknik detay yalnızca log'a. Ham stack trace UI'dan kaldır.
5. `LineReaderScreen` `error`'ı tüketsin: açıklama + "Geri" düğmesi (sonsuz spinner yerine).

**Kabul kriterleri**

- [ ] Bozuk PDF'te `LineReaderScreen` spinner yerine hata mesajı gösteriyor
- [ ] Ayrıştırma iptalinde (ekrandan çıkış) `PDDocument.close()` çağrılıyor (log ile doğrulanır)
- [ ] Kullanıcıya hiçbir koşulda `stackTraceToString()` gösterilmiyor
- [ ] Şifreli PDF'te `ENCRYPTED` nedeni dönüyor

**Risk:** `ParseOutcome` tüm çağıranları (5 ViewModel) değiştirir. **Azaltma:** önce `ParseOutcome`'u ekle, `Success`'i doğrudan `ParsedDocument`'a çeviren bir uzantıyla eski davranışı koru; sonra çağıranları tek tek geçir.

---

### P0-4 — Çağrı sayımı tabanlı performans testleri

**Sorun:** Belge kuran iki test sınıfı da tek bölümlü belge kullanıyor ve `estimate(...)` hiçbir testte tekrar çağrılmıyor; bu yüzden O(N×S) maliyeti ve kelime-başına tekrar-hesap deseni görünmez. "Testler geçiyor" yanlış güven veriyor.

**Yapılacaklar**

```kotlin
class CountingParsedDocument(private val delegate: ParsedDocument) : ParsedDocument by delegate {
    var getWordAtCalls = 0; private set
    override fun getWordAt(index: Int): ParsedWord? { getWordAtCalls++; return delegate.getWordAt(index) }
}

@Test fun `estimate touches at most 5 elements regardless of document size`() {
    val doc = CountingParsedDocument(fakeDocument(words = 105_000, sections = 300))
    val index = WordTimingIndex.build(doc)
    index.remainingMs(50_000, 300)
    assertTrue(doc.getWordAtCalls <= 5)
}
```

**Kabul kriterleri**

- [ ] Test 50 ms'den kısa sürede çalışıyor
- [ ] P0-1 geri alınırsa test **kırmızı** oluyor (mutasyon testi ile doğrulanır)
- [ ] Zamanlama (`System.nanoTime`) tabanlı hiçbir iddia yok

**Neden P0:** Bu, gelecekteki her performans gerilemesini yakalayan **tek kalıcı savunma**. Düzeltmeyle aynı sprint'te yapılmalı, sonraya bırakılmamalı.

---

### P0-5 — Mağaza engellerini kaldır

| Engel | Düzeltme |
|---|---|
| `targetSdk = 34` | **36**'ya çıkar (Play: 31.08.2026'dan itibaren yeni uygulamalar için zorunlu) |
| İmzalama yok | `signingConfigs` + keystore (depoya **girmeyecek**, CI secret) |
| İkon yok | Adaptive icon (foreground + background + monochrome) |
| `READ_MEDIA_IMAGES` gereksiz | Kaldır |
| `READ_MEDIA_DOCUMENTS` (var olmayan izin) | Kaldır |
| Gizlilik politikası | URL + Play beyanı |

**Kabul kriterleri**

- [ ] `./gradlew :app:bundleRelease` başarılı
- [ ] `bundletool` ile cihaza kurulup açılıyor
- [ ] `aapt dump badging` çıktısında `targetSdkVersion:36` ve ikon var

---

## 3. P1 — Yüksek Değer

| ID | İş | UV | TE | KX | RS | EM | BA | P |
|---|---|---|---|---|---|---|---|---|
| **P1-1** | `DocumentRepository` + L1/L2 önbellek | 4 | 5 | 4 | 3 | **4** | P0-3 | **11** |
| **P1-2** | RSVP `TextMeasurer` ölçüm önbelleği | 5 | 3 | 3 | 2 | **2** | P0-1 | **13** |
| **P1-3** | Kapak yolunu DB'ye taşı (migration 8→9) | 4 | 4 | 3 | 3 | **2** | P1-6 | **11** |
| **P1-4** | `PdfOriginalPageViewModel` yaşam döngüsü + bayt LRU | 3 | 4 | 3 | 3 | **2** | — | **9** |
| **P1-5** | Araç zinciri: Gradle 8.7 → Kotlin 2.0 → AGP/compileSdk 36 + version catalog | 2 | 5 | 4 | 4 | **4** | — | **5** |
| **P1-6** | Room `exportSchema=true` + migration testleri | 2 | 5 | 2 | 2 | **2** | — | **12** |
| **P1-7** | OCR tetikleme sezgiseli + render ölçeği sınırı | 4 | 4 | 4 | 3 | **3** | P1-1 | **9** |
| **P1-8** | Modlar arası konum koruma | 5 | 3 | 4 | 3 | **3** | P1-1 | **10** |

**Not — P1-5 neden düşük puanlı ama yine de P1:** Kullanıcı değeri düşük (kimse Gradle sürümünü görmez), teknik etkisi yüksek ama riski de yüksek (araç zinciri yükseltmesi her şeyi kırabilir). Yine de **P0-5 buna bağımlı** — `compileSdk 36` AGP yükseltmesi olmadan mümkün değil. Bağımlılık zinciri, puanı ne olursa olsun bunu kritik yapar.

---

### P1-1 — `DocumentRepository` + önbellek

**Neden:** Beş ViewModel doğrudan parser çağırıyor; aynı PDF her ekran açılışında yeniden ayrıştırılıyor.

**Tasarım**

```kotlin
interface DocumentRepository {
    fun observe(uri: Uri): Flow<LoadState>
    suspend fun invalidate(uri: Uri)
}
sealed interface LoadState { object Loading; data class Ready(val doc: ParsedDocument); data class Failed(val reason: ParseFailureReason) }
```

- **L1:** bayt sınırlı `LruCache` (son 1-2 belge).
- **L2:** disk, ikili serileştirme. Anahtar: `sha256(uri + size + mtime) + parserVersion`.
- `parserVersion` bir sabit; parser mantığı değişince artırılır → eski önbellek otomatik geçersiz.
- Hilt: mevcut `AppModule`'a `@Binds`.

**Kabul kriterleri**

- [ ] Aynı belgeye ikinci giriş **< 300 ms**
- [ ] `parserVersion` artırıldığında eski önbellek kullanılmıyor (test)
- [ ] Disk önbelleği toplam boyutu yapılandırılabilir sınırı aşmıyor (ör. 100 MB, LRU tahliye)

---

### P1-2 — RSVP `TextMeasurer` ölçüm önbelleği

`RsvpScreen.kt:259-321`. Yazı tipi boyutu ikili aramasını kelime başına değil, `(fontSize, chunkMode, width)` değişince bir kez yap. Ölçüm sonuçlarını `(kelime, stil)` anahtarlı LRU'da tut.

**Kabul:** kelime başına `measure` çağrısı **≤ 3** (bugün ~50-60).

---

### P1-3 + P1-6 — Kapak yolu ve şema disiplini

`MIGRATION_8_9`: `BookEntity`'ye `coverPath: String?` ekle; kütüphane yüklemesinde doldur; `LibraryScreen` kompozisyonda dosya sistemi çağırmasın. `exportSchema = true` + `room.schemaLocation` + şemaları VCS'e ekle + her migration için `MigrationTestHelper` testi.

**Kabul:** `LibraryScreen` kaydırma sırasında `File.exists()` çağrısı **sıfır** (StrictMode ile doğrulanır).

---

### P1-4 — PDF orijinal sayfa yaşam döngüsü

- Geçici dosyayı alan olarak tut, `onCleared()`'da sil.
- `LruCache(5)` → `sizeOf` override eden bayt tabanlı LRU (`maxSize = maxMemory / 8`).
- `getPageData` yoklama döngüsünü kaldır; `CompletableDeferred` ile render işini kendisi başlatsın.
- `getDocumentWordOffset` `continue` ile sayfa atlamasın.

**Kabul:** 20 sayfa gezinme sonrası `cacheDir` boyutu **artmıyor** (test/ölçüm).

---

### P1-7 — OCR sezgiseli

`isMeaningfulText` eşiklerini karakter yoğunluğuna çevir; 10-20 gerçek taranmış PDF'lik korpusla kalibre et. `PdfOcrService` render ölçeğini hedef uzun kenar ≤ 2048 px ile sınırla.

**Kabul:** Korpusda taranmış sayfaların **≥ %90'ı** OCR'a giriyor; metin tabanlı sayfaların **≤ %5'i** gereksiz OCR'a giriyor.

---

### P1-8 — Modlar arası konum koruma

Kullanıcı PDF'te sayfa 42'deyken Line Reader'a geçtiğinde aynı global kelime indeksinde kalmalı. `ParsedDocument` global indeks altyapısı **zaten var**; eksik olan, ekranların bunu tek doğruluk kaynağı olarak kullanması.

**Kabul:** RSVP → Line → Normal → RSVP döngüsünde konum ±1 kelime hassasiyetle korunuyor.

---

### P1-5 — Araç zinciri (sıralı, tek tek commit)

1. **Gradle wrapper 9.3.0 → 8.7.** Risk düşük, kırık kombinasyonu düzeltir.
2. **Kotlin 1.9.24 → 2.0.21 + Compose compiler plugin.** `kotlinCompilerExtensionVersion` kaldır, `org.jetbrains.kotlin.plugin.compose` ekle. KSP `2.0.21-x`'e eşzamanlı geç.
3. **AGP 8.3.0 → 8.9+ ve compileSdk/targetSdk 36.** P0-5 buna bağlı.
4. **Version catalog** (`libs.versions.toml`) — 30+ bağımlılık uyarısını tek yerden yönetmek için.
5. **R8 aç** + keep kuralları (PDFBox, ML Kit, Coil). Ayrı commit.

**Her adımda:** `assembleDebug` + `testDebugUnitTest` + `bundletool` ile release doğrulaması.

**Neden tek tek:** Hepsi tek commit'te yapılırsa bir şey kırıldığında hangi değişikliğin kırdığı bulunamaz.

---

## 4. P2 — Ürün İyileştirmeleri

| ID | İş | UV | TE | KX | RS | EM | BA | P |
|---|---|---|---|---|---|---|---|---|
| **P2-1** | Tek dokunuşla geri sarma (rewind) | 5 | 2 | 2 | 1 | **1** | P0-1 | **15** |
| **P2-2** | Bölüm bazlı süre tahmini | 4 | 3 | 2 | 1 | **1** | P0-1 | **13** |
| **P2-3** | İstatistiklere ana menüden erişim | 4 | 1 | 1 | 1 | **0,5** | — | **12** |
| **P2-4** | Türkçe ORP + grapheme cluster indeksleme | 5 | 3 | 3 | 3 | **3** | — | **10** |
| **P2-5** | Kütüphane içi arama | 3 | 2 | 3 | 2 | **2** | P1-1 | **5** |
| **P2-6** | epublib 4.0 + artefakt aynalama | 2 | 4 | 2 | 3 | **1** | — | **7** |
| **P2-7** | Boş kütüphane için örnek içerik / onboarding | 4 | 1 | 2 | 1 | **1** | P0-5 | **11** |

### Öne çıkanlar

**P2-1 — Geri sarma.** RSVP'nin bilinen zayıflığı geri dönüşün imkânsızlığı (Rayner et al. 2016). Tek dokunuşla 1 cümle / 1 paragraf geri sarma, bu zayıflığı doğrudan telafi eder ve **tek günlük iş**. Bu, listedeki en iyi değer/emek oranı.

**P2-3 — İstatistik erişimi.** `StatisticsViewModel` ve `ReadingSessionEntity` **zaten var**; tek eksik, `SettingsScreen.kt:76` dışında bir giriş noktası. Yarım günlük iş, kullanıcıya "ilerleme görüyorum" hissi verir.

**P2-4 — Türkçe ORP.** Farklılaşma noktası. `RsvpScreen.kt:319-321`'de `substring(0, orp)` kullanılıyor; bu UTF-16 birimi olduğu için emoji/birleşik karakterlerde kayar. `BreakIterator` ile grapheme cluster tabanlı hâle getirilmeli. Ayrıca `SmartPauseCalculator.kt:54`'teki `lowercase()` `Locale.forLanguageTag("tr")` ile deterministik yapılmalı.

**P2-6 — epublib 4.0.** Mevcut artefakt Maven Central'da değil, ham GitHub deposundan çözülüyor (`settings.gradle.kts`). Tek nokta arıza. 4.0'a yükselt + kendi deponuza aynala. Karakterizasyon testleriyle birlikte.

---

## 5. P3 — İleri Düzey (araç zinciri olgunlaştıktan sonra)

| ID | İş | UV | TE | KX | RS | EM | Neden şimdi değil |
|---|---|---|---|---|---|---|---|
| **P3-1** | androidx.pdf spike'ı + `PdfEngine` soyutlaması | 3 | 5 | 4 | 4 | **4** | Beta; compileSdk 37 / AGP 9.2+ istiyor |
| **P3-2** | Readium 3.x değerlendirmesi | 3 | 4 | 4 | 4 | **5** | Mevcut EPUB yolu çalışıyor; Kotlin 2.x sonrası |
| **P3-3** | Bölüm özeti (ML Kit GenAI) | 5 | 3 | 3 | 4 | **4** | Kotlin 2.3+ ve Gemini Nano'lu cihaz gerekiyor |
| **P3-4** | TTS (önce Android `TextToSpeech`) | 4 | 3 | 2 | 2 | **2** | Yerleşik API ile başlanabilir; GenAI TTS alpha |
| **P3-5** | Macrobenchmark + Baseline Profiles | 2 | 5 | 3 | 2 | **3** | Önce düzeltilecek performans sorunu var |
| **P3-6** | Okuma sırası korpusu + özel `TextStripper` | 4 | 5 | 5 | 4 | **5** | Korpus toplama gerekiyor |

**P3-6 hakkında:** Kimi K3'ün işaret ettiği en büyük mimari risk bu. Çok kolonlu PDF'lerde `PDFTextStripper` kelimeleri yanlış sırada verebilir ve ürünün tüm token akışı buna bağlı. Bu yüzden **P3'te ama erken doğrulanmalı**: 6 haftalık planın tampon maddesinde 15-20 PDF'lik korpusla bir spike yapılıp "sorun sistematik mi" sorusu cevaplanmalı. Cevap "evet" ise P3-6, P1'e yükselir.

**P3-1 notu:** `androidx.pdf` 1.0.0-beta01 (26.08.2026) `PdfViewer`, `PdfViewerState`, `OcrProvider` ve `MlKitOcrProvider` sunuyor. Ama **kelime düzeyinde metin + koordinat verip vermediği doğrulanmadı** — Line Reader bunu gerektiriyor. Spike'ın ilk sorusu bu olmalı.

**P3-3 notu:** ML Kit GenAI `genai-summarization:1.0.0-beta1` ve `genai-prompt:1.0.0-beta5` mevcut (26.10.2026 sürüm notları). **Kotlin 2.3+** gerektiriyor. Bölüm özeti, RSVP'nin anlama sorununa ürün düzeyinde cevap verir ("hangi bölümü hızlı geçeyim?") — bu yüzden gimmick değil.

---

## 6. P4 — Uzun Vadeli (bilinçli olarak yapılmayacaklar)

| ID | İş | Neden erteleniyor |
|---|---|---|
| P4-1 | Anlamsal arama (`genai-embedding`) | Alpha; cihaz kısıtı; önce temel okuma çalışsın |
| P4-2 | Bulut senkronizasyonu | Ürün konumlandırmasıyla çelişiyor (çevrimdışı) |
| P4-3 | Tablet/foldable düzenleri | Kullanıcı tabanı doğrulanmadan erken optimizasyon |
| P4-4 | TalkBack / erişilebilirlik denetimi | Yapılmalı, ama P0/P1'den sonra |
| P4-5 | "PDF'inle sohbet" | Retrieval kalitesi olmadan gimmick |

---

## 7. 6 haftalık plan (1 geliştirici)

| Hafta | İş | Çıktı |
|---|---|---|
| **1** | P0-1 (tahmin O(1)) + P0-4 (testler) + P1-6 (şema) | RSVP'de jank kayboldu; regresyon testi var |
| **2** | P0-2 (Line Reader) + P1-2 (TextMeasurer) + P0-3 (hata sınırı) | Tüm okuma modları akıcı; hata durumları görünür |
| **3** | P1-1 (repository + önbellek) + P1-4 (PDF VM) | İkinci açılış < 300 ms; disk sızıntısı yok |
| **4** | P1-5 (araç zinciri, adım adım) + P0-5 (mağaza) | `bundleRelease` çalışıyor, targetSdk 36 |
| **5** | P1-3 (kapak DB) + P1-7 (OCR) + P1-8 (konum) | Kütüphane akıcı; mod geçişi tutarlı |
| **6** | P2-1 (rewind) + P2-2 (bölüm süresi) + P2-3 (istatistik) + tampon: PDF korpus spike'ı | Yayınlanabilir sürüm + risk cevabı |

**Tampon:** 6. haftada ~2 gün artıyor. Beklenmeyen işler için plana **%15 pay** bırakıldı.

**Kesilenler (bilinçli):** Readium geçişi, androidx.pdf benimsemesi, AI özellikleri, TTS, anlamsal arama. Bunlar 6 haftalık kapsamda **değil**.

---

## 8. Risk kaydı

| Risk | Olasılık | Etki | Azaltma |
|---|---|---|---|
| Araç zinciri yükseltmesi (P1-5) bir şeyi kırar | **Yüksek** | Yüksek | Adım adım commit, her adımda tam test; geri alma planı |
| PDF okuma sırası sistematik olarak bozuk çıkar | Orta | **Çok yüksek** | 6. hafta tampon spike'ı; erken cevap |
| Önbellek (P1-1) yanlış sonuç döndürür | Orta | Yüksek | `parserVersion` anahtarı + karakterizasyon testleri |
| Kümülatif ağırlık hesabı mevcut davranıştan sapar | Orta | Orta | Eski/yeni eşdeğerlik testi (±%0,5) |
| `targetSdk 36` yeni davranış değişiklikleri getirir | Orta | Orta | Hafta 4'te erken yükselt, cihazda test et |
| Tek geliştirici hastalanır / bağlam değişir | Orta | Yüksek | Her hafta yayınlanabilir bir sürüm bırak |

---

## 9. Başarı tanımı

6 hafta sonunda:

- [ ] 105.000 kelimelik belgede RSVP 600 WPM'de akıcı (kare p95 ≤ 16,6 ms, JankStats ile ölçülmüş)
- [ ] Aynı belgeye ikinci giriş < 300 ms
- [ ] Bozuk/taranmış PDF'te kullanıcı ne olduğunu anlıyor
- [ ] `bundleRelease` çalışıyor, `targetSdk 36`, imzalı, ikonlu
- [ ] Performans regresyon testleri CI'da çalışıyor
- [ ] Mod geçişinde konum kaybolmuyor
- [ ] Mağazaya gönderilebilir durumda

Bunların hiçbiri "yapıldı" olarak işaretlenmeden önce **ölçülmeli**. Ölçülmeyen hiçbir kabul kriteri kabul edilmiş sayılmaz.
