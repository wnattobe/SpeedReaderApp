# SpeedReaderApp — Yazılımsal İyileştirme Uygulama Raporu

**Tarih:** 21 Ekim 2026  
**Kapsam:** Kaynak kodunda doğrulanan kusurların düzeltilmesi, regresyon testleri ve sonraki geliştirme önerileri. Bu turda UI yeniden tasarımı yapılmadı ve yeni ürün önerileri uygulanmadı.

## 21 Ekim 2026 — Tahmini kitap bitirme süresi

### Değişiklikler

- `ReadingTimeEstimator.kt`: PDF/EPUB ayrıştırıcılarının ürettiği tekil `ParsedDocument.totalWords`, aktif global kelime indeksi, WPM ve mevcut `SmartPauseCalculator` ile kalan süre hesaplanıyor. Noktalama, uzun kelime ve gerçek paragraf sonu gecikmeleri kalan kelimeler boyunca hesaba katılıyor; bitiş saati cihazın yerel saat diliminde `HH:mm` olarak oluşturuluyor. Geçersiz WPM, boş belge ve çözülemeyen kelime indeksi için tahmin üretilmiyor.
- `RsvpScreen.kt`: mevcut RSVP kontrol satırına toplam/kalan kelime, tahmini kalan süre ve bitiş saati eklendi; ayar veya kelime indeksi değiştiğinde yeniden hesaplanıyor. Çok kelimeli görünümün bağlam kelimeleri değil motorun aktif global indeksi kullanılıyor.
- `NormalReaderScreen.kt`: metin görünümünde tahmin, geçerli EPUB global indeksi veya PDF sayfasının gerçek ayrıştırılmış başlangıç kelime indeksinden başlatılıyor. Bilgi, tam ekranın sayfa göstergesiyle çakışmaması için kontroller açıkken gösteriliyor.
- `LineReaderScreen.kt`: aktif sayfa ve mevcut ilerleme oranından yaklaşık global kelime konumu hesaplanıyor; tahmin ve WPM mevcut kontrollerde gösteriliyor.
- `ReadingTimeEstimatorTest.kt`: nominal WPM farkı, kalan kelime hesabı, noktalama/uzun kelime/paragraf ek süresi, tamamlanan ve boş belge, geçersiz WPM ve süre biçimlendirme testleri eklendi.

### Sınırlar

- Klasik PDF ekranı sayfa bazlıdır; tahmin o sayfanın başlangıcından kalan toplam kelimeler üzerinden yaklaşık kalır. PDF sayfa içi kaydırma konumu kelime konumuna bağlanmıyor.
- Satır okuyucusu kelime yerine sayfa içindeki görsel ilerlemeyi izlediğinden kalan kelime konumu yaklaşıktır.
- Orijinal PDF ve EPUB görüntüleyicilerinde aynı metin konum sözleşmesi kullanılmadığı için bu modlara tahmin etiketi eklenmedi.
- Akıllı RSVP tahmini kalan sözcüklerin zamanlamasını sırayla hesaplar; her yeniden çizimde tekrar ayrıştırma yapmaz, ancak çok uzun kitaplarda kelime başına hesap maliyeti bulunur.

### Doğrulama

- ` .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL**; 21 birim testi, 0 başarısızlık, 0 hata.
- `ReadingTimeEstimatorTest.kt` içindeki üç test geçti: WPM/kalan kelime hesabı, tempo ek süreleri, tamamlanmış/boş belge ve geçersiz hız durumları.
- Debug APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`.
- APK boyutu: 29.386.190 bayt; SHA-256: `3B5BAA76ED30332FA9B964BBD3C38B2D1BD212C17582B3DD78DA71CCD79DFFCD`.
- Bu görevde APK cihaza kurulmadı. Gerçek cihazda bilgi satırının yerleşimi, tahmin güncellemesi ve gerçek kitaplarla kalan kelime doğruluğu kullanıcı testini bekliyor.

## 21 Ekim 2026 — Akıllı RSVP tempo ve ORP yerleşimi

### Değişiklikler

- `SmartPauseCalculator.kt`: virgül, noktalı virgül/iki nokta/tire, cümle sonu ve üç nokta için farklı ek süreler; kapanış tırnaklarını yok sayan noktalama analizi; temel ondalık sayı ve yaygın kısaltma istisnaları; Unicode harf/rakam sayımı ve sınırlı uzun kelime katkısı eklendi. Birleşik çarpan 3,5 ile sınırlandırıldı. Mevcut DataStore duraklama ve uzun kelime ayarları kullanılıyor.
- `ORPCalculator.kt`: odak indeksi gerçek kelimedeki harf/rakam konumlarına eşlendi; Türkçe karakterler Unicode harf olarak korunuyor.
- `RsvpScreen.kt`: Compose `TextMeasurer` ile gerçek glif genişlikleri ölçülüyor. Kelime kullanılabilir genişliğe sığana kadar font boyutu ikili aramayla küçültülüyor; sol ve sağ parçalar tek satırda ayrı ayrı yarım genişlik sınırıyla çiziliyor, böylece sabit merkez ORP konumu korunuyor ve parçalar satıra sarılmıyor.
- `SmartPauseCalculatorTest.kt`: normal/uzun kelime, noktalama sırası ve üst sınırı, kapanış tırnağı, ondalıklar, kısaltmalar ve akıllı duraklamayı kapatma için regresyon testleri eklendi.

### Doğrulama

