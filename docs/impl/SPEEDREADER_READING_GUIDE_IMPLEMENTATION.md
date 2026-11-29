# SPEEDREADER — HAREKETLİ OKUMA REHBERİ (AŞAMA 1)

**Rapor tarihi:** 25 Kasım 2026
**Kapsam:** Yeni "Hareketli Okuma Rehberi" modunun geliştirilmesi ve Samsung Galaxy S20 FE üzerinde cihaz doğrulaması
**Cihaz:** `RF8T31E6J1J` — SM-G780G (Galaxy S20 FE 5G), Android 13 (SDK 33), build `TP1A.220624.014.G780GXXSHEYJ1`
**Durum:** Aşama 1 tamamlandı. Aşama 2 (QA düzeltmeleri) bu raporun kapsamı dışındadır.

---

## 1. Ne eklendi?

Metin ekranda sabit kalırken, okunmakta olan satırın **hemen altında** ince, yuvarlatılmış uçlu ve hafif glow'lu bir çizgi soldan sağa ilerler. Çizgi satır sonuna ulaştığında bir alt satıra geçer, sayfa sonunda sonraki sayfaya geçilir ve metin otomatik olarak kaydırılır. Hız kullanıcının WPM değerine göre hesaplanır; kelime sayısı ve noktalama işaretleri zamanlamayı etkiler.

Mevcut modlar (**Kelime Grubu / RSVP**, **Satır Bazlı Okuma**, **Göz Rehberi**) korunmuştur; yeni özellik dördüncü bir okuma seçeneği olarak sunulur.

| Mod | Ne yapar |
|---|---|
| Kelime Grubu (RSVP) | Kelimeleri tek tek ORP hizalı gösterir |
| Satır Bazlı Okuma | Etkin satırı arka planla vurgular |
| Göz Rehberi (Odak Noktası) | Satır boyunca/altında hareket eden ince rehber |
| **Hareketli Okuma Rehberi (YENİ)** | **Satır altında ilerleyen, WPM'e bağlı kalınlık/parlaklık/renk ayarlı çizgi** |

---

## 2. Mimari

Yeni ekran açılmadı; mevcut `LineReaderScreen` üçüncü bir mod olarak genişletildi. Rota değişmedi: `linereader/{mode}/{bookUri}` ve `mode = "Guide"`.

### 2.1 Yeni dosyalar

| Dosya | Sorumluluk |
|---|---|
| `app/src/main/java/com/speedreader/app/domain/reader/ReadingGuide.kt` | **Saf** zamanlama/geometri modeli. Android bağımlılığı yok, tamamen birim test edilebilir. |
| `app/src/main/java/com/speedreader/app/presentation/reader/ReadingGuidePlanBuilder.kt` | Compose `TextLayoutResult` → gerçek bounding box'lardan `ReadingGuidePlan` üretir. |
| `app/src/main/java/com/speedreader/app/presentation/reader/ReadingGuideColor.kt` | Göz yormayan renk paleti (Amber / Nane / Gökyüzü / Gül) + koyu tema varyantları. |
| `app/src/test/java/com/speedreader/app/domain/reader/ReadingGuideTest.kt` | 23 birim testi (zamanlama, ağırlık, ilerleme, geçiş, monotonluk). |

### 2.2 Değiştirilen dosyalar

| Dosya | Değişiklik |
|---|---|
| `LineReaderScreen.kt` | `"Guide"` modu: plan üretimi, oynatma döngüsü, Canvas çizimi, otomatik kaydırma, renk/kalınlık/parlaklık kontrolleri, oynatma sırasında kontrol panelinin otomatik gizlenmesi |
| `NormalReaderScreen.kt` | Mod seçim sheet'ine 4. seçenek: "Hareketli Okuma Rehberi" |
| `SettingsRepository.kt` | 3 yeni ayar: `READING_GUIDE_COLOR`, `READING_GUIDE_THICKNESS`, `READING_GUIDE_GLOW` (+ Flow'lar ve setter'lar) |

### 2.3 Veri akışı

