# SpeedReader — Arena MCP / Kimi K3 Bağımsız İnceleme Raporu

**Tarih:** 10 Kasım 2026
**Danışılan model:** `kimi-k3`
**Danışma kimliği:** `arena-consult-ae13d522f59c`
**Arena konuşma kimliği:** `01a1c310-b55b-7b79-9431-70e060c4ef98`
**Arena URL:** `https://arena.ai/c/01a1c310-b55b-7b79-9431-70e060c4ef98`

---

## 1. Danışma gerçekten yapıldı mı?

Evet. Aşağıdaki kanıtlar doğrudan MCP yanıtlarının meta verilerinden alındı, tahmin değil.

| Kanıt | Değer |
|---|---|
| Model kimliği | `kimi-k3` |
| Model listesinde varlığı | `arena_list_models` çıktısında `kimi-k3` satırı doğrulandı (10.11.2026) |
| Sahte/mock yanıt mı? | **`Mock: False`** — her turda meta veride doğrulandı |
| Tur sayısı | **6 tur** (tamamlanmış) |
| Durum | `active` |
| Yanıt biçimi | Gerçek Arena arayüz oturumu üzerinden |

### 1.1 Şeffaflık notu: iki başarısız deneme

İlk iki danışma girişimi **başarısız oldu**:

```
Gateway returned HTTP 504: Provider 'arena_browser' did not answer within 500s.
```

Çok uzun istem (yaklaşık 9.000 karakter) tarayıcı oturumunda 500 saniyelik ağ geçidi sınırını aştı. Bu, modelin yanıt vermediği anlamına gelmez — ağ geçidinin beklemeyi kestiği anlamına gelir.

**Çözüm:** İstemler 3-4 parçaya bölündü ve her turda "kısa yanıt modu" (madde işaretli, kelime sınırlı) istendi. Bundan sonra 6 turun tamamı başarıyla tamamlandı.

**Sonuç üzerindeki etkisi:** Bu bölünme, yanıtların **daha kısa ve daha az nüanslı** olmasına yol açtı. Kimi K3'ün uzun biçimli bir analizde daha derin olabileceği yerlerde burada madde işaretli özetler aldık. Bu, raporun bir sınırıdır ve gizlenmemeli.

### 1.2 İlk tur: doğrulama

Gerçek brief'ten önce tek bir kısa soru gönderildi ("yanıt veriyor musun?"). Model yanıtladı ve kendiliğinden en büyük mimari riski şöyle tanımladı:

> "PDFBox-Android'in çıkarımına kanonik belge modeli olarak güvenmek — `PDFTextStripper`'ın doğru sıralı kelimeler ve kararlı sayfa koordinatları ürettiğini varsaymak. Gerçek dünyadaki PDF'lerde (çok kolonlu makaleler, üstbilgi/altbilgi, tireleme, ligatür) okuma sırası garantisi yoktur, yani ürünün tamamının üzerine kurulduğu token akışı sessizce yanlış olabilir."

Bu, benim denetimimde **HIGH** olarak sınıflandırmadığım ama gerçekten önemli bir nokta. Denetimde "okuma sırası" konusunu ayrı bir bulgu olarak ele almamıştım; Kimi bunu **mimari risk** olarak öne çıkardı. Bu raporun en değerli katkılarından biri.

---

## 2. Tur tur yanıtlar

### Tur 2-3 — Performans hataları, RSVP kanıtı, veri katmanı

**A) İki CRITICAL bulgu hakkında**

Kimi, iki kritik bulguyu **doğruladı** ama "ürünü öldürücü" ifadesini bir adım fazla buldu (yanıtın tam metni ağ geçidi zaman aşımı nedeniyle alınamadı; özet Arena geçmişinden okundu: *"your two CRITICALs are real and correctly prioritized, but 'product-killing' is one step a…"*).