- `.\\gradlew.bat --rerun-tasks :app:testDebugUnitTest :app:assembleDebug` — tüm görevler yeniden çalıştırıldı ve `BUILD SUCCESSFUL` sonucu alındı; yeni `SmartPauseCalculatorTest` dahil dört test geçti.
- Son doğrulama `.\\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — `BUILD SUCCESSFUL` (1 saniye; görevler güncel durumdaydı).
- Debug APK varlığı doğrulandı: `C:\\Users\\Administrator\\Documents\\Projeler\\SpeedReaderApp\\app\\build\\outputs\\apk\\debug\\app-debug.apk` (29.146.319 bayt; 21 Ekim 2026 15:31).
- Gerçek cihazda kısa/uzun Türkçe kelime geçişleri, yüksek WPM, farklı sistem yazı boyutları ve çok dar genişlik henüz görsel olarak doğrulanmadı. Font minimumu 10sp olduğundan fiziksel genişliği tüm cihazlarda karşılamak mümkün değilse okunabilirlik cihazda değerlendirilmelidir.

## Sonuç

` .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` başarıyla tamamlandı. Debug APK üretildi. Yerel birim testleri yeni Visual Search, RSVP paragraf sınırı, belge değişimi ve takvim aralığı senaryolarını içeriyor. Room tekrar tarama testi Android instrumentation kapsamına eklendi ancak bu turda cihaz/emülatörde çalıştırılmadı.

## Yapılan değişiklikler

| Alan | Değişiklik | Kanıt / sınır |
|---|---|---|
| Navigasyon | Orijinal PDF/EPUB ekranları kök navigasyonda URI parametreli rotalara taşındı. Okuyucu araç çubuğu `Screen.Main` rotasına dönüyor. | Derleme başarılı. Android geri düğmesi ve alt sekme durumu gerçek cihazda kontrol edilmedi. |
| Kütüphane taraması | `BookDao.upsertBookMetadata` aynı URI için başlık/formatı günceller, okuma konumu ve PDF sayfa ilerlemesini korur. Tek dosya ve klasör taraması bunu kullanıyor. | `MigrationTest.rescanningABookPreservesReadingProgressAndUpdatesMetadata` yazıldı; instrumentation test koşmadı. |
| RSVP PDF ilerlemesi | PDF sayfa ilerlemesi yazıldıktan sonra kelime yüzdesinin aynı alanı ezmesi kaldırıldı. EPUB kelime ilerlemesi dalı ayrı kaldı. | Build ve yerel testler geçti. |
| RSVP motor yaşam döngüsü | Motor artık ViewModel kapsamındaki bir sağlayıcıdan gelir. Yeni belge önceki oynatmayı durdurur; `play()` ikinci etkin döngüyü açmaz; ViewModel temizlerken belge durumu sıfırlanır. | Ardışık belge ve duraklatma için birim testi eklendi. Gerçek zamanlama profili alınmadı. |
| Paragraf gecikmesi | PDF/EPUB parser'ları gerçek paragraf bitişi kelime indekslerini `ParsedDocument` içine yazar. RSVP motoru section geçişi yerine chunk sonundaki paragraf sınırını kontrol eder. | Birim testi paragraf sonu ile paragraf içindeki kelimeyi ayırıyor. OCR çıktısında gerçek paragraf ayracı yoksa sınır bulunamayabilir. |
| Visual Search | Seçim ViewModel/domain akışına bağlandı; yanıt bir kez kabul edilir; doğru/yanlış sayacı güncellenir, feedback görünür ve sonraki tur başlar. Yetersiz/tekrarlı kelime listesi kilitlenmez. | Doğru, yanlış, çift yanıt ve küçük havuz testleri eklendi. |
| İstatistik dönemleri | Son 7 ve 30 gün filtresi ile sıfırlama aralığı bugünü içeren yerel takvim günlerine hizalandı. | 7 günlük tarih sınırı testi eklendi. UI filtreleme/silme Room ile uçtan uca çalıştırılmadı. |
| Kitap içinden egzersiz | EPUB spine sayısı parse edilerek gerçek 0 tabanlı bölüm konumu seçilir. Sayfa sayısı bilinmeyen PDF için hayali sayfa üretilmez; içerik sağlayıcı geçersiz indeksleri reddeder. | Derleme başarılı; gerçek EPUB/PDF belgeleriyle çalıştırılmadı. |
| Oturum takibi | EPUB orijinal görünümünde tracker yaşam döngüsü ve global sayfa ilerlemesi bağlandı. PDF orijinal görünümünde önceki sayfa geometrileriyle global kelime ofseti hesaplanıyor. DB oturum yazma hatası loglanıyor. | Analitik hâlâ kalibrasyon ister: EPUB sayfa numarası kelime sayısının yaklaşık vekilidir; oturum kalıcılığı `finishSession` içinde fire-and-forget olarak kalıyor. |

## Test ve derleme sonuçları

| Komut | Sonuç |
|---|---|
| Başlangıç ` .\gradlew.bat :app:testDebugUnitTest` | Başarılı, Gradle önbelleği mevcut sonucu kullanmıştı. |
| Düzenlemeler sonrası ` .\gradlew.bat :app:testDebugUnitTest` | İlk çalıştırmada yeni RSVP testi, test girdisindeki yanlış indeks varsayımı nedeniyle başarısız oldu; test beklentisi gerçek indeks API'sine göre düzeltildi. |
| Son ` .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` | **Başarılı.** 11 yerel birim testi; debug APK üretildi. |
| Room instrumentation | Test kaynak kodu eklendi; bu oturumda çalıştırılmadı. |

Derleme sırasında mevcut projede çok sayıda uyarı da raporlandı (deprecations, kullanılmayan değişken/parametreler, `ExperimentalCoroutinesApi` opt-in). Bu turdaki ana kapıyı engellemediler.

## Bu turda çözülmeyen / doğrulanmayı bekleyen bulgular

1. **Oturum yazımının deterministikliği:** `ReadingSessionTracker.finishSession()` veritabanı kaydını bağımsız IO coroutine'inde başlatıyor. Hata artık loglanıyor, fakat kayıt işlemi çağrı dönmeden tamamlanmış sayılmaz. Sonraki turda suspend tabanlı, sahipliği belirli bir API tercih edilmeli.
2. **Original mod analitikleri:** PDF kelime ofseti sayfa geometrisinin çıkarabildiği kelimelere bağlıdır. EPUB şu anda global sayfa indeksini kelime ilerlemesi için kullanır; istatistiklerde kesin kelime sayısı olarak sunulmamalıdır. Daha sağlam çözüm, WebView sayfalama ile spine metnini eşleştiren bir ölçüm sözleşmesi tanımlamaktır.
3. **Dosya hataları:** Erişim izni, silinmiş dosya ve bozuk belge hataları kitaplıkta kullanıcıya anlaşılır durum/eylem olarak sunulmuyor.
4. **OCR cache doğrulaması:** Kaynak fingerprint'i güçlü içerik hash'i değildir; aynı ad/boyutla değişen bir dosya eski cache'i kullanabilir.
5. **Büyük belge performansı:** Büyük ve karmaşık PDF/EPUB örnekleriyle açılış süresi, bellek, iptal ve sayfa geçiş performansı ölçülmedi.
6. **Gerçek cihaz navigasyonu:** Kök/alt NavHost arasındaki geçiş derleniyor; cihazda Kitaplığa dönüş, geri tuşu ve sekme seçimi doğrulanmadı.

## Önerilen yeni özellikler

Bu özellikler var olan envanterde tamamlanmış özellik olarak görünmüyor. Hiçbiri bu uygulama turunda geliştirilmedi.

| # | Öneri | Kullanıcı faydası | İlk uygulama yaklaşımı | Teknik etki / ön koşul | Öncelik ve kapsam |
|---|---|---|---|---|---|
| 1 | **Okuma hedefleri ve haftalık plan** | Günlük kelime/dakika hedefi, seri ve tamamlanma takibiyle düzenli çalışma | DataStore'da kişisel hedef; mevcut `ReadingSessionEntity` verisinden günlük toplam; hedef bildirimi isteğe bağlı | Düşük-orta; önce oturum ölçüm doğruluğu | **P1 / M** |
| 2 | **Kelimelik / kişisel sözlük** | Bilinmeyen kelimeyi kaydetme, tanım ve tekrar listesi | Seçili kelime için yerel Room tablosu; ilk sürüm çevrimdışı not/anlam, sonra isteğe bağlı sözlük sağlayıcısı | Orta; yeni entity/migration ve metin seçim akışı | **P1 / M** |
| 3 | **Aralıklı tekrar kartları** | Kaydedilen kelimeleri zamanlanmış kısa oturumlarla öğrenme | Yerel flashcard modeli ve basit SM-2 benzeri aralık planlayıcı | Orta; veri modeli ve planlayıcı unit testleri | **P2 / M** |
| 4 | **Okuma istatistiklerini dışa aktarma** | CSV/JSON olarak yedekleme ve kişisel analiz | Android SAF `CreateDocument`; kullanıcı seçtiği tarih aralığını dışa aktarır | Düşük-orta; export şeması ve kişisel veri kontrolü | **P2 / S-M** |
| 5 | **Senkronize TTS ve kelime vurgusu** | RSVP/klasik okumada metni dinleme ve takip etme | Android `TextToSpeech`, cümle/kelime callback'leri; lifecycle-safe durdurma/devam | Orta-yüksek; motor, dil paketi ve erişilebilirlik testleri | **P2 / L** |
| 6 | **Oturum öncesi seviye testi ve uyarlanabilir WPM** | Kişinin anlama düzeyine göre rahat ama verimli hız seçimi | Zamanlı kısa okuma ve 3–5 anlama sorusu; sonuçtan hız önerisi | Orta; soru içeriği ve sonuç kalibrasyonu gerekir | **P2 / M** |
| 7 | **PDF/EPUB yer imleri ve notlar** | Önemli bölüme veya sayfaya hızlı dönme | URI + biçime göre sayfa/kelime/spine konumu tutan Room entity; okuyucudan ekle | Orta; biçimler arası konum sözleşmesi ve migration | **P2 / M** |
| 8 | **Odak oturumu ve dikkat molaları** | 10/20/25 dakikalık okuma seansları ve planlı ara | Uygulama içi timer, okuma durumuna bağlı pause/resume, isteğe bağlı bildirim | Düşük-orta; lifecycle ve Android notification izni | **P3 / M** |
| 9 | **Belge kalite raporu** | PDF metin katmanı, sayfa boşluğu, OCR gerektiren alanları erkenden görmek | Parser istatistiklerinden içe aktarma özeti ve kullanıcıya sayfa seçerek OCR çalıştırma | Orta; parser/OCR hata durumları ve örnek belge seti | **P1 / M** |
| 10 | **Kullanıcı kontrollü yedekleme/geri yükleme** | Cihaz değişiminde kitap ilerlemesi, hedefler ve sözlüğü taşıma | SAF ile sürümlenmiş yerel zip/JSON export-import; URI erişim izinlerini yeniden seçtirme | Orta-yüksek; çakışma kuralları, schema sürümü, rollback ve veri güvenliği | **P2 / L** |

### Önerilen uygulama sırası

Önce **#9 Belge kalite raporu** (P1), çünkü OCR ve karmaşık belge davranışını görünür kılar; sonraki sırada **#1 Okuma hedefleri** (P1) ve **#2 Kelimelik** (P1) ürün değerini görece hızlı sağlar. Büyük kapsamlı **#5 TTS** ve **#10 Yedekleme** için oturum yaşam döngüsü, hata yüzeyleme ve kalıcı veri sözleşmesi daha güvenilir hale geldikten sonra başlanması önerilir.

**Durdurma noktası:** Uygulama bu özelliklerden hiçbirini içermez; kullanıcı seçimi alınana kadar yeni özellik geliştirmesi başlamaz.

## 21 Ekim 2026 — Orijinal PDF EISDIR düzeltmesi

### Kök neden ve kanıt

Gerçek Android cihazda `ContentResolver.openInputStream(uri)` akışının ilk `read()` çağrısı `EISDIR` verdi; geçici kopya, `PdfRenderer` ve PDFBox'a ulaşılmıyordu. Room veritabanının salt okunur kopyasında kayıtlı URI'ler geçerli `tree/<tree-id>/document/<document-id>` biçimindeydi. Hata URI'nin kitaplığa kaydedilmesinde değil, okuyucuya aktarılırken oluşuyordu.

### Değişiklik ve doğrulama durumu

Kök neden `Navigation.kt` içindeki iki rota tanımında bulundu: `NavType.StringType` `bookUri` parametresini zaten bir kez çözerken `Uri.decode()` tekrar çağrılıyordu. İkinci çözümleme, URI içindeki document ID'nin `%2F` karakterini gerçek `/` karakterine dönüştürerek belge kimliğini klasör yoluna bölüyordu. Böylece okuyucu dosya yerine klasörü açmaya çalışıyordu. `pdf_original` ve `epub_original` rotalarındaki fazladan `Uri.decode()` kaldırıldı. Tekil belge ve klasör içe aktarma izinleri `LibraryViewModel.kt` içinde READ|WRITE denenerek (sağlayıcı desteklemezse READ ile) kalıcılaştırılıyor. `PdfOriginalPageViewModel.kt` kaynak metadata, geçici dosya ve hata stack trace loglarını koruyor; yerel kopya doğrulaması sürüyor.

### Doğrulama

- `.\gradlew.bat :app:testDebugUnitTest` — başarılı.
- `.\gradlew.bat :app:assembleDebug` — başarılı.
- Debug APK `adb install -r` ile cihaza kuruldu; uygulama verileri ve Room kayıtları korundu.
- Düzeltilmiş APK ile cihazdaki mevcut kitaplardan biri açıldı. Orijinal PDF ekranında `11 / 111` sayfa göstergesi göründü ve yeni `PdfOriginalPage` Logcat kayıtlarında `EISDIR` ya da `SecurityException` oluşmadı. Önceki hata aynı cihaz/kitap ile yeniden üretildiğinden bu sonuç URI rotasındaki çift çözümlemenin kaldırılmasıyla ilişkilendirilebiliyor.

APK: `app/build/outputs/apk/debug/app-debug.apk`.


## 21 Ekim 2026 — RSVP adaptif tek satır kelime grubu

### Değişiklikler

- `RsvpScreen.kt`: kelime satırı ekranın gerçek Compose genişliği ile ölçülüyor. Aktif kelimenin ORP karakteri ekran merkezinde sabit tutuluyor; önceki ve sonraki belge kelimeleri gerçek glif genişliği, boşluk ve kullanılabilir yarım alan ölçümlerine göre satıra ekleniyor.
- Aktif kelimenin tamamı çiziliyor; tek kelime istenen fontta ORP çevresindeki alanlara sığmıyorsa font ölçülü ikili aramayla küçültülüyor. Satır kelime başına ayrı tek satırlı metinler kullanıyor ve okuma indeksi yalnızca motor tarafından ilerletiliyor.
- Okuma zamanlaması, WPM, paragraf ve noktalama gecikmeleri ile kontrol akışı aynı motor içinde bırakıldı.

### Doğrulama

- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL**; birim testleri ve Debug APK derlemesi tamamlandı.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Gerçek Android cihazında görünür sınırlar, sabit ORP ve uzun Türkçe kelimeler henüz bu değişiklik sonrası test edilmedi.

## 21 Ekim 2026 — RSVP çok kelimeli global ORP hizalaması

### Değişiklikler

- `RsvpScreen.kt`: kelime grubu artık aktif kelimenin ORP öncesi/sonrası yarı alanlarına göre değil, gerçek metin ve boşluk genişliklerinin toplamının kullanılabilir satıra sığmasına göre seçiliyor. Sol/sağ adaylar sırayla değerlendirilerek mümkün oldukça birden fazla kelime korunuyor.
- Sabit odak konumu, görünür grubun tamamı `TextMeasurer` ile ölçüldükten sonra aktif kelimenin gerçek karakter kutusunun merkezi üzerinden hesaplanıyor. Satır bu karakter ekran merkezine gelecek biçimde yerleştiriliyor; ORP hesabı yalnızca etkin kelimeyi belirliyor.
- WPM/okuma indeksi ve akıllı duraklama motoruna dokunulmadı.

### Doğrulama

- `.\\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL** (21 Ekim 2026).
- Debug APK: `C:\\Users\\Administrator\\Documents\\Projeler\\SpeedReaderApp\\app\\build\\outputs\\apk\\debug\\app-debug.apk`.
- APK boyutu: 29.148.211 bayt.
- Görsel hizalama hâlâ gerçek cihaz ekranında doğrulanmalı; Compose UI geometri testi eklenmedi.

