# SpeedReader — Ürün ve Teknoloji Araştırması

**Tarih:** 10 Kasım 2026
**Kapsam:** Pazar/rakip analizi, okuma bilimi kanıtları, Türkçe dil özellikleri, teknoloji seçenekleri, yapay zekâ fırsatları
**Yöntem:** Resmî dokümanlar, sürüm notları, açık kaynak depolar ve birincil kaynaklar doğrudan getirilerek okundu. Her iddianın yanında kaynak ve tarih var. **Doğrulanamayan hiçbir sayı raporda kesin bilgi olarak sunulmadı.**

> **Not:** Bu oturumda `websearch` aracı HTTP 402 (ödeme gerekli) döndürdü. Bu yüzden araştırma, bilinen URL'lerin doğrudan getirilmesiyle (`webfetch`) yapıldı. Bu, "en güncel kaynakları taradım" iddiasını sınırlar: **hedefli kaynak doğrulaması** yapıldı, kapsamlı pazar taraması değil.

---

## 1. Pazar haritası

Hızlı okuma uygulamaları pazarı üç ayrı kümeye ayrılıyor. Bu ayrım, ürün konumlandırması için kritik.

### 1.1 Küme A — "Bilgi yönetimi" okuyucuları (PKM)

| Ürün | Ne yapıyor | Kanıt |
|---|---|---|
| **Readwise Reader** | Web makale, RSS, PDF, EPUB, YouTube transkripti, X thread, bülten — hepsi tek gelen kutusunda. Vurgulama birinci sınıf özellik. TTS. "Ghostreader" (GPT tabanlı soru-cevap/sadeleştirme). MCP sunucusu ile Claude/ChatGPT entegrasyonu. | Kaynak: `readwise.io/read`, 10.11.2026'da getirildi. Fiyat: 30 gün deneme, sonra **9,99 $/ay yıllık** veya **12,99 $/ay aylık** |

**Neden önemli:** Readwise Reader, "okuma hızı" satmıyor — **okuduğunu hatırlama ve işleme** satıyor. Fiyatı bunu kanıtlıyor: 120 $/yıl. Türkiye fiyatlandırması sitede ayrıca belirtilmemiş ("US pricing doesn't translate fairly" diyen ülkelere %50 indirim uyguladıklarını söylüyorlar).

**Tek kişilik bir geliştiricinin buraya girmesi mantıksız** — ağ etkisi, çoklu platform senkronizasyonu ve içerik entegrasyonu gerektirir.

### 1.2 Küme B — "Yerel kütüphane" okuyucuları

Moon+ Reader, ReadEra, Librera gibi uygulamalar. EPUB/PDF/CBZ yerel dosya okuma, tema/yazı tipi/sayfalama, TTS, sözlük entegrasyonu. Olgun, ücretsiz/reklamlı, uzun süredir kurulu.

**Neden önemli:** Bu küme, SpeedReader'ın **altyapısal** rakibi. Kullanıcı "EPUB okuyacağım" dediğinde zaten bir tane kurulu. SpeedReader'ın bunlarla yazı tipi/sayfalama yarışına girmesi kaybedilen bir yarış.

### 1.3 Küme C — "Hız" odaklı RSVP uygulamaları

| Ürün | Durum | Kanıt |
|---|---|---|
| **Spritz** | RSVP'nin patentli öncüsü. "Redicle" + ORP (Optimal Recognition Point) kavramlarını popülerleştirdi. | Kaynak: `spritz.com`, 10.11.2026'da getirildi. Site altbilgisi **"© 2019"**; sayfadaki içerik ve ekran görüntüleri 2018-2020 dönemine ait. Sitede 1.000.438 kullanıcı, 30.243.874 okunmuş makale sayısı iddia ediliyor. |

**Önemli uyarı:** Spritz sitesinin 2019'da donmuş görünmesi **teknik terk edilmişlik kanıtı değildir** — Play Store güncellemeleri siteye yansımamış olabilir. Bu raporda "terk edilmiş" demiyorum; **"site bakımı durmuş görünüyor, uygulama durumu doğrulanmadı"** diyorum. Bu ayrım önemli, çünkü rakip analizini yanlış okumak yanlış strateji üretir.

