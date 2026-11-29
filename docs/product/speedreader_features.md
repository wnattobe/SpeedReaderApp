# 🚀 Speedy Reader Uygulama Özellikleri

Speedy Reader, kullanıcıların okuma hızlarını artırmak ve kitap/belge okuma deneyimlerini optimize etmek için tasarlanmış yenilikçi bir uygulamadır. Jetpack Compose ile geliştirilmiş modern arayüzü ve gelişmiş okuma motoruyla kullanıcılara benzersiz ve akıcı bir deneyim sunar.

İşte uygulamanın öne çıkan tüm özellikleri:

## 📚 1. Kapsamlı Format ve Belge Desteği
- **Gelişmiş PDF İşleme:** PDF belgelerini cihazdan içe aktarma, metin katmanlarını yüksek doğrulukla okuma ve ayrıştırma (`PdfParser.kt`).
- **EPUB Desteği:** EPUB formatındaki e-kitaplar için tam uyumluluk ve hızlı metin ayrıştırma (`EpubParser.kt`).
- **Orijinal Sayfa Görünümü (Original Page View):** EPUB ve PDF gibi belgelerde metni salt okuma haricinde, orijinal sayfa düzenini, görsellerini ve formatını (CSS, stiller) koruyarak okuma imkanı sunan özel okuma modları (`EpubOriginalPageScreen.kt`, `PdfOriginalPageScreen.kt`).
- **Gelişmiş Kapak Çıkarıcı (Advanced Cover Extractor):** Kütüphaneye eklenen EPUB ve diğer kitapların kapak resimlerini (hatta SVG formatındaki kapakları bile) en yüksek kalitede otomatik olarak ayıklayıp kütüphanede görsel bir şölen sunar (`AdvancedEpubCoverExtractor.kt`).
- **Gelişmiş Dosya Seçici (Book Picker):** Kullanıcıların cihazlarındaki depolama alanından PDF ve EPUB dosyalarını uygulamaya kolay ve hızlı bir şekilde aktarabilmesi (`BookPickerViewModel.kt`).

## 📖 2. Yenilikçi Okuma Modları
- **⚡ RSVP (Rapid Serial Visual Presentation) Modu:** Kelimeleri ekranda tek tek, kullanıcının seçtiği hızda göstererek göz hareketlerini (saccades) minimize eden, odaklanmayı en üst düzeye çıkaran devrimsel hızlı okuma modu.
- **📄 Klasik Satır Okuma (Line Reader) Modu:** Geleneksel kitap okuma hissiyatını arayanlar için ekran üzerinde kaydırma ve dokunma ile ilerlenen, sayfa ve satır bazlı akıcı okuma deneyimi.
- **🎯 Göz Rehberi (Eye Guide) Modu:** Gözlerinizi eğitmek ve sayfada kaybolmanızı engellemek için metin üzerinde hareket eden akıllı bir odak noktası ve vurgulayıcı sistemi sunar. Gözlerinizi doğru hızda yönlendirir.

## ⚙️ 3. Özelleştirilebilir RSVP ve Hızlı Okuma Ayarları
Kullanıcılar, hızlı okuma deneyimini tamamen kendi anlama kapasitelerine ve seviyelerine göre kişiselleştirebilir:
- **WPM (Kelime/Dakika) Kontrolü:** Okuma hızını hassas bir şekilde artırma veya azaltma.
- **Akıllı Duraklama (Smart Pause Level):** Nokta, virgül, soru işareti gibi noktalama işaretlerinde cümlenin anlamını kavramayı artırmak için otomatik olarak kısa duraklamalar yapma.
- **Uzun Kelime Gecikmesi (Long Word Delay):** Kavranması zor, hece sayısı fazla olan uzun kelimelerde motorun otomatik olarak yavaşlayarak okuyucuya zaman tanıması.
- **Paragraf Geçiş Beklemesi (Paragraph Delay):** Paragraf sonlarında zihinsel sindirme için ekstra süre ekleme.
- **Çoklu Kelime (Chunk) Modu:** İleri seviye okuyucular için ekranda aynı anda tek kelime yerine birden fazla kelime (kelime öbeği) gösterme yeteneği.
- **Biyonik Okuma (Bionic Reading) Desteği:** Kelimelerin başlangıç hecelerini kalınlaştırarak beynin kelimeyi daha hızlı tanımasını sağlayan yapay odaklama sistemi (Hafif, Orta, Güçlü seviyeleriyle).
- **Dinamik Tipografi ve Arayüz Ayarları:** Yazı tipi (FontFamily), metin boyutu, satır aralığı, paragraf boşluğu, metin hizalama (Justify/Left) ve tema (Açık/Koyu) değiştirerek göz yorgunluğunu azaltma.