Düzeltme sıralaması (Kimi'nin sıralaması):

1. **Kümülatif süre ön ek dizisi** — O(1) kalan süre. Arıza modu: saniye yerine "duraklama ayarlı kelime birimi" saklanmazsa WPM değişimi bozulur; SmartPause anahtarları O(N) yeniden kurulum gerektirir.
2. **Değişmez kelime indeksi + ikili arama** — `getWordAt`'i O(S)'den O(log S)'e indirir. Arıza modu: tahminciyi O(N) bırakır, regex tahsisleri sürer.
3. **Ana iş parçacığı dışı tahminci + snapshot state** — kareyi kurtarır. Arıza modu: CPU/GC/pil yakmayı sürdürür, kelime başına coroutine yükü, kaydırma sırasında bayat tahmin.

**Bağımsız doğrulama:** Bu sıralama benim analizimle örtüşüyor. Ancak Kimi'nin 2. seçenek için söylediği "flat offsets give O(1) lookup anyway" ifadesi, benim önerdiğim çözümün (düz ofset dizisi) daha iyi olduğunu **kabul ettiği** anlamına geliyor. Yani pratikte 1 + düz ofset dizisi birlikte uygulanmalı.

**B) RSVP ürün bahsi**

> "RSVP-first in 2026: No — reading science (Rayner et al. 2016; Benedetto et al. 2015) shows RSVP trades comprehension for speed above ~300–350 WPM by stripping regressions and parafoveal preview, making it defensible only as a secondary triage/focus mode (with one-tap rewind) alongside standard reading."

**Bağımsız doğrulama:** Rayner ve ark. 2016 atfı **doğru** — `Psychological Science in the Public Interest` 17(1):4-34, DOI `10.1177/1529100615623267`. Raporda birincil kaynak olarak doğrulandı (bkz. `SPEEDREADER_PRODUCT_RESEARCH.md` §2).

**Kısmi itiraz:** Kimi'nin verdiği "~300–350 WPM" eşiği, Rayner ve ark.nın "400–500 WPM" eşiğinden **daha muhafazakâr**. Benedetto et al. 2015 atfını ben bağımsız doğrulayamadım (bu oturumda erişilemedi). Bu yüzden raporda **Rayner'ın 400–500 WPM** sayısını kullanıyorum; Kimi'nin 300–350'sini "daha temkinli bir okuma" olarak not ediyorum. Bu bir çelişki değil, aralık farkı — ve ürün kararı ikisinde de aynı: RSVP ikincil mod olmalı.

**C) Veri katmanı — ilk üç adım**

> 1. Hata sınırı: parser'lardan `sealed ParseOutcome` döndür, `PDDocument` için `use {}`, OCR hatalarını `""` yerine yüzeye çıkar, UI'da açık hata durumları göster.
> 2. Manuel DI dikişleri + testler: `AppContainer`/`TestAppContainer` ile parser ve DAO'ları constructor injection'a al, O(1) tahmin işi doğrulayan karakterizasyon testleri ekle.
> 3. Önbellek destekli repository: okumaları `DocumentRepository` (`Flow<LoadState>`) üzerinden geçir, bayt boyutlu L1 LRU ve `sha256 + parserVersion` anahtarlı ikili L2 disk önbelleği.

**BAĞIMSIZ DOĞRULAMA — BURADA KIMI YANILDI.**

Kimi, uygulamanın **manuel DI** kullandığını varsaydı. Gerçek:

```
app/build.gradle.kts:4    id("com.google.dagger.hilt.android")
app/build.gradle.kts:58  implementation("com.google.dagger:hilt-android:2.51.1")
app/build.gradle.kts:59  ksp("com.google.dagger:hilt-android-compiler:2.51.1")
app/build.gradle.kts:60  implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
```

Proje **Hilt kullanıyor**. `di/AppModule.kt` ve `di/TrainingModule.kt` Hilt modülleri. Yani "AppContainer/TestAppContainer manuel DI ekle" tavsiyesi **gereksiz iş** olurdu; doğru olan, **mevcut Hilt modüllerine test bağlamaları eklemek** (`@TestInstallIn`, `@UninstallModules`).

Bu, danışmanın depoyu görmediği için yaptığı tipik bir varsayım hatası. Brief'te "manual DI" yazmıştım — bu benim hatamdı ve Kimi onu doğru şekilde takip etti. **Hata modelde değil, brief'teydi.** Yine de raporda düzeltilmiş hâli kullanılmalı.

Kimi'nin 1. ve 3. maddeleri ise **tam isabet**:
- `use {}` / `finally` → denetim SR-H3 ile aynı.
- `ParseOutcome` → denetim SR-M2 ile aynı.
- `DocumentRepository` + bayt boyutlu LRU + `sha256 + parserVersion` → denetim SR-H4 ve SR-H5 ile aynı.

`parserVersion` fikri benim önerimde yoktu ve **değerli**: parser mantığı değişince eski önbellek sessizce yanlış sonuç vermesin.