**RSVP kategorisinin asıl sorunu rakip değil, kanıt.** Bkz. §2.

### 1.4 Doğrulanmayan rakipler

Amazon Kindle'ın "Word Runner" adlı RSVP benzeri bir modu olduğu yaygın olarak biliniyor. **Bu rapor için bağımsız doğrulanmadı** ve bu yüzden pazar argümanlarında kullanılmadı. Roadmap'te "doğrula" olarak işaretlendi.

---

## 2. Okuma bilimi: RSVP gerçekten ne kazandırıyor?

Bu bölüm, ürünün en temel varsayımını sorguluyor. Geliştiricinin bu kanıtı bilmesi gerekiyor, çünkü pazarlama metni ve yol haritası buna bağlı.

### 2.1 Birincil kanıt

**Rayner, Schotter, Masson, Potter & Treiman (2016), "So Much to Read, So Little Time", *Psychological Science in the Public Interest* 17(1):4–34.** DOI: `10.1177/1529100615623267`. PMID 26769745.

Bu, hızlı okuma literatürünün en kapsamlı hakemli derlemesi. Bulguları:

- Okuma hızını anlama kaybı olmadan artırmanın **"sihirli bir yolu" yok**; tek gerçek yol daha fazla okumak ve dil becerisini (kelime dağarcığı) geliştirmek.
- Alt-konuşlandırma (subvocalization) eleme, tek bakışta birden fazla kelime okuma (gruplama), çevresel görüş genişletme, satır renklendirme ve **RSVP** — hepsi "etkisiz" olarak değerlendiriliyor.
- Anlama, ~**400–500 kelime/dakika** üzerinde keskin şekilde düşüyor (özellikle tanıdık olmayan veya karmaşık metinde).

**Destekleyici kaynaklar (Wikipedia `Speed_reading` maddesi üzerinden derlendi, 10.11.2026):**

- Dehaene (2010), *Reading in the Brain*: 1.000 WPM iddialarına "şüpheyle yaklaşılmalı".
- Seidenberg (2017), *Language at the Speed of Sight*: göz ve metin fiziği gereği 25.000 WPM iddiaları imkânsız.
- Carver (1992): en hızlı üniversite mezunu okuyucular bile en fazla ~600 WPM.
- Duggan & Payne (2009), *J Exp Psychol Appl* 15(3):228–242: göz gezdirmede (skimming) ana fikirler, aynı sürede yarım metni normal okumaya göre daha iyi anlaşılıyor — ama bu "hızlı okuma" değil, **seçici okuma**.

### 2.2 Bunu ürüne nasıl çevirmeli

Kanıt, RSVP'nin **işe yaramaz** olduğunu söylemiyor. Şunu söylüyor:

> RSVP, anlama pahasına hız kazandırır. Bu, bazı görevlerde iyi bir takas, bazılarında kötü bir takastır.

| Görev | RSVP uygun mu? | Neden |
|---|---|---|
| Haber/bülten/blog taraması | ✅ Evet | Düşük bilgi yoğunluğu, kaçırılan detayın maliyeti düşük |
| Roman/anlatı | ⚠️ Kısmen | Akış ve atmosfer kaybı; ama "sırf bitirmek" isteyen için işe yarar |
| Ders kitabı, teknik doküman | ❌ Hayır | Geri dönüş (regression) ve durup düşünme gerekli; RSVP ikisini de engeller |
| Yabancı dilde okuma | ❌ Hayır | Kelime işleme süresi değişken; sabit tempo zorlar |
| Akademik makale | ❌ Hayır | Çok kolonlu düzen, formül, tablo |

**Stratejik sonuç:** RSVP'yi ürünün **tek kimliği** yapmak, kanıta karşı bahse girmektir. RSVP'yi **modlardan biri** yapıp, ürünü "aynı belgeyi farklı hızlarda okuyabilme" etrafında kurmak kanıtla uyumludur.