## 📂 4. Kütüphane ve Akıllı İlerleme Yönetimi
- **Kişisel Kütüphane Sistemi:** Tüm kitap ve belgelerinizi tek bir yerde toplayan, kitap kapakları ile listelenen şık ve organize kütüphane arayüzü.
- **Kaldığın Yerden Devam Et:** Her kitap veya PDF için okunan son kelimenin indeksini, sayfa konumunu ve okuma yüzdesini yerel veritabanında (Room DB) güvenle saklama.
- **Detaylı İlerleme Takibi:** Yüzdelik (%) bazda okuma durumu ve ilerleme göstergeleri ile ne kadar yol kat edildiğini anında görme.
- **Dinamik Sayfalama Motoru (Pagination Engine):** Seçilen font boyutuna ve ekran genişliğine göre EPUB dosyalarını kusursuz bir şekilde sayfalara bölerek sayfa sayısını dinamik olarak hesaplar. Kısa paragrafları akıllıca birleştirerek ekran boşluklarını engeller.

## 🧠 5. Göz Egzersizleri ve İstatistikler
- **Göz Egzersizleri (Eye Training):** Periferik görüş genişletme, yatay/dikey göz hareketleri, kelime bulma gibi özel tasarlanmış antrenmanlarla göz kaslarını güçlendirme ve görme alanını genişletme modülleri (`EyeTrainingHomeScreen.kt`).
- **Okuma İstatistikleri (Statistics):** Günlük okuma süresi, ortalama okuma hızı (WPM), okunan toplam kelime ve kitap sayısı gibi verileri toplayıp grafiklerle sunan istatistik paneli (`StatisticsViewModel.kt`).

## 🔍 6. Ekstra Gelişmiş Özellikler
- **OCR (Optik Karakter Tanıma) Entegrasyonu:** Taranmış PDF belgeleri veya resim formatındaki metinleri tanıyarak okunabilir, hızlı okuma (RSVP) formatına dönüştürme özelliği.
  > ⚠️ **Önemli Not:** OCR otomatik olarak her belgede çalışmaz. Uygulama, PDF'lerin kendi metin katmanlarını (text layer) kullanmayı önceliklendirir. Sadece metin katmanı olmayan veya kullanıcının manuel olarak seçtiği durumlarda OCR devreye girer. Bu sayede her zaman en doğru metin aktarımı sağlanır, hatalı veya anlamsız metinlerin çıkarılması engellenir.

## 🎨 7. Modern ve Akıcı Kullanıcı Arayüzü (UI/UX)
- **Kullanıcı Paneli (Dashboard):** Okuma istatistiklerinizi ve son okuduğunuz kitapları görebileceğiniz merkezi ana ekran (`MainScreen.kt`).
- **Gelişmiş Ayarlar Menüsü:** Okuma motoru, uygulama teması ve diğer tüm ayarlara kolay erişim.
- **Jetpack Compose Mimarisi:** Tamamen modern, akıcı, animasyonlarla desteklenmiş ve cihaz dostu Android UI mimarisi (Jetpack Compose) ile kusursuz bir kullanıcı deneyimi.
- **Güvenilir Veri Yönetimi:** Hilt (Dependency Injection), Coroutines/Flow ile asenkron veri akışı, Room Database ve Migration yapılarıyla kesintisiz güncellemeler ve veri güvenliği (`MigrationTest.kt`).
