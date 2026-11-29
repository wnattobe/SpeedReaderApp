# SpeedReader — Derin Teknik Denetim Raporu

**Proje:** `SpeedReaderApp` (uygulama kimliği: `com.speedreader.app`)
**Kod yolu:** `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp`
**Rapor tarihi:** 10 Kasım 2026
**Kapsam:** Salt-okunur denetim. **Hiçbir kaynak dosya değiştirilmedi, taşınmadı, silinmedi.**
**Kod tabanı:** 89 `.kt` dosyası, ~13.450 satır

---

## 0. Yönetici özeti (teknik)

Uygulama **çalışıyor**: `assembleDebug` başarılı, 36 birim testi geçiyor, lint 0 hata veriyor. Ancak çalışıyor olması doğru olduğu anlamına gelmiyor. Denetimin en önemli üç sonucu:

1. **RSVP ve Line Reader ekranlarında, kelime başına yeniden hesaplanan bir okuma süresi tahmini var** (`RsvpScreen.kt:196-200`, `LineReaderScreen.kt:121-127`). Tahmin fonksiyonu belge sonuna kadar tüm kelimeleri tarıyor ve her kelime için bölüm listesinde doğrusal arama yapıyor. Ölçtüm: 105.000 kelimelik bir belgede **tek çağrı 34–37 ms**. Bu, kelime başına çağrıldığında okuma deneyimini fiilen kullanılamaz hale getirir.
2. **PDF ayrıştırma yolu kaynak sızdırıyor ve taranmış sayfaları sessizce yanlış okuyor** (`PdfParser.kt:41-108`). `PDDocument.close()` `finally` içinde değil ve OCR tetikleme sezgiseli herhangi bir alfanümerik metni "anlamlı" sayıyor.
3. **Uygulama bugün Google Play'e yeni uygulama olarak gönderilemez.** `targetSdk = 34`; 31 Ağustos 2026'dan itibaren yeni uygulamalar için **API 36** zorunlu. Ek olarak uygulama simgesi yok, release imzalama yapılandırması yok, R8 kapalı.

Buna karşılık mimari çürümüş değil. Hilt kurulu, Room migration zinciri mevcut, katmanlar (data/domain/presentation) ayrılmış, Compose compiler eşleşmesi doğru. **Yeniden yazma değil, hedefli onarım** doğru strateji.

| Önem | Adet | Anlamı |
|---|---|---|
| CRITICAL | 2 | Ürünün temel vaadini (hızlı okuma) fiilen kırıyor |
| HIGH | 5 | Veri kaybı, çökme, kaynak sızıntısı veya yanlış içerik üretimi |
| MEDIUM | 7 | Kullanıcıyı çıkmazda bırakan durumlar, performans borcu |
| LOW | 4 | Yayın öncesi temizlenmesi gereken teknik borç |
| INFORMATIONAL | 5 | Yanlış alarm veya bağlam bilgisi |

---

## 1. Doğrulama günlüğü (ne çalıştırıldı, ne çalıştırılamadı)

Aşağıdaki komutlar bu denetim sırasında **gerçekten çalıştırıldı**. Çıktılar dosya sisteminden doğrulandı.

### 1.1 Derleme

```
.\gradlew.bat :app:assembleDebug --offline
→ BUILD SUCCESSFUL
```

Debug derlemesi geçiyor. **Ancak bu, release derlemesinin geçtiği anlamına gelmez**; release hiç çalıştırılmadı (bkz. SR-L1).

### 1.2 Birim testleri

```
.\gradlew.bat :app:testDebugUnitTest --offline
→ BUILD SUCCESSFUL
→ 8 test sınıfı, 36 test, 0 hata
```

Test XML sonuçları `app/build/test-results/testDebugUnitTest/` altında doğrulandı.

**Kritik uyarı:** Belge kullanan testlerin tamamı **tek bölümlü** (ve en fazla 1.000 kelimelik) yapay belgeler üretiyor. Örneğin `ReadingTimeEstimatorTest.kt:13-18` her test belgesini `sections = listOf(ParsedSection(...))` ile kuruyor — yani bölüm sayısı **1**. Bu durumda `getWordAt` doğrusal araması ilk bölümde döner ve maliyet sabitlenir; O(N × S) davranışı **matematiksel olarak ortaya çıkamaz**. Bu yüzden bu rapordaki en pahalı iki hata (SR-C1, SR-C2) test paketinde **yapısal olarak görünmez**. Testlerin geçmesi bu hataları çürütmez.

### 1.3 Lint

```
.\gradlew.bat :app:lintDebug
→ BUILD SUCCESSFUL
→ 0 errors, 34 warnings
```

Rapor: `app/build/reports/lint-results-debug.txt` (10.11.2026 04:05).

> Not: `lintDebug` çevrimdışı çalıştırılamadı — `com.android.tools.lint:31.3.0` jar'ları yerel Gradle önbelleğinde yok. Çevrimiçi çalıştırıldı ve başarılı oldu. Bu, CI'da çevrimdışı lint'in kırılacağı anlamına gelir (bkz. SR-L3).

### 1.4 Performans ölçümü

Uygulamanın kendi kodu cihazda profillenmedi (fiziksel cihaz/emülatör bu oturumda kullanılmadı). Bunun yerine **algoritmanın birebir yeniden üretimi** bağımsız bir JVM koşumunda ölçüldü:

```
java EstimateBench
Document: 105000 words / 300 sections
One full-document estimate (remaining = all words), ms: [37, 36, 34, 35, 35]
Estimate at 50% progress, ms: 21
```

Koşum dosyası: `C:\Users\Administrator\AppData\Local\Temp\opencode\EstimateBench.java` (proje deposunun dışında, depoya eklenmedi).

**Bu sayıyı nasıl okumalı:**

