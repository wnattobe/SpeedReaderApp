# SpeedReader — Yönetici Özeti

**Tarih:** 10 Kasım 2026
**Proje:** `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp` (Kotlin / Jetpack Compose, 89 dosya, ~13.450 satır)
**Rapor ailesi:** `SPEEDREADER_PROJECT_AUDIT.md` · `SPEEDREADER_PRODUCT_RESEARCH.md` · `SPEEDREADER_KIMI_K3_REVIEW.md` · `SPEEDREADER_DEVELOPMENT_ROADMAP.md`
**Not:** Bu fazda **hiçbir kaynak kod değiştirilmedi**. Tüm çalışma salt-okunur denetim, araştırma ve danışmadır.

---

## Tek paragrafta durum

Uygulama **çalışıyor ama ürün olarak çalışmıyor**. Derleme geçiyor, 36 test geçiyor, lint sıfır hata veriyor — ama RSVP ve Line Reader ekranları, kelime/kare başına tüm belgeyi yeniden tarayan bir "kalan süre" hesabı yüzünden fiilen kullanılamaz durumda (ölçtüm: 105.000 kelimede tek çağrı 34-37 ms). PDF yolu kaynak sızdırıyor ve taranmış sayfaları sessizce atlıyor. Ve uygulama bugün Google Play'e **yeni uygulama olarak gönderilemez**, çünkü `targetSdk = 34` ve 31 Ağustos 2026'dan itibaren yeni uygulamalar için API 36 zorunlu. Mimari ise çürük değil — Hilt, Room, katman ayrımı doğru kurulmuş. **Yeniden yazma değil, 5-6 haftalık hedefli onarım** doğru strateji.

---

## 1. Mevcut teknik durum nedir?

| Alan | Durum |
|---|---|
| Derleme | ✅ `assembleDebug` başarılı |
| Release | ❌ **Hiç çalıştırılmadı** (imzalama yok, R8 kapalı) |
| Testler | ⚠️ 36/36 geçiyor, ancak belge kuran iki sınıf da tek bölümlü belge kullanıyor — en pahalı iki hata testlerde yapısal olarak görünmez |
| Lint | ✅ 0 hata, 34 uyarı |
| Araç zinciri | ❌ Gradle 9.3.0 + AGP 8.3.0 = desteklenmeyen kombinasyon |
| Mağaza uyumu | ❌ `targetSdk 34`, ikon yok, gizlilik politikası yok |
| Mimari | ✅ Hilt + Room + katman ayrımı sağlam |
| Veri katmanı | ❌ Parser'ı saran repository/önbellek yok; her ekran açılışında tam yeniden ayrıştırma |

**En önemli tek cümle:** Teknik temel sağlam, ama **iki kritik performans hatası ve bir eksik veri katmanı** ürünü kilitliyor.

---

## 2. Gerçek kod problemleri neler?

İki CRITICAL, beş HIGH. Hepsi dosya:satır ile kanıtlandı.

| # | Önem | Sorun | Kanıt |
|---|---|---|---|
| 1 | **CRITICAL** | RSVP'de kalan süre **her kelimede** yeniden hesaplanıyor; hesap tüm belgeyi tarıyor ve her kelimede regex derliyor | `RsvpScreen.kt:196-200` + `ReadingTimeEstimator.kt:52-64` + `ParsedDocument.kt:25-37` + `SmartPauseCalculator.kt:52-57` |
| 2 | **CRITICAL** | Line Reader aynı hesabı **her karede** (60 fps) yapıyor + her karede geometri yeniden kuruyor | `LineReaderScreen.kt:121-127`, `:195-208`, `:306-330` |
| 3 | HIGH | PDF `close()` `finally` içinde değil → iptal edilen ayrıştırma native bellek sızdırıyor | `PdfParser.kt:41,108` ve `:127,151` |
| 4 | HIGH | Taranmış sayfa sezgiseli herhangi bir alfanümerik metni "anlamlı" sayıyor → OCR atlanıyor, kullanıcı boş kitap görüyor | `PdfParser.kt:159-171`, `:59` |
| 5 | HIGH | PDF geçici dosyası hiç silinmiyor; LRU girdi sayısına göre boyutlu (~41 MB); `getPageData` 5 s yokluyor ve beklediği işi iptal edebiliyor | `PdfOriginalPageViewModel.kt:54,105,134,235-248,271-282` |
| 6 | HIGH | Kütüphane kompozisyon sırasında disk G/Ç yapıyor (`File.exists()`) | `LibraryScreen.kt:402,412,429,439,458,468` |
| 7 | HIGH | RSVP'de kelime başına ~50-60 `TextMeasurer.measure()` | `RsvpScreen.kt:259-321` |
| 8 | MEDIUM | Line Reader hata durumunu hiç göstermiyor → sonsuz spinner | `LineReaderScreen.kt:269-270` + `NormalReaderViewModel.kt:125` |
| 9 | MEDIUM | Parser önbelleği yok: 5 ViewModel aynı dosyayı ayrı ayrı ayrıştırıyor | `NormalReaderViewModel.kt:79,84,95,99`, `RsvpViewModel.kt:97,101`, vb. |
| 10 | MEDIUM | `gradle.properties` içinde makineye özel mutlak JDK yolu → depo başka makinede derlenmez | `gradle.properties` |

