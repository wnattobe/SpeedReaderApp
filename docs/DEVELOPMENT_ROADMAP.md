# SpeedReaderApp — Geliştirme Yol Haritası

**Tarih:** 21 Ekim 2026  
**İlke:** Önce mevcut kullanıcı akışlarının ve verinin doğruluğu; sonra test kapsamı ve performans; daha sonra yeni ürün özellikleri. Her aşama dar kapsamlı değişiklik, regresyon testi ve gözlenebilir kabul koşuluyla tamamlanmalı.

## 21 Ekim 2026 güncellemesi

Bu turda kod düzeltmeleri tamamlandı; `:app:testDebugUnitTest :app:assembleDebug` başarılı. İlk beş kusur için ilgili kod yolları güncellendi. RSVP paragraf sınırları parser çıktısına taşındı; tarih filtreleri ve sıfırlama pencereleri 7/30 yerel takvim günü olarak hizalandı; EPUB egzersiz bölümü gerçek spine sayısından seçiliyor. Room yeniden tarama regresyonu Android testine eklendi ancak bu oturumda emülatörde çalıştırılmadı. Gerçek cihaz rota/analitik ve OCR örnek doğrulamaları açık kalıyor.

| Alan | Durum | Kanıt / kalan iş |
|---|---|---|
| Okuyucudan dönüş | Kod düzeltildi | Kök grafik `Main` ve URI parametreli orijinal okuyucu rotaları; Nav UI/emülatör testi bekliyor |
| Tarama ve kalıcılık | DAO düzeltildi | Atomik metadata upsert; Android test eklendi, henüz çalıştırılmadı |
| RSVP PDF ilerlemesi | Kod düzeltildi | PDF sayfası ilerlemesi kelime yüzdesi yazımıyla ezilmiyor |
| Visual Search | Kod ve unit test | Cevap, sayaç, feedback ve az kelime listesi testi başarılı |
| RSVP motor ömrü/paragraf | Kod ve unit test | Motor ViewModel kapsamına alındı; parse edilmiş paragraf sonu sınırları test edildi |
| İstatistik tarih aralığı | Kod ve unit test | Son 7/30 gün bugünü kapsayan takvim günü olarak ortak aralık kullanıyor |
| Original mod analitiği | Kısmen kodlandı | PDF global kelime ofseti geometriye bağlı; EPUB global sayfa numarası kelime metriklerine vekil; gerçek belgede kalibrasyon gerekiyor |
| Hata yüzeyleme/OCR fingerprint/büyük belge performansı | Açık | Ayrı tur ve örnek belgelerle ölçüm önerilir |

## Öncelik özeti

| Sıra | Tema | Neden şimdi? | Tamamlanma kanıtı |
|---|---|---|---|
| P0 | Navigasyon ve ilerleme kaybı | Kullanıcının okuyucudan çıkışını ve kitap ilerlemesini etkileyen kusurlar | Geçerli rota ve ilerlemeyi koruyan tekrar tarama testi |
| P1 | RSVP PDF ilerlemesi ve motor ömrü | Kullanıcı ilerlemesi ve oturum durumu tutarsız olabilir | PDF sayfa ilerleme ve ardışık RSVP oturumu testleri |
| P1 | Visual Search tamamlanması | Seçim butonları işlem yapmıyor, skor artmıyor | Doğru/yanlış seçimin geri bildirimi ve sayaç testi |
| P1 | Okuma analitiği | PDF original indeksleri ve EPUB original takibi tutarsız | Modlar arası oturum senaryoları |
| P2 | Parser/OCR ve büyük belge dayanıklılığı | PDF/EPUB çeşitliliğinde doğruluk/süre belirsiz | Örnek belgelerle doğruluk, süre ve bellek ölçümü |
| P2 | Hata geri bildirimi/cache | Hatalar kullanıcıya görünmüyor; OCR cache eskime riski | Hata UI testi ve değişen kaynak cache testi |
| P3 | Yeni özellikler | Yeni ürün kabiliyetleri | Temel kalite kapılarının geçilmesi |