- Ölçülen şey `ReadingTimeEstimator.estimateRemainingWords` ile **aynı algoritmadır**: `for (index in current until totalWords)` döngüsü, her kelime için `getWordAt(index)` ve `getWordAt(index + 1)`, ve her kelime için `SmartPauseCalculator` içinde `Regex(...)` + `setOf(...)` tahsisi.
- Masaüstü JVM'de JIT ısınmış durumda ölçüldü. **Android'de bu süre daha uzun olur**, çünkü ART ısınmamıştır, ana iş parçacığında çalışır ve cihaz CPU'su masaüstünden yavaştır. Yani 34–37 ms bir **alt sınır**, üst sınır değil.
- Cihaz üzerinde doğrulama için roadmap'te Macrobenchmark/JankStats görevi tanımlı.

### 1.5 Logcat kanıtı

Proje kökündeki `logcat*.txt` dosyalarında:

```
PerfMonitor doFrame : time=293ms
Slow handle animation
```

Bu, ana iş parçacığında ~293 ms'lik kare süreleriyle tutarlıdır ve SR-C1/SR-H1 ile aynı kök nedene işaret eder. Ancak bu log **hangi ekranda** alındığını kanıtlamaz — nedensellik iddiası kod okumasına dayanır, log'a değil.

### 1.6 Çökme kanıtı

`fatal.log:464` (21.09.2026 15:07:29):

```
java.lang.IllegalStateException: A migration from 5 to 8 was required
but not found. Please provide the necessary Migration path via
RoomDatabase.Builder.addMigration(...)
```

`AppModule.kt:21-68` bugün `MIGRATION_5_6`, `MIGRATION_6_7`, `MIGRATION_7_8` tanımlıyor ve `.addMigrations(...)` ile kaydediyor. Yani **hata o tarihte gerçekti, bugünkü kodda yol mevcut**. Bu bulgu "şu an kırık" değil, "migration disiplini yok" olarak sınıflandırıldı (SR-M5).

### 1.7 Çalıştırılamayanlar

| Ne | Neden | Etki |
|---|---|---|
| Cihaz/emülatör profili (Perfetto, JankStats) | Bu oturumda cihaz yok | Süreler masaüstü alt sınırı; cihaz doğrulaması roadmap'e bırakıldı |
| `bundleRelease` / `assembleRelease` | İmzalama yapılandırması yok | Release yolu **hiç doğrulanmadı** — bu bir bulgu, eksiklik değil |
| Instrumented (`androidTest`) testler | Cihaz yok | Enstrümanlı testlerin durumu bilinmiyor |
| Çevrimdışı `lintDebug` | Eksik lint jar'ları | CI çevrimdışı lint kırılır |

---

## 2. Proje envanteri

### 2.1 Yapı

| Katman | Paket | İçerik |
|---|---|---|
| Veri | `data/local` | `BookEntity`, `OcrCacheEntity`, `ReadingSessionEntity`, `BookDao`, `ReadingSessionDao`, `SpeedReaderDatabase` (v8) |
| Veri | `data/parser` | `PdfParser`, `EpubParser`, `PdfOcrService`, `PdfGeometryExtractor`, `CoverExtractor` |
| Veri | `data/repository` | `SettingsRepository` (DataStore) |
| Alan | `domain/rsvp` | `SpeedReadingEngine`, `ReadingTimeEstimator`, `SmartPauseCalculator`, `ORPCalculator` |
| Alan | `domain/reader` | `PaginationEngine`, `EyeGuideMotion`, `EyeGuidePath` |
| Alan | `domain/statistics` | `ReadingSessionTracker` |
| Alan | `domain/training` | `ExerciseEngine`, `ExerciseContentProvider` |
| Sunum | `presentation/rsvp` | `RsvpScreen` (757 satır), `RsvpViewModel` |
| Sunum | `presentation/reader` | `NormalReaderScreen`, `LineReaderScreen`, `PdfOriginalPageScreen`+VM, `EpubOriginalPageScreen`+VM, `PdfViewer` |
| Sunum | `presentation/library` | `LibraryScreen`, `LibraryViewModel` |
| Sunum | `presentation/training` | `BookPickerViewModel`, `ExerciseSetupViewModel` |
| DI | `di` | `AppModule`, `TrainingModule` |

### 2.2 Okuma modları (koddan doğrulandı)

| Mod | Ekran | Durum |
|---|---|---|
| RSVP (kelime flaş + ORP odak) | `RsvpScreen` | Var, gövde çalışıyor, performans kırık |
| Line Reader (satır vurgusu) | `LineReaderScreen` (`mode = "Line"`) | Var, performans kırık, hata durumu yok |
| Eye Guide (göz rehberi) | `LineReaderScreen` (`mode = "EyeGuide"`) | Var |
| Normal metin okuyucu | `NormalReaderScreen` | Var, sayfalama çalışıyor |
| PDF orijinal sayfa | `PdfOriginalPageScreen` | Var, önbellek/yaşam döngüsü sorunlu |
| EPUB orijinal sayfa | `EpubOriginalPageScreen` (WebView + JS) | Var, güvenlik incelemesi gerekli |

### 2.3 Bağımlılık ve araç zinciri matrisi (uyumluluk doğrulandı)

| Bileşen | Sürüm | Uyum | Kanıt |
|---|---|---|---|
| Kotlin | 1.9.24 | ✅ | `build.gradle.kts:4` |
| Compose compiler | 1.5.14 | ✅ Kotlin 1.9.24 ile doğru eşleşme | `app/build.gradle.kts:38` |
| KSP | 1.9.24-1.0.20 | ✅ Kotlin ile birebir eşleşiyor | `build.gradle.kts:5` |
| AGP | 8.3.0 | ✅ compileSdk 34 için | `build.gradle.kts:3` |
| Gradle wrapper | **9.3.0** | ❌ **AGP 8.3.0 Gradle 9.x'i desteklemez** | `gradle/wrapper/gradle-wrapper.properties` |
| compileSdk / targetSdk | 34 / 34 | ❌ Play yeni uygulama için 36 istiyor | `app/build.gradle.kts:10,15` |
| Room | 2.6.1 | ✅ KSP1 ile çalışıyor | `app/build.gradle.kts:64-66` |
| Hilt | 2.51.1 | ✅ KSP ile çalışıyor | `app/build.gradle.kts:58-60` |
| PDFBox-Android | 2.0.27.0 | ✅ minSdk 26 ile | `app/build.gradle.kts:70` |
| epublib-core | 3.1 | ⚠️ Maven Central'da değil, ham GitHub maven deposundan | `settings.gradle.kts`, `app/build.gradle.kts:72` |
| ML Kit text-recognition | 19.0.1 | ⚠️ 19.0.2 mevcut (26.10.2026) | `app/build.gradle.kts:93` |
| Compose BOM | 2024.02.00 | ⚠️ 2026.09.00 mevcut | `app/build.gradle.kts:51` |