Bu, Kimi K3'ün bağımsız olarak vardığı sonuçla **aynı** (bkz. `SPEEDREADER_KIMI_K3_REVIEW.md`, B sorusu): RSVP savunulabilir ama ikincil bir mod olarak.

### 2.3 Bionic Reading ve benzeri "yazı tipi hileleri"

Hızlı okuma iddiası taşıyan bir diğer popüler yaklaşım, kelimenin ilk harflerini kalınlaştırmak (Bionic Reading). Bu uygulamada `BionicTextBuilder.kt` olarak **zaten var**. Kanıt temeli, RSVP'den de zayıf: Rayner ve arkadaşları "alternating colors"/görsel manipülasyon sınıfındaki müdahaleleri etkisiz buluyor. **Pazarlama iddiası olarak kullanılmamalı**; erişilebilirlik/tercih özelliği olarak sunulmalı.

---

## 3. Türkçe dil özellikleri — göz ardı edilen teknik risk

Uygulamanın arayüzü Türkçe (`"Kalan ... kelime"`, `"Kapalı"/"Hafif"/"Normal"/"Belirgin"` ayarları). Ama metin işleme mantığı dile duyarsız.

### 3.1 Somut sorunlar

| Sorun | Nerede | Etki |
|---|---|---|
| **ORP pivotu İngilizce kelime şekline göre** | `domain/rsvp/ORPCalculator.kt` | Türkçe kelimeler uzun ve ek yığmalı ("yapabileceklerimizden"). İngilizce için kalibre edilmiş pivot, uzun kelimede gözü yanlış harfe kilitler |
| **Regex ile kelime bölme** | `PdfParser.kt:85`, `LineReaderScreen.kt:119,136,191` | `\s+` Türkçe için yeterli, ama `\u00A0` (bölünmez boşluk) yalnızca bazı yerlerde ele alınmış — tutarsız |
| **Büyük/küçük harf katlama** | `SmartPauseCalculator.kt:54` `token.removeSuffix(".").lowercase()` | Varsayılan locale kullanılıyor. Türkçe'de `I` → `ı`, `İ` → `i`. `"DR."` gibi kısaltmalar `Locale.ROOT` ile katlanmazsa yanlış eşleşir |
| **Heceleme** | yok | Türkçe ek yığmalı; sabit karakter bölme anlamsız kelimeler üretir |

### 3.2 Öneriler

1. **ORP'yi "hız/algılama" iddiasından ayır.** Görsel bir çapa olarak sun; "beynin kelimeyi daha hızlı tanımasını sağlar" gibi kanıtsız bir cümle kullanma.
2. **Pivotu kelime uzunluğuna göre ayarla**, ama Türkçe için İngilizce sabitlerini kopyalama. Ölçümle kalibre et: 20-30 Türkçe okuyucuyla, farklı pivot konumlarında kelime tanıma süresi ölç.
3. **Unicode grapheme cluster tabanlı indeksleme.** `String.length` UTF-16 birimidir; emoji ve birleşik karakterlerde pivot kayar. Kotlin'de `BreakIterator.getCharacterInstance(Locale.forLanguageTag("tr"))` kullan.
4. **`Locale.forLanguageTag("tr")` ile harf katlama.** `lowercase()` çağrılarını gözden geçir — en azından `lowercase(Locale.ROOT)` ile deterministik yap.
5. **Kelimeyi varsayılan olarak bölme.** Uzun ek yığmalı kelimelerde parçalama yerine **kalma süresini** artır (`SmartPauseCalculator` zaten uzun kelime gecikmesi yapıyor — bu doğru yaklaşım). Heceleme sunacaksan lisanslı Türkçe heceleme sözlüğü kullan, sabit karakter bölme kullanma.