## 21 Ekim 2026 — RSVP ORP taşma ve yazı boyutu regresyon düzeltmesi

### Kök neden

- Global ORP yerleşiminden sonra kelime grubu yalnızca toplam satır genişliğine göre seçiliyordu. Etkin ORP karakteri ekran merkezine taşındığında bu toplam genişlik denetimi sol ve sağdaki ayrı kullanılabilir alanları garanti etmiyordu; bu nedenle `sivri sakallı` ve `gibi siyah ve kivi` gibi gruplar bir tarafa taşabiliyordu.
- Tek kelime için yapılan font küçültme ölçümü, kelime grubundan önce çalışıyor ve ayarlanan yazı boyutunun gereğinden erken küçülmesine neden olabiliyordu. Motorun sabit karakter sayısı limiti de gerçek yazı boyutunu/ekran genişliğini dikkate almıyordu.

### Değişiklikler

- `RsvpScreen.kt`: adaptif grup artık kullanıcının seçtiği RSVP yazı boyutuyla, gerçek Compose metin ölçümü ve gerçek boşluk genişliği kullanılarak değerlendirilir.
- Grup, etkin kelimenin gerçek ORP karakteri merkezde kaldığında sol ve sağ yarı alanlara sığması şartıyla seçilir. En büyük sığan bitişik grup korunur; sığmadığında tek kelimeye düşülür. Görünür bağlam kelimeleri motor indeksini ilerletmez.
- `Tek Kelime`, `İkili`, `Üçlü` ve `Akıllı Grup` modlarının maksimum grup boyutları ekran yerleşiminde doğrudan uygulanır.
- Yalnızca tek kelimenin tamamı seçili boyutta kullanılabilir genişliğe sığmıyorsa o kelimenin çizim boyutu sınırlandırılmış ikili aramayla azaltılır. DataStore'daki yazı boyutu tercihi değiştirilmez; sabit ORP merkez koordinatı korunur.

