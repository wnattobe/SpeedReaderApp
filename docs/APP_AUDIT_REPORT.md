# SpeedReaderApp — Derinlemesine Uygulama İnceleme Raporu

**Tarih:** 21 Ekim 2026  
**Kapsam:** Kaynak kodu, gezinme akışları, kalıcı veri, belge ayrıştırma, okuma motorları, eğitim, istatistik ve mevcut testler.  
**Yöntem:** İlk inceleme salt okunurdu. 21 Ekim 2026 uygulama güncellemesi bu raporun ardından gerçekleştirildi; güncel durum `IMPLEMENTATION_REPORT.md` dosyasında.

**Durum güncellemesi (21 Ekim 2026):** Aşağıdaki ilk inceleme bulgularından navigasyon, kitap ilerlemesi, RSVP PDF yazımı, Visual Search, RSVP motoru, paragraf gecikmesi, istatistik dönemleri ve kitap içi egzersiz konumu bu turda ele alındı. Uygulanan değişiklikler, test kanıtı ve sınırlamalar için [IMPLEMENTATION_REPORT.md](IMPLEMENTATION_REPORT.md) dosyasına bakın. İlk inceleme salt okunurdu; bu durum notu sonradan uygulama değiştirildiğini belirtir.

## 1. Yönetici özeti

SpeedReaderApp, Kotlin ve Jetpack Compose ile geliştirilen yerel bir Android hızlı okuma uygulamasıdır. PDF ve EPUB dosyalarını içe alır; klasik metin, satır/odak rehberi, RSVP hızlı okuma ve orijinal belge görünümü sunar. Kitap ilerlemesi ve okuma oturumları Room veritabanında, tercihlerin çoğu DataStore'da saklanır. Eğitim bölümünde dokuz strateji tanımlıdır.

Temel mimari işlevsel bir başlangıç sunuyor; ancak öncelikli riskler ekran geçişleri ve veri tutarlılığı çevresinde. Kod incelemesinde şu önemli bulgular ortaya çıktı:

1. **Kitaplığa dönüş rotası uyuşmuyor:** okuyucu ekranlarındaki dönüş eylemleri kök `NavController` ile `Screen.Library` rotasına gider; bu rota sadece `MainScreen` içindeki ayrı `NavHost`ta tanımlı. Kök grafik rotayı tanımıyor.
2. **Klasör taraması okuma ilerlemesini kaybettirebilir:** aynı URI yeniden tarandığında sıfır ilerlemeli `BookEntity`, Room `REPLACE` ile mevcut kaydı değiştirebilir.
3. **PDF RSVP ilerlemesi birbiriyle çelişen iki yazımla kaydediliyor:** sayfa yüzdesi yazıldıktan sonra kelime indeksinden hesaplanan yüzde aynı alanı yeniden güncelliyor.
4. **Visual Search etkileşimi tamamlanmamış:** seçenek düğmelerinin `onClick` gövdesi boş; doğru/yanlış sayaçlarını artıran bir yol görünmüyor.
5. **Okuma analitiği bazı modlarda tutarlı değil:** orijinal PDF okuyucusu oturumu sıfır indeksle başlatıyor ve sayfa bazında indeks kullanıyor; orijinal EPUB ekranında oturum takip bağlantısı yok.
6. **RSVP motorunun yaşam döngüsü belirsiz:** Hilt singleton motor kendi coroutine scope'unu kuruyor ve ekran/ViewModel kapanınca bu scope kapatılmıyor.

Bu görevde `:app:testDebugUnitTest` çalıştırıldı ve başarılı oldu. Gerçek cihaz/emülatör akışları, OCR'ın Play Services bulunmayan cihazlarda davranışı ve büyük/düzensiz PDF/EPUB örnekleri bu turda test edilmedi.

## 2. Uygulama sınırları ve mimari

### Teknoloji yığını

| Alan | Kaynakta görülen teknoloji |
|---|---|
| Android ve dil | Kotlin 1.9.24, Android Gradle Plugin 8.3.0, Java 17, minSdk 26, compileSdk/targetSdk 34 |
| UI ve navigasyon | Jetpack Compose, Material 3, Navigation Compose 2.7.7 |
| Dependency injection | Hilt 2.51.1 |
| Yerel veri | Room 2.6.1, DataStore Preferences 1.0.0 |
| PDF | PDFBox Android 2.0.27.0, Android `PdfRenderer` |
| EPUB ve HTML | epublib 3.1, Jsoup 1.17.2, WebView |
| OCR | Google Play Services tabanlı ML Kit Text Recognition |
| Test | JUnit 4.13.2, AndroidX instrumentation test altyapısı |