**Gradle/AGP uyuşmazlığının somut kanıtı:** proje kökündeki `build_log.txt`:

```
Execution failed for task ':app:processDebugResources'
> Cannot mutate the dependencies of configuration ':app:compileDebugClasspath'
  after the configuration was resolved
```

Bu, Gradle 9'un AGP 8.3'ün varsaydığı yapılandırma modelini kırdığı tipik hatadır. Bugün `assembleDebug` geçiyor — bu **şans**, garanti değil. Farklı bir görev grafiği (release, lint, configuration cache) aynı duvara toslayabilir.

---

## 3. Bulgular

Her bulgu şu şablonu izler: **Kanıt → Etki → Doğrulama yöntemi → Düzeltme**.

---

### 3.1 CRITICAL

#### SR-C1 — Okuma süresi tahmini her kelimede yeniden hesaplanıyor (ana iş parçacığında O(N×S))

**Kanıt**

`presentation/rsvp/RsvpScreen.kt:196-200`:

```kotlin
val readingEstimate = remember(document, currentIndex, wpm, smartPauseLevel, longWordDelay, paragraphDelay) {
    document?.let {
        ReadingTimeEstimator().estimate(it, currentIndex, wpm, smartPauseLevel, longWordDelay, paragraphDelay)
    }
}
```

`remember` anahtarları arasında `currentIndex` var. `currentIndex` **her gösterilen kelimede** değişir. Yani bu blok kelime başına yeniden çalışır.

`domain/rsvp/ReadingTimeEstimator.kt:52-64`:

```kotlin
for (index in current until document.totalWords) {
    val word = document.getWordAt(index) ?: return null
    totalMs += baseDelay * pauseCalculator.getDelayMultiplier(
        word.text,
        document.getWordAt(index + 1)?.text,   // ikinci arama
        ...
    )
}
```

`domain/model/ParsedDocument.kt:25-37` — `getWordAt` bölüm listesinde **doğrusal arama**:

```kotlin
for (section in sections) { ... if (index in first..last) return section.words[index - first] }
```

`domain/rsvp/SmartPauseCalculator.kt:50-57` — her çağrıda iki `Regex(...)` derlemesi ve bir `setOf(...)` oluşturuluyor:

```kotlin
if (Regex("\\d+\\.$").containsMatchIn(token) && ...) return true
if (Regex("\\d+\\.\\d+\\.?$").containsMatchIn(token)) return true
...
return token.endsWith('.') && abbreviation in setOf("dr", "prof", "doç", ...)
```

**Etki**

Karmaşıklık: kelime başına `O(kalan kelime × bölüm sayısı)`. 300 bölümlü, 105.000 kelimelik bir kitapta ilk kelimede ~63 milyon bölüm karşılaştırması + ~210.000 regex derlemesi. Ölçüm: **34–37 ms/çağrı**.

300 WPM'de kelime süresi 200 ms. Yani kare bütçesinin **%17-18'i** sadece "kalan süre" yazısını güncellemek için harcanıyor (masaüstünde; cihazda daha fazla). 600 WPM'de kelime süresi 100 ms'ye iner ve bütçenin üçte biri bu işe gider. Sonuç: RSVP'de titreme, WPM yükseldikçe orantısız kötüleşme, pil tüketimi, düşük segment cihazlarda ANR riski.

Bu, "yavaş" bir kusur değil; **ürünün ana vaadini kıran** bir kusur. Uygulamanın tek işi hızlı kelime göstermek, ve her kelimeyi göstermek için geçmişi yeniden hesaplıyor.

**Doğrulama yöntemi**

1. Kod okuması: yukarıdaki dört dosya, satır numaralarıyla.
2. Bağımsız JVM ölçümü: 105.000 kelime / 300 bölüm → 34–37 ms (bkz. §1.4).
3. `logcat`'te `doFrame : time=293ms` kaydı aynı kök nedenle tutarlı (nedensellik kanıtlanmadı, yalnızca tutarlılık).

**Düzeltme (önerilen sıra)**

1. **Kümülatif süre ön ek dizisi**: belge yüklendiğinde bir kez, arka planda `cumulativeMs[i] = i. kelimeye kadar geçen süre` dizisi hesapla. Kalan süre = `cumulativeMs[total] - cumulativeMs[current]` → **O(1)**.
   - Tuzak: WPM değişince dizi geçersizleşir. Çözüm: diziyi "kelime ağırlığı" (pause çarpanı) olarak tut, WPM'i çarpımda uygula: `kalan = (cumWeight[total] - cumWeight[current]) × (60000/wpm)`. Böylece WPM değişimi O(1) kalır.
   - Tuzak: SmartPause ayarı değişince ağırlıklar değişir → O(N) yeniden kurulum, ama bu kullanıcı ayarı değişiminde bir kez olur, kelime başına değil.
2. **`getWordAt` O(1)**: `ParsedDocument` içinde `IntArray` ofset dizisi tut (`sectionStartWord[i]`), `getWordAt` ikili arama veya doğrudan indeksleme.
3. **Regex'leri `companion object`'e taşı** (`private val DECIMAL_TAIL = Regex("\\d+\\.$")`), `setOf(...)`'u da.
4. **Tahmini kelime başına değil, dakikada bir veya `progress` yüzdesi değişince güncelle.** "Kalan süre" 200 ms'de bir değişmek zorunda değil.

**Kabul kriteri:** 105.000 kelimelik belgede tahmin çağrısı **< 0,1 ms**; RSVP oynatma sırasında JankStats p95 kare süresi ≤ 16,6 ms.