### Doğrulama

- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Debug APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk` (29151159 bayt; SHA-256 `FC3BED282A16CFFA2D1F86238D8F9765766B877B4411DC9E978467F1E9558038`).
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` — `Success`; uygulama `adb shell monkey -p com.speedreader.app 1` ile başlatıldı. Gerçek metin örneklerinde taşma ve ORP koordinatının cihaz ekranında görsel kontrolü hâlâ kullanıcı testi bekliyor; bu görev için Compose geometri/UI testi eklenmedi.

## 21 Ekim 2026 — RSVP taşma güvenlik payı ve kelime adımı zamanlaması

### Kök neden

- `SpeedReadingEngine` geçiş sayısını çizim bağlamı metnindeki boşluklardan (`word.text.split(" ").size`) türetiyordu. Görünür grup birden fazla kelime içerdiğinde motor her adımda aynı sayıda gerçek kelime atlıyordu; bu, özellikle kısa kelimelerde atlama hissi oluşturabilir.
- WPM süresi `60000 / WPM` tam sayı bölümüyle hesaplanıyor ve grup kelime sayısıyla çarpılıyordu. Bu hem gerçek ilerlemeyi görünür bağlamla bağlıyor hem de süre hesabını gereksiz biçimde yuvarlıyordu.
- Adaptif grupta ORP sol/sağ kullanılabilir alanı sınırda kullanılıyordu. Son çizimdeki yatay padding ve yuvarlama için ayrıca küçük bir güvenlik alanı yoktu.

### Değişiklikler