İncelenen kaynak ve yapılandırmalarda ayrı sunucu/API katmanı veya kullanıcı hesabı sistemi görünmüyor. Belge ayrıştırma ve temel veriler cihazdaki uygulama katmanlarında işleniyor; sonuç bu kaynak incelemesiyle sınırlıdır.

### Katmanlar

- **Sunum:** `app/src/main/java/com/speedreader/app/presentation/` Compose ekranlarını, gezinmeyi ve ViewModel'leri içerir.
- **Domain:** `domain/model`, `domain/parser`, `domain/rsvp`, `domain/statistics`, `domain/training` veri modellerini, okuma mantığını, oturum takibini ve egzersiz stratejilerini içerir.
- **Data:** `data/parser` PDF/EPUB/OCR işlemlerini; `data/local` Room tablolarını ve DAO'ları; `data/repository` DataStore tercihlerini yönetir.
- **DI:** `di/AppModule.kt` veritabanı ve RSVP motorunu sağlar; `di/TrainingModule.kt` eğitim içerik sağlayıcısını bağlar.
- **Başlangıç:** `SpeedReaderApplication.kt` Hilt'i ve PDFBox kaynaklarını başlatır; `MainActivity.kt` tema ve navigasyonu açar.

Genel katman ayrımı anlaşılır. En belirgin sahiplik problemi, durum tutan `SpeedReadingEngine` bileşeninin singleton ve kendi bağımsız coroutine scope'u ile yönetilmesidir. Kök ve alt navigasyon grafikleri arasındaki rota sahipliği de açık hale getirilmelidir.

## 3. Ekranlar ve kullanıcı akışları

### Ana menü

`presentation/main/MainScreen.kt` alt menüde dört bölüm sunar:

- **Kitaplık:** kitap ekleme, klasör tarama, arama, sıralama, grid/liste tercihi ve okumayı başlatma.
- **Okunanlar:** son okunanlara yönelik `Recent` filtreli kütüphane.
- **Egzersizler:** dokuz göz/okuma egzersizine giriş.
- **Ayarlar:** RSVP, tipografi, vurgu, tema, PDF/EPUB açılış modu ve OCR ayarı.

Kök `presentation/navigation/Navigation.kt` ve `MainScreen.kt` ayrı `NavHost` ve `NavController` kullanıyor. Bu yapı sekmelerin durumunu koruyabilir; fakat ekranın hangi grafik üzerinden gezinme yapacağı açık olmalı. Mevcut “Kitaplığa dön” çağrısı bu kurala uymuyor.

### Okuma modları

| Mod | İşlev | Not |
|---|---|---|
| Klasik metin okuyucu | Sayfalama, yazı boyutu/aile, tema, hizalama, paragraf aralığı, biyonik vurgu, içindekiler ve mod geçişi | EPUB sayfalaması gerçek satır ölçümü yerine karakter kapasitesi tahmini kullanır. |
| RSVP | WPM, oynat/duraklat, kelime/cümle atlama, kelime gruplama, akıllı duraklama, uzun kelime/paragraf gecikmesi, yazı boyutu | Bu ilk incelemede PDF ilerleme çakışması ve singleton motor riski bulundu; uygulama turunda bu kod yolları düzeltildi. Kalan analitik sınırlamaları IMPLEMENTATION_REPORT.md içindedir. |
| Satır okuyucu | Sayfa/satır geçişi, oynatma, Eye Guide, biyonik okuma ve yazı tercihleri | Karmaşık PDF sütunlarında geometri/vurgu eşlemesi sınırlı olabilir. |
| PDF orijinal görünümü | Sayfa görüntüleme, ön yükleme/cache, metin geometrisi, çizgi/odak modu ve otomatik sayfa geçişi | Analitik kelime sayacı sayfa bazlı indekse dayanır; oturum başlangıcı sabit sıfırdır. |
| EPUB orijinal görünümü | WebView ile kaynak HTML/CSS, bölüm/sayfa geçişleri ve arka plan sayfalaması | Diğer okuyucularla aynı oturum takibi görünmüyor; büyük kitaplar ilk açılışı uzatabilir. |

### Dosya içe aktarma

