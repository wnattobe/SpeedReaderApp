# SpeedReader Android — QA Denetim Raporu

## Özet

- **Build:** `:app:assembleDebug` başarılı.
- **Unit test:** `:app:testDebugUnitTest` başarılı; 12 test paketi, **88 test / 0 başarısız / 0 hata / 0 atlanan**.
- **Lint:** `:app:lintDebug` başarılı (lint hatası yok); 34 uyarı ve 6 bilgilendirme kaydı.
- **Gerçek cihaz:** Samsung Galaxy S22 (`SM-S901E`, 1080×2340, 480 dpi), Android 16 / API 36 üzerinde kurulu uygulama açıldı ve temel akışlar incelendi. İkinci cihaz ADB’de bağlı görünüyordu ancak bu rapordaki doğrulamalarda kullanılmadı.
- **Stabilite gözlemi:** İnceleme sırasında uygulama için fatal exception görülmedi. Bu gözlem uzun süreli/yoğun kullanım testinin yerine geçmez.
- **Kod değişiklikleri:** Bu QA turunda yeni uygulama kaynak kodu değişikliği yapılmadı. Daha önce çalışma alanında bulunan değişiklikler korunmuştur.

## İncelenen alanlar

Compose ekranları ve navigasyon; kitaplık, PDF/EPUB ayrıştırma ve okuma; RSVP ve satır bazlı okuma; göz egzersizleri, egzersiz kaynağı/konum seçimi; ayarlar; Room/DataStore ve belge içerik sağlayıcısı incelendi. Kaynakta TODO/FIXME araması sonuç vermedi.

Depo kökünde `.git` bulunmadığından branch, çalışma ağacı durumu, diff ve `git diff --check` ile değişiklik sahipliği doğrulanamadı. Bu nedenle mevcut kullanıcı değişikliklerinin Git üzerinden karşılaştırması mümkün değildi; dosyalar geri alınmadı.

## Gerçek cihaz testleri

### Başarılı gözlemler

- **Kitaplık/navigasyon:** Ana sekmeler, kitaplık listesi ve EPUB/PDF filtreleri açıldı. Kitaplık, uygulama yeniden açıldıktan sonra da mevcut kitapları gösterdi.
- **EPUB normal okuma:** Kütüphanedeki EPUB açıldı; Türkçe kitap metni gösterildi ve sayfa/konum bilgisi görüldü.
- **PDF/OCR:** PDF kitap açıldı. Cihazdaki OCR test PDF’si için dönüşüm durumu `COMPLETED`, ilerleme `100%` olarak görüntülendi ve çıkarılan metin inceleme ekranında gösterildi. Bu, OCR’lı bu örnek PDF’nin akışını doğrular; tüm PDF çeşitlerini kapsamaz.
- **EPUB → WIDTH EXPANSION, rastgele bölüm:** Egzersiz kurulumunda kitap kaynağı seçildi, EPUB kitap seçildi, rastgele bölüm konumu oluşturuldu ve WIDTH EXPANSION başlatıldı. Egzersiz ekranında kitaptan alınmış içerik gösterildi; 30 saniyelik oturum 66 tur ve 790 WPM ile tamamlandı. Bu, rastgele konumdan gerçek cihazda egzersiz başlatma/doğru içerik akışının kanıtıdır.
- **Visual Search:** Önceki cihaz kontrolünde seçeneklerin sabit alt kontrollere çarpmadığı, yanıtsız turda doğru cevabın gösterildiği ve turun ilerlediği gözlendi.
- **Peripheral Vision:** Önceki cihaz kontrolünde kitap seçimi, egzersiz kurulumu ve çalışan egzersiz ekranı gözlendi.
- **Satır bazlı okuma:** Kullanıcı tarafından sağlanan ekran görüntüleri duraklatılmış ve oynatılan ekranları gösteriyor. Görüntüler hareketli/aktif satır görünümünü destekliyor; tek başına sayfa sonuna geçişi kanıtlamıyor.

### Henüz doğrulanmayan cihaz akışları

- **EPUB → WIDTH EXPANSION, Baştan:** Kurulumda varsayılan konumun “Baştan” olduğu görüldü; fakat bu ayarla egzersizin başlangıçtan metin gösterdiği ayrı bir oturumda kesinleştirilemedi. Rastgele bölüm testi başarılıdır, başlangıç testi değildir.
- **RSVP playback:** Farklı uzunluk/genişlikte ardışık kelime gruplarının gerçek cihazdaki hizası ve oynatma sürekliliği bu QA turunda doğrulanmadı.
- **Satır okuyucuda otomatik sayfa sınırı:** Başka sayfaya otomatik geçiş gerçek cihazda sonuna kadar izlenip teyit edilemedi. Kod ve unit test incelemesi bu cihaz doğrulamasının yerine geçmez.
- **Tüm egzersiz türleri:** Her egzersiz türü, zorluk seviyesi, kaynak ve süre kombinasyonu tek tek cihazda denenmedi.
- **PDF’den egzersiz başlatma, ayar değişikliklerinin yeniden başlatma sonrası kalıcılığı, düşük ekran boyutu/inset, erişilebilirlik ve uzun süreli kararlılık:** Kapsamlı biçimde test edilmedi.

## Otomatik doğrulamalar

Çalıştırılan komut:

```text
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --rerun-tasks
```

Sonuç `BUILD SUCCESSFUL`; üç görev grubu da tamamlandı. Debug APK üretildi: `app/build/outputs/apk/debug/app-debug.apk` (yaklaşık 29,2 MB). Unit test raporları `app/build/reports/tests/testDebugUnitTest/`, lint raporu `app/build/reports/lint-results-debug.html` altındadır.

### Lint özeti

Lint işlemi başarısız olmadı; toplam 34 uyarı ve 6 bilgilendirme kaydı raporlandı. Başlıca kategoriler:

- Hedef SDK 34 uyarısı (güncel cihaz API 36).
- Android 14+ kısmi fotoğraf erişimi uyarısı.
- 16 bağımlılık güncellik uyarısı.
- EPUB WebView için JavaScript etkinliği ve dokunma/erişilebilirlik uyarıları.
- Eksik uygulama ikonu ve bazı Compose modifier parametre uyarıları.
- `TrustAllX509TrustManager` uyarıları Gradle önbelleğindeki `org.bouncycastle:bcpkix-jdk15to18:1.72` JAR’ına işaret ediyor; uygulama kaynaklarında karşılık gelen bir trust manager tanımı bulunamadı. Bu, bağımlılık düzeyinde ayrıca değerlendirilmesi gereken uyarıdır.

Derleme sırasında ayrıca kullanılmayan parametre/değişkenler ve eski Compose ikon API’leri için Kotlin uyarıları görüldü. Gradle 10 ile uyumsuz olabilecek deprecation uyarısı da çıktı.

## Çalışma alanında mevcut iyileştirmeler

Aşağıdaki değişiklikler bu QA turundan önce çalışma alanında mevcuttu ve korunmuştur:

