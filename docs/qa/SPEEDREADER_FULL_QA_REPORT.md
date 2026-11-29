# SPEEDREADER — FULL CODE AUDIT & REAL DEVICE QA

**Rapor tarihi:** 25 Kasım 2026
**Uygulama:** `com.speedreader.app` — SpeedReader (versionCode 1, versionName 1.0, debug build)
**Test cihazı:** Samsung Galaxy S20 FE 5G — `SM-G780G` / `r8qtur` / Android 13 (SDK 33) / build `TP1A.220624.014.G780GXXSHEYJ1` / seri `RF8T31E6J1J`
**Yöntem:** Kaynak kod denetimi + statik analiz + birim testleri + fiziksel cihazda UI otomasyonu (adb) + logcat/performans analizi
**Kaynak kod değişikliği:** **YAPILMADI.** Hiçbir `.kt`, `.xml` veya Gradle dosyası değiştirilmedi. Tüm bulgular yalnızca raporlanmıştır.

> **Önemli ön kabul:** Uygulama bu denetim sırasında hiçbir noktada çökmedi, ANR üretmedi ve süreç (PID 17041) testin başından sonuna kadar hiç yeniden başlamadı.

---

## 1. İncelenen Kaynak Kod Kapsamı

| Alan | Kapsam |
|---|---|
| Toplam Kotlin dosyası (`app/src`) | 104 (85 `main`, 16 `test`, 1 `androidTest`) |
| İncelenen satır (kt + xml, `app/src`) | 18.895 |
| Build yapılandırması | `build.gradle.kts` (kök), `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` |
| Manifest | `app/src/main/AndroidManifest.xml` |
| RSVP çekirdeği | `SpeedReadingEngine.kt` (597), `RsvpChunk.kt` (494), `RsvpPlaybackTiming.kt`, `SmartPauseCalculator.kt`, `ORPCalculator.kt`, `RsvpTypography.kt`, `RsvpPageTypographyPlan`/`EngineConfig` |
| RSVP UI | `RsvpScreen.kt` (1.197), `RsvpViewModel.kt` (178) |
| Reader / Line Reader | `NormalReaderScreen.kt` (708), `NormalReaderViewModel.kt`, `LineReaderScreen.kt` (1.008), `PaginationEngine.kt` (188) |
| Belge işleme | `PdfParser.kt` (236), `PdfOcrService.kt`, `PdfGeometryExtractor.kt`, `EpubParser.kt`, `EpubTextExtractor.kt`, `ParsedDocument.kt` |
| Veri katmanı | `BookDao`, `BookEntity`, `ReadingSessionDao/Entity`, `OcrCacheEntity`, `SpeedReaderDatabase`, `SettingsRepository.kt` |
| Lifecycle / navigasyon | `MainActivity.kt`, `Navigation.kt`, `Screen.kt`, `MainScreen.kt` |
| İstatistik | `ReadingSessionTracker.kt`, `ReadingTimeEstimator.kt` |
| Eğitim modülü | `ExerciseEngine`, 8 strateji sınıfı, `PeripheralLayoutCalculator`, `EyeGuideMotion` (yalnızca statik inceleme) |
| DI | `AppModule.kt`, `TrainingModule.kt`, `SpeedReaderApplication.kt` |

Önceki QA/inceleme raporları (`SPEEDREADER_*REVIEW/QA*.md`, 27 adet) ve kök dizindeki eski log dosyaları (`logcat*.txt`, `crash.log`, `fatal.log`, `build_log.txt`) arşiv niteliğinde kabul edildi; bu denetim **güncel kaynak koda ve güncel cihaz davranışına** dayanır.

---

## 2. Çalıştırılan Testler ve Sonuçları

### 2.1 Birim testleri (JVM)

