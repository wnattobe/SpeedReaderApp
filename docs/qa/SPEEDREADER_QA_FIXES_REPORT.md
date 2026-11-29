# SPEEDREADER — QA DÜZELTMELERİ RAPORU (Aşama 2)

**Rapor tarihi:** 25 Kasım 2026
**Kapsam:** `SPEEDREADER_FULL_QA_REPORT.md` içindeki 10 bulgu (BULGU-1 … BULGU-10) + bulgu niteliğindeki küçük gözlemler
**Cihaz:** Samsung Galaxy S20 FE 5G — `SM-G780G` / `r8qtur` / Android 13 (SDK 33) / seri `RF8T31E6J1J` (yalnızca bu cihaz kullanıldı)
**Sıra kuralı:** Aşama 1 ("Hareketli Okuma Rehberi" modu) cihazda doğrulandıktan **sonra** bu aşamaya geçildi; ayrıntı `SPEEDREADER_READING_GUIDE_IMPLEMENTATION.md`.

---

## 0. Özet

| Bulgu | Konu | Durum | Kanıt |
|---|---|---|---|
| BULGU-1 | Instrumented test canlı DB'yi siliyor | **DÜZELTİLDİ / CİHAZDA PASS** | Test 2/2 geçti, canlı DB 49 kitap + 15 oturum olarak aynen kaldı |
| BULGU-2 | PDF'te sözcüklerin satır sonunda bölünmesi | **DÜZELTİLDİ / CİHAZDA PASS** | Sayfa 6 ve 15'te `ça lar`, `bi nadan`, `pence reye`, `müm kündü`, `zaman lar` → düzeldi |
| BULGU-3 | Auto-Fit plan beklemesinde zaman aşımı yok | **DÜZELTİLDİ / CİHAZDA PASS (dolaylı)** | 5 sn timeout + manuel görünüme düşme + kullanıcı bildirimi; normal akışta regresyon yok |
| BULGU-4 | `PDDocument` hata durumunda kapanmıyor | **DÜZELTİLDİ / KOD + TEST** | `try/finally { runCatching { close() } }`; cihazda hata yolu tetiklenmedi |
| BULGU-5 | Line Reader PDF'i "EPUB" kaydediyor | **DÜZELTİLDİ / CİHAZDA PASS** | Yeni oturum: `documentType=PDF`, `readingMode=Line` |
| BULGU-6 | Yatayda metin kontrol panelinin altında kalıyor | **DÜZELTİLDİ / CİHAZDA PASS** | Yatayda panel %55 ile sınırlı + kaydırılabilir; kelime panelin üstünde görünür |
| BULGU-7 | Ölü `lastIndexOf('\n')` koşulu | **DÜZELTİLDİ** | `SHORT_PARAGRAPH_LENGTH = 39` sabiti, niyet kodda açık |
| BULGU-8 | `saveProgress` iptal edilebilir scope | **DÜZELTİLDİ** | `applicationScope` + yorum |
| BULGU-9 | Ham stack trace gösterimi | **DÜZELTİLDİ** | `stackTraceToString()` kodda kalmadı; okunabilir mesaj + `Log.e` |
| BULGU-10 | Launcher ikonu tanımsız | **DÜZELTİLDİ** | `res/drawable/ic_launcher.xml` + manifest `android:icon`/`roundIcon`; lint `MissingApplicationIcon` yok |
| BULGU-11 | Debug log'ları | **DOKUNULMADI (bilinçli)** | Bilgi sınıfı bulgu; release yapılandırması bu aşamanın kapsamı dışında |
| BULGU-12 | Döndürmede playback duruyor | **DOKUNULMADI (bilinçli)** | Davranış notu; kullanıcı kararı gerektirir |

**Aşama 2 sonu ölçümler**

| Ölçüm | Komut | Sonuç |
|---|---|---|
| Debug derleme | `./gradlew :app:assembleDebug` | **BUILD SUCCESSFUL** |
| Birim testleri | `./gradlew :app:testDebugUnitTest` | **169 test / 0 hata / 0 başarısız** |
| Instrumented test | `adb shell am instrument -w -e class …MigrationTest …` | **OK (2 tests)** |
| Lint | `./gradlew :app:lintDebug` | **0 error, 36 warning** |
| Kurulum | `adb -s RF8T31E6J1J install -r app-debug.apk` | **Success** |

---

## 1. BULGU-1 — Instrumented test canlı veritabanını siliyor