- RSVP hizalamasında varsayılan öbek merkezi seçeneği ve odak harfi alternatifi.
- Satır okuyucuda kelime ağırlıklı ilerleme, aktif satıra kaydırma ve sayfa değişiminde oynatma durumunun sıfırlanması.
- EPUB için paylaşılan HTML metin çıkarımı ve okunabilir spine bölümlerinden konum seçimi.
- Egzersiz içeriği yüklenemediğinde örnek metinle sessizce devam etmek yerine açıklayıcı hata gösterimi.
- Egzersiz zorluğu/progresyonu, Visual Search yanıtsız tur geri bildirimi ve Peripheral Vision merkez metni ölçümüne yönelik düzeltmeler.

Bu regresyon testleri unit-test paketine dahildi; toplam 88 testin tamamı geçti. Bununla beraber yukarıdaki cihazda doğrulanmayan akışlar ayrıca cihaz testine ihtiyaç duyar.

## Sonuç ve önerilen takip

Build ve unit-test durumu temiz; test edilen EPUB rastgele bölüm egzersizi, EPUB normal okuma ve örnek OCR’lı PDF akışları cihazda çalıştı. Bu sonuçlar tüm uygulamanın veya tüm cihaz akışlarının eksiksiz QA’dan geçtiği anlamına gelmez.

Kalan öncelikli cihaz kontrolleri: (1) WIDTH EXPANSION’ı EPUB’un başlangıcından başlatmak ve ilk gösterilen içeriği doğrulamak, (2) RSVP’de art arda farklı uzunluktaki grupları izlemek, (3) satır okuyucuyu sayfa sonuna kadar oynatıp otomatik geçişi doğrulamak, (4) kalan egzersiz türlerini ayrı ayrı çalıştırmak. Ayrıca hedef SDK/izin ve EPUB WebView güvenlik/erişilebilirlik lint uyarıları ürün gereksinimleri bağlamında incelenmelidir.

## Phase 2 — odaklı regresyon ve uyarı incelemesi

Bu bölüm ilk QA bulgularını değiştirmeden, takip denetiminin sonuçlarını kaydeder. Durumlar test edilen kapsamla sınırlıdır; test edilmeyen akışlar başarılı kabul edilmemiştir.

### Durum özeti

| Test / inceleme | Durum | Kanıt ve kapsam |
|---|---|---|
| S22 — EPUB → WIDTH EXPANSION, Baştan | **PASS** | SM-S901E / Android 16 üzerinde Anayurt Oteli seçildi; kurulumda `Konum: Baştan` görüldü. İlk sunum `Atılgan 1921'de Manisa'da doğdu.` ve takip eden sunum kitaptan metindi. İki dakikalık seans 84 turla tamamlandı. |
| S22 — EPUB → WIDTH EXPANSION, rastgele bölüm regresyon tekrarı | **PASS** | EPUB Anna Karenina seçildi; rastgele konum `Bölüm 39 / 236` olarak görüntülendi. Çalışan egzersizde `[24] Eski Saksonya porseleni...` metni geldi; seans normal tamamlandı (84 tur / seçili 250 WPM). |
| WIDTH EXPANSION hedef WPM / sonuç metriği incelemesi | **PASS (kod yolu) / NOT VERIFIED (eski 790 ayar geçmişi)** | İlk rapordaki eski cihaz koşusu 66 tur / 790 WPM gösteriyordu. Kodda `finalWpm`, `currentWpm` seçimini raporlar; gerçekleşen kelime sayısından ölçülmüyor. Eski oturumda 790 başlangıçta seçili miydi yoksa oynatma sırasında değiştirildiyse, oturum kaydı bunu göstermediğinden doğrulanamadı. Yeni başlangıç testinde seçili 250 WPM ile 84 tur görüldü. Arayüzde yanlış anlaşılmayı azaltmak için sonuç satırı `Okuma Hızı` yerine `Seçili Hız` olarak değiştirildi; WPM doğruluk/performans ölçümü değildir. |
| S22 — RSVP playback, değişken uzunlukta ardışık öbek hizası ve devamlılığı | **NOT VERIFIED** | Bu fazda oynatma dizisini cihazda izleyip doğrulayan bir oturum tamamlanmadı. |
| S22 — Line Reader otomatik sayfa sonu geçişi | **NOT VERIFIED** | Bu fazda oynatma sayfa sınırına kadar takip edilip otomatik geçiş gözlenmedi. Önceki kullanıcı ekran görüntüleri bu davranışın kanıtı değildir. |
| Tüm egzersiz türlerinin temel akışları | **NOT VERIFIED** | Tüm egzersizleri tek tek cihazda çalıştırma tamamlanmadı. Önceki gözlemde Peripheral Vision ve Visual Search akışları vardı; bu, diğer egzersizleri veya bütün seçenekleri kapsamaz. |
| EPUB WebView — JavaScript / gezinme sınırı | **PASS (erişim sertleştirmesi kod incelemesi) / NOT VERIFIED (kötücül EPUB)** | Görünür okuyucuda ve gizli sayfalama WebView’ında JavaScript gerekli sayfalama kodu için açık; her ikisinde de `allowFileAccess=false` ve `allowContentAccess=false` ayarlandı. Görünür WebView gezinme isteklerini engelliyor; yerel EPUB kaynakları `epub.local` üzerinden sağlanıyor. Kötücül EPUB ile penetrasyon/sandbox testi yapılmadı; güvenlik garantisi verilmez. |
| EPUB WebView dokunma erişilebilirliği | **FAIL (lint)** | Lint, WebView `setOnTouchListener` kullanımında `performClick` çağrısı/erişilebilir tıklama desteği bulunmadığını bildiriyor. Bu okuyucuda dokunma kasıtlı olarak WebView’dan yutuluyor, sayfa kontrolü uygulama düğmeleriyle yapılıyor; yine de TalkBack/dokunma yardımcı teknolojisiyle cihaz doğrulaması yapılmadı ve sorun bu fazda düzeltilmedi. |
| Hedef SDK 34 | **NOT VERIFIED / takip** | `targetSdk=34`, `compileSdk=34`; Android 16 cihazında temel akışlar çalıştı ancak SDK yükseltmesi ve ilgili davranış değişiklikleri regresyonu yapılmadı. Yayın gereksinimlerine göre yükseltilip ayrıca test edilmeli. |
| Android 14+ fotoğraf/medya erişimi | **PASS (izin kapsamı düzeltildi)** | Uygulama belge/klasör seçimi için SAF `OpenDocument` ve `OpenDocumentTree` kullanıyor; kaynak kodunda medya izni isteği yok. Gereksiz `READ_MEDIA_DOCUMENTS` ve `READ_MEDIA_IMAGES` izinleri kaldırıldı (ilki Android izin API’sinde geçerli bir izin değil); legacy `READ_EXTERNAL_STORAGE` da yalnızca SAF kullanımı için gerekli olmadığından kaldırıldı. Yeniden kurulan APK’de izinler yalnızca INTERNET ve ACCESS_NETWORK_STATE; Android 14 medya erişimi istemiyor. SAF ile dosya içe aktarma temel akışı daha önce S22’de çalıştı. |
| Bağımlılık güncellik uyarıları | **NOT VERIFIED / takip** | Lint 16 bağımlılık sürüm uyarısı veriyor. Bu fazda toplu yükseltme yapılmadı; Compose/Room/AndroidX ve ML Kit yükseltmeleri uyumluluk ve regresyon kapsamı gerektiriyor. |
| `TrustAllX509TrustManager` uyarıları | **PASS (kaynak atfı incelemesi)** | Gradle `dependencyInsight`, `org.bouncycastle:bcpkix-jdk15to18:1.72` için `com.tom-roush:pdfbox-android:2.0.27.0` zincirini gösterdi. Uyarı satırları önbellekteki dependency JAR’ına ait, uygulama kaynaklarında bu trust manager yok. PDF işlevi için kullanılan transitif bağımlılıktır; bu bulgu tek başına uygulama ağ isteklerinin bu trust manager’ı kullandığını kanıtlamaz. PDFBox güncellemesi/alternatifi ayrıca değerlendirilmelidir. |
| Debug build ve tüm unit testler | **PASS** | `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --rerun-tasks` başarılı; 12 paket, 88 test, sıfır başarısızlık/hata/atlama; debug APK oluşturuldu ve S22’ye kuruldu/açıldı. |