`LibraryScreen.kt`, Android Storage Access Framework ile tek PDF/EPUB veya klasör seçimi sağlar. `LibraryViewModel.kt` kalıcı URI okuma izni almaya çalışır ve klasörün alt dizinlerini özyinelemeli tarar. Tür belirleme dosya uzantısı/MIME türüyle yapılır. Hataların çoğu yalnızca `printStackTrace()` ile kayda geçtiğinden kullanıcıya anlaşılır bir hata ve toparlanma eylemi sunulmaz.

## 4. Veri modeli ve kalıcılık

Room veritabanı `speedreader_db`, şema sürümü 8'dir.

| Tablo | Amaç | Başlıca alanlar |
|---|---|---|
| `books` | Kitap ve ilerleme | URI anahtarı, başlık, format, son kelime konumu, yüzde, PDF sayfası/toplam sayfa |
| `reading_sessions` | Okuma oturumları ve analitik | Kitap/format/mod, başlangıç/bitiş, aktif süre, okunan kelime, indeksler, WPM, tamamlandı bilgisi |
| `ocr_cache` | PDF OCR önbelleği | URI, sayfa, kaynak parmak izi, çıkarılan metin |

Şema `data/local/SpeedReaderDatabase.kt`, erişim `BookDao.kt` ve `ReadingSessionDao.kt`, geçişler `di/AppModule.kt` içindedir. Migration testi v5 veritabanından sürüm 8'e açılmayı kontrol etmeyi amaçlar.

Tercihler `reader_settings` DataStore'da tutulur: okuma teması, yazı boyutu/aile, aralıklar, kütüphane görünümü, RSVP hızı ve duraklamaları, biyonik düzey, belge görünüm modları ve OCR tercihi. OCR varsayılanı kapalıdır.

### Kalıcılık riskleri

- **Tekrar tarama:** aynı URI için `OnConflictStrategy.REPLACE`, sıfır başlangıç değerli `BookEntity`'yi tekrar kaydederek önceki ilerlemeyi silebilir.
- **PDF RSVP:** `updatePdfProgress()` sonrasında `updateProgress()` yüzdeliği kelime indeksiyle tekrar yazabilir. Sayfa ve yüzde aynı ölçümü temsil etmez.
- **Oturum yazımı:** `ReadingSessionTracker.finishSession()` veritabanı işini bağımsız `CoroutineScope(Dispatchers.IO)` içinde başlatıyor; çağıran sonuçtan haberdar olmuyor.
- **OCR cache:** parmak izi URI son segmenti ve dosya boyutundan oluşuyor. Aynı isim/boyutta değişen dosyada eski metin seçilebilir.
- **Kitap silme:** ViewModel/DAO silme metodu var, fakat incelenen kullanıcı arayüzünde çağrılmıyor. Sonradan bağlanacaksa oturum, OCR cache, kapak dosyası ve kalıcı URI izni yaşam döngüsü de ele alınmalı.

## 5. Belge işleme ve okuma motoru

### PDF ayrıştırma ve OCR

`data/parser/PdfParser.kt`, PDFBox ile PDF'yi açar ve sayfaları ayrı section/word listelerine dönüştürür. Metin boş veya anlamsızsa ve OCR tercihi açıksa `PdfOcrService.kt`, `PdfRenderer` ile ilgili sayfayı bitmap'e render eder ve ML Kit metin tanımayı çağırır. Sonuç `ocr_cache` tablosunda saklanabilir. OCR servisi tek eşzamanlı işlem için `Mutex` kullanır; bitmap ve PDF kaynaklarını `finally` içinde kapatmaya çalışır.

Sınırlamalar:

- PDF ayrıştırması tüm sayfalarda sırayla çalışır ve kelimeleri bellekte toplar; çok uzun belgelerde ilk açılış süresi ve bellek maliyeti artabilir.
- OCR yapılandırması Latin metin tanıma kullanır. Türkçe karakterler, tablo/çok sütun ve olağandışı fontlarla gerçek belge testleri gerekir.
- OCR hatası servis içinde boş metne dönüştürülür; üst ekranlarda bu durum her zaman açık bir kullanıcı mesajı üretmez.
- `buildParagraphsFromLines` noktalama ve satır sonu hecelemesine dayalı sezgisel kurallarla çalışır; belge düzenini genel durumda eksiksiz korumaz.

### EPUB ve orijinal görünüm