```
TextLayoutResult (gerçek satır kutuları)
        │  ReadingGuidePlanBuilder.build(...)
        ▼
ReadingGuidePlan (lines[], words[], totalWeight, totalWords)
        │  ReadingGuide.consumedWeightAt(plan, hedefKelime)
        ▼
ReadingGuideCursor (lineIndex, xPx, yPx, wordIndex, wordFraction, alpha)
        │
        ├─► Canvas: çizgi + glow + yuvarlak uç
        ├─► pageProgress (kelime tabanlı) → mevcut kayıt/sayfa geçiş mantığı
        └─► activeLineForScroll → animateScrollTo (otomatik kaydırma)
```

Plan, `textLayoutResult` her değiştiğinde (yazı boyutu, satır aralığı, font, sayfa) yeniden üretilir. Plan **layout satırlarıyla 1:1** hizalıdır — boş satırlar da plana eklenir ki satır indeksleri kaymasın.

---

## 3. Zamanlama algoritması

### 3.1 Kelime ağırlığı

Her kelimenin "okuma ağırlığı" hesaplanır (`ReadingGuide.wordWeight`):

- Taban ağırlık `1.0`
- Uzun kelimeler (> 6 karakter) kademeli olarak daha ağır — uzun kelime daha uzun sürer
- Cümle sonu noktalama (`.` `!` `?` `…`) belirgin ek duraklama
- Virgül/noktalı virgül/iki nokta daha küçük ek duraklama
- Tire, tırnak, parantez kapanışı küçük ek

Bu katsayılar `SmartPauseCalculator`'ın (RSVP'nin akıllı duraklama) yaklaşımıyla **aynı ailedendir**; böylece aynı metin RSVP'de ve Rehber'de benzer ritimde okunur.

### 3.2 Satır süresi

```
lineWeight      = Σ wordWeight(satırdaki kelimeler)
lineDurationMs  = lineWeight / WPM * 60_000
```

Yani WPM iki katına çıkarsa her satırın süresi yarıya iner. Hız değişikliği anında uygulanır çünkü döngü her karede `latestWpm`'i okur ve `lastWpm != currentWpm` olduğunda **mevcut konumu yeniden çapalar** (`anchorWeight = guideCursor.consumedWeight`, `anchorElapsed = now`). Bu sayede hız değişiminde çizgi ne sıçrar ne de geriye gider.

### 3.3 Konum → çizgi

```
consumed  = anchorWeight + (now - anchorElapsed) * wpm / 60_000
cursor    = ReadingGuide.cursorAt(plan, consumed)
pageProgress = (cursor.wordIndex + cursor.wordFraction) / wordsInPage
```

Satır içi ilerleme, kelime sınırlarına göre parçalıdır (`easedLineFraction`): çizgi kelime kelime ilerler, satır sonuna doğru yumuşar. `wordFraction` alanı sayfa ilerlemesinin (ve dolayısıyla kaydedilen okuma konumunun) doğru hesaplanması için eklendi.

### 3.4 Satır geçişi ve görünürlük

- `TRANSITION_FRACTION = 0.08` — satır sonunun son %8'inde çizgi söner, yeni satırın ilk %8'inde belirir; geçiş "doğal" hissettirir.
- `FADE_FRACTION = 0.05` — satır başı/sonu yumuşak alfa geçişi.
- **Duraklatıldığında** alfa en az `0.85`, çizgi en az `14 dp` uzunluğunda çizilir. Aksi halde satır başında duraklayan kullanıcı hiçbir şey görmüyordu (geliştirme sırasında tespit edilip düzeltildi).

### 3.5 Sayfa sonu

`consumed >= plan.totalWeight` olduğunda döngü sonlanır (`finished` bayrağı `while` koşuluna dahildir), sayfa ilerler (`pageProgress = 0`, `textScrollState.scrollTo(0)`), son sayfada ise oynatma durur.

> **Geliştirme sırasında bulunan ve düzeltilen hata:** İlk sürümde `while` döngüsü yalnızca `isPlaying`'e bakıyordu. Sayfa sonuna gelen çizgi döngüyü bitirmiyor, oynatma "çalışıyor" görünürken sayfa donuyordu. Cihazda (19:02) tespit edildi, `!finished` koşulu eklendi ve tekrar doğrulandı: ilerleme 26809 → 26709 → 26609 kelime olarak kesintisiz aktı.

---

## 4. UI tasarımı