### Phase 2 değişiklikleri ve son lint

- `AndroidManifest.xml`: SAF tabanlı belge okuyucu için kullanılmayan üç geniş izin kaldırıldı: `READ_EXTERNAL_STORAGE`, `READ_MEDIA_DOCUMENTS`, `READ_MEDIA_IMAGES`.
- `ActiveExerciseScreen.kt`: sonuçtaki `Okuma Hızı` etiketi `Seçili Hız` yapıldı. Bu alan ölçülen ortalama okuma hızı değildir.
- `EpubOriginalPageScreen.kt`: gizli EPUB sayfalama WebView’ında da `allowFileAccess=false` ve `allowContentAccess=false` ayarlandı; JavaScript, sayfalama yerleşim kodu gerektirdiği için açık bırakıldı.
- Son lint: hata yok; **34 uyarı ve 6 bilgilendirme**. 16 dependency güncellik, `targetSdk`, WebView JavaScript, WebView dokunma erişilebilirliği, TrustManager dependency kaynaklı uyarıları, eksik uygulama ikonu, modifier ve statik analiz uyarıları sürüyor. İzin temizliğinden sonra `SelectedPhotoAccess` uyarısı artık yok.
- Uygulama kaynaklarında WebView JS kullanımına ihtiyaç olduğu için JavaScript bu fazda kapatılmadı; EPUB içeriklerinin güvenilmeyen girdi olduğu ve ek kötü amaçlı belge testinin yapılmadığı not edildi.

### Phase 2 kapsamı dışında kalanlar

PDF’den her egzersiz türünü başlatma; tüm egzersiz türlerini/kurulum kombinasyonlarını cihazda ayrı ayrı tamamlama; RSVP grup hizası/sürekliliği; Line Reader sayfa sınırı; ayarların yeniden başlatma sonrası kalıcılığı; küçük ekran/inset ve erişilebilirlik cihaz testleri; uzun süreli kararlılık ve kötü amaçlı EPUB güvenlik testleri hâlâ **NOT VERIFIED**. Fatal exception bu fazın sınırlı logcat penceresinde görülmedi; bu uzun süreli kararlılık sertifikası değildir.

## Phase 3 — açık QA maddeleri takibi

Bu bölüm Phase 1/2 kayıtlarını değiştirmez; yalnızca bu turun yeniden denenen kontrollerini ve kalan açık maddeleri kaydeder. **PASS** yalnızca belirtilen test kanıtına aittir; kaynak incelemesi veya test edilemeyen cihaz akışı gerçek cihaz doğrulaması sayılmaz.

### Cihaz ve yürütme koşulları

- **Hedef cihaz:** Samsung Galaxy S22, `SM-S901E`, Android 16 / API 36, 1080×2340, 480 dpi (ADB serial `R5CT90ERNCD`). Bu cihaz modeli/özellikleri önceki S22 test kaydıyla aynıdır.
- **Bu devam turundaki erişim sonucu:** S22 normal kullanıcı kilit açma işlemi sonrasında ADB’de `device` durumundaydı; `com.speedreader.app/.presentation.MainActivity` önde ve odaktaydı. Uygulama kontrolleriyle etkileşim kuruldu. Daha eski Phase 3 giriş denemesinde kilit ekranı engeli yaşanmıştı; o kayıt, bu devam turunun koşulunu yansıtmaz.
- **Kullanılan kitap:** Kitaplıkta bulunan “Anayurt Oteli” EPUB’ı. Normal metin okuyucuda bölüm 5 / sayfa 11/225 civarından başlandı; RSVP ve Line Reader bu içerikten açıldı.
- **İkinci bağlı cihaz:** `SM-G780G`; kullanılmadı.

### Phase 3 durum tablosu