## Aşama 1 — Rota sahipliği ve güvenli ilerleme kalıcılığı

### 1.1 Okuyucudan doğru geri dönüş

**Mevcut durum:** Kök `presentation/navigation/Navigation.kt` grafiği `Screen.Library` rotasını içermiyor. `NormalReaderScreen.kt` ve `PdfOriginalPageScreen.kt` kök controller ile bu rotaya giderken `Library` yalnızca `MainScreen.kt` alt grafiğinde tanımlı.

**Uygulama:** Tek bir rota sahipliği kararı verin. Alt sekme tasarımını koruyarak kök grafiğe dönüş için geçerli bir yol oluşturun veya doğru geri yığınına dönün. URI encode/decode sözleşmesini de koruyun.

**Kabul koşulları:**

- PDF/EPUB metin ve orijinal ekranlarından Kitaplığa dönme çökmeden tamamlanır.
- Android geri düğmesi beklenen ekrana döner.
- Alt menü sekme durumu beklenen şekilde korunur.
- Kök grafikte tanımlı olmayan rota hiçbir okuyucu butonundan çağrılmaz.

### 1.2 Yeniden taramada ilerlemeyi koruma

**Mevcut durum:** Dosya veya klasör taraması aynı URI için sıfır başlangıç konumlu `BookEntity`'yi `REPLACE` ile yazar.

**Uygulama:** URI zaten varsa `lastReadPosition`, `progressPercent`, `lastPdfPage`, `totalPdfPages` gibi ilerleme alanlarını koruyarak gerekli metadataları güncelleyin. Kuralı atomik DAO upsert işlemi olarak tutun; UI'da sorgula-sonra-yaz yarışı yaratmayın.

**Kabul koşulları:**

- İlk belge ekleme sıfır ilerlemeyle başlar.
- Okunmuş kitap klasörü tekrar taranınca ilerleme değişmez.
- Aynı URI iki kez eklenince yalnızca bir kayıt kalır.
- Erişimi iptal edilmiş dosya kullanıcıya açıklanır, klasör taraması çökmeksizin devam eder.

## Aşama 2 — Okuma ilerlemesi ve RSVP yaşam döngüsü

### 2.1 PDF/EPUB ilerleme yazımını tek kurala indirme

`RsvpViewModel.saveProgress()` PDF için sayfa bazlı ilerlemeyi yazıp daha sonra kelime bazlı `updateProgress()` çağırıyor. PDF ve EPUB için birbirini dışlayan tek yazım dalı kullanın; `BookDao` güncellemelerinin sayfa ve yüzde tutarlılığını korumasını sağlayın.

**Kabul koşulları:** PDF'de RSVP, klasik ve orijinal mod sayfa/yüzde tutarlılığını korur; EPUB'da kelime konumu/yüzde doğru saklanır; son kelime indeksi `%100` sınırını aşırmaz.

### 2.2 RSVP motorunun yaşam döngüsü

`SpeedReadingEngine` durum tutan bir sınıftır; şu anda singleton ve kendi scope'unu oluşturuyor. Motor örneğini tek RSVP ViewModel/okuma oturumuna bağlayın ya da scope'u dışarıdan verip açık iptal edin. `play()` çağrısı tekrarlanırsa paralel döngü oluşmayacağını doğrulayın.

**Kabul koşulları:** Aynı anda bir ilerleme döngüsü vardır; ekran kapanınca motor ilerlemez; ikinci kitap öncekinin konumunu/ayarını devralmaz; WPM sınırları motor seviyesinde de korunur.

### 2.3 Gerçek paragraf sınırları

`checkIfEndOfParagraph()` gerçek paragraf listesi yerine section değişimini kontrol eder. Paragraf sınırı bilgisini parse edilmiş modele ekleyip motorun gerçek sınıra göre beklemesini sağlayın. OCR/biçimsiz metinde açık bir fallback belirleyin.