- **Çizgi:** `StrokeCap.Round`, kalınlık 1.0–6.0 dp (varsayılan 3.0 dp). Üç katmanlı çizim: geniş düşük alfalı glow (×5 kalınlık), orta glow (×2.4), keskin çekirdek çizgi. Uçta küçük yuvarlak nokta.
- **Renkler:** Amber (varsayılan, `#FFC24B` ailesi), Nane, Gökyüzü, Gül — her biri koyu temada göz yormayacak şekilde ayarlı.
- **Parlaklık:** %0–100 (varsayılan %60); glow yoğunluğunu ölçekler, çekirdek çizgiyi bozmaz.
- **Kontroller:** Hız (WPM), Çizgi Rengi, Kalınlık, Parlaklık; mevcut Line Reader kontrolleri (önceki/sonraki satır-sayfa, play/pause) aynen korunur.
- **Oynatma sırasında panel gizlenir:** Kontrol paneli okunan satırı kapatabildiği için Guide modunda oynatma başladıktan 3 sn sonra panel gizlenir, duraklatılınca geri gelir. Bu, metnin her zaman görünür kalmasını sağlar.
- **Otomatik kaydırma:** Etkin satır metin görünüm alanının dışına çıktığında `animateScrollTo` ile yumuşak kaydırılır.

---

## 5. Build ve test sonuçları

| Adım | Komut | Sonuç |
|---|---|---|
| Debug derleme | `./gradlew :app:assembleDebug` | **BUILD SUCCESSFUL** |
| Tüm birim testleri | `./gradlew :app:testDebugUnitTest --rerun-tasks` | **155 test / 0 hata / 0 başarısız** |
| Yeni Rehber testleri | `ReadingGuideTest` | **23 test / 0 hata** |
| Cihaza kurulum | `adb -s RF8T31E6J1J install -r app-debug.apk` | **Success** (veri korundu) |

Yeni testlerin kapsadığı davranışlar: kelime ağırlığı (uzun kelime/noktalama), satır ve plan süresi, WPM'in iki katına çıkmasının süreyi yarıya indirmesi, `consumedWeightAt` ↔ `cursorAt` tutarlılığı, satır geçişlerinde monotonluk, `wordFraction` sürekliliği, boş satırların plana dahil edilmesi, sayfa sonu doygunluğu.

---

## 6. Cihaz testleri (Samsung Galaxy S20 FE — RF8T31E6J1J)

Tüm etkileşimler gerçek `adb shell input` dokunuşlarıyla, doğrulamalar `screencap` + `uiautomator dump` ile yapıldı.

### 6.1 Yeni mod

| # | Senaryo | Sonuç | Kanıt |
|---|---|---|---|
| 1 | Mod seçim sheet'inde "Hareketli Okuma Rehberi" görünüyor | **PASS** | Sheet'te 4. seçenek; dokunulduğunda açılıyor |
| 2 | Ekran açılışı: başlık, renk/kalınlık/parlaklık kontrolleri | **PASS** | `guide_shots_g2_*.png` |
| 3 | Duraklatılmışken çizgi görünür (amber glow + yuvarlak uç) | **PASS** | Satır altında 14 dp stub |
| 4 | Oynatınca çizgi soldan sağa ilerliyor | **PASS** | `guide_run_2.png` |
| 5 | Satır sonunda alt satıra geçiş | **PASS** | `guide_run_4.png` (çizgi yeni satırda) |
| 6 | Sayfa sonunda sonraki sayfaya geçiş | **PASS** | İlerleme 26809 → 26709 → 26609 |
| 7 | Otomatik kaydırma | **PASS** | Metin, okunan satırı takip ederek kaydı |
| 8 | Pause: konum donuyor | **PASS** | Arka arkaya iki ekran görüntüsü birebir aynı konum |
| 9 | Resume: kaldığı yerden devam | **PASS** | Aynı kelimeden devam, sıçrama yok |
| 10 | Hız değişikliği anında uygulanıyor | **PASS** | Ölçüm: 10 sn'de **65 kelime @416 WPM**, **151 kelime @980 WPM** (oran 2.32; beklenen 2.36) |
| 11 | WPM değişince tahmini bitiş süresi güncelleniyor | **PASS** | "1 sa 23 dk" → "35 dk" |
| 12 | Renk değişimi (Amber → Nane) | **PASS** | Çizgi ve seçili buton rengi değişti |
| 13 | Kalınlık 3.0 → 5.5 dp | **PASS** | Etiket ve çizgi kalınlığı güncellendi |
| 14 | Parlaklık %60 → %100 | **PASS** | Glow belirginleşti, etiket güncellendi |
| 15 | Uzun metinde (27.209 kelime) uzun süreli oynatma | **PASS** | 36 sn kesintisiz; takılma/crash yok |
| 16 | Oynatma sırasında kontrol paneli gizleniyor | **PASS** | 3 sn sonra panel kalktı, duraklatınca geri geldi |
| 17 | Ayarların kalıcılığı | **PASS** | Yeniden açılışta seçilen ayarlar korunuyor |