| Kontrol | Durum | Adımlar / kanıt / sınırlama |
|---|---|---|
| Kitap okuyucudan RSVP’ye navigasyon | **PASS** | Kitaplık > Anayurt Oteli EPUB > ekrana dokunup okuyucu araç çubuğunu göster > sağ alttaki `Hızlı Oku` > `Kelime Grubu (RSVP)`. Gerçek cihazda RSVP ekranı açıldı; başlık `Bölüm 5`, seçili hız `449 WPM`, konum `Sayfa 11 / 225` göründü. Ekran görüntüsü: `%TEMP%/rsvp-final.png` (araçlarca alınan cihaz kanıtı). |
| RSVP otomatik grup ilerlemesi / değişken uzunluk | **PASS (ilerleme)** | RSVP’de Oynat’a basıldı. Bir saniye arayla alınan görüntülerde merkez odak işaretinin çevresindeki metin `Doğudan geliniyorsa,` ve ardından `okuyan biri` oldu; devam eden görüntülerde `büyük teneke`, `direnme göstermemiş`, `kasaba ya` gibi farklı uzunlukta gruplar göründü. Bu, bu örnek bölümde otomatik ilerlemeyi ve farklı uzunluklu grupları doğrular; her grup türünü kapsamaz. Kanıt: `%TEMP%/rsvp-live1.png`, `%TEMP%/rsvp-live2.png`, `%TEMP%/rsvp-paused.png`, `%TEMP%/rsvp-resume.png`. |
| RSVP duraklatma / devam ettirme | **PASS (gözlenen oturum)** | Oynat/Duraklat düğmesine basınca ikon Oynat oldu. İki saniye arayla alınan iki görüntüde `büyük teneke`, `Sayfa 13 / 225` ve ilerleme `%5` aynı kaldı. Yeniden Oynat’a basınca sonraki görüntülerde grup değişti ve gizli kontroller modunda `Sayfa 13 / 225` gösterildi. PASS yalnızca bu kısa oturumdaki pause/resume davranışına aittir. |
| RSVP WPM ayarını değiştirme | **PASS (değerin güncellenmesi)** | RSVP kontrol paneli açık ve playback duraklatılmışken hız slider’ına dokunuldu. UI hızı `950 WPM` iken `385 WPM` oldu; seçili hız yazısı, slider düğmesi ve kalan süre tahmini birlikte güncellendi. Değişikliği aynı pozisyonda kontrollü playback içinde ilerleme aralığıyla kıyaslama yapılmadığından, **hıza bağlı zamanlama/ilerleme tepkisi NOT VERIFIED** kalır. Kanıt: `%TEMP%/rsvp-final.png` ve `%TEMP%/rsvp-speed-corrected.png`. |
| RSVP değişken gruplarda hizalama/süreklilik (geometrik doğrulama) | **NOT VERIFIED** | Öbeklerin değiştiği ve sabit kırmızı odak işaretinin göründüğü gözlendi; ancak her ardışık grubun seçilen `Öbek merkezi` hizasına göre piksel/ölçüm kıyası yapılmadı. `Odak harfi` seçeneği ile karşılaştırmalı cihaz testi yapılmadı. Kaynak varsayılanı veya ekranı açmak tek başına hizalama PASS kanıtı sayılmadı. |
| Kitap okuyucudan Line Reader’a navigasyon | **PASS** | Normal EPUB okuyucuda araç çubuğunu göstermek için metne dokun > `Hızlı Oku` > `Satır Bazlı Okuma`. Gerçek Line Reader ekranında başlık, kitap metni, vurgulanan etkin satır, `Play/Pause`, satır/sayfa okları ve `Hız (WPM)` kontrolleri görüldü. Başlangıçta `449 WPM`; ayar slider’ı kullanıldıktan sonra `950 WPM` görünür oldu. Kanıt: `%TEMP%/line-qa1.png`, `%TEMP%/line-after-play.png`, `%TEMP%/line-check2.png`. |
| Line Reader otomatik ilerleme (metin/satır) | **PASS (metnin ilerlemesi)** | Play’e basınca etkin satır vurgusu ve metin konumu farklı gerçek cihaz görüntülerinde değişti; `950 WPM` gösterildi. Oynatma duraklatılınca Play simgesi ve sabit etkin satır görüntülendi. Bu PASS yalnızca metin ilerleme/pause gözlemidir. |
| Line Reader otomatik sayfa sınırı geçişi | **NOT VERIFIED** | `LineReaderScreen` UI’sinde mevcut sayfa numarası görünmediğinden, gerçek oynatma sırasında sonraki sayfaya otomatik geçişi ekrandan kesin olarak işaretlemek mümkün olmadı. Okunan metin değişti; fakat bu, sayfa sınırının geçildiğine dair tek başına yeterli kanıt değil. Kodda otomatik sayfa ilerleme yolu görülmesi cihaz PASS sayılmadı; `Sonraki Sayfa` düğmesiyle manuel geçiş de başarı kanıtı olarak kullanılmadı. |
| Dokuz egzersiz türünün cihaz akışları | **NOT VERIFIED** | `PERIPHERAL_VISION`, `WIDTH_EXPANSION`, `TACHISTOSCOPE`, `CHUNKING`, `FIXATION_TRAINING`, `SACCADE_TRAINING`, `PHRASE_FLASH`, `WORD_FLASH`, `VISUAL_SEARCH` listesinin tamamında kurulum/başlatma/geri dönüş adımları bu turda çalıştırılamadı. Unit test paketi seçili stratejileri (Peripheral Vision, Width Expansion, Tachistoscope, Fixation ve Visual Search) kapsıyor; diğer stratejilerin test edilmesi veya her türün cihazda geçmesi anlamına gelmez. Kaynak türü (dahili/EPUB/PDF), zorluk ve süre kombinasyonları da tamamlanmadı. |
| EPUB WebView erişilebilirliği (TalkBack/dokunma) | **NOT VERIFIED** | S22’da WebView açılıp TalkBack/erişilebilirlik etkileşimi denetlenemedi. Lint’te `ClickableViewAccessibility` uyarısı sürüyor; `EpubOriginalPageScreen.kt` içindeki `setOnTouchListener { _, _ -> true }` dokunma olaylarını tüketiyor. Erişilebilirlik etkisi cihazda doğrulanmadı, bu nedenle düzeltilmiş veya erişilebilir olarak işaretlenmedi. |
| EPUB WebView güvenliği / güvenilmeyen EPUB | **NOT VERIFIED** | Kaynak incelemesinde iki WebView’da `allowFileAccess=false`, `allowContentAccess=false`; JavaScript sayfalama kodu nedeniyle açık; görünür WebView’da URL gezinmesi engelleniyor ve uygulama EPUB kaynaklarını `epub.local` üzerinden karşılıyor. Bu statik inceleme gerçek cihazda doğrulama değildir. Kötücül/özel hazırlanmış EPUB, dış kaynak, script davranışı veya WebView sandbox testi bu turda yapılmadı; güvenlik garantisi verilmez. |
| Uygulama stabilitesi | **NOT VERIFIED** | S22 bu devam turunda normal şekilde kilidi açılmış, ADB’de erişilebilir ve uygulama önde kullanılır durumdaydı; uygulama akışları çalıştırıldı. Sınırlı logcat penceresinde `FATAL EXCEPTION`, fatal signal veya `ANR in com.speedreader.app` eşleşmesi görülmedi. Bu gözlem yalnızca kısa oturum içindir; uzun süreli/yoğun kullanım stabilite testi değildir. Önceki giriş denemesinde yaşanan kilit ekranı engeli, bu devam turundaki test koşulu değildi. |
| Unit testler | **PASS (otomatik test kapsamı)** | `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon --rerun-tasks` tamamlandı. Test XML’leri: 12 suite, **88 test / 0 başarısız / 0 hata / 0 atlanan**. |
| Lint ve debug derlemesi | **PASS (komut sonucu; uyarılar sürüyor)** | Aynı Gradle komutu `BUILD SUCCESSFUL` ile tamamlandı; `lintDebug` hata vermedi ve debug APK üretildi. Lint XML’sinde toplam **40 kayıt: 34 warning + 6 information** (Phase 2 son kaydındaki 34/6 sayısıyla aynı). Bu, lint bulgularının temizlendiği anlamına gelmez. |
| SDK ve bağımlılık uyarıları | **NOT VERIFIED / takip** | `compileSdk=34`, `targetSdk=34`, `minSdk=26` değişmedi. Lint’te `OldTargetApi` (1), bağımlılık güncellik (`GradleDependency`, 16) ve BouncyCastle dependency kaynaklı TrustManager (`TrustAllX509TrustManager`, 3) kayıtları sürüyor. Bu turda SDK veya bağımlılık yükseltmesi yapılmadı; uyumluluk regresyonu/uygulama ağ davranışı doğrulanmadı. |

### Değişiklikler ve takip