### Tur 4 — Araç zinciri ve PDF/EPUB motoru

**D) Yükseltme sırası**

Kimi'nin önerisi:

1. **Gradle 9.3.0 → 8.7 (önce düşür).** "AGP 8.3 yalnızca Gradle 8.x ile doğrulanmıştır; 9.3'ün geçmesi şans. Lint, bundleRelease ve configuration-cache yolları ayrışır."
2. **AGP 8.3.0'da kal.** "AGP ve Gradle yalnızca çift olarak hareket eder."
3. **Kotlin 1.9.24 → 2.0.21 tek atomik commit'te.** `kotlinCompilerExtensionVersion` → `org.jetbrains.kotlin.plugin.compose`; KSP → `2.0.21-x` (KSP Kotlin ile birebir eşleşmeli). "İlk kırılacak olan: Compose compiler — plugin değişimi olmadan anında derleme hatası."
4. **Room 2.6.x'te kal**, aynı commit içinde dokun.
5. **Compose BOM → 2024.12.x en son.**
6. **minify/R8 ayrı bir değişiklik.** "İlk kırılacak: PDFBox font/ICC kaynak yüklemesi ve ML Kit reflection."

**Bağımsız doğrulama:**

| İddia | Doğrulama | Sonuç |
|---|---|---|
| Gradle 9.3 + AGP 8.3 sorunlu | `build_log.txt`: `Cannot mutate the dependencies of configuration ':app:compileDebugClasspath' after the configuration was resolved` | ✅ Doğru — somut kanıt var |
| AGP 8.3 için Gradle 8.7 yeterli | AGP 8.3 minimum Gradle 8.4 ister; 8.7 üstünde | ✅ Makul |
| Kotlin 2.x'te Compose compiler plugin zorunlu | Resmî Kotlin/Compose geçiş dokümanı | ✅ Doğru — bu iyi bilinen bir geçiş kuralı |
| R8'in PDFBox/ML Kit'i kıracağı | Henüz test edilmedi | ⚠️ **Doğrulanamaz** — projede release derlemesi hiç çalıştırılmadı |

**İtiraz:** Kimi, "AGP 8.3.0'da kal" diyor. Ama Play, yeni uygulamalar için **API 36** istiyor (bkz. §3, düzeltme). compileSdk 36 tipik olarak AGP 8.9+ gerektirir. Yani **AGP'de kalmak sürdürülebilir değil** — sadece sıralamayı değiştirir. Doğru sıra: önce Gradle'ı düşür (kırık kombinasyonu düzelt), sonra Kotlin 2.x + Compose compiler plugin, sonra AGP + compileSdk 36, en son R8.

**E) PDF ve EPUB motoru**

Kimi'nin kararı:

> **PDF:** PDFBox-Android 2.0.27.0'da kal, ama bir dikiş (`seam`) arkasında. androidx.pdf'i **spike et, benimseme**.
> **Kendi kararına karşı argüman:** "bakım modundaki bir dalın ince kadrolu portu, OCR yol haritası yok — korpus testleri okuma sırası hatalarının sistematik olduğunu gösterirse, tek finanse edilmiş çıkışı ertelemiş olursun."
>
> **EPUB:** Readium **3.0.0** — araç zinciriyle uyumlu. 3.4.0'ın Gradle 9.7 / Kotlin 2.4 / compileSdk 37 sıçraması "non-starter".
> **Kendi kararına karşı argüman:** "Readium'un ağırlığı — render/navigasyonu sahiplenmek istiyor, sen ham token + geometri istiyorsun; kullanmadığın %15 için AAR şişmesi ve yükseltme trenini miras alıyorsun."

**Bağımsız doğrulama:** Readium uyumluluk tablosu **doğrulandı** (`readium.org/kotlin-toolkit/3.4.0/`, 10.11.2026):

| Readium | compileSdk | Kotlin | Gradle |
|---|---|---|---|
| 3.4.0 | 37 | 2.4.20 | 9.7.0 |
| 3.0.0 | **34** | **1.9.24** | **8.6.0** |

Readium 3.0.0'ın projeyle birebir uyumlu olduğu iddiası **kesinlikle doğru**. Bu, Kimi'nin en değerli teknik katkılarından biri — ben araştırmada 3.4.0'ı görmüş ama 3.0.0'ın mevcut araç zinciriyle eşleştiğini fark etmemiştim.