Kimi K3 de bağımsız olarak aynı noktaya geldi (bkz. M sorusu): "pivotu isteğe bağlı görsel çapa olarak ele al, anlama/hız iddiası yapma; grapheme cluster indeksle; Türkçe locale ile katlama; uzun kelimeleri bütün tut ve kalma süresini ayarla."

---

## 4. Teknoloji araştırması

### 4.1 PDF motoru

#### Seçenek 1 — Mevcut: PDFBox-Android 2.0.27.0

- **Sürüm:** 2.0.27.0, en son sürüm.
- **Durum:** Proje bakımda; ~114 açık issue. BouncyCastle 1.72'yi geçişli bağımlılık olarak çekiyor (lint'in `TrustAllX509TrustManager` uyarılarının kaynağı bu jar — uygulama kodunda değil).
- **Güçlü yanı:** Olgun, tam kontrol. Kelime düzeyinde metin + koordinat çıkarma (`PDFTextStripper`, `PDFTextStripperByArea`) mümkün. Bu, Line Reader'ın geometri ihtiyacı için **şart**.
- **Zayıf yanı:** Okuma sırası (reading order) garantisi yok — çok kolonlu düzenlerde kelimeler yanlış sırada gelebilir. Render maliyeti yüksek. Android'e özel port, upstream Apache PDFBox'un gerisinde kalabiliyor.

#### Seçenek 2 — androidx.pdf 1.0.0-beta01

- **Sürüm:** 1.0.0-beta01, 26 Ağustos 2026 (AndroidX PDF sürüm notları).
- **İçerik:** `PdfViewer` (Compose bileşeni), `PdfViewerState`, `OcrProvider` arayüzü ve `MlKitOcrProvider` uygulaması (`pdf-ocr-play-services` artefaktı).
- **Kısıtlar:**
  - **Beta.** API kırılabilir.
  - `compileSdk 37` gerektiriyor; bu da **AGP ≥ 9.2.0** demek. Proje AGP 8.3.0'da.
  - minSdk eşiği daha yüksek (28) ve alt sürümler için ayrı bir geri uyumluluk yolu var.
- **Değerlendirme:** `PdfViewer` "hazır görüntüleyici" sunar; SpeedReader'ın ihtiyacı olan **kelime düzeyinde metin + koordinat** ise `OcrProvider`/metin çıkarma tarafında. Bugün için **benimseme değil, spike** (küçük deneme) önerilir.

#### Karar

**PDFBox-Android'de kalın, ama arkasına bir soyutlama koyun** (`PdfEngine` arayüzü: `renderPage`, `extractWords`, `pageCount`). Böylece:
- androidx.pdf olgunlaştığında motor değiştirmek 1 haftalık iş olur, yeniden yazım olmaz.
- Okuma sırası sorunu için kendi `TextStripper` alt sınıfınızı yazma özgürlüğü kalır.