---

#### SR-C2 — Line Reader her karede (60 fps) aynı tahmini yeniden hesaplıyor

**Kanıt**

`presentation/reader/LineReaderScreen.kt:111-127`:

```kotlin
var pageProgress by remember { mutableFloatStateOf(0f) }
...
val currentPageWords = currentPage?.paragraphs?.sumOf { it.split(Regex("[\\s\\u00A0]+")).count(String::isNotBlank) } ?: 0
val currentWordIndex = currentPage?.let { it.startGlobalIndex + (pageProgress * currentPageWords).toInt() }
val readingEstimate = remember(document, currentWordIndex, wpm, smartPauseLevel, longWordDelay, paragraphDelay) {
    ... ReadingTimeEstimator().estimate(doc, index, ...)
}
```

`LineReaderScreen.kt:195-208` — `pageProgress` her karede yazılıyor:

```kotlin
while (pageProgress < 1f && isPlaying) {
    androidx.compose.runtime.withFrameMillis {
        ...
        pageProgress = eyeGuideProgress(segmentStart, now - segmentStartedAt, duration, latestMotion)
        viewModel.sessionTracker.updateProgress(...)
    }
}
```

`pageProgress` her karede değişir → `currentWordIndex` her karede değişir → `readingEstimate` **her karede** yeniden hesaplanır. Bu, SR-C1'den **daha kötü**: kelime başına değil, kare başına.

Ek olarak aynı ekranda:

- `LineReaderScreen.kt:119`, `:136`, `:191` — her kompozisyonda `split(Regex(...))` tahsisi.
- `LineReaderScreen.kt:306-330` — her karede kelime başına `layoutResult.getBoundingBox(offset)` ile nokta listesi yeniden kuruluyor.

**Etki**

RSVP'den daha ağır. Kullanıcı Line Reader'da 60 fps hedeflerken her karede onlarca milisaniyelik hesaplama yapılıyor. Bu, "akıcı satır vurgusu" vaadinin tam tersi: vurgu titrer, kayar, batarya tüketir.

**Doğrulama yöntemi**

Kod okuması (yukarıdaki satırlar) + `logcat`'teki `doFrame : time=293ms` ile tutarlılık + SR-C1 ölçümünün aynı fonksiyona ait olması.

**Düzeltme**

1. `readingEstimate`'i `pageProgress`'ten **ayır**: anahtar olarak `(document, pageIndex)` kullan, ilerlemeyi yalnızca dakikada bir güncelle.
2. `currentPageWords` ve `split(Regex(...))` sonuçlarını `remember(page)` ile önbelleğe al; `Regex`'i `companion object`'e taşı.
3. `getBoundingBox` noktalarını sayfa yerleşimi değiştiğinde **bir kez** hesapla, `drawBehind` içinde `pageProgress`'i oku (Compose'un "ertelenmiş okuma" deseni — resmî doküman: *Defer reads as long as possible*).
4. Kare döngüsünü `withFrameMillis` yerine `Animatable`/`animateFloatAsState` ile kur; Compose animasyon altyapısı kare bütçesini kendi yönetir.

**Kabul kriteri:** Line Reader'da sürekli oynatmada kare başına ayırma < 2 ms; `pageProgress` değişimi `Recomposition` değil `Layout/Draw` fazında tüketilsin.

---

### 3.2 HIGH

#### SR-H1 — RSVP ekranında kelime başına düzinelerce `TextMeasurer.measure()` çağrısı

**Kanıt** — `presentation/rsvp/RsvpScreen.kt:259-321`:

```kotlin
val wordsForLine = remember(document, currentIndex, currentText, availableWidth, requestedFontSize, bionicLevel, chunkMode) {
    fun textWidth(text: String) = textMeasurer.measure(...)
    ...
}
val fontSizeSp = remember(wordsForLine, requestedFontSize, availableWidth, bionicLevel) {
    // 18 adımlı ikili arama, her adımda ~3 ölçüm
    val before = textMeasurer.measure(activeWord.substring(0, orp), style, ...)
    val focus  = textMeasurer.measure(activeWord.substring(orp, orp + 1), style, ...)
    val after  = textMeasurer.measure(activeWord.substring(orp + 1), style, ...)
}
```

Ayrıca `:366-385`'te ek ölçümler.

**Etki** — Metin ölçümü Compose'da pahalıdır (text shaping + font metrics). Kelime grubu sığdırma araması + 18 adımlı yazı tipi boyutu ikili araması × 3 ölçüm, kelime başına ~50-60 ölçüm demek. SR-C1 ile birleşince kelime bütçesi tamamen tükeniyor.

**Doğrulama** — Kod okuması; `remember` anahtarında `currentIndex` olduğu için kelime başına çalıştığı kesin. Cihazda süre ölçülmedi.

**Düzeltme**

- Yazı tipi boyutu aramasını **kelime başına** değil, `fontSize`/`chunkMode`/ekran genişliği değiştiğinde bir kez yap.
- Ölçüm sonuçlarını kelime+stil anahtarlı bir `LruCache`'e al.
- Uzun kelimeler için ikili arama yerine 2-3 sabit adımlı yaklaşım (ör. 6 ölçüm) yeterli.
- `bionicLevel` değişimi ölçümü geçersiz kılıyorsa, bunu ayrı bir `remember` katmanına al.

---

#### SR-H2 — Kütüphane ekranında kompozisyon sırasında disk G/Ç

**Kanıt** — `presentation/library/LibraryScreen.kt:402, 412, 429, 439, 458, 468`:

```kotlin
coverPath = viewModel.getCoverPath(book),
```

`presentation/library/LibraryViewModel.kt:73-86` içinde bu fonksiyon `File.exists()` / `File.length()` çağırıyor. Aynı desen `presentation/training/BookPickerViewModel.kt:46-56`'da da var.

**Etki** — Kütüphane listesi her kaydırmada / her yeniden kompozisyonda öğe başına disk erişimi yapar. Kapak dosyası çoksa (yüzlerce kitap) kaydırma titrer; yavaş depolamada belirgin takılma. Compose'un temel kuralı ihlali: kompozisyon yan etkisiz ve hızlı olmalı.

