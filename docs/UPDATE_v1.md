# SpeedReader — UPDATE v1

**Hızlı okuma, RSVP ve göz egzersizleri için Android uygulaması**

Bu belge SpeedReader v1'in ürün kataloğudur: uygulamanın bugün sunduğu okuma deneyimini, özel
okuma modlarını, teknik yeteneklerini, son güncellemelerde teslim edilen iyileştirmeleri ve henüz
cihazda doğrulanmamış noktaları tek yerde açıklar.

> **Doğrulama dili:** Bu belgede "uygulandı" ifadesi, özelliğin kaynak kodda ve otomatik testlerde
> mevcut olduğunu anlatır. "Cihazda doğrulanmadı" ifadesi ise gerçek kullanımda (Samsung S22)
> görsel/ergonomik onayın henüz alınmadığını belirtir. Ayrıntılı test kanıtları için
> [`docs/QA_REPORT.md`](QA_REPORT.md), sürüm kayıtları için [`docs/CHANGELOG.md`](CHANGELOG.md).

---

## 1. Sürüm bilgisi

| Alan | Değer |
|---|---|
| Uygulama sürümü (Android metadata) | `versionName = 1.0`, `versionCode = 1` |
| Doküman sürüm geçmişi | `1.1.0` ve `1.2.0` (yayınlanmadı / Unreleased) |
| Son doğrulanan derleme | Debug APK, v1.2 doğrulama turu |
| Platform | Android 8.0+ (`minSdk 26`), `targetSdk 34` |

`1.1.0` ve `1.2.0` etiketleri dokümantasyon sürümleridir; Android `versionName`/`versionCode`
değerleri bu güncellemelerde bilinçli olarak değiştirilmedi. Sürümler için tarih verilmedi, çünkü
henüz bir yayın kesilmedi.

---

## 2. Özellik kataloğu

### 2.1 Okuma Motoru

- **PDF okuma.** PDF belgeleri sayfa sayfa ayrıştırılır, metin çıkarılır ve hem akıcı okuma
  ekranında hem de orijinal sayfa görünümünde açılır. Orijinal görünüm, belgenin gerçek sayfa
  düzenini gösterir.
- **EPUB okuma.** EPUB dosyaları kitap yapısına göre (spine sırası) ayrıştırılır; bölüm başlıkları
  ve paragraflar korunur. EPUB'lar ayrıca orijinal sayfa (WebView) görünümünde açılabilir.
- **Kitaplık yönetimi.** Kitaplar cihazdan dosya seçici (SAF) ile eklenir. Kütüphane; arama,
  sıralama, format filtresi (`Tümü`, `EPUB`, `PDF`, `Okunanlar`), kapak görselleri, ızgara/liste
  görünümü ve okuma geçmişini sıfırlama işlemlerini destekler.
- **Okuma ilerlemesi ve konum yönetimi.** Her kitap için son okunan konum, kelime indeksi,
  ilerleme yüzdesi ve (PDF için) son sayfa bilgisi saklanır. Kitap yeniden açıldığında okuma
  kaldığı yerden devam eder; ilerleme sıfırlanabilir.
- **Bölüm ve sayfa gezinme.** Okuyucuda bölüm listesi, sayfa göstergesi ve konum çubuğu bulunur.
  RSVP ekranında ileri/geri kelime atlama, cümle başına/sonuna gitme ve konum kaydırıcısı vardır.
- **Metin çıkarma.** PDF sayfalarından ve EPUB bölümlerinden düz metin üretilir; metinsiz
  (taranmış) sayfalar için isteğe bağlı OCR yedeği devreye girebilir.
- **Okuma istatistikleri.** Toplam süre, okunan kelime, gün serisi (streak), mod bazlı ortalama
  hız ve mod kullanım oranları kaydedilip raporlanır.
- **Kalan süre tahmini.** Seçili WPM ve duraklama ayarlarına göre kalan okuma süresi ve tahmini
  bitiş saati hesaplanır.

### 2.2 Okuma Modları

- **RSVP (Rapid Serial Visual Presentation).** Kelimeler sabit bir odak noktasında art arda
  gösterilir; göz hareketi en aza iner.
- **Tek kelime sunumu.** Varsayılan RSVP görünümü: her adımda tek kelime.
- **Çok kelimeli gruplama.** `İkili`, `Üçlü` ve `Akıllı Grup` seçenekleri; `Akıllı Grup` kelime
  uzunluğu, karakter bütçesi, cümle sonu ve paragraf sonu sınırlarını dikkate alır.