- Bu devam turunda üretim kodu değiştirilmedi ve regresyon testi eklenmedi; yalnızca doğrulanan cihaz gözlemleri `docs/QA_REPORT.md` içine eklendi. Önceden var olan kaynak/test değişiklikleri korunmuştur.
- Git metadata’sı bulunmadığı için değişiklik sahipliği/diff doğrulaması yapılamıyor.
- Açık kalanlar: RSVP hız ayarının playback zamanlamasına etkisini aynı içerikte karşılaştırmak; RSVP hizalamasını iki modda kıyaslamak; Line Reader sayfa sınırını sayfa numarası ya da başka kesin bir UI göstergesiyle izlemek; dokuz egzersiz türü, TalkBack/WebView ve ayar kalıcılığı testleri. Kötücül EPUB testi ve SDK/dependency yükseltmesi ayrı takip işleridir.

## Phase 4 — işlevsel doğrulama devamı

Bu bölüm yalnızca Phase 4 devamında doğrudan gözlenen sonuçları kaydeder. Phase 1–3 kayıtları tarihsel kayıt olarak korunmuştur; aşağıdaki test edilmeyen alanlar PASS sayılmaz.

### Koşullar ve kanıt

- Hedef: Samsung Galaxy S22 (`SM-S901E`, Android 16 / API 36; ADB `R5CT90ERNCD`). İkinci bağlı cihaz `SM-G780G` bu turda kullanılmadı.
- İçerik: daha önce açılmış “Anayurt Oteli” EPUB’ı, Bölüm 6. Sınama ekranında RSVP başlangıç konumu yaklaşık Sayfa 92 / 225 idi.
- Kanıtlar bu çalışma istasyonunun `%TEMP%` klasöründe: `p4-250.png`, `p4-rsvp250.mp4`, `p4-postcapture.png`, `p4-250after.png`, `p4-visible-controls.png`, `p4-config2.png`, `p4-settingslow.png`. Bunlar cihaz görüntüsü/video dosyalarıdır, test raporuna gömülü değildir.

### Phase 4 durum tablosu

| Kontrol | Durum | Adımlar / gözlem / sınırlama |
|---|---|---|
| RSVP 250 WPM playback ilerlemesi | **PASS (ilerleme; zamanlama ölçümü değil)** | Ayarlarda `Tek Kelime`, `Öbek merkezi`, noktalama beklemesi `Kapalı`, paragraf sonu beklemesi `Kapalı` ve uzun kelime ekstra beklemesi kapalı olarak görsel biçimde doğrulandı. Hız menüsünde 250 preset’i seçildi; ana ekranda `250 WPM`, Sayfa 92 / 225 gösterildi. 12 saniyelik ekran kaydında oynat/duraklat simgesi Oynat’tan Duraklat’a geçti ve farklı tek kelime kareleri (örn. `yaktı.`, `bir`, `Kilis'li;`, `mıydı`, `Malatyalı`, `Dışarıda,`) görüldü. Sonraki ekran görüntüsünde sayfa 96 / 225 görünüyordu. Bu gözlemler RSVP’nin bu içerikte ilerlediğini destekler. Kayıt kare zamanları, oynatma etkileşim gecikmesi ve ilk/son kare sınırları güvenilir kelime aralığı ölçümü sağlamadığından 250 WPM gerçek zamanlaması ölçülmüş sayılmaz. |
| RSVP 250 ile 500 WPM gerçek zamanlama kıyası | **NOT VERIFIED** | 250 preset’i ve konfigürasyonu doğrulandı; aynı metin aralığında 500 WPM için eş süreli/aynı koşullu karşılaştırma ve kelime geçiş zamanları elde edilmedi. UI’da seçili WPM’nin değişmesi, zamanlama etkisinin cihazda ölçüldüğünü kanıtlamaz. Bu turda 500 WPM zaman örneği kaydedilmedi. |
| RSVP “Öbek merkezi” ve “Odak harfi” geometrik hizalama kıyası | **NOT VERIFIED** | Ayarlar ekranında her iki seçeneğin varlığı, `Tek Kelime` modunda `Öbek merkezi` seçili olduğu doğrulandı. Her iki hizalama modunda aynı içerik/kelime dizisini karşılaştıran görüntüler ve odak noktasına göre geometrik ölçüm alınmadı. Bu nedenle hizalama doğruluğu/akıcılığı için PASS yoktur. |
| Line Reader otomatik sayfa sınırında page-index geçişi | **NOT VERIFIED** | RSVP’den tek geri navigasyon sonrası normal sayfalı kitap okuyucusu göründü (erişilebilirlik ağacında sayfa `99/225`); bu ekran Line Reader olarak doğrulanamadı ve oradan Line Reader oynatmasına geçilmedi. Bu nedenle Line Reader’da `currentPageIndex`/page index değişimi, yeni sayfanın ilk metni ve oynatmanın devamı birlikte gözlenmedi. Kod incelemesi veya RSVP’deki sayfa numarası Line Reader cihaz kanıtı değildir. Önceki Phase 3 sayfa sınırı sonucu da NOT VERIFIED olarak kalır. |
| Dokuz egzersizin her birini bağımsız cihazda çalıştırma | **NOT VERIFIED** | Phase 4’te `PERIPHERAL_VISION`, `WIDTH_EXPANSION`, `TACHISTOSCOPE`, `CHUNKING`, `FIXATION_TRAINING`, `SACCADE_TRAINING`, `PHRASE_FLASH`, `WORD_FLASH`, `VISUAL_SEARCH` türlerinin her biri için bağımsız kurulum/başlatma/ilerleme/sonlandırma gözlemi alınmadı. Önceki fazlardaki sınırlı egzersiz oturumları bu listenin tamamlanması değildir. |
| Ayar kalıcılığı, kitap değiştirme ve eski metnin kalmaması | **NOT VERIFIED** | Ayarların uygulama yeniden başlatıldıktan sonra kalıcılığı, iki farklı kitabı art arda açınca içeriğin doğru yenilenmesi veya eski kitap metninin yeni kitapta görünmemesi bu Phase 4 devamında test edilmedi. |
| Egzersiz zamanlayıcısı, duraklat/devam et ve durum geri yükleme | **NOT VERIFIED** | Her egzersiz türünde zaman aşımı/tamamlama, pause/resume ve navigasyon/yeniden başlatma sonrası durum bu turda denetlenmedi. Önceki Visual Search zaman aşımı sonucu yalnızca o tarihsel tek koşul için geçerlidir. |
| Desteklenen PDF kaynaklarıyla regresyon | **NOT VERIFIED (Phase 4)** | Bu devamda PDF kaynaklarının/çeşitlerinin her biri denenmedi. Önceki fazda örnek OCR PDF’sinin tamamlanma ve çıkarılmış metin gözlemi kayıtlıdır; bu, desteklenen tüm PDF kaynakları veya sayfa/okuyucu regresyonları için kanıt değildir. |
| Uygulama stabilitesi açıklaması | **Sınırlı gözlem; uzun dönem NOT VERIFIED** | S22 kilidi normal kullanıcı etkileşimiyle açılmıştı ve uygulama önde çalışırken kısa cihaz akışları yürütüldü. Önceki sınırlı logcat sorgusunda fatal exception/ANR eşleşmesi yoktu; bu sonuç kilitli cihazda test yapılamadığı anlamına gelmez ve uzun süreli stabilite kanıtı değildir. Düzeltilen Phase 3 tablosu bu ayrımı yansıtır. |
| Lint kayıt sayısı | **PASS (mevcut rapor/XML sayımı)** | Mevcut lint raporundaki sayım korunmuştur: **34 warning + 6 information**. Phase 4’te lint yeniden çalıştırılmadı; yeni lint sonucu olduğu iddia edilmez. |