**Kabul koşulları:** Paragraf gecikmesi gerçek paragraf sonunda uygulanır, sayfa değişimi tek başına gecikme tetiklemez ve noktalama gecikmesi korunur.

## Aşama 3 — Eğitim etkileşimini tamamlamak

### 3.1 Visual Search

`ActiveExerciseScreen` içindeki `ChoiceGrid` butonları boş `onClick` kullanıyor; doğruluk sayaçlarını güncelleyen kod görünmüyor. Seçimi ViewModel olayına gönderin, domain tarafında doğrulayın, geri bildirim gösterin ve sayaçları tek yerde güncelleyin.

**Kabul koşulları:** Doğru seçim doğru sayısını, yanlış seçim yanlış sayısını yalnızca bir kez artırır; geri bildirim ve sonraki tur işlevi çalışır; sonuç ekranı gerçek sayıları gösterir; birim/VM testi bulunur.

### 3.2 Kitaptan geçerli egzersiz konumu seçme

EPUB bölüm seçiminde gerçek spine sayısını kullanın; PDF sayfa sayısı bilinmiyorken 1–49 arası tahmini sayfa üretmeyin. İçerik sağlayıcı geçerli indeks/sınır bilgisini sunabilir. Boş kaynak durumunda örnek fallback kelimeleri gerçek içerik gibi oynatmak yerine kullanıcıya kaynak seçme mesajı gösterin.

**Kabul koşulları:** Tek bölümlü, küçük ve büyük EPUB; sayfa sayısı bilinmeyen PDF; metin katmanı olmayan PDF senaryolarında seçim geçerlidir.

## Aşama 4 — Analitik güvenilirliği

### 4.1 Oturum ölçüm sözleşmesi

`ReadingSessionTracker` singleton mutable alanlar kullanıyor. PDF orijinal modda başlangıç indeksi `0`; EPUB original modunda tracker bağlantısı görünmüyor. Her mod için gerçek ölçümü tanımlayın: global kelime indeksi, sayfa indeksi veya süre temelli oturum. Farklı ölçümleri tek “kelime sayısı” metriği gibi toplamayın.

**Kabul koşulları:** Başlat/duraklat/devam et/mod değiştir/ekrandan çık/arka plana al senaryolarında aktif süre tutarlıdır. Original mod analitikleri doğru ölçülür veya bu mod için desteklenmediği açık belirtilir.

### 4.2 İstatistik sıfırlama tarih aralıkları

`resetLast7Days()` başlangıcı bugünden yedi gün önce gece yarısı, bitişi yarın gece yarısı yapıyor; böylece sekiz takvim tarihine dokunabilir. “Son 7×24 saat” ile “bugün dahil yedi takvim günü” kararını netleştirin. Filtreleme ve silme için ortak tarih aralığı hesaplayıcısı ve sabit saatle test kullanın.

**Kabul koşulları:** Bugün, sınır anı ve sınır dışındaki eski kayıtlar için test vardır; silme penceresi ekranda gösterilen seçimle aynıdır.

### 4.3 Oturum yazımının deterministik olması

`finishSession()` bağımsız `CoroutineScope(Dispatchers.IO)` ile DB insert başlatıyor. Kayıt işini sahip olunan scope veya suspend metotla çağırana bağlayın; reset/silme ile aynı anda biten oturumun davranışını tanımlayın.

**Kabul koşulları:** Metot tamamlandığında test veritabanında kayıt görünür; yazım hatası sessizce kaybolmaz; kısa oturum eşiklerinin sınır testleri vardır.

## Aşama 5 — Hata yönetimi ve belge dayanıklılığı

### 5.1 Kullanıcıya anlaşılır hata

Dosya izninin alınamaması, silinen/taşınan dosya, bozuk PDF/EPUB ve ayrıştırma hataları ViewModel `UiState` içinde temsil edilmeli. Stack trace geliştirici loglarında kalabilir; kullanıcıya teknik traceback yerine toparlanma önerisi sunulmalı.