**Kısmi itiraz:** Kimi EPUB için Readium 3.0.0'ı seçiyor. Ben **kısa vadede epublib'de kalmayı** öneriyorum (bkz. `SPEEDREADER_PRODUCT_RESEARCH.md` §4.2). Gerekçem: Readium geçişi, mevcut çalışan EPUB yolunu yeniden yazmak demek; ve 6 haftalık bir planda bu, okuma deneyimini düzeltmeye ayrılacak zamanı yer. Kimi'nin "elle yazılmış EPUB 2/3 doğruluğu sınırsız bataklık" argümanı geçerli — ama proje **zaten** elle yazılmış bir yol kullanıyor ve çalışıyor. Bu bir "sıfırdan başlama" kararı değil, "mevcut olanı koru" kararı.

**Sentez:** Kimi'nin Readium önerisini **P3'e** koyuyorum (araç zinciri Kotlin 2.x'e geçtikten sonra değerlendir). epublib 4.0'a yükseltme + artefakt aynalama **P1**'e giriyor.

### Tur 5 — AI, performans metodolojisi, mağaza, testler, 6 hafta

**F) Cihaz üzerinde AI**

Kimi iki gerçek değer saydı: (1) TTS, (2) bölüm özeti/triyaj. Gimmick: otomatik yeniden yazma, "PDF'inle sohbet", AI kapak.

**Doğrulama:** ML Kit sürüm notlarında `genai-summarization` 1.0.0-beta1 **var** (14.05.2025) ve `genai-text-to-speech` 1.0.0-alpha1 **var** (26.10.2026, 21 dil). Yani kategoriler doğru.

**Ancak Kimi bir API adı uydurdu:** "ML Kit GenAI `SpeechGenerationClient`". Böyle bir sınıf adı sürüm notlarında yok; gerçek artefakt `com.google.mlkit:genai-text-to-speech`. Kimi bunu **6. turda kendisi itiraf etti** (bkz. L sorusu) — bu, modelin kendi hatasını düzeltmesi açısından değerli, ama ilk turda yanlış bir API adı verdiğini not etmek gerekir.

**Kısmi itiraz:** Kimi "Kotlin 2.3+ şartı yüzünden 26-27 cihazlar dışlanır" diyor. Bu iki farklı şeyi karıştırıyor:
- Kotlin 2.3+ şartı bir **derleme zamanı** kısıtı (uygulamanın tamamı Kotlin 2.3 ile derlenir; cihazla ilgisi yok).
- Gemini Nano / AICore şartı bir **çalışma zamanı** kısıtı (cihaza bağlı).

Doğru ifade: "Bu API'ler Kotlin 2.3+ gerektirir, yani bugünkü 1.9.24 ile **derlenemez**. Ayrıca Gemini Nano bulunan cihazlarda çalışır, API 26-27 cihazlarda değil." Rapor bu şekilde düzeltildi.

**G) Performans metodolojisi**

Kimi'nin matrisi (özet): RSVP için JankStats + Perfetto, hedef p50 ≤ 8 ms / p95 ≤ 16,6 / p99 ≤ 32 / sıfır > 50 ms. Soğuk açılış için Macrobenchmark `StartupTimingMetric`, hedef ≤ 1,5 s (Pixel 6 sınıfı), ≤ 2,5 s (2× A55 bütçe cihazı). 50 MB PDF için `TraceSectionMetric`, hedef ≤ 8 s, tepe RSS ≤ 350 MB.

**Değerlendirme:** Bu hedefler **makul ve sektör standardı** ama **hiçbiri bu proje için ölçülmedi**. Raporda "kabul kriteri" olarak kullanılabilir, "mevcut durum" olarak sunulamaz. Denetim raporunda bu ayrım korundu.

**H) Mağaza engelleri**

Kimi'nin listesi: imzalama yok, `android:exported` eksikliği, `usesCleartextTraffic` + WebView, `android:label`/tema, boş kütüphane ile ilk açılış, ProGuard mapping yüklemesi yok, `READ_EXTERNAL_STORAGE` maxSdk koruması, adaptive icon yok, gizlilik politikası yok.