### Phase 4 değişiklikleri

- Üretim kodu değiştirilmedi; herhangi bir hata düzeltmesi, build/reinstall veya koda dayalı değişiklik doğrulaması gerekmedi.
- `docs/QA_REPORT.md` güncellendi: S22’nin kilitli olduğu şeklindeki Phase 3 stabilite açıklaması düzeltildi ve Phase 4’te elde edilen sınırlı RSVP gözlemleri ile açık kontroller eklendi.
- Git metadata’sı olmadığından Git status/diff/ownership kontrolleri hâlâ yapılamaz. Lint sayısı 34 uyarı ve 6 bilgilendirme olarak korunmuştur.
- Kalan öncelikli işler: aynı RSVP içeriğinde 250/500 WPM için zaman damgalı kontrollü ölçüm; iki RSVP hizalama modunun aynı kelimelerde geometrik kıyası; Line Reader’da otomatik sınır geçişinde page index + yeni sayfa metni + playback’in birlikte doğrulanması; dokuz egzersizin bağımsız testleri; persistence/book-switch/stale-text/timer/pause-resume ve desteklenen PDF kaynak regresyonları.

## Phase 4 — RSVP font modu ve görsel hizalama (S22 devamı)

- Cihaz: Samsung S22 (`SM-S901E`, Android 16/API 36, `R5CT90ERNCD`); test Mobile-MCP ile başlatıldı ve ayar ekranı/UI incelemesinde kullanıldı. Mobile-MCP etkileşim çağrıları zaman aşımına uğrayınca bazı playback dokunuşları ve ekran yakalamaları ADB ile tamamlandı. İçerik: “Anayurt Oteli”, Bölüm 6; RSVP ekranı `250 WPM`, `Öbek merkezi` hizalaması ve başlangıç sayfası 140/225 civarında.
- **Manuel boyutun korunması — PASS (gözlenen tercih değeri):** Ayarlar açıldığında `Manuel` modu `47sp` gösteriyordu. `Otomatik Sığdır` seçilince görünen boyut `31sp` oldu ve manuel slider devre dışı kaldı. Sheet kapatılıp RSVP’ye yeniden girildikten sonra `Otomatik Sığdır` seçili ve `31sp` görünür kaldı. Yeniden `Manuel` seçildiğinde tercih tekrar `47sp` olarak gösterildi. Bu, gözlenen ayar geçişi/navigasyonu içindir; uygulama zorla kapatılıp yeniden başlatma kalıcılığı ayrıca sınanmadı.
- **Auto Fit render — PASS (gözlenen içerik ve ekran):** Ayarlarda `31sp` Auto Fit değeri; canlı RSVP ekranında “sokağa çıktı,” ve “Başkan kürsüye” gibi farklı genişlikte metin grupları görüldü. Bu örnek içerikte kırpılma gözlenmedi; tüm olası uzun kelime/grup uzunlukları veya minimum okunabilir boyut doğrulanmış sayılmaz.
- **Kırmızı odak işaretleri — PASS (gözlenen kareler; sınırlı kapsam):** Farklı playback ekranlarında iki dikey kırmızı işaret aynı yatay konumda, ekran merkezinde kaldı; seçili harfin kırmızı vurgusu gözlenen “sokağa çıktı,” ve “sözde dedesinin” gruplarında bu merkeze yakın hizalandı. Bu görsel örnekler tüm Türkçe karakterler/fokal harf pozisyonları veya iki hizalama modu arasında geometrik kıyas için yeterli değildir.
- **Duraklat/devam — PASS (kısa gözlenen oturum):** Duraklatılmış ekranlarda aynı grup (`sözde dedesinin`), aynı sayfa göstergesi (141/225) ve Oynat ikonu görüldü; devam ettirince başka grup (`Başkan kürsüye`) ve sayfa 143/225 göründü. Bu, kısa oturumda bekleme ve yeniden ilerleme gözlemidir; zaman damgalı WPM ölçümü değildir.
- **Kapsam dışı/açık:** 250/500 WPM karşılaştırmalı zamanlama ölçümü, `Odak harfi` ile eş koşullu geometrik kıyas, uzun/orta Türkçe kelimelerde değişik odak konumları ve uzun süreli Auto Fit kararlılığı hâlâ **NOT VERIFIED**. Önceki fazlardaki 93 test/build/lint/assembly başarısı ve APK kurulum kaydı kod doğrulamasıdır; cihazda Auto Fit görsel kanıtının yerine geçmez.
- Görüntü kanıtları geçici klasörde: `mcp-rsvp-postplay.png`, `mcp-rsvp-paused.png`, `mcp-rsvp-paused-again.png`, `mcp-rsvp-resumed2.png`, `mcp-rsvp-persist-scroll.png`, `mcp-rsvp-reopen-settings.png`. Bunlar test raporuna gömülü değildir.
- Bu cihaz devamında RSVP’de log tabanlı ölçüm için geçici `onTextLayout` tanılama satırları eklendi ve ölçüm sonunda kaynak dosyadan kaldırıldı; kalıcı üretim kodu değişikliği yapılmadı. Tanılamalı APK test sırasında S22’ye yüklenmişti; sonrasında cihaza yeni APK yüklenmedi. Bu nedenle aşağıdaki debug APK kaynak ağacıyla eşleşir; S22’da kurulu APK’nın hâlâ geçici tanılama sürümü olabileceği göz önünde tutulmalıdır.
- Geçici logda Auto Fit oturumunda `31.542315sp` değeri dört farklı kayıt için aynı kaldı; üç farklı grup geçişi görüldü (`kapının_ardına`, `'KAPALl'_yı_asıp`, `sokağa_çıktı,`). Bu, istenen en az 10 farklı playback güncellemesi değildir ve font kararlılığı testi **NOT VERIFIED** kalır. Aynı sınırlı kayıtlarda ölçülen grup genişlikleri 597, 641 ve 529 px idi; bu gruplarda ekran görüntülerinde kırpılma gözlenmedi. Aşırı uzun grup, minimum boyut davranışı ve uzun süreli oturum **NOT VERIFIED**.
- Tanılama, “Öbek merkezi” seçiliyken alındı; kaydedilen `alignmentErrorPx=0` değeri gerçek çizilmiş piksellerin bağımsız cihaz ölçümü değil, hesaplanan yerleşim değeridir. İki hizalama modunun geometrik kıyası ve “Odak harfi” cihaz sonucu **NOT VERIFIED**. Auto Fit/Manuel’in uygulama süreci kapatılıp yeniden başlatıldıktan sonraki kalıcılığı da bu devamda sınanmadı.
- Bu devamda kontrollü 250/500 WPM karşılaştırması, ekstrem metin, Line Reader otomatik sayfa sınırı veya diğer kapsamlı cihaz regresyonları yürütülmedi. Git metadata’sı olmadığı için Git status/diff/ownership kontrolleri yine yapılamaz.
- Ölçüm amaçlı geçici log kodu kaldırıldıktan sonra `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon` ve ardından `./gradlew :app:testDebugUnitTest --no-daemon --rerun-tasks` çalıştırıldı. Build/lint/test görevleri başarılı; taze test çalıştırması **12 suite, 91 test, 0 başarısızlık, 0 hata, 0 atlanan** verdi. Yeni APK: `app/build/outputs/apk/debug/app-debug.apk` (29,263,006 bayt; SHA-256 `0ebfdb6f9db9054e6286d9ee0cefc6c102bd7dff72c50f159778429f37fcc490`). APK cihaza kurulmadı. Lint hatasız tamamlandı; bu çalıştırmada raporlanan Kotlin uyarıları mevcut, lint uyarı sayısı rapordan ayrıca yeniden sayılmadı.