`EpubParser.kt`, epublib spine öğelerini okur; Jsoup ile `p` ve başlık öğelerinden metin çıkarır, bölüm başına global kelime indeksleri oluşturur. Orijinal görünüm `EpubOriginalPageViewModel.kt` ve WebView ile kaynak HTML/CSS gösterir. Bu iki yolun sayfalama ve bölüm eşlemesi farklı olduğundan modlar arası ilerleme eşlemesi doğrulanmalıdır.

### RSVP motoru

`SpeedReadingEngine.kt` WPM üzerinden kelime süresi üretir; `SmartPauseCalculator.kt` noktalama ve kelime uzunluğuna göre gecikme uygular; `ORPCalculator.kt` kelime içi odak indeksini bulur. Bununla beraber paragraf gecikmesi `checkIfEndOfParagraph()` içinde gerçek paragraf sınırları yerine section değişimiyle hesaplanır. PDF'de section sayfa, EPUB'da spine bölümü anlamına gelir; dolayısıyla ayar her gerçek paragraf sonunda tetiklenmez.

## 6. Bulgular ve öncelikler

Seviyeler tahmini etkiyi gösterir; üretimde ölçülmüş hata sıklığı değildir.

### P1 — Kullanıcı akışı / veri bütünlüğü

**A1. Okuyucudan kitaplığa dönüş rotası kök grafikte yok**  
Kanıt: `presentation/navigation/Navigation.kt` kök rotaları; `presentation/main/MainScreen.kt` alt rota tanımları; `presentation/reader/NormalReaderScreen.kt` ve `PdfOriginalPageScreen.kt` içindeki `navigate(Screen.Library.route) { popUpTo(0) }` çağrıları. `Screen.Library` sadece iç NavHost'ta kayıtlı.  
Etki: Geri dönüş eylemi geçersiz rota hatası oluşturabilir.  
Öneri: Tek bir rota sahipliği kuralı belirleyip dönüş çağrılarını kök grafiğin desteklediği şekilde düzenleyin. UI gezinme testi ekleyin.

**A2. Klasör tekrar taraması kitap ilerlemesini sıfırlayabilir**  
Kanıt: `presentation/library/LibraryViewModel.kt` iki ekleme yolunda sıfır başlangıçlı `BookEntity` yaratır; `data/local/BookDao.kt` insert stratejisi `REPLACE`.  
Etki: Aynı URI tekrar bulunduğunda son okuma konumu, PDF sayfası ve yüzde başlangıç değerlerine dönebilir.  
Öneri: Mevcut kayıt varsa ilerleme alanlarını koruyan atomik upsert uygula. Yeni kitap ve tekrar tarama için DAO regresyon testi ekle.

**A3. RSVP PDF ilerlemesi kelime yüzdesiyle ikinci kez yazılıyor**  
Kanıt: `presentation/rsvp/RsvpViewModel.kt` `saveProgress()` önce PDF sayfa ilerlemesi yazar, daha sonra her format için `updateProgress()` çağırır; `BookDao.kt` ikinci sorguda `progressPercent` alanını değiştirir.  
Etki: Kitap kartındaki yüzde kayıtlı gerçek PDF sayfasıyla uyuşmayabilir.  
Öneri: PDF ve EPUB yollarını birbirini dışlayan dallara ayır ve ilerleme politikasını tek noktada tanımla.

### P2 — Özellik ve analitik doğruluğu

**A4. Visual Search seçimleri tepki vermiyor**  
Kanıt: `presentation/training/ActiveExerciseScreen.kt` içindeki `ChoiceGrid` `OutlinedButton(onClick = { })`; `correctAnswers`/`wrongAnswers` alanları için artış yapan kod görünmüyor.  
Etki: Seçim sonuç üretmiyor ve sonuç penceresindeki doğruluk değerleri anlamsız kalıyor.  
Öneri: Seçim olayını ViewModel/domain katmanına taşı, doğru/yanlış geri bildirimi ve sayaçları ekle, strateji testleri oluştur.

**A5. Orijinal PDF oturum sayacı belge geneli indeks değil**  
Kanıt: `presentation/reader/PdfOriginalPageScreen.kt`, oturum başlatırken `currentWordGlobal = 0` kullanır; otomatik okuma döngüsü `activeWordGlobal` değerini yalnızca o sayfanın kelime sayısından üretir.  
Etki: Sayfa değişince kelime sayısı geriye gidebilir veya sıfırdan başlamış gibi görünebilir; oturum WPM değeri güvenilir değildir.  
Öneri: PDF geometri kelimelerini belge geneli indekse eşle; bu mümkün değilse o metrikleri yanlış kesinlikle raporlama.