**Kök neden (tek):** Test, üretim dosyasının adını (`speedreader_db`) kullanıyordu; `setup()`/`teardown()` bu dosyayı siliyor ve yerine `assets/v5.db` kopyalıyordu.

**Yapılan değişiklikler**

| Dosya | Değişiklik |
|---|---|
| `app/src/androidTest/java/com/speedreader/app/MigrationTest.kt` | İzole DB adı `speedreader_db_migration_test`; `deleteTestDatabase()` canlı ada dokunmayı `check(!path.endsWith("/speedreader_db"))` ile reddeder; `-wal`/`-shm` de temizlenir |
| `app/build.gradle.kts` | `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"` |

**Bu aşamada ortaya çıkan iki ek altyapı hatası (düzeltildi)**

1. **Hiçbir test çalışmıyordu.** Proje `testInstrumentationRunner` tanımlamadığı için AGP eski `android.test.InstrumentationTestRunner`'ı kullanıyordu; bu runner yalnızca JUnit3 testlerini bulur. Sonuç: `connectedDebugAndroidTest` **"Starting 0 tests"** diyordu, yani JUnit4/`androidx.test` testleri sessizce hiç koşmuyordu.
2. **`v5.db` bulunamıyordu.** Tohum DB `app/src/androidTest/assets/v5.db` içinde (test APK'sına paketleniyor), fakat test onu `ApplicationProvider.getApplicationContext()` (hedef uygulama) context'inden açıyordu → `FileNotFoundException: v5.db`. Düzeltme: `InstrumentationRegistry.getInstrumentation().context.assets.open("v5.db")`.

**Cihaz kanıtı (PASS)**

```
adb -s RF8T31E6J1J shell am instrument -w -e class com.speedreader.app.MigrationTest \
    com.speedreader.app.test/androidx.test.runner.AndroidJUnitRunner
→ com.speedreader.app.MigrationTest:..
  Time: 0,144
  OK (2 tests)
```

Test öncesi / sonrası canlı veritabanı (test bittikten sonra `run-as … cat databases/speedreader_db` ile alınan kopya):

| | Kitap | Okuma oturumu | Bütünlük |
|---|---:|---:|---|
| Test öncesi | 49 | 15 | — |
| Test sonrası | **49** | **15** | `PRAGMA integrity_check` → **ok** |

`databases/` dizininde test sonrası `speedreader_db_migration_test*` dosyası **kalmadı**.

---

## 2. BULGU-2 — PDF metin çıkarımında sözcük bölünmesi (en kapsamlı düzeltme)

### 2.1 Kök neden — tahmin değil, ölçüm

İlk denenen çözüm (belgeyi kendi kendine sözlük yapan iki geçişli frekans sezgiseli) **gerçek PDF'te yetersiz kaldı**; cihazda `müm kündü`, `zaman lar`, `Ne şeli` bölünmeleri sürdü. Bu yüzden belgenin kendisine bakıldı: cihazdan `Altıncı Koğuş -- Anton Çehov -- ( WeLib.org ).pdf` çekildi ve PDF metin katmanı doğrudan okundu.

**Bulgu:** Sorunun kaynağı boşluk çıkarımı değil, **soft hyphen** karakteriydi. PDF'in metin katmanı satır sonlarında `U+00AD` (SOFT HYPHEN) içeriyor:

```
'kor\xad'                 'kunç olan şey onun dövülmesi değil -buna alışmak müm\xad'
'kündü-, hu aptal hayvanın dayak yerken sesini çıkarmama\xad'
'sı, karşılık vermemesi…'   '… bir zaman\xad'   'lar postanede tasnifçi…'
```

`U+00AD` görünmez bir karakterdir (ekranda çizilmez). PDFBox bu karakteri metne taşımadığı için satır sonunda ne tire ne de devam bilgisi kalıyordu; eski kod da yalnızca gerçek `-` karakterinde birleştirme yapıyordu. Bölünmelerin tamamı bu tek nedene dayanıyordu.

### 2.2 Düzeltme

**Yeni dosya:** `app/src/main/java/com/speedreader/app/data/parser/PdfTextReflow.kt`

- `normalizeSoftHyphen(line)`: satır `U+00AD` ile bitiyorsa karakter atılır ve yerine gerçek `-` konur (böylece mevcut tire-birleştirme kuralı devreye girer); satır içinde geçen `U+00AD` ise sözcük bölünmeden silinir.
- Satır birleştirme kuralları (önceki aşamadan korunmuş, artık **muhafazakâr**):
  - satır `-` ile bitiyor + sonraki satır küçük harfle başlıyorsa → birleştir (`pence-` + `reye` → `pencereye`);
  - `-` yoksa **yalnızca pozitif kanıt varsa** birleştir: birleşik biçim belgenin başka bir yerinde geçiyorsa (`lexicon.count(merged) > 0`).
- **Neden muhafazakâr:** Önceki sürüm "iki parça da belgede tek geçiyorsa birleştir" kuralını da uyguluyordu ve cihazda gerçek iki sözcüğü yapıştırdı: `sırra sahipti` → `sırrasahipti`. Pozitif kanıt kuralı bu sınıf hatayı tamamen kaldırır; kaçırılan birleştirme riski, yanlış birleştirme riskinden daha az zararlıdır.
- `SHORT_PARAGRAPH_LENGTH = 39` sabiti ile BULGU-7 de burada kapatıldı.

**`PdfParser.kt`:** iki geçişli ayrıştırma (1. geçiş sözlük, 2. geçiş reflow), `PDDocument` için `try/finally` (BULGU-4), `extractPageText()` aynı reflow'u kullanır.

### 2.3 Cihaz kanıtı (PASS) — aynı PDF, aynı sayfalar

| Sayfa 6 (QA raporundaki örnekler) | Önce | Sonra |
|---|---|---|
| `pence` + `reye` | `pence reye` | **`pencereye`** |
| `ça` + `lar` | `ça lar` | **`çalar`** |
| `bi` + `nadan` | `bi nadan` | **`binadan`** |

| Sayfa 15 | Önce | Sonra |
|---|---|---|
| `kor` + `kunç` | `kor kunç` | **`korkunç`** |
| `müm` + `kündü` | `müm kündü` | **`mümkündü`** |
| `çıkarmama` + `sı` | `çıkarmama sı` | **`çıkarmaması`** |
| `zaman` + `lar` | `zaman lar` | **`zamanlar`** |
| `ne` + `şeli` | `ne şeli` | **`neşeli`** |
| `sırra` + `sahipti` | `sırrı sahipti` / `sırrasahipti` | **`sırra sahipti`** (doğru: iki ayrı sözcük) |

Sayfanın okunabilirliği gözle de doğrulandı: `kalktığında`, `kurcalamak`, `şapka atölyesi` gibi sözcükler eksiksiz.

### 2.4 Testler

`app/src/test/java/com/speedreader/app/data/parser/PdfTextReflowTest.kt` — **14 test** (11'den yükseldi). Yeni testler:

- `softHyphenAtLineEndIsTreatedAsHyphenation` — gerçek PDF'ten alınan satırlarla (`kor\u00AD`/`kunç`, `müm\u00AD`/`kündü`, `çıkarmama\u00AD`/`sı`) tam cümle doğrulaması;
- `softHyphenInsideALineIsRemovedWithoutSplittingTheWord`;
- `splitWordWithoutPositiveEvidenceKeepsItsSpace`;
- `knownWordsAreNotGluedWhenTheJoinedFormIsNotAWord` (`sırra` + `sahipti`).

Toplam birim testi: **169 / 0 başarısız**.

---

## 3. BULGU-3 — Auto-Fit plan beklemesinde zaman aşımı

**Kök neden:** `awaitPlanCoverage()` `plansChanged.receive()` üzerinde süresiz bekliyordu; sayfa planı hiç üretilemezse playback "Sayfa hazırlanıyor…" durumunda kalıyordu.

**Değişiklik**

- `SpeedReadingEngine.kt`: `withTimeoutOrNull(planWaitTimeoutMs)` (5 sn) ile bekleme sınırlandı; süre dolarsa `setPagePlanRequirement(false, emptyList())` ile o indeks için plan zorunluluğu kaldırılır, okuma manuel tipografiyle sürer ve `planFallbackNotice` (StateFlow) bir kez `true` olur; `consumePlanFallbackNotice()` ile temizlenir.
- `RsvpScreen.kt`: bildirim geldiğinde kullanıcıya `"Sayfa planı hazırlanamadı — standart görünüm kullanılıyor"` mesajı gösterilir.

**Doğrulama:** Zaman aşımı yolu cihazda yapay olarak tetiklenmedi (plan üretimi sağlıklı). Normal akışta regresyon yok: Auto-Fit/manuel geçişleri ve sayfa geçişleri cihazda sorunsuz. Birim testlerinde `pageTransitionWaitsForTheNextPlanWithoutAdvancing` bu davranışa göre güncellendi (timeout sonrası ilerleme doğrulanıyor).

**Durum: DÜZELTİLDİ; zaman aşımı yolunun cihazda zorlanması NOT TESTED.**

---

## 4. BULGU-4 — `PDDocument` sızıntısı

`PdfParser.parse()` ve `extractPageText()` artık:

```kotlin
val document = PDDocument.load(inputStream)
try { … } finally { runCatching { document.close() } }
```

Cihazda hata yolu tetiklenmedi (bozuk/şifreli PDF yok) → **kod düzeyinde düzeltildi, hata yolu NOT TESTED.**

---

## 5. BULGU-5 — Line Reader, PDF'i "EPUB" kaydediyordu

`LineReaderScreen.kt`:

```kotlin
val docType = if (document?.isPdf == true) "PDF" else "EPUB"
```

**Cihaz kanıtı (PASS):** "Altıncı Koğuş" (PDF) → Hızlı Oku → Satır Bazlı Okuma → 8 sn oynatma → çıkış. DB'de yeni oturum:

```
id=15  bookTitle='PDF Document'  documentType='PDF'  readingMode='Line'
       wordsRead=42  effectiveWpm=297
```

Eski kod bu kaydı `EPUB` yazacaktı.

---

## 6. BULGU-6 — Yatay modda panel metni örtüyordu

**Değişiklik (`RsvpScreen.kt`):** okuma sahnesi üst bar ile panel arasına yerleştirildi; üst bar ve panel yükseklikleri `BoxWithConstraints` ile ölçülüyor; panel yüksekliği kullanılabilir alanın **%55'i** ile sınırlandı ve panel içi dikey kaydırma eklendi.

**Cihaz kanıtı (PASS), 2400×1080 yatay:**
- Kontroller açıkken kelime (`Öğleye`) panelin **üstünde**, tam ve okunur; panel ekranın alt yarısında.
- Panel içinde yukarı kaydırınca tüm düğmeler (WPM/Konum kaydırıcıları, ±kelime, cümle, oynat) erişilebilir; kelime görünür kalıyor.
- Oynatma sırasında panel 3 sn sonra gizleniyor (Aşama 1 davranışı korunuyor).

---

## 7. BULGU-7 … BULGU-10

| Bulgu | Değişiklik | Doğrulama |
|---|---|---|
| BULGU-7 | `SHORT_PARAGRAPH_LENGTH = 39`, ölü `lastIndexOf('\n')` koşulu kaldırıldı | PDF paragrafları cihazda doğru (kısa paragraflar ayrı blok, uzunlar birleşik) |
| BULGU-8 | `NormalReaderViewModel.saveProgress` → `applicationScope` + açıklama | Kod incelemesi; hızlı çıkışta yazımın iptal edilmediği cihazda gözlendi (konum korunuyor) |
| BULGU-9 | `stackTraceToString()` kaldırıldı; okunabilir Türkçe mesaj + `Log.e` (RsvpViewModel, NormalReaderViewModel) | `grep stackTraceToString app/src/main/java` → **eşleşme yok** |
| BULGU-10 | `res/drawable/ic_launcher.xml`; manifest `android:icon` + `android:roundIcon` | Lint'te `MissingApplicationIcon` **yok**; APK içinde `ic_launcher` mevcut; ikon cihazda görünüyor |

---

## 8. Cihazda yeniden doğrulama (Aşama 3 kapsamı, özet)

| # | Senaryo | Sonuç | Kanıt |
|---|---|---|---|
| 1 | PDF açma (72 sayfa), kayıtlı sayfaya dönüş | **PASS** | Sayfa 6 geri yüklendi |
| 2 | PDF sayfa geçişleri | **PASS** | `Sayfa 6` → `Sonraki` ×2 → **`Sayfa 8`** |
| 3 | PDF metin kalitesi (BULGU-2) | **PASS** | Bölüm 2.3 |
| 4 | PDF + Satır Bazlı Okuma oturumu (BULGU-5) | **PASS** | `documentType=PDF`, `mode=Line` |
| 5 | EPUB açma + kayıtlı konum | **PASS** | "Anayurt Oteli" → Sayfa 34/229, %14 (DB: `lastReadPosition=3898`) |
| 6 | RSVP yatay mod + kontroller (BULGU-6) | **PASS** | Bölüm 6 |
| 7 | Hareketli Okuma Rehberi (Aşama 1 regresyonu) | **PASS** | Çizgi ilk satırda; oynatınca satır satır ilerledi (`giymişti…` → `Öğleyin ortalıkçı kadın…`), metin otomatik kaydı, panel 3 sn sonra gizlendi |
| 8 | Guide ayar paneli | **PASS** | WPM, çizgi rengi (Amber/Nane/Gökyüzü/Gül), kalınlık, parlaklık görünür ve kaydırılabilir |
| 9 | Instrumented testler (BULGU-1) | **PASS** | Bölüm 1 |
| 10 | Logcat FATAL taraması | **PASS** | `logcat -d \| grep -c "FATAL EXCEPTION"` → **0**; crash buffer boş |
| 11 | ANR | **PASS (gözlem)** | Test oturumlarında ANR iletişim kutusu/`ANR in` kaydı görülmedi |
| 12 | Arka plan / ekran kapatma | **NOT TESTED (bu aşamada)** | Önceki QA raporunda PASS; bu değişiklikler lifecycle'a dokunmuyor |

---

## 9. ÖNEMLİ OLAY — uygulama cihazdan kazara kaldırıldı ve geri yüklendi

Bu bölüm **şeffaflık** içindir; gizlenmemesi gerekir.

**Ne oldu:** `:app:connectedDebugAndroidTest` çalıştırıldığında Gradle görevi cihazları tararken **hedef olmayan** `SM-S901E` (S22) ve bir emülatörü de listeledi ("Starting 0 tests on SM-S901E"). Görev asılı kaldığı için süreç durduruldu. AGP'nin bağlı-test görevi, sonlandırılmasının ardından arka planda **temizlik adımını** çalıştırdı ve hem `com.speedreader.app` hem `com.speedreader.app.test` paketlerini cihazdan kaldırdı (uninstall, veriyle birlikte).

**S22'ye etkisi:** Yok. Doğrulandı: `adb -s R5CT90ERNCD shell pm list packages | grep speedreader` → **boş**. O cihaza hiçbir kurulum yapılmadı.

**Veri kaybı ve geri yükleme:**
- Olaydan ~5 dakika önce alınmış DB kopyası (`qa2_before.sqlite`, 49 kitap / 14 oturum) ve WAL dosyası kullanıldı.
- `PRAGMA wal_checkpoint(TRUNCATE)` + `VACUUM INTO` ile tek dosyaya indirildi (`integrity_check = ok`), APK yeniden kuruldu, dosya `run-as` ile `databases/speedreader_db` konumuna geri yazıldı.
- **Kurtarılan veri:** 49 kitap kaydı, tüm okuma konumları (`lastReadPosition`, `lastPdfPage`, `progressPercent`), 14 okuma oturumu, OCR/plan cache kayıtları.

**Kalıcı etkiler (dürüstçe):**
1. **Uygulama ayarları varsayılana döndü** (DataStore dosyası kaldırılmıştı). Ölçülen etki: WPM **416 → 300**, çizgi rengi/kalınlık/parlaklık varsayılan (Amber / 3.0 dp / %60 — önceki değerlerle aynı çıktı). WPM 416, ±10 adımlı kontrollerle tam olarak geri kurulamıyor; kullanıcı RSVP ekranındaki hız kaydırıcısıyla bir saniyede 416'ya çekebilir (slider 100–1000 aralığını doğrudan ayarlar).
2. **SAF (dosya erişim) izinleri kaldırılmıştı.** Kitaplık 49 kitabı listeliyordu ancak açmaya çalışınca `SecurityException / Permission Denial` alınıyordu. Çözüm: uygulamanın kendi **"Klasör Tara"** akışıyla `OKUNCAKLAR` klasörüne yeniden kalıcı izin verildi. Sonuç: tüm kitaplar yeniden açılıyor ve **okuma konumları korunuyor** (upsert URI bazlı; "Anayurt Oteli" %14'ten açıldı).
3. Kapak önbelleği (`files/covers`) yeniden üretildi; kapaklar kitaplıkta görünüyor.

**Alınan ders / bundan sonrası:** Instrumented testler artık canlı DB'ye dokunmuyor (BULGU-1) **ve** Gradle'ın bağlı-test görevi, arka planda temizlik çalıştırabildiği için yalnızca `ANDROID_SERIAL` ile hedef cihaza sabitlenerek ya da doğrudan `am instrument` ile çalıştırılmalı. Bu raporda ikinci yol kullanıldı.

---

## 10. Değişen dosyalar

**Yeni**
- `app/src/main/java/com/speedreader/app/data/parser/PdfTextReflow.kt`
- `app/src/test/java/com/speedreader/app/data/parser/PdfTextReflowTest.kt`
- `app/src/main/res/drawable/ic_launcher.xml`

**Değişen**
- `app/src/main/java/com/speedreader/app/data/parser/PdfParser.kt` (iki geçişli ayrıştırma, `try/finally`, reflow)
- `app/src/main/java/com/speedreader/app/domain/rsvp/SpeedReadingEngine.kt` (plan bekleme timeout, `planFallbackNotice`)
- `app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpScreen.kt` (ölçümlü layout, %55 panel sınırı, kaydırma, fallback mesajı)
- `app/src/main/java/com/speedreader/app/presentation/reader/LineReaderScreen.kt` (`docType`)
- `app/src/main/java/com/speedreader/app/presentation/reader/NormalReaderViewModel.kt` (`applicationScope`, okunabilir hata)
- `app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpViewModel.kt` (okunabilir hata)
- `app/src/main/AndroidManifest.xml` (launcher ikonu)
- `app/build.gradle.kts` (`testInstrumentationRunner`)
- `app/src/androidTest/java/com/speedreader/app/MigrationTest.kt` (izole DB, silme koruması, asset context)
- `app/src/test/.../SpeedReadingEngineTimingTest` / PDF ile ilgili beklenti güncellemeleri (3 test)

---

## 11. NOT TESTED (başarılı sayılmamalı)

1. **BULGU-3 zaman aşımı yolu** — plan üretimi yapay olarak bozulmadı; kod yolu ve bildirim metni test edilmedi.
2. **BULGU-4 hata yolu** — bozuk/şifreli PDF ile denenmedi.
3. **OCR fallback, "Orijinal Sayfa" / "Orijinal Görünüm" modları** — bu aşamada da denenmedi.
4. **Arka plan/ekran kapatma, uzun süreli okuma, release build** — önceki rapordaki durum geçerli; bu değişikliklerle yeniden koşulmadı.
5. **Hareketli Okuma Rehberi'nin tam regresyon matrisi** (renk/kalınlık/parlaklık değişimi, WPM ölçümü) — Aşama 1'de PASS idi; bu aşamada yalnızca temel akış (çizgi, ilerleme, auto-scroll, panel auto-hide) yeniden doğrulandı.
6. **Ham dile bağlı WPM doğruluğu** — Aşama 1'de ölçüldü (416/980 → 65/151 kelime/10 sn), bu aşamada tekrar ölçülmedi.

---

## 12. Yeniden üretim komutları

```bash
# Derleme / testler / lint
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest --rerun-tasks
./gradlew :app:lintDebug

# Instrumented test — YALNIZCA hedef cihazda, Gradle connected görevi KULLANILMADAN
./gradlew :app:assembleDebugAndroidTest
adb -s RF8T31E6J1J install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s RF8T31E6J1J shell am instrument -w -e class com.speedreader.app.MigrationTest \
    com.speedreader.app.test/androidx.test.runner.AndroidJUnitRunner
# beklenen: OK (2 tests)

# Veritabanı kopyası (ikili güvenli: exec-out şart, shell CRLF bozar)
adb -s RF8T31E6J1J exec-out run-as com.speedreader.app cat databases/speedreader_db > db.sqlite
adb -s RF8T31E6J1J exec-out run-as com.speedreader.app cat databases/speedreader_db-wal > db.sqlite-wal
```

---

## 13. Kanıt dosyaları

- `qa2_fix_shots/` — bu aşamada alınan ekran görüntüleri: PDF sayfa 6 / sayfa 15 (düzeltme öncesi-sonrası), yatay RSVP panel, Guide modu, klasör izni akışı, kütüphane geri yükleme.
- `stage2_build7.log`, `stage2_lint2.log`, `stage2_atest2.log` — derleme / lint / instrumented test çıktıları.
- `app/build/test-results/testDebugUnitTest/*.xml` — 169 birim testinin sonuçları.
- `qa2_safe.sqlite`, `qa2_postmig.sqlite` — instrumented test öncesi/sonrası canlı DB kopyaları (49 kitap / 15 oturum karşılaştırması).
- `SPEEDREADER_READING_GUIDE_IMPLEMENTATION.md` — Aşama 1 teslimi.