## RSVP Auto Fit — sayfa bazlı planlama (otomatik doğrulama)

- Auto Fit artık bütün kalan doküman yerine geçerli sayfanın RSVP gruplarını ölçer ve her sayfada tek boyutu kilitler. EPUB sayfa aralıkları mevcut dinamik sayfalardan; PDF aralıkları kaynak bölümlerinden alınır. Mevcut chunk modu, font ailesi/Medium ağırlığı, bionic anotasyonları, gerçek viewport, sabit orta marker ve seçili hizalama ankrajı ölçüm girdileridir; focal harf/grup merkezi Compose `TextLayoutResult` glyph bounds’larından hesaplanır.
- Gerçek playback chunk’ları ölçülür. Öbek minimum boyutta dahi yatay/dikey alana sığmıyorsa yalnız o çok-kelimeli öbek, metin ölçümleri ve ankrajları yeniden hesaplanmış kelime sınırındaki alt öbeklere ayrılır. Tek uzun sözcük korunur; sığmıyorsa boyut okunabilirlik önerisinin altına inebilir. Motor planlı chunk’ları kelime indeksinden seçer; mevcut WPM/pause hesaplama yolu chunk’ın tüm kelimeleri için çalışmaya devam eder. Manuel modda plan kullanılmaz, kayıtlı manuel boyutu değiştirilmez.
- Geçerli ve bir sonraki RSVP sayfası planı `Dispatchers.Default` üzerinde hazırlanır; Compose lifecycle `STARTED` dışında iş iptal edilir. Anahtar/viewport/font/bionic/chunk/hizalama revizyonları değişince eski iş iptal olur ve revision kontrolü eski planın uygulanmasını engeller. Bellekte yalnız geçerli ve sıradaki sayfanın planları tutulur.
- Unit regresyonları: en büyük sığan sayfa boyutu, minimumda oversized çok-kelimeli grubun kelime kaybetmeden ayrılması, tek uzun kelimenin korunması ve playback motorunun mevcut split içinde ileri bir kelimeye seek edildiğinde kalan kelimeleri doğru göstermesi. Son doğrulama komutu `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon`; sonuç **BUILD SUCCESSFUL**, 12 suite, **95 test / 0 başarısızlık / 0 hata / 0 atlanan**. Lint hatasız tamamlandı; rapor XML’si 34 warning ve 6 information içeriyor. Debug APK `app/build/outputs/apk/debug/app-debug.apk` (29,385,265 bayt; SHA-256 `e3a1d42811a3d37bfad76a27b9640f7aabadec9eb94fcc7770cfe5ebd26c8b4e`). APK cihaza kurulmadı.
- Bu kod/test sonucu gerçek cihaz görsel doğrulaması değildir. Auto Fit’in Samsung S22’daki sayfa geçişi, uzun kelime görünümü ve ergonomisi kullanıcı testi yapılana kadar **NOT VERIFIED** kalır. Bu geliştirme turunda ADB veya Mobile-MCP testi çalıştırılmadı.

## RSVP Auto Fit — sayfa boyutu kısıtları ve grup bölme düzeltmesi

- **27sp nedeni (kod incelemesi):** Önceki planlayıcı, çok-kelimeli playback grubunu yalnızca grup önerilen minimum boyutta (`16sp`) bile sığmıyorsa bölüyordu. Bu yüzden minimumda sığan ancak daha büyük boyutta ekranı daraltan bir grup, tek parça kalıp sayfa fontunu örneğin `27sp` civarında sınırlayabiliyordu. Bununla birlikte, elde 27sp üreten sayfanın ölçüm planı/limitleyici grubu kaydı yok; dolayısıyla cihazdaki belirli 27sp değerini hangi kelimenin oluşturduğu geriye dönük doğrulanamıyor. Erişilebilir önceki S22 ekran görüntüsünde `31sp` görünüyordu; bu 27sp’nin kaynağını kanıtlamaz.
- **Düzeltme:** Sayfa boyutu artık tüm kelimelerin ölçülebilir alt grupları kullanılarak hesaplanır; büyük çok-kelimeli gruplar, sayfa boyutunu düşürmeden önce kelime sınırlarından bölünür. Ardından bu boyutta sığan en uzun ardışık gruplar seçilir. Böylece metin gereksiz yere tek kelimeye ayrılmaz; kaynak kelime tokenları ve noktalama korunur. `RsvpPageTypographyPlan.fontSizeLimiters` hesaplanan boyutu sınırlayan kelime gruplarını belirtir.
- **Otomatik regresyon:** Çok-kelimeli grubun tek kelime ölçümleri daha büyük boyuta elverirken grubun tamamının daha küçük boyuta zorladığı senaryo eklendi. Test, en büyük boyutun kullanılmasını, gerektiğinde split edilmesini, tüm kelime ve noktalamanın korunmasını ve sınırlayıcı kelimenin kaydedilmesini kontrol eder. Aşırı uzun tek kelime testi de min. okunabilir önerinin altına inme davranışını kapsar.
- Son doğrulama komutu `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon`: **BUILD SUCCESSFUL**, 12 test suite, **96 test / 0 başarısızlık / 0 hata / 0 atlanan**. Lint hatasız; 34 warning ve 6 information. APK `app/build/outputs/apk/debug/app-debug.apk` (29,385,265 bayt; SHA-256 `fef3bcb1281201411d0312a550698c7b41a7483618203477ed7e97afb642a7c1`).
- Bu düzeltme için S22’da yeniden üretim/görsel kontrol yapılmadı; yeni Auto Fit boyutu, grup geçişleri, uzun kelime görünümü ve ergonomi **NOT VERIFIED**. Bu turda ADB/Mobile-MCP kullanılmadı.
- Changelog incelemesinde `docs/CHANGELOG.md` mevcut değildi; `app/build.gradle.kts` geçerli uygulama sürümünü `1.0` gösteriyor. Yeni dosyada bir sonraki minör sürüm notları `1.1.0` olarak başlatıldı; önceki changelog kayıtları olmadığı için sürüm geçmişi karşılaştırılamadı.