**A6. EPUB orijinal ekranı oturum takip sistemine bağlanmamış**  
Kanıt: `presentation/reader/EpubOriginalPageScreen.kt` içindeki yükleme/sayfalama kodunda `ReadingSessionTracker` çağrısı görünmüyor.  
Etki: Bu modda okunan süre ve ilerleme analitik toplamlarına girmeyebilir.  
Öneri: Bölüm/sayfa hareketi veya süreye dayalı tutarlı bir oturum sözleşmesi ekle.

**A7. RSVP motoru singleton ve scope'u bağımsız**  
Kanıt: `di/AppModule.kt` `provideSpeedReadingEngine` sağlayıcısı singleton; `domain/rsvp/SpeedReadingEngine.kt` kendi `CoroutineScope(Dispatchers.Default + SupervisorJob())` scope'unu açar; `RsvpViewModel.onCleared()` sadece pause çağırır.  
Etki: Okuma durumu oturumlar arasında paylaşılabilir ve coroutine scope'unun yaşam döngüsü belirsiz kalır.  
Öneri: Motor örneğini ViewModel/okuma oturumuna bağla veya scope'u açıkça dışarıdan yönet. Ardışık kitap oturumlarını test et.

**A8. Paragraf gecikmesi gerçek paragraf sonlarına göre değil section değişimine göre çalışıyor**  
Kanıt: `SpeedReadingEngine.checkIfEndOfParagraph()` section indekslerini karşılaştırır; PDF parser her sayfa, EPUB parser her spine öğesi için section üretir.  
Etki: Paragraf sonu ayarı çoğunlukla sayfa/bölüm sınırında tetiklenir.  
Öneri: Kelime/paragraph modeline gerçek paragraf sınırı bilgisi ekle.

**A9. “Son 7 gün” istatistik sıfırlama aralığı 8 takvim gününe uzanabilir**  
Kanıt: `presentation/statistics/StatisticsViewModel.kt` başlangıç saatini bugünden 7 gün önce gece yarısı, bitişi yarın gece yarısı alır; DAO alt sınırı dahil, üst sınırı hariç tutar.  
Etki: Beklenenden eski oturumlar da silinebilir.  
Öneri: “Son 7×24 saat” ile “bugün dahil 7 takvim günü” kararını netleştir ve filtre/silme tarih aralıklarını ortak hesaplat.

**A10. Egzersiz kitap konumunda geçersiz bölüm/sayfa seçilebiliyor**  
Kanıt: `presentation/training/ExerciseSetupViewModel.kt` EPUB için `nextInt(1, 20)` kullanır, oysa spine indeksleri 0 tabanlıdır ve gerçek bölüm sayısı alınmaz. PDF sayfa sayısı bilinmiyorsa 1–49 arasında tahmin sayfa seçer.  
Etki: Seçilen konum kitapta bulunmayabilir ve yedek içerik/boş sonuç oluşabilir.  
Öneri: Gerçek sayfa/bölüm sınırını içerik sağlayıcıdan al; yalnız geçerli aralıktan seçim yap.

### P3 — Dayanıklılık ve bakım

**A11. Dosya işlemi hataları kullanıcıya aktarılmıyor**  
Kanıt: `LibraryViewModel.addDocument`, `addDirectory` ve `deleteBook` hata yakalama bloklarında çoğunlukla `printStackTrace()` kullanır.  
Öneri: ViewModel durumunda hata/başarı sonucu göster; izin kaybı halinde yeniden seçme akışı sun.

**A12. OCR cache anahtarı içerik hash'i değil**  
Kanıt: `PdfParser.getFileFingerprint()` URI son segmentini ve dosya boyutunu kullanır.  
Öneri: Daha güçlü kaynak doğrulama veya açık cache geçersizleştirme kuralı ekle; aynı yol/boyutta değişen PDF test edilsin.

**A13. Oturum kaydı bağımsız scope'ta ve sonucu gözlenmiyor**  
Kanıt: `ReadingSessionTracker.finishSession()` `CoroutineScope(Dispatchers.IO).launch` içinde insert başlatır.  
Öneri: Kayıt işini sahip olunan scope veya suspend metotla çağırana bağla; yazma hatalarını gözlenebilir kıl.