### 6.2 Mevcut modların bozulmadığının doğrulanması

| # | Senaryo | Sonuç | Kanıt |
|---|---|---|---|
| 18 | RSVP: sayfa/kelime/ORP göstergesi doğru | **PASS** | "Sayfa: 15/229", "%5", ORP işaretçisi |
| 19 | RSVP: WPM diyaloğu (+10) ve kalıcılık | **PASS** | 406 → 416, uygulama yeniden açıldığında korundu |
| 20 | Satır Bazlı Okuma: vurgu, kontroller, WPM | **PASS** | Amber satır vurgusu, Biyonik %30, 416 WPM |
| 21 | Satır Bazlı Okuma: oynatma ilerliyor | **PASS** | `pageProgress` 0.0 → 0.29 (log ile doğrulandı), sayaç azaldı |
| 22 | Göz Rehberi: çizgi ve ayarlar | **PASS** | Başlık, satır altı rehber, Rehber Modu / Hareket Biçimi kontrolleri |
| 23 | Okuma konumu korunuyor | **PASS** | Sayfa 15/229 her iki modda da korundu |

### 6.3 Kararlılık

| # | Kontrol | Sonuç |
|---|---|---|
| 24 | `FATAL EXCEPTION` / `ANR in` taraması (tüm oturum) | **Temiz** — hiç kayıt yok |
| 25 | Süreç sürekliliği | Tek PID, yeniden başlama yok |
| 26 | Kullanıcı verisi | Silinmedi; kitaplar, oturumlar ve konumlar korundu |

### 6.4 Test sırasında değiştirilen ve geri alınan ayarlar (şeffaflık)

| Ayar | Önce | Test sırasında | Son durum |
|---|---|---|---|
| WPM | 416 | 416 → 980 → 406 (slider adımı) | **416'ya geri alındı** (diyalog ile +10) |
| Çizgi rengi | Amber | Nane | **Amber'a geri alındı** |
| Kalınlık | 3.0 dp | 5.5 dp | **3.0 dp'ye geri alındı** |
| Parlaklık | %60 | %100 | **%60'a geri alındı** |
| "Anayurt Oteli" konumu | Sayfa 15 civarı | Test boyunca ilerledi | Konum kaydedildi (normal okuma davranışı) |

---

## 7. Bilinen sınırlamalar (Aşama 1)

1. **Kontrol paneli açıkken okunan satır panelin arkasında kalabilir.** Oynatma sırasında panel otomatik gizlendiği için pratikte okumayı engellemez; ancak duraklatılmış durumda panel açıkken alt satırlar örtülebilir. Aynı kök neden (panel yüksekliğinin okuma görünüm alanına yansıtılmaması) **BULGU-6** ile birlikte Aşama 2'de ele alınacaktır.
2. **Guide modu sayfa tabanlıdır:** plan yalnızca o anki sayfa için üretilir; sayfa geçişinde yeniden hesaplanır (ölçüm maliyeti düşük tutuldu).
3. **Tema:** renkler sabit paletlidir; sistem temasına göre otomatik palet seçimi yoktur (koyu tema için ayrı tonlar tanımlı).

---

## 8. Aşama 1 sonucu

Hareketli Okuma Rehberi **geliştirildi, derlendi, birim testleriyle ve gerçek Samsung Galaxy S20 FE cihazında doğrulandı**. Mevcut RSVP, Satır Bazlı Okuma ve Göz Rehberi modları çalışmaya devam ediyor; kullanıcı verisi korundu. Aşama 2'ye (QA bulgularının düzeltilmesi) geçilebilir.