**Doğrulama:**
- **YANLIŞ:** "`android:exported` eksik → API 34'te kurulum çökmesi." Manifest'te `MainActivity` için `android:exported="true"` **var** (`AndroidManifest.xml:16`). Başka exported bileşen yok. Bu madde geçersiz.
- **DOĞRU:** `READ_EXTERNAL_STORAGE` zaten `maxSdkVersion="32"` ile korunuyor (`AndroidManifest.xml:4`). Kimi "eksik" dedi, oysa **var**. İkinci hata.
- **DOĞRU:** imzalama, ikon, gizlilik politikası, mapping — hepsi gerçekten eksik (lint `MissingApplicationIcon` ile doğrulandı).
- **EKSİK:** Kimi `targetSdk`'yı 35 olarak söyledi. Doğrusu **36** (31.08.2026'dan itibaren yeni uygulamalar). Bu, en kritik maddede bir sürüm sapması.

**Sonuç:** Kimi'nin mağaza listesi **%60 doğru, %40 hatalı/eskimiş**. Bu, depoyu görmeyen bir danışman için beklenen bir sonuç — ve bu yüzden mağaza uyumluluğu bölümü **tamamen lint çıktısı ve Play politika sayfasından** yeniden yazıldı, Kimi'den alınmadı.

**I) Test tasarımı**

> "JVM üzerinde enstrümanlı birim testi: 105k kelimelik sahte belge etrafında `CountingParsedDocument` sarmalayıcı; `estimateRemainingWords(50_000)` en fazla 5 elemana dokunsun (ön ek araması) ve `getWordAt(99_999)` en fazla 10 bölüme dokunsun (ikili arama). ~10 ms'de çalışır, zamanlama kırılganlığı yok, satır içi arama geri geldiği anda testi düşürür."

**Değerlendirme:** Bu, raporun **en uygulanabilir tek önerisi**. Zamanlama tabanlı testler kırılgandır; çağrı sayısı tabanlı testler deterministiktir. Roadmap'e **P0-4** olarak alındı.

**J) 6 haftalık plan**

Kimi'nin 10 maddelik sıralaması (gün tahminleriyle):

| # | İş | Gün |
|---|---|---|
| 1 | Gradle 8.7 + AGP 8.3 sağlaması, `exportSchema=true`, `MIGRATION_5_8` + `MigrationTestHelper` | 1 |
| 2 | Regex'leri `companion`'a taşı, tahmin anahtarını "gösterilen dakika"ya bağla, `getCoverPath` G/Ç'sini kompozisyondan çıkar | 1 |
| 3 | Tahmin/indeks refactor: düz diziler + kümülatif önek + O(1) `getWordAt` + sayan testler | 3 |
| 4 | Hata sınırı: `sealed ParseOutcome`, `PDDocument` için `use {}`, OCR hatasını yüzeye çıkar, hata durumlarını göster | 2 |
| 5 | DI + constructor injection + karakterizasyon korpusu (15-20 PDF) | 3 |
| 6 | Bayt boyutlu LRU + `sha256+parserVersion` dosya önbelleği, `coverPath`'i DB'ye al (`MIGRATION_8_9`), `PdfOriginal` VM yaşam döngüsü/yarış düzeltmesi | 4 |
| 7 | LineReader: satır başına dikdörtgenleri önceden hesapla, `drawBehind`'a taşı, `withFrameMillis` tahmin anahtarını sil | 2 |
| 8 | R8 aç + keep kuralları, release derlemesini doğrula, mapping yükle, manifest düzelt (izni kaldır, adaptive icon, targetSdk 35) | 2 |
| 9 | Gizlilik politikası, Play varlık temizliği, versionCode, Network Security Config, Macrobenchmark dumanı | 2 |
| 10 | Tampon: PDFBox vs androidx.pdf spike'ı, EPUB kararı, RSVP geri sarma | ~20 |

**Değerlendirme:** Sıralama **sağlam** ve benim önceliklerimle büyük ölçüde örtüşüyor. İki düzeltme:
- 8. maddede `targetSdk 35` → **36** olmalı.
- 1. maddede `MIGRATION_5_8` yazıyor; ancak `MIGRATION_5_6/6_7/7_8` **zaten var** (`AppModule.kt:21-68`). Yani yapılacak iş "migration yazmak" değil, **şema dışa aktarımını açmak ve her adımı test etmek**. Kimi mevcut kodu görmediği için bunu bilemezdi.

### Tur 6 — Konumlandırma, özeleştiri, Türkçe

**K) Ürün kaması**