- `SpeedReadingEngine.kt`: Her zamanlama turu aktif gerçek `ParsedWord` ve indeksi üzerinden hesaplanıyor; indeks her turda yalnızca `+1` ilerliyor. Çok kelimeli satır sadece görsel bağlam olarak kalıyor. Paragraf sonu kontrolü aktif indeksin gerçek paragraf sınırında olmasına göre yapılıyor.
- `SpeedReadingEngine.kt`: Temel gecikme `60000.0 / WPM` ile hesaplanıyor; mevcut akıllı noktalama/uzun kelime ve paragraf ek süreleri korunuyor. WPM veya zamanlama ayarları okuma sırasında değişince etkin döngü eski ayarlara takılı kalmıyor.
- `SpeedReadingEngine.kt`: Ekran ölçüsüne bağlı olmayan sabit 22 karakterlik grup sınırı kaldırıldı; gruplama ekranın gerçek ölçüm ve kullanılabilir alan hesabını belirleyen RSVP yerleşimine bırakıldı.
- `RsvpScreen.kt`: Kullanılabilir yatay genişlik azaltıldı, ORP'nin her iki yanında ek güvenlik payı bırakıldı ve tek kelimelik font küçültme kararı kelimenin toplam genişliği yerine sabit ORP merkezinden gerçek sol/sağ parçaların sığmasına göre veriliyor. ORP koordinatının grup çizimini güvenli kenarların dışına itmesi sınırlandırıldı.
- `ReadingProgressTest.kt`: Çok kelimeli bağlamda 528 WPM'de aktif indeksin her adımda bir artmasını ve 200/528 WPM temel zaman hesabını kapsayan regresyon kontrolleri eklendi.

### Doğrulama

- `.\gradlew.bat :app:testDebugUnitTest` — **BUILD SUCCESSFUL** (yeni RSVP kelime ilerleme testi dahil).
- `.\gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL**; testlerden sonraki kaynak durumu ile APK yeniden oluşturuldu.
- 528 WPM taban süresi `60000 / 528 = 113.64 ms` (milisaniyeye kesilince 113 ms); 200 WPM taban süresi 300 ms. Noktalama, uzun kelime ve paragraf ayarları fiilî ortalamayı artırabilir; arayüzde seçilen WPM temel hızdır.
- Gerçek Android cihazında yüksek WPM algısı ve tüm ekran genişliklerinde 36–44sp görsel taşma bu turda bağımsız olarak doğrulanmadı. Birim testi zamanlayıcı sırası için kanıt sağlar, çizim sınırları için gerçek cihaz/Compose geometri testi yerine geçmez.




- Son doğrulama: `.\\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL** (21 Ekim 2026, 16:21). APK: `C:\\Users\\Administrator\\Documents\\Projeler\\SpeedReaderApp\\app\\build\\outputs\\apk\\debug\\app-debug.apk`; 29.283.710 bayt; SHA-256 `D1CAD6A37FCBDE5A5914C0C3F08F601B3C75C6757B7673AE670C063B5ACE6252`.
- Bu son APK için `adb install -r app/build/outputs/apk/debug/app-debug.apk` — `Success`; `adb shell monkey -p com.speedreader.app 1` — etkinlik başlatma komutu başarılı. Ekrandaki taşma ve okuma hissi gerçek kullanımda kullanıcı tarafından kontrol edilmeyi bekliyor.

## 21 Ekim 2026 — RSVP ORP hizası ve WPM zamanlayıcı düzeltmesi

### Kod incelemesinde doğrulanan nedenler

- ORP satırının merkezi `TextMeasurer` ile düz metinden ölçülürken her kelime ayrı `Text` bileşenlerinde çiziliyordu. Ölçüm ve çizim farklı metin düzenleri üzerinden ilerlediği için kerning/glif yuvarlamaları ve ayrı yerleşim genişlikleri kelime grubu değiştiğinde küçük yatay farklar oluşturabiliyordu. Ayrıca geniş grubun kenar kısıtına zorla sıkıştırılması odak koordinatını merkezden uzaklaştırabiliyordu.
- Motor temel süreyi `60000 / WPM` olarak hesaplıyor; kısa kelimeleri otomatik atlayan ek bir minimum süre tespit edilmedi. Bununla beraber hız değişikliğinde bekleyen eski gecikme sonuna kadar bekleyebildiği için ekrandaki yeni hız bir sonraki adımda etkili oluyordu. Bu durum, hız düşürüldüğünde ilk kelime geçişinin eski tempoda tamamlanmasına neden olabiliyordu.

### Değişiklikler

- `RsvpScreen.kt`: ölçüm stili ve çizim stili aynı `TextStyle` değerlerini (boyut, ağırlık, SansSerif ve font sentezi) kullanıyor. Kırmızı odak karakteri, aynı kelime düzeninde `SpanStyle` ile işaretleniyor ve satırdaki odak kutusu ölçülmüş metinden alınıyor. Satır güvenli sınırlara sığıyorsa kenar boşluğu korunuyor; satır sığmıyorsa odak koordinatı kenara zorlanıp kaydırılmıyor.
- `SpeedReadingEngine.kt`: WPM değişimi mevcut gecikmeyi sinyalle kesiyor; etkin motor döngüsü aynı kelimeyi yeni ayarla yeniden zamanlıyor. Bir kelime yalnızca beklenen süre tamamlandığında ve belge/indeks/ayarlar hâlâ aynı olduğunda ilerletiliyor. Görsel bağlam grubu motor hız çarpanına katılmıyor.
- `ReadingProgressTest.kt`: temel süreler için 250 WPM = 240 ms, 500 WPM = 120 ms, 528 WPM = 113 ms (kesilmiş), 200 WPM = 300 ms kontrolleri eklendi.

### Doğrulama

- `.\gradlew.bat clean :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL**; temiz derlemede tüm birim testleri ve Debug APK tamamlandı.
- XML test sonuçları: 18 test, 0 failure, 0 error, 0 skipped.
- Temel hesap: 250 WPM → 240 ms; 500 WPM → 120 ms. Gerçek adımda akıllı noktalama, uzun kelime ve paragraf duraklamaları süreyi uzatır; gerçek ortalama hız temel WPM'den düşük olabilir.
- APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`.
- APK boyutu: 29152763 bayt; SHA-256: `8D6FF1B7468BC526071E71081031265B6080F3AD3404A685AA7CD7C6F15A788C`. ADB `install -r` başarılı; launcher etkinlik komutu çalıştı.
- Bir Android cihazı ADB üzerinden erişilebilir durumda; gerçek kitabın üzerinde ORP’nin sabit piksel koordinatı, dar ekran taşması ve kullanıcının 250/500 WPM algısı hâlâ görsel/etkileşimli cihaz testi gerektiriyor. Logcat taraması gerçek okuma zamanlaması ölçümü yerine geçmez.