**Kabul koşulları:** Hata türleri uygun mesaj ve yeniden seçme/deneme eylemi üretir; ekran yükleniyor halinde sonsuza dek kalmaz.

### 5.2 OCR cache geçersizleştirme

Mevcut fingerprint URI son segmenti ve dosya boyutu. Aynı yol ve boyutta değişen içeriğin eski metni kullanmaması için cache doğrulamayı güçlendirin. Tam dosya hash'i ancak maliyet ölçümüyle seçilsin; alternatif meta veri ve açık yenileme kuralı olabilir.

**Kabul koşulları:** OCR kapalıyken ML Kit çağrılmaz; açıkken yalnız anlamsız/boş metin sayfasında denenir; cache yalnız doğru kaynakta kullanılır; kaynak içeriği değişince eski cache devre dışı kalır; başarısız OCR kullanıcıya yansır.

### 5.3 Büyük PDF/EPUB performansı

PDF ayrıştırması sayfa metinlerini bellekte topluyor; EPUB orijinal görünüm sayfalaması tüm spine'ı tarıyor. Önce temsilî büyük belgelerle açılış süresi, bellek, sayfa değişim gecikmesi ve iptali ölçün. Sonrasında ölçümün gösterdiği darboğaza göre tembel ayrıştırma, bölüm cache'i veya iptal kontrolü ekleyin.

**Kabul koşulları:** Büyük belge yüklemesi ilerleme sunar; ekrandan ayrılınca arka plan işi iptal olur; kaynaklar kapanır; OCR açıkken bellek büyümesi sınırlandırılır.

## Aşama 6 — Test kapıları ve dokümantasyon

Önceki incelemede altı birim test bulunuyordu. Uygulama turu sonunda 11 yerel birim testi geçiyor; Room regresyon testi eklendi ama instrumentation çalıştırılmadı. Sonraki değişikliklerde şu alanlara test ekleyin:

1. **DAO/Room:** yeni kitap, yeniden taramada ilerleme, PDF/EPUB ilerleme, migration fixture.
2. **Domain:** RSVP zamanlama/paragraf sınırları, ORP, oturum pause/resume/finish, son 7 gün sınırı.
3. **UI/navigasyon:** okuyucudan dönüş, tab/geri davranışı, hata mesajı, Visual Search cevapları.
4. **Belge örnekleri:** basit PDF, taranmış PDF, çok sütunlu PDF, küçük/çok bölümlü EPUB ve bozuk dosya.

`FEATURE_INVENTORY.md`, bu turdaki kod ve test kanıtıyla güncellendi; `IMPLEMENTATION_REPORT.md` değişiklik ve sınırlamaları özetler. “Uygulandı” ile “gerçek cihazda test edildi” ayrı durumlar olarak tutulmalı. Yerel SDK yolu, kullanıcı verisi veya log içerikleri dokümanlara taşınmamalı.

**Kabul koşulları:** Kritik yolların otomatik testleri var, temiz kurulumda çalışıyor, bilinen sınırlamalar belirtiliyor ve özellik durumları güncel.

## Aşama 7 — Temel sorunlardan sonra düşünülecek özellikler

| Özellik | Yaklaşım | Önkoşul |
|---|---|---|
| RSVP ile senkron TTS | Android `TextToSpeech` ile hız/atlama/duraklama yaşam döngüsünü eşleştir; dil ve iptal davranışını tanımla | Motor yaşam döngüsü deterministik |
| Sözlük/çeviri | Seçili kelime ve sağlayıcı; çevrimdışı davranış/gizlilik kararı | Metin seçimi ve hata sunumu |
| İstatistik dışa aktarma | Kullanıcı seçimiyle JSON/CSV, Android SAF `CreateDocument` | Oturum ve süre ölçümü güvenilir |
| Cihazlar arası eşitleme | Veri sahipliği, çakışma çözümü, hesap ve silme politikası tasarla | Yerel model ve migration kararlı |
| Kamera ile göz takibi | Ayrı prototip, izin ve biyometrik veri mahremiyeti; varsayılan kapalı | Ürün doğrulaması ve açık rıza |