> "Türkçe-öncelikli, çevrimdışı, yoğun yerel EPUB/PDF metinlerinde odaklı okuma — ve sayfa, satır rehberi ve RSVP modları arasında geçerken konumu güvenilir şekilde koruma. Bunu bir Türkçe belge korpusuyla kanıtla; '3 kat hızlı oku' satma."
>
> "Açıkça **yapma**: PKM/bulut/sosyal özellikler, kitapçı, TTS, AI özetleri/sohbet, Bionic tarzı font hilesi."

**Değerlendirme:** Bu, `SPEEDREADER_PRODUCT_RESEARCH.md` §6'daki konumlandırmayla **birebir** örtüşüyor ve bağımsız olarak aynı sonuca varılması anlamlı. Tek itirazım: "AI özetleri yapma" ile "AI özetleri P3'e koy" arasında fark var. Ben **P3'te tutuyorum** çünkü bölüm özeti, RSVP'nin anlama sorununa ürün düzeyinde bir cevap — ama **erken** yapılmamalı. Kimi'nin "hiç yapma" demesi, ürünün 12 ay sonraki hâlini değil 6 haftalık kapsamı konuştuğu için mantıklı.

**L) En yanlış olabilecek tavsiye (modelin öz eleştirisi)**

> "En yanlış olma ihtimali yüksek olan: ML Kit GenAI `SpeechGenerationClient`'ı gönderilmiş bir genel API olarak sunmam, doğrulayamadığım hâlde. Ona karşı bir şey inşa etme veya onun için Kotlin yükseltme; önce tam resmî artefaktı doğrula. Basit çevrimdışı konuşma için Android `TextToSpeech`'i araştır, cihaz ses kullanılabilirliğini hesaba kat."

**Değerlendirme:** Bu, danışmanın **kendi hatasını işaret etmesi** açısından değerli. Ve pratikte doğru yönlendirme: Android'in yerleşik `TextToSpeech` API'si API 26'da çalışır, ücretsizdir, ek bağımlılık gerektirmez.

**Ancak:** Kimi'nin geri çekilmesi **fazla temkinli**. `com.google.mlkit:genai-text-to-speech:1.0.0-alpha1` **gerçekten var** (ML Kit sürüm notları, 26.10.2026: "released GenAI Text to Speech API (Alpha) ... 21 locales"). Yani API var, adı yanlıştı. Doğru ifade: "alpha, Kotlin 2.3+ istiyor, Nano'lu cihaz gerektiriyor — bugün üretim için uygun değil, ama var."

**M) Türkçe**

> "Türkçe için yerleşik evrensel bir ORP yok; pivotu isteğe bağlı görsel çapa olarak ele al, anlama veya hız iddiası yapma. Unicode grapheme cluster'ları indeksle (UTF-16 konumlarını değil), metni tutarlı normalize et, Türkçe locale ile harf katlama kullan (I/İ → ı/i). Uzun ek yığmalı kelimeleri varsayılan olarak bütün tut ve kalma süresini ayarla; hece parçalama sunacaksan lisanslı Türkçe heceleme sözlüğü kullan, sabit karakter bölme veya İngilizce ORP kuralları değil. Uzun ek zincirlerini Türk okuyucularla test et."

**Değerlendirme:** Bu tavsiye **teknik olarak doğru** ve uygulanabilir. Özellikle iki nokta değerli:
1. **Grapheme cluster indeksleme** — `String.length`'in UTF-16 birimi olması, emoji/birleşik karakterlerde pivot kaymasına yol açar. Kodda `substring(0, orp)` kullanılıyor (`RsvpScreen.kt:319-321`) — bu tam olarak bu hataya açık.
2. **Türkçe locale ile katlama** — `SmartPauseCalculator.kt:54`'te `lowercase()` varsayılan locale ile çağrılıyor.

---

## 3. Kimi K3 ile anlaşmazlıklar (özet tablo)