**Doğrulama** — Kod okuması; `getCoverPath` gövdesi `File` API'si çağırıyor, `remember` yok.

**Düzeltme**

- Kapak yolunu **veritabanında** sakla (`BookEntity.coverPath`), listeyi tek seferde yükle (bkz. roadmap P1-3, migration 8→9).
- Geçici çözüm: `viewModel.getCoverPath` sonucunu `Book` modeline yükleme anında hesapla ve `LibraryUiState` içinde taşı.
- Coil zaten bağımlılıkta (`coil-compose:2.6.0`); kapağı `AsyncImage` ile yükle, yolu kompozisyonda hesaplama.

---

#### SR-H3 — PDF ayrıştırma: `close()` garantisi yok, taranmış sayfa sezgiseli fazla gevşek, OCR hataları yutuluyor

**Kanıt (üç ayrı kusur, tek kök: hata yolu tasarlanmamış)**

1. **Kaynak sızıntısı.** `data/parser/PdfParser.kt:41` `PDDocument.load(inputStream)`, `:108` `document.close()`. `try/finally` yok. `parse()` bir `suspend` fonksiyon ve `onProgress` callback'leri içeriyor; kullanıcı ayrıştırma sırasında ekrandan çıkarsa `CancellationException` fırlar ve `close()` **hiç çalışmaz**. PDFBox-Android native bellek + dosya tanıtıcısı tutar. İkinci ayrıştırma yolu `:127-151` aynı desende.
2. **Taranmış sayfa kaçırma.** `:159-171`:

```kotlin
private fun isMeaningfulText(text: String): Boolean {
    if (text.isBlank()) return false
    ...
    if (!hasAlphanumeric) return false
    if (controlCharsCount > text.length * 0.3) return false
    return true
}
```

Taranmış bir sayfada damga/başlık/altbilgi olarak tek bir alfanümerik dize varsa (ör. "12", "BÖLÜM", yayıncı adı) bu fonksiyon `true` döner ve **OCR hiç çalışmaz**. Kullanıcı boş/döküntü metinle baş başa kalır. Gerçek dünyada taranmış PDF'lerin çoğunda sayfa numarası veya üstbilgi bulunur.
3. **Sessiz başarısızlık.** `:67-74`:

```kotlin
val ocrText = ocrService.extractTextFromPage(uri, pageNum)
if (ocrText.isNotBlank()) { pageText = ocrText; ... }
```

`extractTextFromPage` boş dize dönerse veya istisna atarsa (bkz. `PdfOcrService`) hiçbir şey olmaz: `pageText` eski (anlamsız) hâliyle kalır, kullanıcıya hata gösterilmez, `onProgress` "OCR İşleniyor..." der ama sonuç sessizce yoktur.

**Etki** — Uzun oturumlarda bellek/descriptor sızıntısı (OOM riski), taranmış PDF'lerde "boş kitap" deneyimi, teşhis edilemeyen hatalar. Uygulamanın hedef kitlesi (PDF okuyanlar) için doğrudan ürün kaybı.

**Doğrulama** — Kod okuması; `try/finally` yokluğu ve `isMeaningfulText` dönüş yolu satır satır doğrulandı. Cihazda sızıntı ölçülmedi.

**Düzeltme**

- `PDDocument` için `use { }` veya `try/finally { runCatching { document.close() } }`.
- `isMeaningfulText` eşiklerini ölçülebilir yap: sayfa alanına göre **karakter yoğunluğu** (ör. sayfa başına < 200 karakter veya kelime/sayfa oranı < eşik) + "metin kutularının sayfa alanına oranı". Bunu 10-20 gerçek taranmış PDF'lik bir korpusla kalibre et.
- `ParseOutcome` (sealed: `Success` / `Partial(reason)` / `Failure(cause)`) döndür; OCR başarısızlığını `Partial` olarak yüzeye çıkar ve kullanıcıya "bu sayfada OCR başarısız" bilgisini ver.
- `PdfOcrService.kt:54` — kullanılmayan `densityDpi` parametresi ve sabit 2.0 render ölçeği. Ölçeği sayfa boyutuna göre sınırla (ör. hedef uzun kenar ≤ 2048 px) — büyük format sayfalarda `OutOfMemoryError` riski.

---

#### SR-H4 — PDF orijinal sayfa: geçici dosya sızıntısı, yanlış boyutlanmış LRU, yarış koşulu

**Kanıt** — `presentation/reader/PdfOriginalPageViewModel.kt`

1. `:105` — `File.createTempFile("speedreader-pdf-", ".pdf", context.cacheDir)`; `:109` kopyalama; `:134` `tempFile.delete()` **yalnızca hata yolunda**. `onCleared()` (`:271-282`) geçici dosyayı **silmiyor**. Her açılış yeni bir kopya bırakır → `cacheDir` sınırsız büyür.
2. `:54` — `private val pageCache = LruCache<String, PageRenderResult>(5)`. Bu LRU **girdi sayısına** göre boyutlanmış, bayta göre değil. ARGB_8888'de 1080×1920 bir sayfa ≈ 8,3 MB; 5 girdi ≈ **41 MB** ve `PageRenderResult` geometri de tutuyor. `onCleared` `evictAll()` çağırıyor ama ekran açık kaldığı sürece bellek baskısı sürüyor.
3. `:235-248` — `getPageData` önbellekte yoksa `updatePrefetchTarget` çağırıp 5 saniyeye kadar **50 ms aralıklarla yokluyor**. `updatePrefetchTarget` (`:154-155`) bir `generation` sayacını artırıyor ve **uçuştaki işi iptal ediyor**; `:173` ve `:211` bu generation'ı kontrol ediyor. Yani beklenen iş, bekleyeni tatmin etmek için iptal edilebiliyor. En kötü durum: her sayfa için 5 s bekleme ve yine `null`.
4. `:251-257` — `getDocumentWordOffset` önbellekte olmayan sayfaları `continue` ile **atlıyor**, yani kelime ofseti eksik hesaplanıyor. Bu, ilerleme yüzdesini ve konum geri yüklemeyi bozar.