- Final APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`; 29382675 bytes; SHA-256 `891D00DE024400C9AA4694E4C248C84AE29E3270BFE142546213BCD1E599C7B3`.

- Final verification after the report edit: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — BUILD SUCCESSFUL; 18 tests, 0 failures, 0 errors, 0 skipped.

- `adb install -r` — Success. `adb shell monkey -p com.speedreader.app 1` — main activity launch intent issued.

- Final validation: `.\gradlew.bat clean :app:testDebugUnitTest :app:assembleDebug` — BUILD SUCCESSFUL; 18 tests, 0 failures, 0 errors, 0 skipped.

- Final validation: `.\gradlew.bat clean :app:testDebugUnitTest :app:assembleDebug` — BUILD SUCCESSFUL; 18 tests, 0 failures, 0 errors, 0 skipped.

- Final installed Debug APK: 29152763 bytes; SHA-256 `8D6FF1B7468BC526071E71081031265B6080F3AD3404A685AA7CD7C6F15A788C`. `adb install -r` returned Success; `adb shell monkey -p com.speedreader.app 1` issued the launch intent.

## 21 Ekim 2026 — Göz Rehberi hareket biçimleri ve zamanlama düzeltmesi

### Kök neden (kodla doğrulandı)

- `LineReaderScreen.kt` içindeki ilerleme coroutine'i `LaunchedEffect(isPlaying, currentPageIndex, textLayoutResult, eyeGuidePath, wpm)` anahtarlarına bağlıydı. `Text` her yerleşim sonucu ürettiğinde `textLayoutResult` state'i güncelleniyor, çalışan coroutine iptal edilip yeni başlangıç zamanı ve başlangıç ilerlemesiyle tekrar başlıyordu. Bu, ilerlemeyi yeniden başlatan ve sıçrama hissi oluşturan doğrudan bir neden.
- `PdfOriginalPageScreen.kt` zamanlayıcısı `currentPageGeometry` ve `wpm` değişimine bağlıydı. Geometri kurulumu/yenilenmesi zamanlamayı baştan kurabiliyordu. PDF rehberi ayrıca satır genişliğini kelime sayısı oranına göre interpolasyon yapıyordu; kelime koordinatlarının gerçek geometrisi zaten elde edilebildiği hâlde kullanılmıyordu.
- Son tahmini süre özelliğinin kendisi kök neden olarak kanıtlanmadı. Metin okuyucudaki tahmin `remember` ile hesaplanıyor; ancak ilerleme state'inin ve `TextLayoutResult`'ın animasyon anahtarında bulunması animasyonu yeniden başlatabiliyordu.

### Değişiklikler

- `SettingsRepository` içinde DataStore kalıcı `eye_guide_motion_mode` ayarı eklendi. Eksik/eski tercih varsayılan olarak `Akıcı`; geçersiz değer de `Akıcı` kabul edilir.
- `EyeGuideMotion.kt`: Akıcı zaman temelli kesirli ilerleme, Zıplamalı mod için kontrollü adımlama ve Kelime Adımlı mod için kelime konumu yardımcıları; saf fonksiyon testleri eklendi.
- `LineReaderScreen.kt`: ilerleme döngüsünün anahtarlarından layout sonucu, satır yolu ve WPM kaldırıldı. WPM değişimi devam eden konumdan yeni zaman aralığıyla sürer. Hareket biçimi ile satır/sütun yolu ayrı tutulur. Metin modunda Kelime Adımlı rehber, ölçülen satır ve karakter kutularından kelime başlangıcına hizalanır.
- `PdfOriginalPageScreen.kt`: zamanlayıcı animasyon ilerleme/geometry/WPM state güncellemeleriyle yeniden başlatılmaz; PDF Kelime Adımlı ve Zıplamalı konumlandırması gerçek çıkarılmış kelime geometrisini kullanır. Seçenek ekran altındaki mevcut araç çubuğuna eklendi.

### Doğrulama

- `.\gradlew.bat :app:testDebugUnitTest` — ilk denemede bir import hatası bulundu ve düzeltildi; sonraki çalıştırma **BUILD SUCCESSFUL**.
- Bu rapor güncellemesi ve son hareket biçimi düzeltmelerinden sonra test/derleme tekrar çalıştırılmalı.
- Gerçek cihazda doğal hareket, duraklatma/devam ve satır/sütun sonu geçişleri henüz kullanıcı tarafından doğrulanmadı.

### Son doğrulama — Göz Rehberi

- ` .\gradlew.bat :app:testDebugUnitTest` — **BUILD SUCCESSFUL**.
- ` .\gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Nihai Debug APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`.
- Boyut: 29168903 bayt.
- SHA-256: `A04D4444F6B683577E9F2AF3F7421C9E94CB444B0D6BAB939C334B277519A456`.
- Metin okuyucu için dört yeni saf mantık testi dahil sekiz test sınıfında toplam 25 test, 0 başarısızlık, 0 hata ve 0 atlama.
- Fiziksel cihazda hareket akıcılığı, duraklatma/devam, satır/sütun sonu geçişleri ve mod kombinasyonları hâlâ kullanıcı testi bekliyor. Derleme ve birim testleri görsel akıcılığı kanıtlamaz.

### Nihai doğrulama — Göz Rehberi (21 Ekim 2026)

- ` .\gradlew.bat :app:testDebugUnitTest` — **BUILD SUCCESSFUL**; 25 test, 0 başarısızlık, 0 hata, 0 atlama.

- ` .\gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL**.