**Gerçek hata vs. iyileştirme ayrımı:** 1, 2, 3, 4, 5, 8, 10 gerçek hatalar. 6, 7, 9 doğru çalışan ama yanlış yerde/eksik yapılan işler. Bu ayrım, "bunu optimizasyon saymayın" demek için önemli.

---

## 3. Hangi performans ve mimari düzeltmeler gerekli?

### Performans — tek kök neden, tek çözüm

Kalan süre hesabı **belge yüklenirken bir kez** yapılmalı, kelime/kare başına değil:

```
cumulativeWeight[i] = i. kelimeye kadarki duraklama ağırlıklarının toplamı
kalanMs = (totalWeight - cumulativeWeight[current]) × 60_000 / wpm
```

Bu:
- Hesabı **O(N×S) → O(1)** yapar (105.000 kelimede 35 ms → < 0,1 ms)
- **WPM değişimini bedava** kılar (çarpmada uygulanır)
- İki CRITICAL'i **birden** kapatır

Yanına iki küçük düzeltme: `getWordAt` için düz ofset dizisi (O(1)), `Regex`/`setOf`'un `companion object`'e taşınması.

Line Reader'da ek olarak: kare döngüsünü `Animatable`'a taşı, geometriyi sayfa başına bir kez hesapla, çizimi `drawBehind { }` içinde yap (Compose'un resmî "faz erteleme" deseni).

### Mimari — eksik olan tek katman

Bugün **parser → ViewModel** doğrudan bağlı. Araya `DocumentRepository` girmeli:

- `Flow<LoadState>` döndürür
- L1: bayt sınırlı bellek LRU
- L2: disk, `sha256(uri+size+mtime) + parserVersion` anahtarlı
- `parserVersion` sayesinde parser değişince önbellek otomatik geçersiz

Bu tek katman; yeniden ayrıştırma, PDF VM sızıntısı, kapak G/Ç'si ve hata yayılımının **dördünü birden** çözer.

### Hata yolu

`sealed ParseOutcome` (`Success` / `Partial(warnings)` / `Failure(reason)`). Bugün hatalar ya yutuluyor ya ham stack trace olarak kullanıcıya gösteriliyor. İkisi de kabul edilemez.

---

## 4. Rakip boşlukları neler?

Pazar üç kümeye ayrılıyor:

| Küme | Temsilci | Ne satıyor | Boşluk |
|---|---|---|---|
| Bilgi yönetimi | **Readwise Reader** (9,99 $/ay yıllık) | "Okuduğunu hatırla ve işle" — vurgulama, RSS, PDF/EPUB, TTS, AI, MCP | Bulut + abonelik. **Çevrimdışı yerel dosya okuyan yok** |
| Yerel kütüphane | Moon+ Reader, ReadEra, Librera | EPUB/PDF okuma, tema, sayfalama | **Hız/odak modu yok**; Türkçe'ye özel hiçbir şey yok |
| RSVP / hız | **Spritz** (site 2019'da donmuş görünüyor; uygulama durumu doğrulanmadı) | "Kelime kelime, daha hızlı" | Kategori **kanıt sorunu** yaşıyor (bkz. §5) |

**Üç gerçek boşluk:**

1. **Çevrimdışı + yerel dosya + hız modu** kesişimi. Readwise bulut, Moon+ hız modu sunmuyor.
2. **Türkçe.** Hiçbir büyük oyuncu Türkçe ek yapısına göre ORP/heceleme kalibre etmiyor. Bu, ölçülebilir ve savunulabilir bir fark.
3. **Modlar arası konum koruma.** Sayfa → satır → RSVP geçişinde yerini kaybetmemek. Teknik olarak zor, kullanıcı için çok değerli, kimse yapmıyor.

**Araştırmanın sınırı (dürüstçe):** `websearch` aracı HTTP 402 döndürdüğü için Play Store yorumları ve Reddit tartışmaları incelenmedi. Bu raporda kullanıcı şikâyetlerine dair **hiçbir iddia yok**.

---

## 5. En yüksek değerli UX özellikleri hangileri?

Önce bir uyarı: **RSVP'nin bilimsel temeli zayıf.** Rayner ve ark. (2016, *Psychological Science in the Public Interest* 17(1):4-34) hızlı okumanın "sihirli bir yolu" olmadığını, anlamanın ~400-500 WPM üzerinde keskin düştüğünü ve RSVP'nin bunu **çözmediğini** gösteriyor. RSVP, geri dönüşü (regression) ortadan kaldırdığı için anlama pahasına hız kazandırıyor.

Bunun ürün sonucu: **"3 kat hızlı oku" satmayın.** RSVP'yi *ikincil* bir mod yapın ve şu özelliklerle destekleyin:

| # | Özellik | Neden en yüksek değer | Emek |
|---|---|---|---|
| 1 | **Tek dokunuşla geri sarma** | RSVP'nin zayıflığını doğrudan telafi eder. Listedeki en iyi değer/emek oranı | 1 gün |
| 2 | **Modlar arası konum koruma** | "Sayfa 42'deydim, Line Reader'da da 42'deyim" — güven verir | 3 gün |
| 3 | **Bölüm bazlı süre tahmini** | "Bu bölüm 6 dk" — toplam süreden kullanışlı; O(1) hesaplanır | 1 gün |
| 4 | **İstatistiklere ana menüden erişim** | Veri zaten var, sadece giriş noktası yok | 0,5 gün |
| 5 | **Hata durumlarında eyleme dönük mesaj** | Sonsuz spinner yerine "dosya bozuk, başka dosya seç" | P0-3 içinde |
| 6 | **Türkçe ORP + grapheme cluster indeksleme** | Farklılaşma noktası | 3 gün |
| 7 | **Okuma sırasında tempo eğrisi görselleştirmesi** | `SmartPauseCalculator` zaten duraklatıyor ama kullanıcı görmüyor | 2 gün |

**Yapılmaması gerekenler:** bulut senkronizasyonu, kitapçı, sosyal özellikler, TTS'i ana özellik yapmak, Bionic font'u ana mesaj yapmak, Moon+/ReadEra ile tema yarışı.

---

## 6. AI nerede gerçekten yardımcı olur?

ML Kit GenAI sürüm notlarından (26.10.2026) doğrulanan kısıt: **`genai-prompt`, `genai-text-to-speech`, `genai-embedding` gibi artefaktlar Kotlin 2.3+ istiyor.** Proje Kotlin 1.9.24'te. Yani bugünkü araç zinciriyle **hiçbiri kullanılamaz**. Ayrıca hepsi Gemini Nano / AICore gerektiriyor ve API 26-27 cihazlarda çalışmıyor.

### Gerçek değer (2 kullanım)

1. **Bölüm özeti ile triyaj.** Uzun kitabı açmadan "hangi bölümü hızlı geçeyim, hangisini normal okuyayım" kararı. Bu, RSVP'nin anlama sorununa **ürün düzeyinde** cevap verir — hız değil, dikkat dağıtımı satar. `genai-summarization:1.0.0-beta1`.
2. **Cihaz üzerinde TTS.** "Gözlerim yorgun" senaryosu. Ama **önce Android'in yerleşik `TextToSpeech` API'si** denenmeli: API 26'da çalışır, ücretsiz, ek bağımlılık yok. `genai-text-to-speech:1.0.0-alpha1` yalnızca ses kalitesi ölçülebilir şekilde daha iyiyse ve hedef cihazların çoğunluğunda çalışıyorsa devreye alınmalı.

### Gimmick (3 kullanım)

1. **"PDF'inle sohbet"** — retrieval kalitesi olmadan kullanıcı 3 soru sorar, 2'sine yanlış cevap alır, siler.
2. **Otomatik yeniden yazma/sadeleştirme** — çıkarılmış token'ları bozar; okuma konumu ve vurgulama anlamsızlaşır.
3. **AI üretimi kapak/özet** — değer üretmez, mağaza metnini şişirir.

**Sıralama:** AI **P3**'e aittir. Ve Kotlin 2.3'e geçiş **AI için** yapılmamalı; araç zinciri kendi gerekçesiyle yükseltilmeli, AI sonra gelmeli. Tersi, "teknoloji için ürün" hatasıdır.

---

## 7. Hangi kütüphane ve teknolojiler mantıklı?

| Karar | Seçim | Gerekçe |
|---|---|---|
| **PDF motoru** | **PDFBox-Android 2.0.27.0'da kal**, arkasına `PdfEngine` soyutlaması koy | Olgun, kelime + koordinat çıkarımı veriyor (Line Reader için şart). androidx.pdf 1.0.0-beta01 henüz beta ve compileSdk 37 / AGP 9.2+ istiyor. **Spike et, benimseme.** |
| **EPUB motoru** | **epublib 3.1 → 4.0'a yükselt + artefaktı kendi deponuza aynala** | Mevcut yol çalışıyor. Artefakt Maven Central'da değil, ham GitHub deposundan çözülüyor — tek nokta arıza. |
| **EPUB (orta vade)** | **Readium 3.0.0** değerlendir | Resmî uyumluluk tablosu: 3.0.0 = compileSdk 34 / Kotlin 1.9.24 / Gradle 8.6.0 — projeyle **birebir** uyumlu. Ama kendi görüntüleyicisini dayatıyor; Kotlin 2.x sonrası. |
| **OCR** | ML Kit `play-services-mlkit-text-recognition` **19.0.2** | 19.0.1'den bir yama ileri, API değişikliği yok. Varsayılan kapalı kalmalı, tetikleme sezgiseli düzeltilmeli. |
| **AI** | ML Kit GenAI — **sadece P3'te** | Kotlin 2.3+ ve Gemini Nano gerekiyor. Bugünkü araç zinciriyle imkânsız. |
| **Araç zinciri** | Gradle 9.3.0 → **8.7** → Kotlin **2.0.21** + Compose compiler plugin → AGP **8.9+** + compileSdk **36** → version catalog → R8 | Kırık kombinasyonu önce düzelt, sonra tek tek yükselt. Mağaza API 36 istiyor, bu opsiyonel değil. |

**"Kütüphane değiştirmek otomatik çözüm değil" notu:** Hiçbir motor değişikliği, mevcut iki CRITICAL hatayı düzeltmez. Onlar algoritma hatası, kütüphane hatası değil. Motor kararları **sonra** gelir.

---

## 8. Kimi K3 bağımsız olarak ne buldu?

**Danışma gerçekten yapıldı.** Model `kimi-k3`, Arena oturumu `arena-consult-ae13d522f59c`, **6 tur**, her turda `Mock: False` doğrulandı. İlk iki girişim `HTTP 504` ile zaman aşımına uğradı; istemler bölünerek tamamlandı (bkz. `SPEEDREADER_KIMI_K3_REVIEW.md`).

### Kimi'nin doğru bulduğu ve benim gözden kaçırdığım şeyler

1. **PDF okuma sırası = en büyük mimari risk.** Ürünün tüm token akışı `PDFTextStripper`'ın sıralamasına bağlı, ve bu garanti edilmiyor (çok kolonlu makaleler, üstbilgi/altbilgi, tireleme). → Roadmap'e korpus testi olarak eklendi.
2. **`parserVersion` ile önbellek anahtarlama.** Parser değişince eski önbellek sessizce yanlış sonuç vermesin.
3. **Readium 3.0.0'ın mevcut araç zinciriyle birebir uyumlu olduğu.** Bunu ben fark etmemiştim.
4. **Çağrı sayısı tabanlı test.** Zamanlama yerine dokunulan eleman sayısını saymak — deterministik, kırılgan değil.
5. **RSVP ikincil mod olmalı** — Rayner atfıyla, benim vardığım sonucun aynısı.

### Kimi'nin yanıldığı yerler (depoyu göremediği için)

| Kimi'nin iddiası | Gerçek |
|---|---|
| "Manuel DI kullanılıyor, `AppContainer` ekle" | **Hilt zaten kurulu** (`build.gradle.kts:4,58-60`) |
| "`android:exported` eksik, çökme olur" | **Mevcut** (`AndroidManifest.xml:16`) |
| "`READ_EXTERNAL_STORAGE` maxSdk koruması eksik" | **Mevcut** (`AndroidManifest.xml:4`) |
| "`MIGRATION_5_8` ekle" | `5_6/6_7/7_8` **zaten var** (`AppModule.kt:21-68`) |
| "`targetSdk 35`" | Doğrusu **36** (Play, 31.08.2026) |
| "ML Kit TTS API'si yok" | `genai-text-to-speech:1.0.0-alpha1` **var** (alpha) |

**Ders:** Danışman, depo hakkında **%36 oranında yanlış** olgusal iddia üretti. Hiçbir önerisi kodla doğrulanmadan rapora alınmadı. MCP danışmanlığı **fikir kaynağıdır, kanıt değildir**.

---

## 9. İlk 10 geliştirme görevi

Sıralı. Her biri tek başına yayınlanabilir bir iyileşme bırakır.

| # | Görev | Süre | Neden ilk |
|---|---|---|---|
| **1** | **Kalan süre tahminini O(1)'e indir** — kümülatif ağırlık ön ek dizisi + düz ofset `getWordAt` + regex'leri `companion`'a taşı | 3 gün | İki CRITICAL'i birden kapatır. Ürünün çalışması buna bağlı |
| **2** | **Çağrı sayımı testleri** — `CountingParsedDocument` ile "en fazla 5 elemana dokun" | 1 gün | 1'in geri alınmasını engeller. Aynı sprint'te olmalı |
| **3** | **Line Reader kare döngüsü** — tahmin anahtarını ayır, `Animatable`, `drawBehind` | 2 gün | İkinci CRITICAL |
| **4** | **Parser hata sınırı** — `sealed ParseOutcome`, `PDDocument` için `use {}`, sonsuz spinner'ı kaldır, ham stack trace'i gizle | 2 gün | Kaynak sızıntısı + kullanıcı çıkmazı |
| **5** | **Room `exportSchema = true` + migration testleri** | 2 gün | Geçmişte gerçek çökme yaşandı (`fatal.log:464`); veri kaybını önler |
| **6** | **`DocumentRepository` + L1/L2 önbellek** | 4 gün | Her ekran açılışında yeniden ayrıştırmayı bitirir |
| **7** | **RSVP `TextMeasurer` önbelleği** | 2 gün | Kelime başına ~50-60 ölçümü ~3'e indirir |
| **8** | **Araç zinciri, adım adım** — Gradle 8.7 → Kotlin 2.0.21 + Compose plugin → AGP 8.9+ / compileSdk 36 | 4 gün | Mağaza engelinin önkoşulu; tek tek commit |
| **9** | **Mağaza paketi** — `targetSdk 36`, imzalama (keystore depo dışı), adaptive icon, gereksiz izinleri kaldır, gizlilik politikası | 2 gün | Bunlar olmadan uygulama mağazaya çıkamaz |
| **10** | **PDF orijinal sayfa yaşam döngüsü** — geçici dosyayı `onCleared`'da sil, bayt tabanlı LRU, yoklama döngüsünü kaldır | 2 gün | Disk şişmesi + bellek baskısı |

**Toplam:** ~24 kişi-gün ≈ 5 hafta (tampon dahil).

**1 ve 2 birlikte yapılmalı.** Düzeltmeyi testsiz bırakmak, aynı hatanın 3 ay sonra geri gelmesi demek.

---

## Kapanış: üç cümle

1. **Sorun mimari değil, hesaplamanın yanlış yerde olması.** İki kritik hata tek bir ön ek dizisiyle çözülüyor.
2. **Sorun teknoloji değil, eksik bir katman.** Parser'ı saran bir repository; dört ayrı belirtiyi birden iyileştiriyor.
3. **Sorun ürün vizyonu değil, kanıta uymayan bir vaat.** "3 kat hızlı oku" yerine "hangi metne ne kadar dikkat vereceğini seç" — bu, hem bilimle hem rekabetle uyumlu.

---

## Ek: doğrulama özeti

Bu raporda geçen her sayı ve her dosya:satır iddiası, bu oturumda çalıştırılan komutlarla veya kaynak okumasıyla doğrulandı.

| Doğrulanan | Yöntem |
|---|---|
| Derleme geçiyor | `gradlew :app:assembleDebug --offline` |
| 36 test geçiyor | `gradlew :app:testDebugUnitTest --offline` + XML sonuçları |
| Lint 0 hata / 34 uyarı | `app/build/reports/lint-results-debug.txt` |
| 105.000 kelimede 34-37 ms | Bağımsız JVM koşumu (`EstimateBench`) |
| v5→v8 migration çökmesi | `fatal.log:464` |
| targetSdk 36 zorunluluğu | Play politika sayfası, 10.11.2026 |
| Readium 3.0.0 uyumluluğu | readium.org uyumluluk tablosu |
| ML Kit GenAI Kotlin 2.3+ şartı | ML Kit sürüm notları, 26.10.2026 |
| Kimi K3 danışması gerçek | 6 tur, `Mock: False`, Arena oturum kimliği |

**Doğrulanamayanlar:** cihaz üzeri performans (cihaz yok), release derlemesi (imzalama yok), Play Store yorumları (websearch 402), androidx.pdf kelime koordinatı desteği (spike gerekli), AGP↔compileSdk 36 tam eşleşmesi.