**Etki** — Depolama şişmesi (kullanıcı "uygulama 2 GB" görür), bellek baskısı, sayfa geçişlerinde 5 s'lik donma, yanlış ilerleme.

**Doğrulama** — Kod okuması. `onCleared` gövdesi tam okundu; `tempFile` referansı orada yok.

**Düzeltme**

- `tempFile`'ı alan olarak tut, `onCleared()` içinde `delete()`.
- LRU'yu `LruCache<String, PageRenderResult>` yerine `sizeOf` override eden bayt tabanlı bir LRU ile değiştir (ör. `maxSize = (Runtime.getRuntime().maxMemory() / 8)`).
- Yoklama döngüsünü kaldır: `getPageData` doğrudan `CompletableDeferred`/`Mutex` ile render işini **kendisi** başlatsın ve sonucu beklesin; prefetch ayrı bir öncelik kuyruğu olsun ve öncelikli isteği iptal etmesin.
- `getDocumentWordOffset`'i sayfa geometrisinden değil, ayrıştırılmış belgeden hesapla (tek doğruluk kaynağı).

---

#### SR-H5 — Ayrıştırılmış belge önbelleği yok: her ekran açılışında tam yeniden ayrıştırma

**Kanıt** — Beş ayrı ViewModel doğrudan parser çağırıyor:

```
presentation/reader/NormalReaderViewModel.kt:79, 84, 95, 99
presentation/rsvp/RsvpViewModel.kt:97, 101
presentation/training/ExerciseSetupViewModel.kt:56
presentation/reader/EpubOriginalPageViewModel.kt (EpubParser)
presentation/reader/PdfOriginalPageViewModel.kt (PdfGeometryExtractor)
```

Ara katman (repository/cache) yok. `ParsedDocument` yalnızca bellekte, ekran kapsamında yaşıyor.

**Etki** — Kullanıcı Kütüphane → RSVP → geri → Line Reader yaptığında aynı PDF/EPUB **iki kez tam ayrıştırılır**. 300 sayfalık bir PDF için bu onlarca saniye ve ciddi pil tüketimi. OCR açıksa daha kötü — gerçi OCR'ın Room önbelleği var (`OcrCacheEntity`), ama metin ayrıştırma önbelleği yok.

**Doğrulama** — Kod okuması; parser'ı saran tek bir cache/repository sınıfı yok.

**Düzeltme** — `DocumentRepository` ekle: `Flow<LoadState>` döndürsün, L1 bellek (bayt sınırlı LRU) + L2 disk (ikili serileştirme, `sha256(uri+size+mtime) + parserVersion` anahtarlı). Room'a `ParsedDocumentEntity` eklemek de mümkün ama büyük belgelerde şişer; dosya tabanlı L2 daha uygun.

---

### 3.3 MEDIUM

#### SR-M1 — NormalReaderScreen'de yinelenen ilerleme kaydı

**Kanıt** — `presentation/reader/NormalReaderScreen.kt:149-158` ve `:205-210`: aynı `LaunchedEffect(pagerState.currentPage, pages)` bloğu iki kez tanımlı. İkisi de `saveProgress` çağırıyor.

**Etki** — Sayfa değişiminde iki kez DB yazımı, iki kez yan etki; ileride biri güncellenip diğeri unutulursa tutarsız durum.

**Düzeltme** — Tek bloğa indir, `remember(pagerState, pages)` ile koru.

---

#### SR-M2 — Line Reader hata durumunu hiç göstermiyor → sonsuz spinner

**Kanıt** — `presentation/reader/LineReaderViewModel` diye bir sınıf yok; ekran `NormalReaderViewModel` kullanıyor (`LineReaderScreen.kt:56`). ViewModel hatayı **stack trace olarak** yayınlıyor (`NormalReaderViewModel.kt:123-127`: `_errorMessage.value = e.stackTraceToString()`). `NormalReaderScreen.kt:448-450` bunu gösteriyor. Ama `LineReaderScreen.kt:269-270`:

```kotlin
if (isLoading || pages.isEmpty()) {
    CircularProgressIndicator(...)
}
```

`errorMessage` bu ekranda **hiç okunmuyor**. Ayrıştırma başarısız olursa `isLoading=false`, `pages` boş kalır → kullanıcı **sonsuz spinner** görür ve geri dönmekten başka çıkış yok.

**Ek sorun:** kullanıcıya ham `stackTraceToString()` göstermek hem kötü deneyim hem bilgi sızıntısı (dosya yolları, sınıf adları).

**Düzeltme** — `errorMessage`'ı Line Reader'da da tüket; kullanıcıya eyleme dönük mesaj ("PDF açılamadı — dosya bozuk veya şifreli") + "Geri" düğmesi. Teknik detayı yalnızca log'a yaz.

---

#### SR-M3 — Manifest'te var olmayan izin + gereksiz izin

**Kanıt** — `app/src/main/AndroidManifest.xml:5-6`:

```xml
<uses-permission android:name="android.permission.READ_MEDIA_DOCUMENTS" />
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
```

`READ_MEDIA_DOCUMENTS` diye bir Android izni **yoktur** (belgeler SAF/`ACTION_OPEN_DOCUMENT` ile okunur). `READ_MEDIA_IMAGES` ise uygulama belge okuyucu olduğu için gereksiz — ve Play incelemesinde "gereksiz hassas izin" olarak işaretlenir. Lint bunu `SelectedPhotoAccess` olarak uyardı (`AndroidManifest.xml:6`).

**Düzeltme** — İkisini de kaldır. `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`) korunabilir ama SAF kullanılıyorsa o da tartışmalı.

---

#### SR-M4 — release yolu hiç doğrulanmamış (imzalama yok, R8 kapalı)

**Kanıt** — `app/build.gradle.kts:21-26`:

```kotlin
release {
    isMinifyEnabled = false
    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
}
```

`signingConfigs` bloğu yok. `versionCode = 1`.