**Kendi kararıma karşı en güçlü argüman** (Kimi K3'ün formülasyonuyla aynı): PDFBox-Android, bakım modundaki bir dalın ince kadrolu portudur; OCR yol haritası yok. Korpus testleri okuma sırası hatalarının sistematik olduğunu gösterirse, **tek finanse edilmiş çıkışı** ertelemiş olursunuz. Bu yüzden spike'ı ertelemeyin — ilk 6 hafta içinde yapın.

### 4.2 EPUB motoru

#### Seçenek 1 — Mevcut: epublib-core 3.1 + Jsoup

- **Bulgu:** Proje `nl.siegmann.epublib:epublib-core:3.1` kullanıyor, **4.0 mevcut** ve README 4.0'ı belgeliyor. Depo GitHub'da (`psiegman/epublib`): 1.1k yıldız, 325 fork, **79 açık issue**. Arşivlenmiş değil.
- **Kritik tedarik zinciri notu:** Artefakt **Maven Central'da değil**; `settings.gradle.kts` içinde ham bir GitHub deposundan (`github.com/psiegman/mvn-repo/raw/master/releases`) çözülüyor. Bu, tek nokta arıza demek: o depo kapanırsa veya ham dosya sunumu değişirse **derleme kırılır**.
- **Güçlü yanı:** Küçük, basit, zaten çalışıyor. EPUB 2/3 navigasyonunu (NCX/nav) bir ölçüde hallediyor.

#### Seçenek 2 — Readium Kotlin Toolkit

Resmî uyumluluk tablosu (readium.org/kotlin-toolkit, 10.11.2026):

| Readium | Android minSdk | compileSdk | Kotlin | Gradle |
|---|---|---|---|---|
| 3.4.0 | 24 | **37** | **2.4.20** | **9.7.0** |
| 3.2.0 | 23 | 36 | 2.3.20 | 9.1.0 |
| 3.1.2 | 23 | 36 | 2.1.21 | 8.14.1 |
| 3.1.0 | 21 | 35 | 2.1.20 | 8.13 |
| **3.0.0** | **21** | **34** | **1.9.24** | **8.6.0** |

**Bu tablo belirleyici.** Readium **3.0.0**, projenin bugünkü araç zinciriyle (compileSdk 34, Kotlin 1.9.24) **birebir** uyumlu. 3.4.0 ise compileSdk 37 / Kotlin 2.4.20 / Gradle 9.7.0 istiyor — bu, AGP 9.2+ demek.

Readium özellikleri: EPUB 2 ✅, EPUB 3 ✅, PDF ✅, sayfalama ✅, kaydırma ✅, RTL ✅, metinde arama ✅, vurgulama (Decoration API) ✅, TTS ✅.

#### Karar

**Kısa vadede epublib'de kalın, ama 4.0'a yükseltin ve artefaktı kendi deponuza aynalayın.** Orta vadede (araç zinciri Kotlin 2.x'e taşındıktan sonra) Readium 3.x'e geçiş değerlendirin.

Gerekçe: Readium, **kendi görüntüleyicisini** dayatır. SpeedReader'ın ihtiyacı ham token + geometri; Readium'un navigator'ını kullanmayacaksanız AAR şişmesi ve sürüm treni miras alırsınız. Buna karşılık elle yazılmış EPUB 2/3 doğruluğu (NCX vs nav, gizlenmiş fontlar, şifreleme) sınırsız bir bataklıktır.

**Kendi kararıma karşı en güçlü argüman:** epublib 3.1 → 4.0 geçişi sırasında davranış değişebilir; test korpusu yoksa sessizce içerik bozulabilir. Bu yüzden geçiş, **karakterizasyon testleriyle** birlikte yapılmalı.

### 4.3 OCR ve ML Kit

| Bileşen | Güncel sürüm | Tarih | Not |
|---|---|---|---|
| `com.google.mlkit:text-recognition` (paketli) | 16.0.1 | 07.08.2024 | Model uygulamaya gömülü, indirme yok |
| `play-services-mlkit-text-recognition` (Play services üzerinden) | **19.0.2** | **26.10.2026** | Proje 19.0.1 kullanıyor → bir yama geride |
| Latin dışı (Çince/Devanagari/Japon/Kore) | 16.0.2 | 26.10.2026 | Gerekmiyor |

**Öneri:** 19.0.2'ye yükselt (API değişikliği yok — sürüm notları "no API changes" diyor). OCR'ı varsayılan **kapalı** tutmaya devam et (`SettingsRepository.kt:76`), ama tetikleme sezgiselini düzelt (bkz. denetim SR-H3).

### 4.4 Yapay zekâ: nerede gerçekten işe yarıyor

ML Kit GenAI sürüm notlarından doğrulanan güncel durum (26.10.2026):

| Artefakt | Sürüm | Ne yapar |
|---|---|---|
| `genai-summarization` | 1.0.0-beta1 | Makale/sohbet özeti, **1-3 madde** |
| `genai-prompt` | 1.0.0-beta5 | Serbest prompt; 4K çıktı limiti, çoklu görüntü, sistem talimatı, thinking mode |
| `genai-rewriting` | 1.0.0-beta1 | Yeniden yazma (resmî/özlü/emoji'li) |
| `genai-proofreading` | 1.0.0-beta1 | Yazım/dilbilgisi düzeltme |
| `genai-text-to-speech` | 1.0.0-alpha1 | Cihaz üzerinde TTS, 21 dil |
| `genai-embedding` | 1.0.0-alpha1 | Cihaz üzerinde gömme vektörleri → anlamsal arama |
| `genai-agent` | 1.0.0-alpha1 | Uygulama fonksiyonlarını çağıran ajan |

**Kritik kısıt (sürüm notlarından birebir):** `genai-agent`, `genai-common`, `genai-embedding`, `genai-prompt`, `genai-schema`, `genai-schema-compiler`, `genai-speech-recognition`, `genai-speech-translation`, `genai-text-to-speech` **Kotlin 2.3 veya üstü** gerektiriyor.

**Bunun anlamı:** Proje Kotlin 1.9.24'te. Bu API'lerin hiçbiri bugünkü araç zinciriyle kullanılamaz. Ayrıca hepsi **Gemini Nano / AICore** gerektiriyor; API 26-27 cihazlarda ve Nano bulunmayan cihazlarda `FEATURE_NOT_SUPPORTED` döner.

#### Gerçek değer üreten iki kullanım

1. **Bölüm özeti ile triyaj.** Uzun bir kitabı açmadan önce her bölüm için 2-3 maddelik özet. Kullanıcı "hangi bölümü RSVP ile hızlı geçeyim, hangisini normal okuyayım" kararını verebilir. Bu, RSVP'nin kanıt sorununu **ürün seviyesinde** çözer: hız değil, **hangi metne ne kadar dikkat vereceğini seçme**.
   - API: `genai-summarization` (beta1) veya `genai-prompt` (beta5).
   - Kısıt: Kotlin 2.3+, Nano'lu cihaz, bölüm başına token limiti. Uzun bölümler parçalanmalı.
2. **Cihaz üzerinde TTS.** "Gözlerim yorgun" senaryosu. Ama **önce** Android'in yerleşik `TextToSpeech` API'si değerlendirilmeli — ücretsiz, API 26'da çalışır, cihaz sesleriyle uyumlu. ML Kit GenAI TTS yalnızca ses kalitesi ölçülebilir şekilde daha iyiyse ve hedef cihazların çoğunluğunda çalışıyorsa devreye alınmalı.

#### Gimmick olan üç kullanım

1. **"PDF'inle sohbet et".** Retrieval kalitesi olmadan bu, hava cıva. Kullanıcı 3 soru sorar, 2'sine yanlış cevap alır, siler.
2. **Otomatik yeniden yazma/sadeleştirme.** Çıkarılmış token'ları bozar; okuma konumu, vurgulama ve ilerleme haritası anlamsızlaşır. Ayrıca "metin değişti" hissi güveni kırar.
3. **AI üretimi kapak/özet pazarlaması.** Değer üretmez, mağaza metnini şişirir.

**Sıralama:** AI, P2/P3'e aittir. Önce okuma deneyimi çalışsın; AI, çalışan bir ürüne eklenir. Kotlin 2.3'e geçiş **AI için** yapılmamalı; araç zinciri kendi gerekçesiyle yükseltilmeli, AI sonra gelmeli.

### 4.5 Compose performans rehberi (resmî doküman, doğrulandı)

`developer.android.com/develop/ui/compose/performance/bestpractices` (10.11.2026'da getirildi) — bu rapordaki düzeltmelerin dayanağı:

- **"Use `remember` to minimize expensive calculations"** — hesaplama kompozisyonda değil, `remember` içinde. Ama uyarı: `remember` anahtarı büyük koleksiyon ise `equals()` maliyeti hesaplamadan pahalı olabilir.
- **"Defer reads as long as possible"** — sık değişen state'i modifier'ın **lambda** versiyonuna geçirin (`Modifier.offset { }`, `drawBehind { }`). Böylece kompozisyon ve layout atlanır, doğrudan draw'a gidilir. **SR-C2 ve SR-H1'in doğru çözümü budur.**
- **`derivedStateOf` / `computedStateOf`** — hızlı değişen state'ten türetilen değerler için.
- **"Avoid backwards writes"** — kompozisyon içinde state yazmak sonsuz yeniden kompozisyon döngüsü yaratır.

Bu doküman, "kodu `remember` ile sarmala" tavsiyesinin **yetersiz** olduğunu da gösteriyor: asıl kazanç, state okumasını **faz** olarak ertelemekte.

---

## 5. Kullanıcı deneyimi: en yüksek değerli özellikler

Mevcut kodda olmayan veya eksik olan, kanıta dayalı fırsatlar:

| # | Özellik | Neden değerli | Kanıt/dayanak |
|---|---|---|---|
| 1 | **Mod arası konum koruma** | PDF'te sayfa 42'deyken Line Reader'a geçince aynı yerde kalmalı. Bugün her ekran kendi konumunu yönetiyor | `ParsedDocument.getWordAt` global indeks altyapısı **zaten var**; eksik olan tek şey tutarlı kullanım |
| 2 | **Tek dokunuşla geri sarma (rewind)** | RSVP'nin anlama kaybını telafi eden tek mekanizma. Kanıt: RSVP'de regresyon yok — bu yüzden elle regresyon şart | Rayner 2016: RSVP'nin zayıflığı geri dönüşün imkânsızlığı |
| 3 | **Bölüm bazlı zaman tahmini** | "Bu bölüm 6 dk" — toplam süre yerine bölüm süresi. Hem daha kullanışlı hem O(1) hesaplanabilir | `PaginationEngine` ve bölüm yapısı mevcut |
| 4 | **Ayarlanabilir tempo eğrisi** | Sabit WPM yerine cümle sonunda yavaşlama. `SmartPauseCalculator` **bunu zaten yapıyor** — ama kullanıcıya hangi kelimede duraklatıldığı gösterilmiyor | Kod: `SmartPauseCalculator.getDelayMultiplier` |
| 5 | **Okuma istatistiklerine erişim** | İstatistik ekranı var ama yalnızca Ayarlar'dan erişilebiliyor (`SettingsScreen.kt:76`) | Kod: `StatisticsViewModel`, `ReadingSessionEntity` |
| 6 | **Kütüphane içinde arama** | Yerel kütüphane rakiplerinin standart özelliği | `ModernSearchBar` bileşeni var; kapsamı doğrulanmalı |
| 7 | **Hata durumlarında eyleme dönük mesaj** | Sonsuz spinner yerine "dosya bozuk, başka bir dosya seç" | Denetim SR-M2 |
| 8 | **Türkçe odaklı ORP** | Farklılaşma noktası; İngilizce uygulamalar bunu yapmıyor | §3 |

---

## 6. Konumlandırma önerisi

Kimi K3'e sorulan "tek savunulabilir kama nedir" sorusuna verdiği yanıt, bu araştırmanın kanıtlarıyla örtüşüyor:

> **Türkçe-öncelikli, çevrimdışı, yoğun yerel EPUB/PDF metinlerinde odaklı okuma — ve modlar arasında geçerken konumu güvenilir şekilde koruma.**

Bunu destekleyen üç kanıt:

1. **RSVP kanıtı** (§2) tek başına hız satmayı riskli kılıyor. "Hangi metne ne kadar dikkat" satmak kanıtla uyumlu.
2. **Türkçe** (§3): büyük oyuncuların hiçbiri Türkçe ek yapısına göre ORP/heceleme kalibre etmiyor. Gerçek, ölçülebilir bir fark.
3. **Çevrimdışı** : Readwise Reader bulut + abonelik. Yerel dosya okuyan, ağ gerektirmeyen bir uygulama farklı bir kullanıcıya hitap ediyor.

### Yapılmaması gerekenler (bilinçli olarak)

- Bulut senkronizasyonu, hesap sistemi, sosyal özellikler
- Kitap mağazası / içerik lisanslama
- TTS'i ana özellik yapmak (Speechify ile yarışılamaz)
- "PDF'inle sohbet" tarzı AI
- Bionic font gibi görsel hileleri ana mesaj yapmak
- Moon+ Reader/ReadEra ile yazı tipi/tema özellik yarışı

---

## 7. Play Store gereklilikleri (doğrulanmış)

Kaynak: `support.google.com/googleplay/android-developer/answer/11926878`, 10.11.2026'da getirildi.

> **31 Ağustos 2026'dan itibaren:** Yeni uygulamalar ve uygulama güncellemeleri, Google Play'e gönderilmek için **Android 16 (API seviye 36)** veya üzerini hedeflemelidir.

- Mevcut uygulamalar, yeni kullanıcılara görünür kalmak için **API 35** veya üzerini hedeflemelidir.
- Uzantı talep edilebilir: **1 Kasım 2026**'ya kadar.

**Bu, projeyi doğrudan etkiliyor:** `targetSdk = 34` (`app/build.gradle.kts:15`). Bugün mağazaya **yeni uygulama olarak gönderim yapılamaz**. Bu bir "iyileştirme" değil, **engel**.

Ayrıca hedef API 36'ya çıkmak AGP'yi de yükseltmeyi gerektirir (compileSdk 36 için AGP 8.9+ tipik olarak gerekir; tam eşleşme doğrulanmalı). Bu yüzden araç zinciri yükseltmesi **opsiyonel değil**.

---

## 8. Kaynak listesi

| Kaynak | URL | Erişim |
|---|---|---|
| Rayner et al. 2016, *PSPI* 17(1):4–34 | `doi.org/10.1177/1529100615623267` | 10.11.2026 (DOI üzerinden künye) |
| Wikipedia, "Speed reading" | `en.wikipedia.org/wiki/Speed_reading` | 10.11.2026 |
| AndroidX PDF sürüm notları | `developer.android.com/jetpack/androidx/releases/pdf` | 10.11.2026 |
| PdfBox-Android sürümleri | `github.com/TomRoush/PdfBox-Android/releases` | 10.11.2026 |
| Readium Kotlin Toolkit | `readium.org/kotlin-toolkit/3.4.0/` | 10.11.2026 |
| epublib deposu | `github.com/psiegman/epublib` | 10.11.2026 |
| ML Kit sürüm notları | `developers.google.com/ml-kit/release-notes` | 10.11.2026 |
| Compose performans en iyi uygulamaları | `developer.android.com/develop/ui/compose/performance/bestpractices` | 10.11.2026 |
| Play hedef API gereklilikleri | `support.google.com/googleplay/android-developer/answer/11926878` | 10.11.2026 |
| Readwise Reader | `readwise.io/read` | 10.11.2026 |
| Spritz | `spritz.com` | 10.11.2026 |

---

## 9. Araştırmanın sınırları

Dürüstlük için açıkça yazıyorum:

1. **Play Store yorumları ve Reddit tartışmaları incelenmedi.** `websearch` çalışmadığı için bu kaynaklara ulaşılamadı. Bu raporda kullanıcı şikâyetlerine dair hiçbir iddia yok.
2. **Rakip uygulamaların güncel sürümleri test edilmedi.** Yalnızca üretici sayfaları okundu.
3. **RSVP üzerine Türkçe okuma çalışması bulunamadı.** Türkçe için kanıt, İngilizce literatürün aktarımı + dilbilimsel çıkarımdır; **doğrudan ölçüm değildir**.
4. **androidx.pdf'in kelime düzeyinde metin çıkarma yeteneği doğrulanmadı.** Sürüm notları `PdfViewer`/`OcrProvider` diyor; kelime koordinatı verip vermediği spike ile doğrulanmalı.
5. **AGP ↔ compileSdk 36 tam eşleşmesi doğrulanmadı.** Yükseltme sırasında kontrol edilmeli.