- **Line Reader (satır bazlı okuma).** Sayfa üzerinde satır satır ilerleyen, aktif satırı
  vurgulayan mod. İsteğe bağlı **Göz Rehberi** modu, gözün takip etmesi için hareketli bir rehber
  sunar.
- **WPM kontrolleri.** Varsayılan 300 WPM; hazır hız düğmeleri (200–800) ve kaydırıcı ile
  değiştirilebilir. Seçili WPM "seçilen hız"dır; ölçülmüş okuma performansı iddiası değildir.
- **Duraklatma ve devam etme.** Oynat/durdur; duraklatma sırasında konum korunur.
- **Konum gezinme.** Kelime atlama, cümle ileri/geri, konum kaydırıcısı ve sayfa/bölüm geçişleri.

### 2.3 RSVP Tipografi

- **Manuel font boyutu.** Kullanıcının seçtiği boyut saklanır ve Auto Fit'ten bağımsız çalışır.
- **Sayfa bazlı Auto Fit.** Her sayfa için okunabilir en büyük font boyutu otomatik hesaplanır.
- **Otomatik metin ölçümü.** Ölçüm; gerçek ekran genişliği/yüksekliği, font ailesi ve ağırlığı,
  bionic anotasyonlar, seçili hizalama ve sabit odak işareti birlikte kullanılarak yapılır.
- **Aşırı büyük grup bölme.** Bir kelime grubu ekrana sığmıyorsa yalnız o grup, kelime
  sınırlarından daha küçük gruplara ayrılır. Kelimeler ve noktalama aynen korunur.
- **Sabit odak referansı.** Kırmızı dikey odak işareti sabittir; metin, seçilen hizalama
  noktasına göre konumlanır. Font büyüdükçe işaret ile metin arasındaki boşluk dinamik ölçeklenir.
- **`Öbek merkezi` hizalaması.** Grubun görünen glif merkezine en yakın karakter odak noktasına
  hizalanır; boşluklara hizalama yapılmaz.
- **`Odak harfi` hizalaması.** Seçilen odak harfi (ORP) merkeze hizalanır.
- **Bionic tipografi.** Kelimelerin ilk harflerini kalınlaştıran vurgu; hem normal okuyucuda hem
  RSVP'de desteklenir ve `Hiçbiri` / `%30` / `%50` / `%70` seviyeleriyle ayarlanır.
- **Sayfa içi font kilidi.** Normal ileri okuma sırasında sayfa boyunca tek font boyutu kullanılır;
  boyut her kelimede değişmez.

### 2.4 RSVP Oynatma Zekası

- **Kelime gruplama.** Gruplar deterministik kurallarla üretilir; cümle ve paragraf sınırları
  aşılmaz. `Akıllı Grup` en fazla üç kelime/18 karakter kullanır ve çok uzun ilk kelimeyi tek
  başına gösterir.
- **Noktalama farkındalıklı zamanlama.** Cümle sonu, üç nokta, virgül, noktalı virgül, iki nokta
  ve tire için bekleme uygulanır. Kapanış tırnağı/parantezi (`"geldi,"`, `'geldi;'`, `«geldi,»`)
  gecikmeyi gizlemez; ondalık sayılar ve yaygın kısaltmalar cümle sonu sayılmaz.
- **Paragraf sonu beklemesi.** `Kapalı`, `Kısa`, `Normal`, `Uzun` seviyeleriyle ayarlanır ve grup
  başına bir kez uygulanır.
- **Uzun kelime gecikmesi.** Açılıp kapatılabilir; uzun kelimelerde okuma otomatik yavaşlar.
- **Kalan süre koruma.** Duraklatma, aktif grubun kalan gösterim süresini dondurur; devam edildiğinde
  aynı bütçeyle sürer.
- **Monoton oynatma zamanlaması.** Zamanlama, duvar saatinden bağımsız monoton bir saat üzerinden
  yürür; sistem saati değişse bile grup süresi bozulmaz.
- **Sayfa planı hazırlığı.** Auto Fit'te bir sayfanın planı hazır değilse oynatma o sayfaya
  geçmez; son hazır grup ekranda kalır ve `Sayfa hazırlanıyor…` durumu gösterilir.