Bu özellikleri geliştirmeye başlamadan önce rota, ilerleme ve analitik düzeltmelerinin kabul koşulları geçilmeli.

## İlk uygulanacak üç görev

1. **Rota düzeltmesi:** kök/alt grafikte tek dönüş sözleşmesi ve okuyucu dönüş UI testi.
2. **İlerleme koruması:** tekrar tarama için DAO seviyesinde ilerleme koruyan upsert ve regresyon testi.
3. **RSVP PDF ilerlemesi:** PDF ve EPUB yazım yollarını ayır, aynı alanı iki metrikle iki kez güncellemeyi kaldır ve test et.

Bu üç görev tamamlanmadan geniş çaplı refactor veya yeni bağımlılık ekleme.

## Known Issues / Technical Debt (Short-Term)

### Çözüldü — 29 Kasım 2026

| Sorun | Durum | Düzeltme ve doğrulama |
|---|---|---|
| RSVP Auto Fit beklerken metin görünmeden konumun ilerlemesi veya konum seçiminin takılması | **Çözüldü** | Plan beklemeleri belge ve konum sürümüne bağlı. Konum seçimi eski beklemeyi iptal ediyor; zaman aşımında yedek metin çizilmeden okuma ilerlemiyor. `SpeedReadingEngineTimingTest` ve `RsvpReadingStageTest` bunu doğruluyor. |
| RSVP Auto Fit'in tam sığan tek kelimeyi atlaması | **Çözüldü** | Punto hesabı ve öbek seçimi aynı sınırı kullanıyor; sığmayan öbekler tek kelimelere ayrılabiliyor. Tam sınır birim testi ve S22'de öbekli oynatma geçti. |
| İstatistikte konum atlamalarının kelime, Auto Fit beklemesinin aktif süre olarak sayılması | **Çözüldü** | Yalnız tamamlanan gösterimler kelimeye, etkin okuma da süreye ekleniyor. `ReadingSessionTrackerTest` atlamaları, beklemeleri ve duraklamaları kapsıyor. |
| ETA'nın çizim sırasında tüm metni taraması ve Hareketli Rehber'in her karede ağırlıkları hesaplaması | **Çözüldü** | ETA birikimli süreleri arka planda hesaplıyor; rehber birikimli ağırlıkları planında saklıyor. `ReadingTimeEstimatorTest` ve `ReadingGuideTest` geçti. |
| ORP'nin birleşik karakterleri bölmesi ve satıra taşan bir kelimenin iki kez sayılması | **Çözüldü** | Odak hesapları grafem sınırlarını koruyor; birden fazla satıra taşan kelime tek kimlikle izleniyor. `RsvpLayoutAndChunkingTest`, `RsvpReadingStageTest` ve `ReadingGuideLayoutTest` geçti. |
| Okuyucu kontrolleri gizlenirken RSVP sahnesinin yer değiştirmesi ve büyük yazıda son ayara erişilememesi | **Çözüldü** | Kontroller gizlenirken RSVP sahnesi sabit kalıyor ve tek dokunuşla geri geliyor. Okuma modu seçicisi kaydırılabiliyor; ayarların son düğmesi sistem gezinme çubuğunun üstünde kalıyor. `ReaderChromeTest` ve S22 kontrolü geçti. |
| İlerleme yüzdesi %0'a yuvarlandığında devam seçeneğinin kaybolması ve bazı okuma modlarının istatistikte görünmemesi | **Çözüldü** | Devam seçeneği kayıtlı kelime veya PDF sayfasını kullanıyor. İstatistik, kaydedilmiş tüm modları ortak okuma süresi üzerinden gösteriyor. S22'de kayıtlı konuma dönüş ve beş modun gösterimi doğrulandı. |
| Silinen PDF ve EPUB dosyalarının bozuk dosya hatası vermesi | **Çözüldü** | Kitaplık kartı ve **Okunanlar → Okumaya devam et** üzerinden yokluğu doğrulanan dosyalar için “Dosya silinmiş veya bulunamıyor.” gösterilir. Okuyucular, kayıp SAF izni ve geçici erişim sorunları için ayrı mesajlar gösterir. |
| Yokluğu doğrulanmış PDF ve EPUB kayıtlarının kitaplıkta kalması | **Çözüldü** | **Kütüphaneyi yenile**, kaynağının eksik olduğu doğrulanan kayıtları kaldırır. Sağlayıcıdan gelen boş yanıt veya kayıp SAF izni tek başına silinme kanıtı değildir. Böyle bir kayıt ve ilerlemesi korunur; kullanıcı dosyayı yeniden seçebilir veya kitaplıkta karta uzun basarak **Kitaplıktan kaldır** seçeneğini kullanabilir. Kaynak dosya ve okuma oturumu geçmişi silinmez. |