**Etki** — Play'e yükleme yapılamaz (imzasız). R8 kapalı olduğu için release'te ne PDFBox'un reflection'ı ne ML Kit'in model yüklemesi test edilmiş. R8 açıldığında büyük olasılıkla keep kuralları gerekecek — bunu **şimdi** keşfetmek, yayın haftasında keşfetmekten iyidir. Minify'sız APK ayrıca gereksiz büyük.

**Düzeltme** — İmzalama yapılandırması + `isMinifyEnabled = true` + `isShrinkResources = true`, keep kuralları PDFBox/ML Kit/Coil için. Release derlemesini CI'ya ekle.

---

#### SR-M5 — `exportSchema = false` + migration disiplini yok

**Kanıt** — `data/local/SpeedReaderDatabase.kt:6`:

```kotlin
@Database(entities = [...], version = 8, exportSchema = false)
```

`exportSchema = false` şema geçmişi üretmiyor. `MigrationTest.kt` var ama şema dosyaları olmadan kapsamı sınırlı. 21.09.2026'da gerçek bir çökme yaşandı (`fatal.log:464`, v5→v8 yolu bulunamadı).

**Etki** — Gelecekteki her migration gözden kaçabilir; kullanıcı verisi kaybı ya da açılışta çökme. Store'da "açılmıyor" yorumlarına dönüşür.

**Düzeltme** — `exportSchema = true` + `room.schemaLocation` KSP argümanı + şemaları VCS'e ekle + `MigrationTestHelper` ile her migration için test.

---

#### SR-M6 — `gradle.properties` içinde makineye özel mutlak yol

**Kanıt** — `gradle.properties`:

```
org.gradle.java.home=C:/Users/Administrator/.jdks/jbr-17.0.14
```

**Etki** — Bu depo başka bir makinede veya CI'da **derlenmez**. `jvmToolchain(17)` zaten var (`app/build.gradle.kts:98`), yani bu satır gereksiz.

**Düzeltme** — Satırı sil. Toolchain + `foojay-resolver` (`settings.gradle.kts`) JDK'yı kendisi çözer.

---

#### SR-M7 — Test paketi büyük belge davranışını yapısal olarak kapsamıyor

**Kanıt** — 8 test sınıfının yalnızca ikisi `ParsedDocument` kuruyor (`ReadingTimeEstimatorTest.kt:13-18`, `ReadingProgressTest.kt:19-24`), ve her ikisi de **tek bölümlü** belge üretiyor (`sections = listOf(ParsedSection(0, ...))`). En büyük örnek 1.000 kelime ama yine 1 bölüm (`ReadingTimeEstimatorTest.kt:22`); `estimate(...)` hiçbir testte kelime/kare başına tekrar çağrılmıyor. Yani O(N×S) çarpanı (S=1) ve O(N²) tekrar-çağrı deseni testlerde yapısal olarak görünmüyor. `EstimateBench` 105.000 kelimede **tek** çağrıyı 34-37 ms ölçüyor; gerçek ekranlarda bu çağrı S bölüm ve N kelime boyunca tekrarlanıyor.

**Etki** — SR-C1/SR-C2 geriye dönüşleri testlerle yakalanamaz. "Testler geçiyor" yanlış güven veriyor.

**Düzeltme** — Zamanlama tabanlı değil, **çağrı sayısı tabanlı** test: `CountingParsedDocument` sarmalayıcı ile `getWordAt` çağrı sayısını say. `estimate(...)` çağrısı 100'den fazla `getWordAt` yaparsa test patlasın (bkz. roadmap P0-4).
Ayrıca `FakeClock`/`TestDispatcher` ile deterministik süre testleri.

---

### 3.4 LOW

| ID | Bulgu | Kanıt | Düzeltme |
|---|---|---|---|
| SR-L1 | Uygulama simgesi tanımlı değil | Lint `MissingApplicationIcon`, `AndroidManifest.xml:8` | Adaptive icon + Play asset |
| SR-L2 | `allowBackup="true"`, yedekleme kuralları yok | `AndroidManifest.xml:10` | `dataExtractionRules` / `fullBackupContent` ile okuyucu verisini sınırla |
| SR-L3 | Çevrimdışı lint çalışmıyor | §1.3 | CI'da lint bağımlılıklarını önceden indir / çevrimiçi lint adımı |
| SR-L4 | Depo hijyeni: log, sqlite, python betikleri kökte | `crash.log`, `fatal.log`, `v5_db.sqlite`, `init_*.py`, `pull_db.py`, `TestJsoup.java` | `.gitignore` + temizlik |

### 3.5 INFORMATIONAL (yanlış alarm / bağlam)