**A14. EPUB orijinal sayfalama büyük kitaplarda pahalı olabilir**  
Kanıt: `EpubOriginalPageViewModel.startBackgroundPagination()` arka planda spine içeriklerini tarar; `EpubOriginalPageScreen.kt` gizli ve görünür WebView kullanır.  
Öneri: Gerçek büyük kitaplarda açılış süresi/bellek ölç; ölçüm sonucuna göre tembel sayfalama ve iptal davranışını geliştir.

## 7. Test ve doğrulama durumu

### Bu turda çalıştırılan test

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Sonuç: `BUILD SUCCESSFUL in 14s`. Mevcut altı birim test çalıştırma görevinde başarılı oldu: `ExerciseStrategyTest.kt` üç test ve `PeripheralLayoutCalculatorTest.kt` üç test.

### Mevcut kapsam

- Egzersiz birim testleri: Peripheral Vision, Width Expansion ve Tachistoscope zamanlama/ilerleyişi.
- Yerleşim testleri: normal genişlik, dar ekran ve aşırı dar ekran.
- `app/src/androidTest/.../MigrationTest.kt` v5 veritabanını taşıma testi içeriyor; bu turda bağlı cihaz/emülatörde çalıştırılmadı.
- Okuyucu gezinmesi, PDF/EPUB parser, OCR fallback/cache, ilerleme kalıcılığı, RSVP yaşam döngüsü, oturum istatistiği ve Visual Search etkileşimi için bu kaynak envanterinde doğrudan test görünmüyor.

Önceden var olan test XML'leri de aynı altı testin hatasız sonuçlarını içeriyordu; bu turda test görevi yeniden çalıştırıldı ve başarılı oldu. Gradle deprecation uyarısı raporlandı; tek başına bunun kullanıcıya dönük bir davranış hatası olduğuna kanıt yok.

## 8. Kod sağlığı ve proje operasyonları

- **Olumlu:** egzersiz stratejileri ayrı domain sınıflarında; Room ve DataStore kullanımı anlaşılır; PDF sayfa cache'i sınırlı; OCR varsayılan kapalı ve OCR işlemi mutex ile sıraya alınıyor.
- **Zayıf:** bazı hatalar yalnızca stack trace olarak kalıyor; oturum tracker ortak mutable singleton; testler temel kullanıcı akışlarını kapsamıyor.
- **Dokümantasyon farkı:** `PROGRAM_OZELLIKLERI.md` birçok özelliği “uygulanmış ve test edilmiş” diye sınıflıyor. Kaynakta Visual Search etkileşiminin boş ve EPUB original oturum takibinin bağlı olmadığı görülüyor. Dokümandaki “test edilmiş” sözü bu turda bağımsız cihaz doğrulaması sayılmaz.
- **Repo sınırı:** proje kökünde yerel build/log dosyaları ve yardımcı deneme scriptleri var. `.git` dizini bulunmadığından commit geçmişi veya önceden yapılmış kullanıcı değişikliklerinin diff'i değerlendirilemedi. Log içerikleri okunmadı ve raporlarda logdan çıkarılmış varsayım kullanılmadı.

## 9. Düzeltme sırası

1. Navigasyon rotası ve okuyucu dönüş eylemleri (A1).
2. Kütüphane upsert davranışında ilerlemeyi koruma (A2).
3. PDF/EPUB RSVP ilerlemesini tek kurala indirme (A3).
4. Visual Search etkileşimini ve original okuyucu analitiğini tamamlama (A4–A6).
5. RSVP motor scope/DI yaşam döngüsünü düzeltme; gerçek paragraf sınırlarını modelleme (A7–A8).
6. İstatistik silme sınırları ve egzersiz konumlarını gerçek veriyle sınırlandırma (A9–A10).
7. Kullanıcıya hata gösterimi, OCR cache geçersizleştirme ve büyük belge performansı (A11–A14).
8. Sözlük, TTS ve eşitleme gibi yeni özellikleri bu temel kalite kapıları kapatıldıktan sonra ele alma.

## 10. İnceleme sınırları

Bu rapor statik kaynak incelemesidir; her Android sürümü ve her kitap dosyasında davranış garantisi vermez. Bu turda kaynak kod değiştirilmedi; birim test görevi dışında build, instrumentation test veya manuel UI test yürütülmedi.