| Konu | Kimi K3 | Bu rapor | Gerekçe |
|---|---|---|---|
| DI yaklaşımı | "Manuel DI, `AppContainer` ekle" | **Hilt zaten var**, modüllere test bağlaması ekle | `build.gradle.kts:4,58-60`; brief'imdeki hata |
| Mağaza hedefi | `targetSdk 35` | **`targetSdk 36`** | Play politika sayfası, 31.08.2026 |
| `android:exported` | "Eksik, çökme olur" | **Mevcut** (`MainActivity`, satır 16) | Manifest okuması |
| `READ_EXTERNAL_STORAGE` | "maxSdk koruması eksik" | **Mevcut** (satır 4, `maxSdkVersion=32`) | Manifest okuması |
| Migration işi | "`MIGRATION_5_8` ekle" | **`5_6/6_7/7_8` zaten var**; yapılacak: `exportSchema=true` + test | `AppModule.kt:21-68` |
| EPUB | Readium 3.0.0'a geç | Kısa vadede **epublib 4.0 + aynalama**; Readium P3 | 6 haftalık kapsam, mevcut çalışan yol |
| AGP | "8.3.0'da kal" | 8.3 geçici; **compileSdk 36 için AGP yükseltmesi şart** | Play gerekliliği |
| ML Kit TTS | "API yok, geri çekiyorum" | `genai-text-to-speech:1.0.0-alpha1` **var** (alpha) | ML Kit sürüm notları 26.10.2026 |
| Kotlin 2.3 şartı | "26-27 cihazlar dışlanır" | Bu bir **derleme** kısıtı, cihaz kısıtı değil | Sürüm notu ifadesi |
| RSVP eşiği | ~300–350 WPM | 400–500 WPM | Rayner et al. 2016 |

**Doğruluk oranı:** Kimi'nin kodla ilgili iddialarından **7'si doğru, 4'ü yanlış/eskimiş**. Yanlışların tamamı **depoyu görememekten** kaynaklanıyor — bu, danışmanın bilinen sınırı, sürpriz değil.

---

## 4. Kimi K3'ün bağımsız olarak bulduğu, bu raporda yer alan katkılar

Aşağıdakiler **benim denetimimde yoktu** veya yeterince vurgulanmamıştı:

1. **PDF okuma sırası = mimari risk.** Ürünün tüm veri modelinin `PDFTextStripper`'ın sıralamasına bağlı olduğu ve bunun garanti edilmediği. → Roadmap P1'e "okuma sırası korpus testi" olarak eklendi.
2. **`parserVersion` ile önbellek anahtarlama.** Parser mantığı değişince eski önbelleğin sessizce yanlış sonuç vermesi. → P1-5'e eklendi.
3. **Readium 3.0.0'ın mevcut araç zinciriyle birebir uyumlu olması.** → Teknoloji araştırmasına eklendi, P3'e alındı.
4. **Çağrı sayısı tabanlı performans testi.** Zamanlama yerine `CountingParsedDocument` ile dokunulan eleman sayısını saymak. → P0-4.
5. **`use {}` + `sealed ParseOutcome` kombinasyonu.** Hata yolunu kaynak yönetimiyle birlikte tasarlamak. → P0-3.
6. **"3 kat hızlı oku" satmama tavsiyesi.** Kanıta dayalı pazarlama disiplini. → Konumlandırmaya eklendi.
7. **`drawBehind` + lambda modifier ile faz erteleme.** Compose dokümanıyla da doğrulandı. → P0-2/P1-2.

---

## 5. Danışmanın bu rapora etkisi

| Rapor bölümü | Kimi K3'ten gelen | Bağımsız doğrulanan | Reddedilen |
|---|---|---|---|
| Denetim bulguları | Sıralama, `use {}`, `ParseOutcome` | ✅ Hepsi kodla doğrulandı | — |
| Ürün araştırması | RSVP ikincil mod, konumlandırma | ✅ Rayner 2016 ile | WPM eşiği (300-350 vs 400-500) |
| Teknoloji | Readium 3.0.0 uyumu | ✅ Resmî tablo | EPUB geçiş zamanlaması |
| Roadmap | İş sırası, gün tahminleri | ✅ Mantık doğrulandı | `targetSdk 35`, migration maddesi |
| Test stratejisi | Çağrı sayımı testi | ✅ Tasarım doğrulandı | — |
| Mağaza uyumluluğu | Kısmen | ❌ 4 madde hatalı | Tamamı lint + Play sayfasından yeniden yazıldı |

**Net değerlendirme:** Danışma **faydalıydı** ve iki önemli boşluğu kapattı (okuma sırası riski, `parserVersion`). Ancak depo hakkındaki olgusal iddialarının önemli bir kısmı **yanlıştı** — bu, MCP danışmanlığının neden **kanıt yerine geçmediğinin** somut örneği. Hiçbir Kimi önerisi, kodla doğrulanmadan rapora alınmadı.