**PDF/EPUB doğrulaması (29 Kasım 2026):**

- `testDebugUnitTest`: 22 test sınıfında **191/191**; `-PisolatedDeviceTests=true installDebug connectedDebugAndroidTest`: Galaxy S22 (SM-S901E, Android 16) üzerinde `com.speedreader.app.devicecheck` ile **14/14**. Hata veya atlanan test yok.
- `LibraryDocumentAccessTest`, bellek içi Room ile kitaplık kartını, Okunanlar devam eylemini, iki biçimin metin ayrıştırmasını ve yenilemede geçerli veya erişimi belirsiz kayıtların ilerlemesinin korunmasını kapsıyor. Düzeltmeden önce boş sağlayıcı yanıtını silinme sayan iki test başarısız oldu; düzeltmeden sonra ikisi de geçti.
- S22'de klasör seçiciyle eklenen PDF ve alt klasörü silinen EPUB eksik dosya mesajını gösterdi. Yenileme bu iki kaydı kaldırdı ve tek tek belge seçiciyle eklenen geçerli PDF ve EPUB'u korudu. İki belge de metin ve orijinal görünümde açıldı. Downloads, dosyalar silinince iki SAF iznini geri çekti: kitaplar yenilemede korundu, okuyucu erişim kaybı mesajını gösterdi ve iki kayıt da elle kaldırılabildi. İzole uygulamanın `logcat` kaydında çökme, ANR veya tipografi hatası saptanmadı.

### Açık

- **Kısaltmalar ve noktalama:** Öbekleyici ile `SmartPauseCalculator` `örn.`, `av.` ve `3.14.` gibi belirteçleri farklı yorumlayabiliyor. `ParsedDocument` ile birlikte taşınan ortak, değişmez bir sınır analizi modeli oluşturun; öbekleme, cümle atlama ve akıllı duraklar aynı analizi kullansın.
- **Zamanlama politikası:** `SpeedReadingEngine`, `ReadingTimeEstimator` ve `ReadingGuide` için ortak bir zamanlama politikası tanımlayın; aynı ayarlarda kelime ve paragraf beklemelerini tutarlı hesaplayın.
- **PDF metin akışı:** `PdfTextReflow.buildParagraphs()` içindeki satır sonu tirelerini birleştirme uç durumlarını ve tek sayfa ile tüm kitap çıkarımı arasındaki farkları test belgeleriyle inceleyin.

## Future Enhancements (Mid/Long-Term)

- **İfade odaklı Akıllı Grup:** Dinamik programlamayla aday öbekleri puanlayın; `12 km` ve `bir kitap` gibi bağlı ögeleri birlikte tutun, yan cümle sınırlarını gözetin.
- **Bağlama duyarlı bekleme:** Sayısal yoğunluk ve bilinmeyen terimler için gösterim süresini uyarlayın; cümle ve paragraf beklemeleri çakıştığında süreyi birlikte kalibre edin.
- **Oturuma göre kişiselleştirilmiş hız:** Hız uyarlamasını güvenilir tamamlanmış gösterim ölçümleri ve anlama sinyalleri üzerine kurun.