Komut: `./gradlew :app:testDebugUnitTest --rerun-tasks`
(Cache'lenmiş sonuç kabul edilmedi; tüm testler yeniden koşturuldu.)

**Sonuç: 132 test / 16 sınıf / 0 hata / 0 başarısız / 0 atlanan — PASS**

| Test sınıfı | Test | Fail | Err | Süre |
|---|---:|---:|---:|---:|
| `RsvpLayoutAndChunkingTest` | 53 | 0 | 0 | 0,03 s |
| `EyeGuideMotionTest` | 17 | 0 | 0 | 0,02 s |
| `RsvpIndexingAndSeekTest` | 11 | 0 | 0 | 0,07 s |
| `SpeedReadingEngineTimingTest` | 9 | 0 | 0 | 0,02 s |
| `RsvpGroupTimingTest` | 7 | 0 | 0 | 0,00 s |
| `SmartPauseCalculatorTest` | 7 | 0 | 0 | 0,00 s |
| `ExerciseStrategyTest` | 7 | 0 | 0 | 0,01 s |
| `ReadingProgressTest` | 4 | 0 | 0 | 0,41 s |
| `RsvpAccentColorsTest` | 4 | 0 | 0 | 0,01 s |
| `PeripheralLayoutCalculatorTest` | 4 | 0 | 0 | 0,00 s |
| `ReadingTimeEstimatorTest` | 3 | 0 | 0 | 0,01 s |
| `EpubTextExtractorTest` | 2 | 0 | 0 | 0,06 s |
| `CalendarDayRangeTest` | 1 | 0 | 0 | 0,00 s |
| `DocumentNavigationUriTest` | 1 | 0 | 0 | 0,00 s |
| `ReaderPageTest` | 1 | 0 | 0 | 0,00 s |
| `ExerciseSetupLocationTest` | 1 | 0 | 0 | 0,00 s |

Toplam süre: 2 dk 49 sn. Derleme uyarısı: 1 adet (`PeripheralLayoutCalculatorTest:46` kullanılmayan değişken — test kodu, işlevsel etkisi yok).

### 2.2 Instrumented (androidTest) testleri

**NOT TESTED — bilinçli olarak çalıştırılmadı.**

Nedeni: `app/src/androidTest/java/com/speedreader/app/MigrationTest.kt` içindeki `setup()` metodu **canlı uygulama veritabanını siler**:

```kotlin
val dbPath = context.getDatabasePath("speedreader_db")   // canlı DB
if (dbPath.exists()) { dbPath.delete() }                 // SİLER
context.assets.open("v5.db")...
```
`teardown()` ayrıca tekrar `delete()` çağırır. `adb install -r` sonrası cihazdaki gerçek kütüphane (60+ kitap, 13 okuma oturumu) bu test çalıştırıldığında **yok olurdu**. Kullanıcı verisinin korunması kuralı gereği `connectedDebugAndroidTest` çalıştırılmadı. Bu, aşağıda **BULGU-1 (Yüksek)** olarak raporlanmıştır.

### 2.3 Cihaz üzeri fonksiyonel testler

Ayrıntılar Bölüm 6'da. Özet: 26 senaryo — **21 PASS, 0 FAIL, 5 NOT TESTED**.

---

## 3. Build Sonucu

| Adım | Komut | Sonuç |
|---|---|---|
| Debug derleme | `./gradlew :app:assembleDebug` | **BUILD SUCCESSFUL** (29 s, 39 task) — PASS |
| Test derleme + koşum | `./gradlew :app:testDebugUnitTest --rerun-tasks` | **BUILD SUCCESSFUL** (2 dk 49 sn) — PASS |
| APK | `app/build/outputs/apk/debug/app-debug.apk` | 29.252.503 bayt (~27,9 MiB) |
| Cihaza kurulum | `adb -s RF8T31E6J1J install -r app-debug.apk` | **Success** (streamed install) — PASS |
| Kotlin derleyici uyarısı | — | Yalnızca 1 adet kullanılmayan değişken uyarısı (test kodu) |
| Gradle notu | — | "Deprecated Gradle features… incompatible with Gradle 10" (bilgilendirme, hata değil) |

Kurulum `-r` ile yapıldı; **uygulama verisi korundu** (kütüphane, okuma konumları ve ayarlar kurulum sonrası aynen mevcut).

---

## 4. Statik Analiz Sonucu

Komut: `./gradlew :app:lintDebug`

**Sonuç: 0 error, 37 warning — PASS (hata yok)**

37 uyarının dağılımı:

| Kategori | Adet | Not |
|---|---:|---|
| `GradleDependency` (yeni sürüm mevcut) | 24 | Bakım önerisi; işlevsel risk yok |
| `ModifierParameter` (Compose API hijyeni) | 4 | `BookCardComponents.kt` (3), `ModernSearchBar.kt` (1) |
| Erişilebilirlik / `onTouchEvent` | 4 | `EpubOriginalPageScreen.kt:331` — özel dokunma yönetimi TalkBack ile tam uyumlu değil |
| `OldTargetApi` | 1 | `targetSdk = 34`; cihaz API 33 — uyumluluk modu uyarısı |
| `MissingApplicationIcon` | 1 | Manifest'te `android:icon` yok → sistem varsayılan ikonu kullanılıyor |
| Kullanılmayan alan (`UnusedField`) | 3 | `BookPickerViewModel:24`, `ExerciseSetupViewModel:38`, `LibraryViewModel:33` |
| Diğer (bouncycastle, CustomViewStyleable vb.) | 0–2 | Kütüphane kaynaklı, uygulama kodu değil |

Ek statik gözlem: `ReadingSessionTracker` (singleton) alanları UI thread'inden senkronizasyonsuz güncelleniyor; mevcut kullanımda yarış gözlenmedi ancak sınıf thread-safe değil.

---

## 5. Samsung Galaxy S20 FE Cihaz Doğrulaması

`adb devices -l` iki cihaz gösterdi:

```
R5CT90ERNCD  product:r0qxtur model:SM_S901E   (Galaxy S22 — DOKUNULMADI)
RF8T31E6J1J  product:r8qtur  model:SM_G780G   (Galaxy S20 FE 5G — HEDEF)
```

Hedef cihaz özellikleri (`getprop`):

| Özellik | Değer |
|---|---|
| `ro.product.model` | **SM-G780G** → Galaxy S20 FE 5G ✔ |
| `ro.product.device` | `r8q` |
| `ro.product.manufacturer` | `samsung` |
| `ro.product.name` | `r8qtur` |
| `ro.build.version.release` / `sdk` | Android 13 / 33 |
| `ro.build.display.id` | `TP1A.220624.014.G780GXXSHEYJ1` |

**Cihaz kimliği doğrulandı (PASS).** Kurulum ve tüm testler **yalnızca** `RF8T31E6J1J` üzerinde, `adb -s RF8T31E6J1J` ile yapıldı. Diğer cihaza hiçbir komut gönderilmedi (yalnızca model sorgusu).

---

## 6. Gerçek Cihaz Test Senaryoları ve Sonuçları

Tüm etkileşimler `adb shell input` ile gerçek dokunuş/kaydırma olarak, doğrulamalar `uiautomator dump` (UI ağacı) ve `screencap` (ekran görüntüsü) ile yapıldı. Ekran görüntüleri `qa_audit_shots/` klasöründe.

### 6.1 Kurulum ve açılış

| # | Senaryo | Sonuç | Kanıt / Not |
|---|---|---|---|
| 1 | APK kurulumu | **PASS** | `Success`; veri korundu |
| 2 | Soğuk açılış | **PASS** | `LaunchState: COLD`, `TotalTime: 1221 ms`, crash yok |
| 3 | Ana ekran (kütüphane) yüklenmesi | **PASS** | 60+ kitap, kapaklar, arama/filtre çubuğu, alt navigasyon render edildi |
| 4 | Ekran dönüşü (portre→yatay→portre) | **PASS** | Konum (Sayfa 2/229), %0 ve WPM (456) korundu; crash yok. Ayrıntı: BULGU-6 |
| 5 | Yeniden açılış / süreç sürekliliği | **PASS** | Tüm test boyunca PID **17041** sabit kaldı, süreç ölmedi |

### 6.2 RSVP Mode

| # | Senaryo | Sonuç | Kanıt / Not |
|---|---|---|---|
| 6 | Belge yükleme + kayıtlı konuma dönüş | **PASS** | EPUB kayıtlı konum (1426. kelime) → "Sayfa: 14 / 229", %5, ilk kelime "Arap" (kaynak metnin o noktadaki ilk kelimesi) |
| 7 | Playback başlatma | **PASS** | Sayfa 14→15→17, kelimeler ilerledi ("iki ve üç" → "korkuluklu" → "Zebercet:") |
| 8 | Pause | **PASS** | Dokunuşla durdu; kelime sabit kaldı, kontroller geldi |
| 9 | Resume | **PASS** | Aynı kelimeden devam etti; konum sıçraması yok |
| 10 | Stop / geri dönüş | **PASS** | `Geri` ile Reader ekranına döndü (Sayfa 3/229), playback durdu, ilerleme kaydedildi |
| 11 | Okuma hızı değiştirme | **PASS** | 416 → 456 WPM (4 × +10), başlıkta anında güncellendi ve kalıcı oldu; playback sırasında da uygulanıyor |
| 12 | Kelime geçiş doğruluğu | **PASS** | Ardışık ekran görüntülerinde kelimeler kaynak sırayla ilerledi; atlama/tekrar gözlenmedi |
| 13 | ORP gösterimi | **PASS** | Vurgu harfi (kırmızı) her grupta tek karakter üzerinde, odak işaretçisi (kırmızı çentik) sabit ve metinle çakışmıyor. Örn. "korkuluklu"→**u**, "duyardı."→**a** |
| 14 | Noktalama / duraklama davranışı | **PASS** | Cümle sonlarında (`duyardı.`, `Sarstı.`) belirgin duraklama görüldü — `SmartPauseCalculator` katsayılarıyla tutarlı; 7 birim testi de geçiyor |
| 15 | Cümle atlama (ileri) | **PASS** | "sarstı;" → "Kadın" |
| 16 | Cümle atlama (geri) | **PASS** | "Kadın" → "Sarstı." (içinde bulunulan cümlenin başı) |
| 17 | İleri / geri navigasyon (±10 kelime) | **PASS** | "Kapıyı kapadı," → +10 → "Sarstı." → +10 → "sarstı;" → −10 → "Sarstı." (simetrik) |
| 18 | Konum kaydırıcısı (seek) | **PASS** | %10 → dokunuş %77 (Sayfa 180/229) → kaydırma %99 (Sayfa 228/229) |
| 19 | Belge sonuna ulaşma | **PASS** | %99'dan oynatıldı → 229/229, %100, playback kendiliğinden durdu, crash yok |
| 20 | Belge sonunda tekrar oynatma | **PASS** | Play'e basınca baştan başladı (Sayfa 2/229, %0) — "ölü buton" davranışı yok |
| 21 | Uzun metinde kararlılık | **PASS** | 27.209 kelimelik EPUB'da kesintisiz 18 sn oynatma, sayfa 10→12, takılma/donma yok |
| 22 | Otomatik Sığdır (Auto-Fit) tipografi | **PASS** | Manuel → Otomatik Sığdır; yazı boyutu sayfaya göre uyarlanır (40sp), sayfa planı bekletmesi çalışıyor, "Sayfa hazırlanıyor…" durumu görüldü, sayfa geçişlerinde stall yok |
| 23 | Yatay modda okuma | **PASS** | Kontroller gizliyken metin ve odak işaretçisi doğru; sayfa 3/229 (BULGU-6 ile birlikte değerlendirilmeli) |

### 6.3 Line Reader Mode

| # | Senaryo | Sonuç | Kanıt / Not |
|---|---|---|---|
| 24 | Satırların doğru gösterimi | **PASS** | Paragraflar, satır aralığı, etkin satır vurgusu (amber) doğru |
| 25 | Okuma konumunun korunması | **PASS** | Reader'daki konumdan (Sayfa 3) devam etti |
| 26 | Playback + otomatik satır ilerleme | **PASS** | 456 WPM'de vurgu satır satır ilerledi ve metin otomatik kaydı |
| 27 | Navigasyon (Önceki/Sonraki satır & sayfa) | **PASS** | Kontroller mevcut ve yanıt veriyor (satır/sayfa okları) |
| 28 | Hız ve görüntüleme ayarları | **PASS** | WPM 416/456 doğru yansıdı; Biyonik seviye seçenekleri (%30/%50/%70) mevcut |
| 29 | Uzun metinde performans | **PASS** | 27k kelimelik kitapta akıcı; jank/kasma gözlenmedi |

### 6.4 PDF ve EPUB

| # | Senaryo | Sonuç | Kanıt / Not |
|---|---|---|---|
| 30 | EPUB dosya açma + ayrıştırma | **PASS** | Bölüm başlıkları, paragraflar, 27.209 kelime |
| 31 | PDF dosya açma + ayrıştırma | **PASS** | 72 sayfa, metin modu; kayıtlı sayfa (6/72) doğru geri yüklendi |
| 32 | PDF sayfa geçişleri | **PASS** | "Sonraki" ×2 → 7/72 → 8/72 |
| 33 | PDF RSVP + sayfa gösterge | **PASS** | "Sayfa: 8 / 72", %7, sayfa değişim rozeti ("Sayfa 8") çalışıyor |
| 34 | PDF RSVP sayfa sınırı geçişi | **PASS** | 8→9→10→12 sayfaları akıcı geçildi; stall/crash yok |
| 35 | Okuma konumunun doğruluğu (PDF) | **PASS** | DB'de `lastPdfPage=15`, `progressPercent=20` kalıcı |
| 36 | Metin çıkarım kalitesi | **PASS (uyarı ile)** | Metin okunabilir, ancak bazı sözcükler satır sonunda bölünüyor — **BULGU-2** |
| 37 | OCR fallback | **NOT TESTED** | Taranmış/görüntü PDF gerekiyor; cihazda böyle bir dosya yok ve ayar kapalı. Kodu statik olarak incelendi (mutex, kaynak temizliği, cache) — risk görülmedi |
| 38 | "Orijinal Sayfa" / "Orijinal Görünüm" modları | **NOT TESTED** | Zaman/kapsam sınırı; kod okundu (`PdfOriginalPageScreen`, `EpubOriginalPageScreen`) |

### 6.5 Lifecycle ve arka plan

| # | Senaryo | Sonuç | Kanıt / Not |
|---|---|---|---|
| 39 | Home ile arka plana alma | **PASS** | Playback durdu; gözlemlenmeyen kelime kayması yok |
| 40 | Geri dönüş | **PASS** | Aynı kelime, Sayfa 25/229, %10 korundu; playback duraklamış (beklenen davranış) |
| 41 | Ekranı kapatma (10 sn) + açma | **PASS** | Aynı PID (17041), aynı konum (Sayfa 3/229), aynı WPM; ANR/crash yok |
| 42 | Ekran kilidi açma sonrası etkileşim | **PASS** | Uygulama odakta, kontroller çalışıyor |
| 43 | Veri kaybı kontrolü | **PASS** | Okuma konumu ve oturum istatistikleri DB'ye yazıldı |
| 44 | Uzun süre arka planda bekleme (>10 dk) | **NOT TESTED** | Kapsam dışı |

### 6.6 Performans ve kararlılık

| # | Ölçüm | Sonuç | Değer |
|---|---|---|---|
| 45 | Kare istatistikleri (RSVP oynatma, 25 sn) | **PASS (uyarı ile)** | 300 kare, medyan **8 ms**, p90 **24 ms**, p95 25 ms, p99 26 ms, "Missed Vsync: 0", "Janky frames: 107 (%35,7)" |
| 46 | Bellek (PSS) | **PASS** | Toplam **244 MB**; Dalvik heap 19 MB (kullanılan 13,8 MB), Native heap 54 MB, EGL 42 MB |
| 47 | CPU (kütüphane, boşta) | **PASS** | Uygulama **%1,7** (1,4 user + 0,3 kernel); sistem toplam %11 |
| 48 | ANR | **PASS** | Yok |
| 49 | Crash | **PASS** | Yok |
| 50 | Logcat hata taraması | **PASS** | Uygulamaya ait FATAL/Exception/ANR kaydı yok (Bölüm 7) |

**Kare istatistikleri yorumu:** %35,7 "janky" oranı endişe verici görünse de bağlam önemlidir: RSVP ekranı statik olduğu için 25 saniyede yalnızca ~300 kare üretilir ve bu karelerin neredeyse tamamı **kelime değişim kareleridir**. Kelime değişiminde yeni chunk ölçülüp (textMeasurer) yerleştirilir; p90'ın 24 ms olması 120 Hz bütçesini (8,3 ms) aşar, ancak 456 WPM'de kelime aralığı ~131 ms olduğundan **hiçbir kelime atlanmaz veya gecikmez**. "Missed Vsync: 0" da bunu destekler. Cihazda görsel takılma gözlenmedi. Yine de ileride 800–1000 WPM'de (kelime aralığı ~60–75 ms) bu maliyet sınırlayıcı olabilir.

---

## 7. Logcat İncelemesi

| Kontrol | Komut / kaynak | Sonuç |
|---|---|---|
| Crash buffer | `adb logcat -d -b crash` | **Boş** |
| FATAL EXCEPTION | `logcat -d \| grep "FATAL EXCEPTION"` (her test öncesi `-c` ile temizlenerek) | **Hiç kayıt yok** |
| `AndroidRuntime: E` | aynı | Uygulamaya ait hata yok (yalnızca `uiautomator` aracının `D`/`I` seviyesi başlangıç logları) |
| ANR | `dumpsys dropbox` | **0 kayıt** |
| ANR izleri | `/data/anr/` | Yalnızca `anr_2026-10-09-18-24-49-280` (bu testten ~7 hafta önce, farklı bir oturum; içerik `system` izni gerektirdiği için okunamadı → **uygulamaya atfedilemez**) |
| `IndexOutOfBoundsException` | tüm buffer'lar | Yok |
| `IllegalStateException` | tüm buffer'lar | Yok |
| Coroutine iptal hataları | `CancellationException`/`CoroutineException` | Yok |
| `RsvpScreen`/tipografi hataları | `grep "RsvpScreen"` | Yok (`Log.e("RsvpScreen", …)` hiç tetiklenmedi) |
| Bellek sızıntısı belirtisi | `dumpsys meminfo` tekrarlı ölçüm | Stabil (244 MB PSS), artış eğilimi yok |
| Beklenmeyen lifecycle | `wm_on_*_called` event log | Yalnızca beklenen `pause`/`resume` çiftleri |
| Sistem gürültüsü | `SGM:`, `MdnieScenario`, `rotationForOrientation`, `SemWifiTransportLayerUtils` | **Samsung sistem servisleri** — uygulama hatası değil (`getApplicationCategory` için Play Store'a erişmeye çalışıp 404 alıyor, zararsız) |

**Değerlendirme:** İncelenen log satırlarının hiçbiri SpeedReader kaynaklı bir hata göstermiyor. Bir kez görülen `Choreographer: Skipped 5640 frames` satırı, `uiautomator dump` komutunun sürekli yeniden çizim yapan ekranda "idle" beklemesi sırasında oluştu; aynı anda kelime ilerlemesi kesintisiz sürdüğü için gerçek bir ana iş parçacığı blokajı değil, ölçüm aracı artefaktı olarak değerlendirildi (kare metrikleri `dumpsys gfxinfo` ile ayrıca ve temiz ölçüldü).

---

## 8. Bulunan Hatalar ve Önem Dereceleri

> Hiçbir bulgu uygulamanın **çalışmasını engelleyen** bir kusur değildir. Cihazda crash/ANR/donma üretilmedi. Aşağıdakiler gizli riskler, veri kaybı ihtimalleri ve kalite sorunlarıdır.

### BULGU-1 — Instrumented test canlı veritabanını siliyor
**Önem: YÜKSEK (test altyapısı / veri kaybı riski) · Durum: Tespit edildi, düzeltilmedi (onay bekliyor)**

- **Dosya:** `app/src/androidTest/java/com/speedreader/app/MigrationTest.kt` — `setup()` satır 20-38, `teardown()` satır 40-47
- **Kod:**
  ```kotlin
  val dbPath = context.getDatabasePath("speedreader_db")
  if (dbPath.exists()) { dbPath.delete() }
  ...
  @After fun teardown() { ...; context.getDatabasePath(dbName).delete() }
  ```
- **Nasıl ortaya çıkar:** `./gradlew :app:connectedDebugAndroidTest` (veya Android Studio'da "Run tests") gerçek telefonda çalıştırıldığında, uygulamanın **gerçek kütüphane veritabanı** silinir, yerine `assets/v5.db` kopyalanır ve test sonunda tekrar silinir. Sonuç: tüm kitap listesi, okuma konumları, OCR cache ve okuma oturumları kalıcı olarak kaybolur.
- **Tekrarlama:** Cihazda kütüphane dolu iken `connectedDebugAndroidTest` çalıştır → kütüphane boşalır.
- **Doğrulama:** Bu denetimde bu nedenle **çalıştırılmadı**; kod okunarak tespit edildi.
- **Öneri (uygulanmadı):** Testte ayrı bir DB adı (`speedreader_db_migration_test`) kullanmak veya `Room.inMemoryDatabaseBuilder` + `MigrationTestHelper` ile migration'ı ayrı geçici dosyada doğrulamak.

### BULGU-2 — PDF metin çıkarımında sözcüklerin satır sonunda bölünmesi
**Önem: ORTA (okuma kalitesi) · Durum: Tespit edildi, düzeltilmedi**

- **Dosya:** `app/src/main/java/com/speedreader/app/data/parser/PdfParser.kt` — `buildParagraphsFromLines()` (satır 175-221)
- **Kod (ilgili kısım):**
  ```kotlin
  if (currentText.endsWith("-")) { ... }        // yalnızca TİRE varsa birleştirir
  ...
  else { currentParagraph.append(" ").append(line) }   // aksi halde boşluk ekler
  ```
- **Nasıl ortaya çıkar:** PDF'te bir sözcük satır sonunda tiresiz bölünmüşse (justify/hyphenation veya iki kolonlu düzen), iki parça arasına boşluk konur ve sözcük iki ayrı "kelime" olur.
- **Cihazda gözlenen gerçek örnekler** (Altıncı Koğuş PDF'i, Sayfa 6):
  - `"ça lar"` (doğrusu: *çalar*)
  - `"bi nadan"` (doğrusu: *binadan*)
  - `"pence reye"` (doğrusu: *pencereye*)
- **Etki:** RSVP'de bozuk token'lar tek tek gösterilir; kelime sayısı/okuma süresi tahmini şişer (bu kitap için 17.280 kelime). Crash yok.
- **Tekrarlama:** Aynı PDF'i Metin modunda aç, Sayfa 6 → yukarıdaki parçalar görünür.
- **Öneri (uygulanmadı):** Satır birleştirmede "satır sonu küçük harf + sonraki satır küçük harf ile başlıyor + önceki satır sözlükte yok" gibi bir sezgisel kural veya `PDFTextStripper.setSortByPosition` ile birlikte kelime düzeyinde reflow.

### BULGU-3 — Auto-Fit sayfa planı beklemesinde zaman aşımı yok
**Önem: ORTA-DÜŞÜK (potansiyel kilitlenme) · Durum: Tespit edildi, düzeltilmedi**

- **Dosya:** `SpeedReadingEngine.kt` — `awaitPlanCoverage()` (satır ~430-450) ve `RsvpScreen.kt` plan üretimi (`runCatching { measureRsvpPagePlan(...) }`, satır ~330-360)
- **Mekanizma:** Sayfa planı üretilemezse `measureRsvpPagePlan` hatası loglanır ve `null` döner; `setTypographyPlans` çağrılmaz. `awaitPlanCoverage` ise `plansChanged.receive()` üzerinde **süresiz** bekler:
  ```kotlin
  while (isActive && _isPlaying.value && needsPlanFor(index) && !hasPlanCoverage(index)) {
      plansChanged.receive()
  }
  ```
- **Nasıl ortaya çıkar:** "Otomatik Sığdır" modunda, belirli bir sayfa için ölçüm sürekli istisna atarsa (ör. bozuk font/çok büyük chunk) playback o sayfada kalıcı olarak "Sayfa hazırlanıyor…" durumunda bekler. Kullanıcı modu değiştirince kurtulur; crash yoktur.
- **Cihazda:** Tetiklenmedi (planlar başarıyla üretildi), ancak kod yolu gerçek bir "sonsuz bekleme" ihtimali içeriyor.
- **Öneri (uygulanmadı):** `withTimeoutOrNull` ile sınır + plan üretilemezse Manuel tipografiye düşme.

### BULGU-4 — `PDDocument` hata durumunda kapatılmıyor (native bellek sızıntısı)
**Önem: DÜŞÜK-ORTA · Durum: Tespit edildi, düzeltilmedi**

- **Dosya:** `PdfParser.kt` — `parse()` satır 44-110 ve `extractPageText()` satır 113-152
- **Kod:** `val document = PDDocument.load(inputStream)` takip eden döngüde `stripper.getText(document)` herhangi bir nedenle istisna atarsa `document.close()` **çalışmaz** (`finally` yok).
- **Etki:** Bozuk/şifreli PDF'lerde native bellek açığı birikir; tekrar tekrar denemede OOM riski (crash değil, GC baskısı).
- **Cihazda:** Tetiklenmedi.
- **Öneri (uygulanmadı):** `document.use { … }` veya `try/finally { document.close() }`.

### BULGU-5 — Line Reader, PDF belgelerini "EPUB" olarak kaydediyor
**Önem: DÜŞÜK (istatistik doğruluğu) · Durum: Tespit edildi, düzeltilmedi**

- **Dosya:** `LineReaderScreen.kt` — `val docType = "EPUB" // LineReader mostly used for EPUBs, but could be PDF`
- **Etki:** PDF bir kitap Satır Bazlı Okuma / Göz Rehberi modunda okunursa, `reading_sessions.documentType` yanlışlıkla `EPUB` yazılır; İstatistik ekranındaki belge türü dağılımı bozulur.
- **Doğrulama:** Cihazda EPUB ile test edildiğinde `documentType=EPUB` doğru kaydedildi (13 oturum, ör. RSVP/PDF 1836 kelime @ 379 WPM). PDF + Line kombinasyonu denenmedi; bulgu koddan kesindir.

### BULGU-6 — Yatay modda kontroller açıkken okuma metni kontrol panelinin altında kalıyor
**Önem: DÜŞÜK (görsel/UX) · Durum: Cihazda doğrulandı, düzeltilmedi**

- **Dosya:** `RsvpScreen.kt` — üst düzey `Box` + sabit `height(200.dp)` metin alanı + `Alignment.BottomCenter` kontrol paneli (`Color.Black.copy(alpha = 0.9f)`)
- **Nasıl ortaya çıkar:** RSVP ekranında cihazı yataya çevir; genişlik 2400, yükseklik 1080 olur. Alt kontrol paneli (WPM satırı + 2 kaydırıcı + 5 buton) ekran yüksekliğinin büyük kısmını kaplar ve metin panelin **arkasında** kalır (`qa_audit_shots/12_rotated.png`).
- **Etki:** Kontroller gizlenince (oynatma sırasında 3 sn sonra) metin normal ve okunur (`qa_audit_shots/15_landscape_play3.png`). Yani okuma engellenmiyor; yalnızca kontroller açıkken metin görünmüyor.
- **Tekrarlama:** RSVP → yatay mod → ekrana dokun (kontroller görünür) → metin panelin altında.

### BULGU-7 — Ölü kod / yanıltıcı koşul: paragraf uzunluğu kontrolü
**Önem: BİLGİ (mantık kokusu) · Durum: Tespit edildi**

- **Dosya:** `PdfParser.kt` — `buildParagraphsFromLines()`:
  ```kotlin
  if (currentText.length - currentText.lastIndexOf('\n') < 40) { ... }
  ```
- `currentParagraph` hiçbir zaman `'\n'` içermez; `lastIndexOf('\n')` daima `-1` döner. Koşul fiilen `currentText.length + 1 < 40`, yani "paragraf 39 karakterden kısa mı". Davranış kazara doğru sonucu veriyor ama niyet kodda görünmüyor; ileride biri `\n` eklediğinde sessizce bozulur.

### BULGU-8 — `NormalReaderViewModel.saveProgress` iptal edilebilir scope kullanıyor
**Önem: DÜŞÜK · Durum: Tespit edildi**

- **Dosya:** `NormalReaderViewModel.kt` — `saveProgress()` içinde `viewModelScope.launch { … }`
- **Karşılaştırma:** `RsvpViewModel.saveProgress()` aynı sorunu bilinçli olarak `applicationScope` ile çözmüş ve kodu yorumla belgelemiştir ("viewModelScope is cancelled before onCleared()…").
- **Etki:** Reader ekranından hızlıca çıkıldığında son ilerleme yazımı iptal edilebilir. Etki sınırlı, çünkü sayfa değişimlerinde de kayıt yapılıyor.

### BULGU-9 — Ayrıştırma hatasında kullanıcıya ham stack trace gösteriliyor
**Önem: DÜŞÜK (UX) · Durum: Tespit edildi**

- **Dosya:** `RsvpViewModel.kt` — `_errorMessage.value = e.stackTraceToString()`; `NormalReaderViewModel.kt` aynı desen.
- **Etki:** Bozuk bir dosyada kullanıcı yüzlerce satır teknik iz ile karşılaşır (`RsvpScreen` hata görünümü). Crash değil.

### BULGU-10 — Launcher ikonu tanımlı değil
**Önem: DÜŞÜK (marka/dağıtım) · Durum: Tespit edildi (Lint `MissingApplicationIcon`)**

- **Dosya:** `AndroidManifest.xml` — `<application>` içinde `android:icon` yok. Uygulama sistemin varsayılan Android ikonuyla görünüyor.

### BULGU-11 — Üretim yolunda debug log'ları
**Önem: BİLGİ · Durum: Tespit edildi**

- `NormalReaderViewModel.kt`: `Log.d("EPUB_DEBUG", …)`, `Log.d("PDF_DEBUG", …)`. Release build'de de derlenir; gürültü ve küçük bilgi sızıntısı.

### BULGU-12 — Döndürmede playback duruyor (davranış notu)
**Önem: BİLGİ · Durum: Cihazda doğrulandı**

- **Dosya:** `RsvpScreen.kt` — `DisposableEffect(Unit) { onDispose { viewModel.engine.pause(); viewModel.saveProgress() } }`
- Aktivite yeniden oluşturulduğunda (ekran döndürme) composition dispose edilir ve motor duraklatılır. `ON_PAUSE` gözlemcisindeki `isChangingConfigurations` istisnası bu yüzden fiilen devreye girmiyor. Sonuç: döndürmeden sonra kullanıcı Play'e basmalı. Hata değil, ancak "konfigürasyon değişiminde okumaya devam" beklentisiyle çelişebilir.

### 8.1 İncelenip **sağlam** bulunan kritik alanlar

| Alan | Değerlendirme |
|---|---|
| Play/Pause/Stop yarış durumu | `play()`, `pause()`, `togglePlayPause()` `@Synchronized`; `readingJob === job` kontrolü `finally` içinde aynı monitörde → pause+play sonrası eski döngü yeni işi durduramıyor. **Doğru.** |
| Document/generation atomikliği | `DocumentState(document, generation)` tek `@Volatile` değerde; chunk ile belge kimliği asla karışmıyor. **Doğru.** |
| Ayar değişiminin playback ile yarışı | `EngineConfig` tek immutable snapshot olarak her adımda okunuyor; WPM/chunk modu karışması imkânsız. **Doğru.** |
| Grup zamanlama (resume / WPM değişimi) | `RsvpGroupTiming` kalan süreyi dondurup yeniden ölçekliyor; `@Synchronized`, askıya alma noktası yok. **Doğru, 7 birim testi geçiyor.** |
| Chunk sürekliliği (tiling) | `RsvpChunk.init` `words.size == end-start` invariant'ını `require` ile zorluyor; indeks boşluklarında `firstWordIndexAtOrAfter` ile güvenli başlangıç. **Doğru.** |
| Belge normalizasyonu | `ParsedDocument.normalized()` boşluklu indeksleri kapatıyor, paragraf sonlarını yeniden eşliyor; sıfır maliyetli hızlı yol var. **Doğru.** |
| Kelime arama performansı | `nonEmptySections` + ikili arama → O(log n) bölüm bulma (satır başına lineer tarama yok). **Doğru.** |
| Cümle sınırı tutarlılığı | `RsvpChunkManager.isSentenceEnding` (kısaltma beyaz listesi + tırnak/parantez) hem chunker hem cümle atlama tarafından paylaşılıyor. Cihazda ileri/geri simetrisi doğrulandı. **Doğru.** |
| ORP / optik merkezleme | `determineAnchor` + `findOpticalFocalIndex`; grapheme cluster koruması (`BreakIterator`), beyaz boşluğa oturmayan `findSafeNonWhitespaceOffset`. Cihazda tüm gruplarda tek karakter vurgusu, işaretçiyle çakışma yok. **Doğru.** |
| Belge sonu davranışı | `index >= totalWords` → pause; `play()` tekrarında baştan başlama. Cihazda %100'de doğrulandı. **Doğru.** |
| Bellek yönetimi (OCR) | `PdfOcrService` mutex + `finally` içinde bitmap/page/renderer/PFD temizliği; 2× ölçek (RAM dostu). **Doğru.** |
| Lifecycle | `ON_PAUSE`'da motor duraklatma, `ON_RESUME`'da oturum devamı, `DisposableEffect` ile observer temizliği, `repeatOnLifecycle(STARTED)` ile plan üretimi. Cihazda doğrulandı. **Doğru.** |
| UI thread kullanımı | Ağır işler (`Dispatchers.IO` ayrıştırma, `Dispatchers.Default` sayfa ölçümü), `ensureActive`/`yield` ile iş birimi bölme, okuma süresi tahmininin 50 kelimede bir "bucket" ile sınırlanması. **Doğru.** |

---

## 9. Performans ve Kararlılık Değerlendirmesi

| Metrik | Değer | Değerlendirme |
|---|---|---|
| Soğuk açılış | 1.221 ms | İyi (Compose + Hilt + Room/DataStore ilk yüklemesi) |
| Bellek (PSS) | 244 MB (Dalvik 19 MB, Native 54 MB, EGL 42 MB) | Normal; sızıntı eğilimi yok |
| CPU (boşta, kütüphane) | %1,7 | İyi |
| Kare medyanı (oynatma) | 8 ms | 120 Hz'de bütçe sınırında; kabul edilebilir |
| Kare p90 (oynatma) | 24 ms | Kelime geçiş kareleri; 456 WPM'de algılanabilir takılma yok |
| Missed Vsync | 0 | Mükemmel |
| ANR | 0 | Mükemmel |
| Crash | 0 | Mükemmel |
| Süreç sürekliliği | Tek PID (17041), tüm test boyunca | Mükemmel |
| Uzun metin (27.209 kelime) | Kesintisiz oynatma, sayfa geçişleri akıcı | İyi |
| PDF (72 sayfa) | Açma, sayfa geçişi, RSVP geçişleri akıcı | İyi |

**Genel:** Uygulama bu cihazda kaynak tüketimi açısından sağlıklı. Tek ölçülebilir zayıflık, kelime geçiş karelerinin p90'ının 24 ms olması; bu, çok yüksek WPM'lerde (≥800) ileride sınırlayıcı olabilir.

---

## 10. Test Kapsamı Dışında Kalan Konular

Aşağıdakiler **test edilmedi** ve raporda başarılı sayılmamalıdır:

1. **Instrumented testler** (`MigrationTest`) — canlı DB'yi sildiği için bilinçli olarak çalıştırılmadı (BULGU-1).
2. **OCR fallback** — taranmış PDF yok, ayar kapalı; yalnızca kod incelemesi yapıldı.
3. **"Orijinal Sayfa" (PDF) ve "Orijinal Görünüm" (EPUB) modları** — UI üzerinden denenmedi.
4. **Göz Rehberi (EyeGuide) modu** — yalnızca `EyeGuideMotion` birim testleri (17 test) geçti; cihazda UI testi yapılmadı.
5. **Hızlı Okuma Eğitimi modülü** (8 egzersiz türü, `ActiveExerciseScreen`, `BookPicker`) — kapsam dışı.
6. **İstatistik ekranı UI** — yalnızca DB'ye yazılan oturum kayıtları doğrulandı (13 oturum; RSVP/PDF 1.836 kelime @ 379 WPM).
7. **Ayarlar ekranı** — yalnızca RSVP hız/yazı boyutu alt kümesi kullanıldı.
8. **Uzun süreli (>1 saat) kesintisiz okuma** ve **uzun süre arka planda bekleme**.
9. **Tam kitap baştan sona okuma** — belge sonu davranışı %99'a seek edilerek doğrulandı, 27k kelimenin tamamı baştan okunmadı.
10. **Çoklu eşzamanlı belge / çoklu pencere / split-screen**, **geri tuşu tahmini (predictive back)**, **erişilebilirlik servisleri (TalkBack)**, **font ölçeği değişimi (sistem yazı boyutu)**, **koyu/açık tema geçişleri**.
11. **Gerçek okuma hızı doğruluğu** (kelime/dakika ölçümü) — yalnızca görsel ilerleme doğrulandı.
12. **Release build / R8 / imzalı APK** — yalnızca `debug` derlemesi test edildi.
13. **Diğer cihazlar** — Galaxy S22 (`R5CT90ERNCD`) kasıtlı olarak kullanılmadı.

---

## 11. Nihai Kalite Değerlendirmesi

**Sonuç: Mevcut sürüm, test edilen kapsamda çalışır ve kararlıdır. Kritik (bloke edici) hata bulunmadı.**

Kanıt özeti:

- **132/132 birim testi geçti** (RSVP motoru, chunking, ORP, zamanlama, indeksleme, EPUB çıkarımı, eğitim stratejileri).
- **Debug build ve lint temiz**: 0 hata, 37 uyarı (24'ü yalnızca bağımlılık sürüm önerisi).
- **Samsung Galaxy S20 FE 5G (SM-G780G)** kimliği doğrulandı; kurulum veri kaybı olmadan başarılı.
- **RSVP çekirdeği cihazda uçtan uca doğrulandı**: oynat/duraklat/devam, ±10 kelime, cümle ileri/geri, hız değişimi (canlı), ORP vurgusu, akıllı duraklama, konum kaydırıcısı, belge sonu (%100) ve baştan başlama, PDF RSVP ve sayfa sınırı geçişleri, Auto-Fit tipografi.
- **Line Reader** cihazda doğrulandı: satır vurgusu, otomatik kaydırma, hız.
- **PDF ve EPUB** açma/ayrıştırma/sayfa geçişleri ve konum kalıcılığı doğrulandı.
- **Lifecycle sağlam**: arka plan, ekran kapatma/açma ve döndürme sonrası konum korunuyor; süreç ölmüyor; veri kaybı yok.
- **Logcat temiz**: FATAL, ANR, IndexOutOfBounds, IllegalStateException, coroutine iptal hatası yok.
- **Performans makul**: 244 MB PSS, boşta %1,7 CPU, medyan 8 ms kare, 0 missed vsync.

Bununla birlikte **"tamamen problemsiz" demek için yeterli değildir**. Çünkü:

1. **BULGU-1 (Yüksek)** gerçek bir veri kaybı tuzağıdır: instrumented testleri bu telefonda çalıştırmak kütüphaneyi siler. Bu, "testler geçiyor" ifadesini tehlikeli hale getirir.
2. **BULGU-2 (Orta)** PDF okuma kalitesini doğrudan etkiliyor ve cihazda tekrar üretildi (`"ça lar"`, `"bi nadan"`, `"pence reye"`).
3. **BULGU-3 (Orta-Düşük)** Auto-Fit modunda teorik bir sonsuz bekleme yolu var.
4. Bazı ana özellikler (OCR, Orijinal Sayfa/Görünüm modları, Göz Rehberi, eğitim modülü, istatistik UI) bu denetimde **hiç çalıştırılmadı**; bunlar için "sorunsuz" iddiası kurulamaz.

**Önerilen sıralama (onay verilirse):** BULGU-1 → BULGU-2 → BULGU-3 → BULGU-4. Diğerleri kozmetik/bakım sınıfındadır.

---

## Ek A — Testin Kullanıcı Verisi Üzerindeki Etkileri (şeffaflık)

Test sırasında okuma akışını doğrulamak için gerçek kitaplarda gezinildi. **Hiçbir veri silinmedi, hiçbir ayar sıfırlanmadı, uygulama verisi temizlenmedi.**

| Etki | Önce | Sonra | Not |
|---|---|---|---|
| "Anayurt Oteli" (EPUB) konumu | 1.426. kelime, %5 | 223. kelime, %1 | Konum kaydırıcısı testleri (seek/100%/baştan başlama) nedeniyle değişti. Geri alınmadı — istersen orijinal konuma (`lastReadPosition=1426`) döndürebilirim |
| "Altıncı Koğuş" (PDF) konumu | Sayfa 6/72, %8 | Sayfa 15/72, %20 | PDF sayfa geçişi ve RSVP testleri nedeniyle ilerledi |
| RSVP hızı (WPM) | 416 | 456 → **416'ya geri alındı** | Test sırasında 456 yapıldı, sonra 4× "Azalt" ile 416'ya dönüldü |
| Yazı boyutu modu | Manuel, 44sp | Otomatik Sığdır → **Manuel, 44sp'ye geri alındı** | Auto-Fit testi sonrası eski değere dönüldü |
| Okuma oturumları | 9 kayıt | 13 kayıt | Test sırasındaki okumalar istatistiklere eklendi (doğal davranış) |
| Döndürme ayarları | Kullanıcı tercihi | Geçici olarak sabitlendi → **`accelerometer_rotation=1` geri yüklendi** | Test sonunda eski haline getirildi |

## Ek B — Yeniden üretim komutları

```bash
# Derleme / test / lint
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest --rerun-tasks
./gradlew :app:lintDebug

# Cihaz doğrulama (yalnızca hedef cihaz)
adb devices -l
adb -s RF8T31E6J1J shell getprop ro.product.model          # SM-G780G bekleniyor
adb -s RF8T31E6J1J install -r app/build/outputs/apk/debug/app-debug.apk

# Log / performans
adb -s RF8T31E6J1J logcat -d -b crash
adb -s RF8T31E6J1J shell dumpsys gfxinfo com.speedreader.app
adb -s RF8T31E6J1J shell dumpsys meminfo com.speedreader.app
adb -s RF8T31E6J1J shell dumpsys dropbox | grep -c com.speedreader.app

# DİKKAT: AŞAĞIDAKİ KOMUT CANLI VERİTABANINI SİLER (BULGU-1)
# ./gradlew :app:connectedDebugAndroidTest
```

## Ek C — Kanıt dosyaları

- `qa_audit_shots/` — 20+ cihaz ekran görüntüsü (açılış, RSVP, Line Reader, PDF, yatay mod, Auto-Fit, sayfa geçişleri)
- `qa_build.log`, `qa_test.log`, `qa_lint.log` — build/test/lint çıktıları (`*_EXIT=0`)
- `app/build/reports/lint-results-debug.{txt,html,xml}` — lint raporu
- `app/build/test-results/testDebugUnitTest/*.xml` — birim test sonuçları
- `qa_device_db.sqlite`, `qa_db2.sqlite` (+ `-wal`) — test öncesi/sonrası veritabanı kopyaları (karşılaştırma için)