- APK yolu: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`
- Boyut: 29168903 bayt.
- SHA-256: `A04D4444F6B683577E9F2AF3F7421C9E94CB444B0D6BAB939C334B277519A456`.

- Gerçek cihaz testi henüz yapılmadı. Akıcılık, duraklatma/devam, satır/sütun sonu ve kelime hizalaması kullanıcı doğrulaması bekliyor.


## 21 Ekim 2026 — Göz Rehberi hareket motoru, geometri ve doğrulama

### Kod incelemesinde bulunan nedenler

- `LineReaderScreen.kt` rehber konumunu satırların toplam piksel genişliği üzerinde tek bir yatay mesafe olarak hesaplıyordu. Satırlar farklı uzunlukta olduğundan, satır geçişlerinde konumun yeni satırın gerçek başlangıç ve kelime koordinatlarıyla eşleşmesi garanti değildi.
- Sütun seçimi yalnızca X koordinatını satır ortasına taşıyor, Y ekseninde sütun hedef sırası oluşturmuyordu. Dolayısıyla seçilen yol hareketin güzergâhını değiştirmiyordu.
- `Akıcı`, `Zıplamalı` ve `Kelime Adımlı` seçenekleri aynı sayfa ilerleme zamanlayıcısını kullanıyor; mod ayrımı ağırlıklı olarak çizim sırasında uygulanıyordu. Zıplamalı hareket 20 kaba ilerleme basamağına yuvarlanıyordu.

### Değişiklikler

- `EyeGuideMotion.kt`: gerçek ölçülmüş nokta koordinatları arasında sürekli doğrusal interpolasyon eklendi. Zıplamalı ve Kelime Adımlı modlar aynı noktalar arasında ayrı ayrık hedefler seçiyor.
- Tarama yolu `LINE` ve `COLUMN` olarak ayrıldı. Satır yolu, satır içindeki gerçek kelime başlangıçlarından ilerliyor ve satır sonunda zikzak geçiş yapıyor; sütun yolu satırlar boyunca kelime sütunlarını dikey zikzak sıralıyor.
- `LineReaderScreen.kt`: rehber koordinatı artık toplam satır genişliğinden değil metin yerleşiminin gerçek kelime kutularından türetilen yol noktalarından hesaplanıyor. Mod değişikliği zamanlayıcıyı yeniden başlatmadan güncel hareket tercihine yansıyor; WPM değişikliği geçerli ilerleme konumundan zamanlamayı güncelliyor.
- `EyeGuideMotionTest.kt`: zaman temelli kesirli ilerleme, modların ayrık hedefleri, ölçülmüş noktalar arasında interpolasyon ve satır/sütun yol sırası için regresyon testleri eklendi.

### Doğrulama

- ` .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL**.
- Birim testleri: toplam 28 test; `EyeGuideMotionTest` içinde 7 test; 0 başarısızlık, 0 hata, 0 atlama.
- ADB bağlantısı doğrulandı: `R5CT90ERNCD`, `SM_S901E`.
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` — `Success`; uygulama verileri kaldırılmadı.
- `adb shell monkey -p com.speedreader.app 1` — başlatma isteği gönderildi; son doğrulamada süreç PID `4259` olarak çalışıyordu. Son 300 Logcat satırında `FATAL EXCEPTION` veya `AndroidRuntime` çökme kaydı bulunmadı.
- APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`.
- APK boyutu: 29.218.286 bayt. SHA-256: `5CF6AE6A7B7908E991835CFFF210FE3D34466CADAAE446E6F0433000255F0079`.
- Fiziksel cihazda metin okuyucu içinden altı kombinasyonun (satır/sütun × üç hareket biçimi) ekran üzerinde tek tek etkileşimli hareket gözlemi tamamlanamadı. APK'nın kurulması ve uygulamanın açık kalması, gerçek hareket akıcılığının cihazda doğrulandığını kanıtlamaz. Kullanıcının gerçek cihaz deneyimi bekleniyor.

### Sınırlar

- Sütun yolu, metindeki satırlarda aynı kelime ordinaline göre dikey hedefler kurar. Satırların farklı kelime sayısı olduğu için eksik sütunları atlar; tam sayfa dizgi/çok sütunlu gazete düzeni tanıma içermez.
- Metin okuyucu için rehber geometrisi gerçek karakter kutularından ve kelime başlangıçlarından hesaplanır. Bu doğrulama PDF orijinal sayfa ekranındaki ayrı çizim yolunun davranışını kapsamaz.

## 21 Ekim 2026 — Göz Rehberi zikzak regresyon düzeltmesi

### Doğrulanan neden

- `EyeGuideMotion.kt` içindeki `eyeGuidePathPoints`, satır yolunda çift satırları `asReversed()` ile ters çeviriyordu. Sütun yolunda da her ikinci sütun `asReversed()` ile aşağıdan yukarıya sıralanıyordu. Bu, istenmeyen yön değişiminin doğrudan nedeniydi; önceki yol testi de bu zikzak davranışını beklenen sonuç sayıyordu.
- `LineReaderScreen.kt` animasyon döngüsü zaten `LaunchedEffect(isPlaying, currentPageIndex)` ile çalışıyor ve ilerlemeyi kare zamanına göre hesaplıyor. Metin yerleşim state'i bu efekti anahtarlamadığından mevcut kanıtta yeniden başlatma/zıplamanın bu döngüden geldiği doğrulanmadı. Bu düzeltmenin kapsamı, kesin olarak hatalı yol sıralamasıdır.

### Değişiklikler

- Satır hedefleri gerçek X koordinatına göre artan sırada sıralanıyor; her satır soldan sağa kalıyor.
- Sütun hedefleri mevcut kelime sıra numarası sütunlarına göre gruplanıyor ve her grupta Y koordinatına göre artan sırada ilerliyor. Sütunlar da aynı yönde başlıyor.
- Yol regresyon testleri, ters sıralanmış giriş noktalarıyla her satırdaki soldan sağa ve her sütundaki yukarıdan aşağıya yönü doğruluyor.
- Üç hareket biçiminin ilerleme seçimi ve ayarları değiştirilmedi. Akıcı hareketin fiziksel cihaz üzerindeki pürüzsüzlüğü yalnızca derleme veya bu saf yol testlerinden çıkarılamaz.

### Doğrulama

- `.\gradlew.bat :app:testDebugUnitTest` — **BUILD SUCCESSFUL**.
- `.\gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL**.
- `adb devices -l` ile `R5CT90ERNCD` (`SM_S901E`) cihazı bağlı bulundu.
- `adb install -r app/build/outputs/apk/debug/app-debug.apk` — **Success**; uygulama kaldırılmadı ve veriler temizlenmedi.
- `adb shell monkey -p com.speedreader.app 1` — başlatma isteği gönderildi; süreç PID `10282` olarak çalışıyordu. Kontrol edilen son 500 Logcat satırında `FATAL EXCEPTION` veya `AndroidRuntime` eşleşmesi yoktu.
- Debug APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`; boyut 29.173.339 bayt; SHA-256: `491151F0F8D4389FC0BAF246C3A403501786CD59AB603B37E2217205D3F5FF17`.
- Kullanıcıya özgü kitap içinde Akıcı/Zıplamalı/Kelime Adımlı × Satır/Sütun altı kombinasyonun gerçek hareket gözlemi yapılmadı. Kullanıcının cihaz denemesinden sonuç bekleniyor.