- **Öngörülü sonraki sayfa hazırlığı.** Geçerli sayfa oynatılırken bir sonraki sayfanın tipografisi
  önceden hazırlanır.
- **Arka plan tipografi planlaması.** Planlama ana iş parçacığını bloke etmez; yaşam döngüsüne
  bağlıdır, eski/geçersiz sonuçlar iptal veya revizyon kontrolüyle atılır ve bellekte yalnız
  geçerli + sıradaki sayfa planı tutulur.
- **WPM değişiminde kontrollü geçiş.** Hız değiştirildiğinde grup baştan başlamaz; kalan süre yeni
  hıza ölçeklenir. Kelime atlanmaz, tekrarlanmaz.

### 2.5 Göz Egzersizleri

Dokuz egzersiz türü, dört zorluk seviyesi (`Başlangıç`, `Orta`, `İleri`, `Uzman`), hedef WPM ve
süre seçimiyle çalışır. İçerik yerleşik metinlerden veya kullanıcının kitaplarından (PDF sayfası /
EPUB bölümü) gelebilir. Her egzersiz, zorluk seviyesine göre kademeli adım döngüleri kullanır.

| Egzersiz | Ne yapar |
|---|---|
| **Peripheral Vision** | Merkez kelimeyi sabit tutarken çevresel kelimeleri gösterir; çevresel görüş alanını genişletmeyi hedefler. |
| **Width Expansion** | Görülen kelime öbeğinin genişliğini kademeli artırır. |
| **Tachistoscope** | Metni çok kısa süre gösterip gizler; algılama hızını çalıştırır. |
| **Chunking** | Kelimeleri giderek büyüyen öbekler (2–5 kelime) halinde sunar. |
| **Fixation Training** | Bakışı tek noktada sabit tutmayı çalıştırır. |
| **Saccade Training** | Gözün hedefler arasında hızlı sıçramalarını (sakkad) çalıştırır. |
| **Phrase Flash** | İfadeleri kısa flaşlar halinde gösterir. |
| **Word Flash** | Tek kelimeleri kısa flaşlarla gösterir. |
| **Visual Search** | Bir hedef kelimeyi benzer uzunluktaki çeldiriciler arasında bulmayı çalıştırır. |

### 2.6 Belge İşleme

- **EPUB ayrıştırma.** Kitap meta verisi (başlık), spine sırası, bölüm başlıkları ve paragraflar
  çıkarılır; HTML içerik düz metne dönüştürülür.
- **PDF metin çıkarma.** Sayfa bazlı metin çıkarma yapılır; boş/anlamsız metin tespiti sonraki
  adımı (OCR yedeği) belirler.
- **OCR ve kullanıcı kontrollü yedek davranışı.** OCR varsayılan olarak **kapalıdır** ve yalnız
  ayarlardan açıldığında, yalnız metinsiz sayfalarda devreye girer. Sayfa görüntüsü işlenir,
  sonuç önbelleğe alınır (aynı sayfa tekrar işlenmez) ve aynı anda tek sayfa işlenir.
- **Meta veri ve bölüm çıkarma.** Kitaplık kayıtları; başlık, format, toplam kelime, ilerleme
  yüzdesi, son konum ve PDF sayfa bilgilerini taşır. Kapak görselleri EPUB içeriğinden çıkarılır.
- **Orijinal sayfa görünümü.** PDF için gerçek sayfa düzeni, EPUB için WebView tabanlı sayfa
  görünümü sunulur; metin okuma modlarıyla birlikte kullanılabilir.

---

## 3. Güncelleme geçmişi

### v1.1 — RSVP Sayfa Bazlı Auto Fit

- **Sayfa bazlı metin analizi.** Auto Fit artık tüm kalan dokümanı değil, o anki sayfanın gerçek
  oynatma gruplarını ölçer.
- **Otomatik font boyutu hesaplama.** Sayfadaki tüm grupların sığdığı en büyük boyut seçilir;
  sol/sağ taşma ve yükseklik ayrı ayrı değerlendirilir.
- **Sayfa içinde font kilidi.** Bir sayfa boyunca tek boyut kullanılır; kelime kelime boyut
  değişmez.
- **Aşırı büyük grup bölme.** Sığmayan çok kelimeli gruplar kelime sınırından bölünür; gereksiz
  bölme yapılmaz (sayfa boyutunu düşürmek yerine önce bölme denenir).