## RSVP Engine Stabilization v1.2 — plan hazırlığı, kalan süre ve noktalama (otomatik doğrulama)

- **Kök neden 1 — plan hazırlığı playback’ten bağımsızdı:** Motor yalnız kelime indeksini ilerletiyordu; sayfa planı hazır olmasa da bir sonraki sayfaya geçebiliyor, ekran plan olmadığı için metni gizliyordu. Artık `SpeedReadingEngine` `setPagePlanRequirement(required, pageRanges)` ile hangi sayfaların plan gerektirdiğini bilir. Geçerli sayfa planı yoksa playback hiç başlamaz; sayfa sınırında son hazırlanmış grup görünür kalır, indeks ilerlemez ve `waitingForPlan` durumu yayınlanır. Plan geldiğinde okuma kaldığı yerden devam eder. Kelime atlama, görünmez metin üzerinden ilerleme veya plansız fallback grup gösterme yolu kapatıldı; eşleşmeyen kelime indeksleri (plan aralığı dışında kalan dokümanlar) kilitleme yaratmaz.
- **Kök neden 2 — cache güncellemesi aktif grubu yeniden zamanlıyordu:** `setTypographyPlans` her çağrıda `updateCurrentWord()` sonrası `settingsChanged` gönderiyordu; bir sonraki sayfanın planı gelmesi, aktif grubun süresini baştan başlatabiliyordu. Artık plan listesi eşitse hiçbir iş yapılmaz; plan değiştiğinde yalnız aktif chunk gerçekten değiştiyse playback zamanlaması uyarılır. Yalnız gelecek sayfa eklendiğinde aktif grup ve kalan süresi korunur.
- **Kök neden 3 — duraklatma/ayar değişikliği geçen süreyi atıyordu:** Motor grup süresini her turda tam olarak yeniden hesaplıyordu; `pause()` ve WPM değişikliği grubu baştan başlatıyordu. Yeni `RsvpGroupTiming` (monoton `System.nanoTime` tabanlı `RsvpClock`) aktif grubun kalan süresini tutar: duraklatma kalan süreyi dondurur, devam aynı bütçeyle sürer; WPM/zamanlama değişikliği gruptaki konumu koruyup kalan süreyi yeni süreye ölçekler (baştan başlatmaz, kelime atlamaz/çoğaltmaz). Sinyallerle bölünen beklemeler geçen süreyi düşerek ilerler, böylece toplam gösterim süresi uzamaz. Mevcut WPM formülü, kelime çarpanları ve paragraf katsayıları değiştirilmedi; seek ve chunk modu değişikliği grubu bilinçli olarak tam süreyle başlatır.
- **Kök neden 4 — tırnaklı cümle içi noktalama gecikmesi kayboluyordu:** `SmartPauseCalculator` cümle sonunu kapanış tırnağından arındırılmış token üzerinden, virgül/noktalı virgülü ise ham kelime üzerinden kontrol ediyordu. Bu nedenle `«geldi,»`, `"geldi,"` ve `'geldi;'` gibi tokenlar cümle içi gecikme almıyordu. Virgül, noktalı virgül, iki nokta ve tire kontrolleri de aynı normalize token’a taşındı; kısaltma/ondalık koruma ve mevcut katsayılar değişmedi.
- **Ölçüm tekrarı:** Sayfa planlayıcısı tam grubu ayrıca ölçüyordu (2 kelimede 4, 3 kelimede 7 layout). `RsvpSubgroupPlanner.contiguousRanges` her bitişik kelime aralığını tam olarak bir kez üretir ve tam grup ölçümü kendi ölçümü olarak yeniden kullanılır (2 kelimede 3, 3 kelimede 6 layout). Tipografi algoritması, odak konumu ve split seçimi değişmedi.
- **Arayüz:** Auto Fit sırasında sayfa planı beklenirken alt bölgede `Sayfa hazırlanıyor…` durumu gösterilir; boş ekran yerine açık bekleme durumu vardır. Manuel mod plan gereksinimini kapatır. Plan ölçümü hata verirse okuyucu çökmez ve plansız bir fallback düzen göstermez; bekleme durumu korunur ve hata `android.util.Log` ile kaydedilir.
- **Yeni regresyon testleri (deterministik, sanal saat):** `SpeedReadingEngineTimingTest` — gelecek sayfa planı eklenince aktif grubun yeniden başlamaması, sayfa sınırında plansız metne ilerlememe/bekleme, ilk plan gelmeden playback başlamaması, duraklat/devam kalan süre korunumu, WPM değişiminde kalan sürenin ölçeklenmesi (tek ilerleme, atlama/çoğaltma yok), split içine seek’te token sırası, tekrarlı plan güncellemelerinde kelime çoğaltmama, 250 WPM’de iki kelimelik grubun 480 ms kalması ve chunk modu değişiminde artık süre kalmaması. `RsvpGroupTimingTest` — tam süre, duraklatmada donma, tekrarlı kesintilerde süre uzamaması, zamanlama değişiminde ölçekleme, farklı grupta tam süre, taşma kırpma, reset. `SmartPauseCalculatorTest` — tırnak/guillemet/parantez içindeki virgül, noktalı virgül, iki nokta ve cümle sonu; tırnaklı kısaltma/ondalık. `RsvpLayoutAndChunkingTest` — alt grup aralıklarının tekrarısız ve tam kapsaması.
- Son doğrulama komutu `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --no-daemon`: **BUILD SUCCESSFUL**, 14 test suite, **117 test / 0 başarısızlık / 0 hata / 0 atlanan**. Lint hatasız; 35 warning ve 6 information (tümü önceden var olan kategoriler: hedef SDK, bağımlılık sürümü, erişilebilirlik, WebView ayarları, static field, modifier parametresi). Değiştirilen dosyalarda yeni lint uyarısı yok. Debug APK `app/build/outputs/apk/debug/app-debug.apk` (29,638,337 bayt; SHA-256 `6fd318657c28d9766d81263e4ed383e6b6b6868f632db710936fabf5220c8f6e`).
- **Cihaz doğrulaması YOK:** Okuma ritmi, sayfa sınırında bekleme davranışı, duraklat/devam hissi, tırnaklı noktalama ritmi, Auto Fit sayfa geçişleri ve genel ergonomi Samsung S22’de **NOT VERIFIED**. Bu turda ADB veya Mobile-MCP testi çalıştırılmadı. Yukarıdaki sonuçlar yalnız otomatik test/lint/build kanıtıdır.