## 21 Ekim 2026 — Göz Rehberi metin okuyucusu için güvenli alt çizgi

### Kök neden ve seçilen yaklaşım

- `LineReaderScreen.kt` önce gösterge noktasını her satırın dikey ortasında çiziyordu; bu doğrudan karakter gliflerinin üstüne gelmesine neden oluyordu.
- Önceki saf yol testleri sıralamayı ve nokta interpolasyonunu kontrol ediyordu, gerçek `TextLayoutResult` satır geometrisini veya ekranda gösterge çiziminin metinle çakışmadığını kontrol etmiyordu.
- Metin okuyucusunda gösterge artık her kelime hedefinin gerçek satır alt sınırından 3 dp aşağıya yerleştirilen kısa bir alt çizgi. X konumu ölçülmüş kelime başlangıçlarından türetiliyor; satır yolu için aktif satır yol ilerlemesinden belirleniyor ve satır sonundaki geçiş, çizgiyi metnin içinden çapraz geçirmiyor. Kolon yolunda X/Y hedef sırası, ölçülmüş noktaların mevcut sütun düzeni üzerinden seçiliyor.
- `LocalDensity` ile bütün `TextLayoutResult` piksel koordinatları dp'ye dönüştürülüyor. Çizginin tamamı metin alanında sığmıyorsa çizilmiyor; alt satıra veya yazı gliflerine itilerek bindirilmiyor.
- `eyeGuideWordProgress` ilerlemeyi `[0, 1]` aralığında tutuyor. `eyeGuideActiveRow` satırların farklı kelime sayılarını dikkate alıyor ve bunun için regresyon testi eklendi.

### Doğrulama

- ` .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — **BUILD SUCCESSFUL**; birim testleri geçti (29 test, 0 başarısızlık/hata/atlama) ve Debug APK derlemesi başarılı.
- Yeni regresyon testi boş yol ve değişken uzunluktaki satırlar arasında etkin satır seçimini kapsıyor. Saf hareket testleri ara değerleri, sınırların kırpılmasını ve satır/sütun hedef sırasını doğruluyor.
- Fiziksel cihaz `R5CT90ERNCD` (`SM_S901E`), çözünürlük 1080×2340; `adb install -r app/build/outputs/apk/debug/app-debug.apk` — **Success**, kullanıcı verileri temizlenmedi.
- Gerçek ekranda önceki tam genişlikli çizginin bir satırın altında gösterildiği, sonraki kısa çizginin de metin glifleriyle çakışmadan yazının hemen altında göründüğü ekran görüntüsüyle kontrol edildi. Ancak kurulu uygulama otomatik olarak PDF'in ayrı `PdfOriginalPageScreen` akışında açılıyor. Bu ekranın kendi `Canvas` tabanlı gösterge motoru farklı olduğundan, bu görevdeki `LineReaderScreen` alt çizgisinin Akıcı/Zıplamalı/Kelime Adımlı × Satır/Sütun altı kombinasyonunu fiziksel cihazda etkileşimli biçimde doğrulayamadım. Cihaz kurulumu ve ekran görüntüsü sürekli animasyon akıcılığını tek başına kanıtlamaz.
- Debug APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`.
- Boyut: 29.416.610 bayt. SHA-256: `82609A29B74936F1E585FFC00D4B00D9A840CFAA9294C5C3FB33F39EFECA6A92`.

### Kalan sınırlamalar

- Kolon taraması, hâlâ satırlardaki kelime sırasına göre oluşturulan sütun gruplarını kullanır; gerçek gazete/çok sütunlu sayfa bölümlendirmesi yapmaz.
- PDF'in `PdfOriginalPageScreen.kt` içindeki ayrı `Canvas` çizim yolu bu metin okuyucusu düzeltmesinin parçası değildir ve ayrı cihaz doğrulaması gerektirir.
- Cihazda Akıcı modun zaman içindeki kare kare hareketi, duraklatma/devam ve altı kombinasyonun tamamı kanıtlanmadığı için görev, gerçek cihaz hareket kriterleri açısından **kısmen doğrulandı** olarak bırakılmıştır.
## 21 Ekim 2026 — Göz Rehberi Akıcı satır taraması

### Kök neden
- PDF ekranındaki Akıcı rehber, sayfa genelindeki kelime ilerlemesini satırın sol/sağ koordinatlarına uyguluyordu. Böylece gerçek satır süresi bağımsız değildi; satır değişiminde noktanın yolu ve hızı satır geometrisinden kopabiliyordu.
- `LaunchedEffect` sayfa geometrisi değişiminde yeniden başlatılabiliyordu; bu anahtarı kaldırarak animasyonun normal geometri yenilemesinde yeniden sıfırlanmasını önledim.

### Değişiklikler
- `EyeGuideMotion.kt`: WPM ve satırdaki kelime sayısından süre hesaplayan `eyeGuideRowDurationMs` ve satır boyunca Y sabitken düz X interpolasyonu yapan `eyeGuideRowPosition` eklendi.
- `PdfOriginalPageScreen.kt`: Akıcı mod için ölçülen aktif satırın altındaki yatay tarama çizgisi sağdan sola hesaplanıyor; Zıplamalı/Kelime Adımlı çizim dalı korunuyor. Sürekli zamanlayıcının effect anahtarı geometri state'ini içermiyor.
- `EyeGuideMotionTest.kt`: yatay monotonluk, sabit Y ve WPM/kelime sayısı süre hesapları için testler eklendi.

### Doğrulama
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug` — BUILD SUCCESSFUL; 36 test, 0 başarısızlık.
- Cihaz: `R5CT90ERNCD` (`SM_S901E`), 1080×2340, 480 dpi.
- APK kurulumu `adb install -r` ile başarılı; `adb shell monkey -p com.speedreader.app 1` başlatma isteğini gönderdi. Uygulama PID 25360 ile çalışıyor; kontrol edilen son 800 Logcat satırında `FATAL EXCEPTION` / `AndroidRuntime` eşleşmesi yok.
- Son APK: `C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\app\build\outputs\apk\debug\app-debug.apk`; 29.420.597 bayt; SHA-256 `19270D6CF341637220E9A7F6C1D049BAB430EFC6335379525DFDB5112D5B9F18`.
### Sınırlar
- Bu sürümde Akıcı satırın düz yatay interpolasyonu ve WPM süresi eklendi; gerçek cihazda kullanıcı tarafından gözlenen yumuşak satır geçişi ayrıca görsel olarak doğrulanmalı.