- **Orijinal metin ve noktalama korunumu.** Bölme yalnızca görüntüleme gruplarını değiştirir;
  kaynak kelimeler ve noktalama aynen kalır.
- **Sabit odak hizalaması.** Seçilen glif, ölçülen yerleşim sınırlarıyla sabit odak noktasına
  hizalanır.
- **Sonraki sayfanın arka planda hazırlanması.** Geçerli ve sıradaki sayfa planı arka planda
  üretilir; eski sonuçlar revizyon kontrolüyle atılır.
- **Manuel font tercihinin korunması.** Manuel mod plan kullanmaz; kayıtlı boyut değişmez.

### v1.2 — RSVP Motor Stabilizasyonu

- **Açık sayfa planı hazırlığı.** Sayfalar `hazırlanıyor → hazır → etkin` akışıyla izlenir; plan
  yoksa oynatma beklemede kalır.
- **Hazır olmayan metne ilerlememe.** Sayfa sınırında plan gelmeden kelime ilerletilmez; görünmez
  metin üzerinden geçilmez, plansız yedek düzen gösterilmez.
- **Cache güncellemelerinin oynatma zamanlamasından ayrılması.** Bir sonraki sayfanın planı
  gelmesi aktif grubun süresini artık yeniden başlatmaz.
- **Monoton kalan süre zamanlaması.** Aktif grup için bitiş anı ve kalan süre tutulur.
- **Duraklatma/devam süre koruması.** Duraklatma kalan süreyi dondurur; uzun bir aradan sonra
  devam edildiğinde grup baştan başlamaz.
- **WPM değişiminde kontrollü geçiş.** Kalan süre yeni hıza ölçeklenir; kelime atlanmaz veya
  tekrarlanmaz.
- **Tutarlı tırnaklı noktalama gecikmesi.** Cümle içi noktalama, kapanış tırnağı/parantezinden
  arındırılmış metin üzerinden değerlendirilir.
- **Azaltılmış yinelenen ölçüm.** Her bitişik alt grup bir kez ölçülür; tam grup ölçümü yeniden
  kullanılır.
- **Deterministik regresyon testleri.** Zamanlama testleri sanal saat ile çalışır; gerçek
  beklemelere bağlı değildir.

---

## 4. Teknik durum

Aşağıdaki sonuçlar **v1.2 doğrulama turunda** alınmıştır; bu doküman hazırlanırken yeni test
çalıştırılmamıştır.

| Kontrol | Sonuç |
|---|---|
| Birim testleri | **117 test / 14 paket / 0 başarısızlık / 0 hata / 0 atlanan** |
| Lint | **0 hata**, 35 uyarı, 6 bilgilendirme |
| Debug derleme | **Başarılı** (`:app:assembleDebug`) |
| Debug APK SHA-256 | `6fd318657c28d9766d81263e4ed383e6b6b6868f632db710936fabf5220c8f6e` |

**Cihaz durumu:** v1.2'nin okuma ritmi, sayfa sınırında bekleme davranışı, duraklatma/devam hissi
ve tırnaklı noktalama zamanlaması Samsung S22 üzerinde **kullanıcı tarafından görsel olarak
doğrulanmayı beklemektedir**. Otomatik testler davranışın kod düzeyinde tutarlı olduğunu gösterir;
gerçek okuma deneyiminin onayı değildir.

---

## 5. Bilinen sınırlamalar

- **S22 doğrulaması.** v1.2 oynatma davranışının (ritim, sayfa geçişi, duraklat/devam) gerçek
  cihazda görsel onayı henüz yapılmadı.
- **Auto Fit okunabilirliği.** Olağandışı uzun içerikte (çok uzun tek kelimeler, yoğun noktalama)
  en küçük boyut davranışı ve uzun oturum kararlılığı doğrulanmadı.
- **Hizalama karşılaştırması.** `Öbek merkezi` ve `Odak harfi` modlarının aynı içerikte ölçümlü
  karşılaştırması yapılmadı.
- **Line Reader sayfa sınırı.** Otomatik sayfa geçişinin cihazda gözlenmesi tamamlanmadı.
- **Erişilebilirlik ve güvenlik.** TalkBack/dokunma davranışı ve güvenilmeyen EPUB senaryoları
  için ek cihaz kontrolleri gerekiyor.

Ayrıntılı test kanıtları, ekran gözlemleri ve açık maddelerin tam listesi için
[`docs/QA_REPORT.md`](QA_REPORT.md).