| ID | Konu | Değerlendirme |
|---|---|---|
| SR-I1 | Lint `TrustAllX509TrustManager` uyarıları | **Uygulama kodunda değil.** Uyarılar `bcpkix-jdk15to18-1.72.jar` içinden geliyor (PDFBox-Android'in geçişli bağımlılığı). Uygulama ağ iletişimi yapmıyor. Aksiyon gerekmez; ama BouncyCastle sürümünü izleyin. |
| SR-I2 | `SetJavaScriptEnabled` (2×) | `EpubOriginalPageScreen.kt:213,238`. Yerel içerik + `allowFileAccess=false` olduğu için risk sınırlı, ama EPUB içeriği güvenilmez kaynaktır. `javascriptEnabled` gerekmiyorsa kapatın; gerekiyorsa `WebViewClient` ile dış navigasyonu engelleyin. |
| SR-I3 | `StaticFieldLeak` (3×) | `LibraryViewModel.kt:33` vb. — lint, Hilt `@ApplicationContext` enjeksiyonunu tanımıyor. Gerçek sızıntı değil (Application context). Yine de doğrulayın: `context` alanı gerçekten application context mi? |
| SR-I4 | `ModifierParameter` (4×) | `BookCardComponents.kt:124,199,301`, `ModernSearchBar.kt:22` — API tutarlılığı, performans değil. |
| SR-I5 | `AutoboxingStateCreation` (6× bilgi) | `LineReaderScreen.kt:101,114`, `NormalReaderScreen.kt:264,281`, `RsvpScreen.kt:657,677` — `mutableIntStateOf`/`mutableFloatStateOf` kullanın; küçük kazanç. |

---

## 4. Gerçek hatalar vs. iyileştirme fırsatları

Kullanıcı isteği doğrultusunda ayrım net yapıldı. **"Bug"** = kod, yazılı görünen davranışı üretmiyor veya kaynak/veri bütünlüğünü bozuyor. **"Fırsat"** = kod doğru çalışıyor ama daha iyi olabilir.

### 4.1 Gerçek hatalar (kanıtlı)

| ID | Neden hata |
|---|---|
| SR-C1 | "Kalan süre" özelliği, hesaplama maliyeti yüzünden okumayı fiilen bozuyor — özellik amacının tersini yapıyor |
| SR-C2 | Aynı, kare başına |
| SR-H3 | `close()` garantisi yok → sızıntı; `isMeaningfulText` yanlış sonuç → OCR atlanıyor |
| SR-H4 | Geçici dosya silinmiyor → disk şişmesi; `getDocumentWordOffset` eksik sayım → yanlış ilerleme |
| SR-M2 | Ayrıştırma hatasında sonsuz spinner — kullanıcı çıkmazda |
| SR-M6 | Depo başka makinede derlenmez |
| SR-M1 | Aynı yan etki iki kez |

### 4.2 İyileştirme fırsatları (bug değil)

| ID | Neden fırsat |
|---|---|
| SR-H1 | Doğru sonuç üretiyor, sadece pahalı |
| SR-H2 | Doğru yol döndürüyor, sadece yanlış yerde hesaplanıyor |
| SR-H5 | Doğru çalışıyor, önbellek yok |
| SR-M3, M4, M5, M7 | Yapılandırma/kapsam borcu |
| SR-L*, SR-I* | Temizlik ve tutarlılık |

**Bu ayrım önemli:** SR-C1'i "optimizasyon" olarak ele almak yanlış olur. Özellik, maliyeti nedeniyle işlevsiz hale gelmişse bu bir hatadır.

---

## 5. Güvenlik ve Play uyumluluğu

### 5.1 Yayını bugün engelleyenler

| Engel | Kanıt | Durum |
|---|---|---|
| `targetSdk = 34` | `app/build.gradle.kts:15` | **Engel.** 31.08.2026'dan itibaren yeni uygulamalar API 36 hedeflemeli (Play politika sayfası, bkz. Ürün Araştırması §7) |
| İmzalama yapılandırması yok | `build.gradle.kts:21-26` | **Engel.** Release imzalanamaz |
| Uygulama simgesi yok | Lint `MissingApplicationIcon` | **Engel.** Play asset doğrulaması |
| Gizlilik politikası | Manifest/meta yok | **Engel.** Veri toplamasa bile beyan gerekir |
| `READ_MEDIA_IMAGES` gereksiz | `AndroidManifest.xml:6` | İnceleme riski |

### 5.2 Yayın öncesi düzeltilmeli (engel değil, risk)

- `isMinifyEnabled = false` → R8 hiç test edilmedi.
- WebView'de `setJavaScriptEnabled(true)` (2 yer).
- `allowBackup="true"`, kural yok — kullanıcının kütüphanesi/ilerlemesi yedeğe gidiyor (istenen de olabilir, ama bilinçli karar olmalı).
- Ham stack trace kullanıcıya gösteriliyor (`NormalReaderViewModel.kt:125`).
- ProGuard mapping yüklemesi yok → Play Console'da okunamaz çökme raporları.

### 5.3 Gizli anahtar / sır taraması

Kaynakta API anahtarı, token, parola veya imza anahtarı **bulunmadı**. Uygulama ağ isteği yapmıyor; tüm işlemler cihazda. Bu rapora hiçbir sır dahil edilmedi.

---

## 6. Performans: hedef ve ölçüm planı

Bugünkü durumda ölçülebilir tek sayı §1.4'teki 34–37 ms'dir. Aşağıdaki hedefler **öneridir**, ölçülmüş değil:

| Metrik | Ölçüm aracı | Bugün | Hedef |
|---|---|---|---|
| RSVP kare süresi p95 | JankStats (uygulama içi) | bilinmiyor (logcat 293 ms gösteriyor) | ≤ 16,6 ms |
| RSVP kare süresi p99 | Perfetto trace (10 s @ 600 WPM) | bilinmiyor | ≤ 32 ms |
| Soğuk açılış | Macrobenchmark `StartupTimingMetric` | bilinmiyor | ≤ 1,5 s (Pixel 6 sınıfı) |
| 50 MB PDF içe aktarma | Macrobenchmark `TraceSectionMetric` | bilinmiyor | ≤ 8 s |
| Belge açma (önbellek isabeti) | Özel trace | bilinmiyor | ≤ 300 ms |
| `estimateRemainingWords` | Birim testi (çağrı sayımı) | 34–37 ms | < 0,1 ms |

**Not:** Hiçbir hedef "ölçüldü" olarak raporlanmadı. Bunlar kabul kriterleridir.

---

## 7. Sonuç

- **Mimari sağlam, uygulama katmanı borçlu.** Hilt, Room, katman ayrımı ve modüler ekran yapısı doğru kurulmuş. Sorunların çoğu "yanlış yerde hesaplama" ve "hata yolu yok" kategorisinde.
- **İki kritik hata tek bir kök nedene bağlı:** okuma süresi tahmini, her kelime/kare için sıfırdan hesaplanıyor. Tek bir ön ek dizisi + indeks düzeltmesi iki CRITICAL'i birden kapatır.
- **Üç HIGH tek bir eksik katmana bağlı:** parser'ı saran repository/önbellek katmanı yok. Bu katman SR-H3, SR-H4, SR-H5 ve SR-M2'nin çoğunu çözer.
- **Yayın engelleri mekanik:** targetSdk, imzalama, simge. Bir-iki günlük iş; ama yapılmazsa uygulama mağazaya hiç çıkmaz.

Detaylı iş sırası ve puanlama: `SPEEDREADER_DEVELOPMENT_ROADMAP.md`.
