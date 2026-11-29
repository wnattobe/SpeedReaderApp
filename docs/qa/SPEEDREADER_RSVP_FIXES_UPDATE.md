# SpeedReader RSVP — Uygulanan Düzeltmeler (Güncelleme Notu)

**Tarih:** 2026-11-25  
**Kapsam:** `SPEEDREADER_RSVP_LOGIC_HANDOFF.md` §9'da "mutlaka geliştirilmeli" olarak işaretlenen
**1 (thread-safety)**, **3 (cümle atlama)** ve **6 (indeks boşlukları)** maddeleri ile **8 (`play()` idempotency / ölü döngü)** maddesinin sertleştirilmesi.

> Bu belge uygulanan değişikliklerin mühendislik kaydıdır. Mantık referansı olarak handoff belgesi geçerlidir;
> aşağıdaki davranışlar artık kodda mevcuttur ve `RsvpIndexingAndSeekTest` ile güvence altındadır.

---

## 1. Özet

| # | Madde | Durum | Ana dosyalar |
|---|-------|-------|--------------|
| 1 | Eşzamanlılık / thread-safety | ✅ Uygulandı | `EngineConfig.kt` (yeni), `SpeedReadingEngine.kt`, `RsvpPlaybackTiming.kt` |
| 2 | Boşluksuz indeksleme + binary search | ✅ Uygulandı | `ParsedDocument.kt`, `RsvpChunk.kt`, `PdfParser.kt`, `EpubParser.kt` |
| 3 | Cümle atlama kenar düzeltmeleri | ✅ Uygulandı | `SpeedReadingEngine.kt`, `RsvpChunk.kt` |
| 4 | `play()` idempotency + hata toparlama | ✅ Sertleştirildi | `SpeedReadingEngine.kt` |

**Test durumu:** `:app:testDebugUnitTest` → **BUILD SUCCESSFUL**, 15 sınıf, **128 test**, 0 hata.

---

## 2. Eşzamanlılık (thread-safety) düzeltmesi

### 2.1 Sorun (eski durum)

`SpeedReadingEngine` alanları (`wpm`, `smartPauseLevel`, `longWordDelayEnabled`, `paragraphDelayLevel`,
`chunkMode`, `typographyPlans`, `document`, `documentGeneration`) UI thread'i (ViewModel `combine`
collector, ayar ekranı, seek butonları) ile oynatma döngüsü (`Dispatchers.Default`) arasında
**senkronizasyonsuz** paylaşılıyordu. Döngü bir adımda WPM'i eski, chunk modunu yeni okuyabildiği gibi,
`updateCurrentWord()` eski dokümanla yeni `documentGeneration`'ı eşleştirebiliyordu.

### 2.2 Çözüm

**a) Tek değişmez snapshot:** `EngineConfig` eklendi.

```kotlin
internal data class EngineConfig(
    val wpm: Int = 300,
    val smartPauseLevel: String = "Normal",
    val longWordDelayEnabled: Boolean = true,
    val paragraphDelayLevel: String = "Normal",
    val chunkMode: String = "Tek Kelime"
)
```

`@Volatile private var config: EngineConfig` tek referans olarak yayınlanır. Oynatma döngüsü her
iterasyonda **tek** snapshot alır:

```kotlin
val stepConfig = config
val activeChunk = updateCurrentWord(stepConfig, docState)
```

Böylece bir adımın süre hesabı (`RsvpTimingSettings`) ve chunk üretimi aynı ayar kümesini kullanır.
`applySettings` ve `setWpm` değer değişmediğinde erken döner; `chunkMode` değişimi plan önbelleğini ve
`RsvpGroupTiming` durumunu temizler, ardından `_currentChunk` yeniden hesaplanır.

**b) `play()` / `pause()` serileştirmesi:** her ikisi de `@Synchronized`.

```kotlin
@Synchronized
fun play() {
    ...
    if (readingJob?.isActive == true) return
    _isPlaying.value = true
    readingJob = playbackScope.launch { runPlaybackLoop() }
}
```

Böylece iki eşzamanlı `play()` çağrısı indeksi iki ayrı döngüyle ilerletemez.

**c) Döngü her durumda tutarlı "durdu" hâline döner:** gövde `runPlaybackLoop()`'a taşındı;

```kotlin
try {
    while (currentCoroutineContext().isActive && _isPlaying.value) { ... }
} catch (t: Throwable) {
    if (t is CancellationException) throw t
    // hata: döngü ölür ama durum bozulmaz
} finally {
    synchronized(this) {
        if (readingJob === job) {
            runCatching { groupTiming.freezeSegment() }
            _isPlaying.value = false
            _waitingForPlan.value = false
            readingJob = null
        }
    }
}
```

Kontrol ve yazma aynı monitor altında olduğu için `pause()` + hemen `play()` yarışında **yeni** iş,
eski döngünün teardown'ı tarafından durdurulamaz.

**d) Doküman + nesil birlikte yayınlanır:**

```kotlin
private data class DocumentState(val document: ParsedDocument?, val generation: Int)
@Volatile private var documentState = DocumentState(null, 0)
```

`setDocument` ve `clearDocument` nesli artırır; döngü adım başında `docState`'i bir kez okur ve
adım sonunda `documentState.generation` değişmişse ilerlemez, yeniden değerlendirir.

**e) Plan listeleri atomik takas:** `typographyPlans`, `planCoverageRequired`, `planPageRanges`,
`readingJob` `@Volatile`; listeler değişmez (immutable) olarak yayınlanır.

**f) `RsvpGroupTiming`:** `startSegment`, `freezeSegment`, `reset`, `remainingMs` `@Synchronized`.
Kilit kapsamında askıya alma (suspension) yoktur; kilit sırası her yerde **engine → groupTiming**'dir,
ters yön yoktur (deadlock riski yok).

### 2.3 Kazanılan garantiler

- Bir oynatma adımı asla karışık ayar kümesi görmez.
- `isPlaying = true` iken ölü döngü kalamaz; hata sonrası `play()` yeniden çalışır.
- Aynı anda iki döngü indeks ilerletemez.
- Doküman değişimi sırasında eski dokümanla hesaplanan chunk yeni nesille etiketlenmez.

---

## 3. Boşluksuz indeksleme + binary search

### 3.1 Sorun (eski durum)

Bölümlerin `ParsedWord.globalIndex` değerleri arasında boşluk olabiliyordu (ör. kelimesiz PDF sayfası).
`getWordAt`, bölümü doğrusal tarayıp `index - firstIndex` ofsetiyle okuyordu; bu hem O(sections) idi hem de
boşluklu indekste yanlış/`null` sonuç üretiyordu. Chunk üretimi boşluk üzerinden ilerlerse
`words.size < endExclusiveIndex - startIndex` olabiliyor, Auto Fit sayfa döşemesi ve süre hesabı bozuluyordu.

### 3.2 Çözüm

**a) `ParsedDocument` — binary search:** boş olmayan bölümler `lazy(PUBLICATION)` ile bir kez hesaplanır;
`sectionContaining(index)` bölüm ilk kelime indeksleri üzerinde O(log n) arama yapar. `getWordAt` ve
`getSectionAt` boşlukta `null` döner, komşu bölümün kelimesi sızmaz.

**b) `ParsedDocument.normalized()`:** indeksleri 0'dan itibaren boşluksuz yeniden numaralandırır,
boş bölümleri atar, `paragraphEndWordIndices`'i yeni indekslere taşır, `totalWords`'ü yeniden hesaplar.
Zaten bitişik dokümanda `this` döner (maliyetsiz no-op).

**c) Parser entegrasyonu:** `PdfParser` ve `EpubParser` çıktıları `.normalized()` ile yayınlanır:

```kotlin
ParsedDocument(...).normalized()
```

**d) `RsvpChunk` tiling sözleşmesi:**

```kotlin
require(startIndex >= 0)
require(endExclusiveIndex >= startIndex)
require(words.size == endExclusiveIndex - startIndex)
```

Artık sessizce kelime düşüren bir chunk oluşturulamaz; hata erken ve açık verir.

**e) `computeChunk` boşluk toleransı:** başlangıç indeksi boşluğa düşerse `firstWordIndexAtOrAfter` ile
bir sonraki gerçek kelimeye çözülür; hiç kelime yoksa `RsvpChunk(total, emptyList(), total)` döner.
Sabit ve akıllı chunk döngüleri `null` kelimede kırılır, böylece `words.size == span` korunur.

### 3.3 Sonuç

- `getWordAt` / `getSectionAt` O(log n).
- Chunk aralıkları her modda (`Tek Kelime`, `İkili`, `Üçlü`, `Akıllı Grup`) tam döşer.
- `PaginationEngine` ve `RsvpScreen.rsvpPageRanges`'in bitişik indeks varsayımı garanti altına alınır.

---

## 4. Cümle atlama (sentence seek) kenar düzeltmeleri

### 4.1 Ortak sınır kuralı

Cümle sınırı artık chunker ile **aynı** fonksiyonla belirlenir:

```kotlin
private fun isSentenceBoundaryAt(doc: ParsedDocument, index: Int): Boolean {
    if (index in doc.paragraphEndWordIndices) return true
    val word = doc.getWordAt(index)?.text ?: return false
    return RsvpChunkManager.isSentenceEnding(word)
}
```

`isSentenceEnding` kısaltma beyaz listesini (`Dr.`, `vb.`, `vs.` …) ve kapanış tırnağı/parantezini
(`geldi."`, `oldu!)`, `«hayır!»`) doğru ele alır. Paragraf sonu da sınırdır.

### 4.2 `seekToNextSentence()`

- Tarama **mevcut indeksten** başlar; ekranda duran sınır kelimesi bir sonraki cümleyi atlatmaz.
- Sınır bulunamazsa konum değişmez (eskiden dokümanın son kelimesine zıplıyordu).
- `boundary + 1 >= totalWords` ise konum değişmez (son cümlenin sonunda kalınır).

### 4.3 `seekToPreviousSentence()`

- Önce mevcut kelimenin ait olduğu cümlenin başı (`sentenceStartFor(doc, current)`) bulunur.
- `current > startOfCurrent` ise hedef cümlenin başıdır (ekrandaki grubun içine düşmez).
- Zaten cümle başındaysa hedef, bir önceki cümlenin başıdır; doküman başında 0'da kalır.
- Eski `index - 2` taraması kaldırıldı.

### 4.4 Örnekler

| Doküman | Konum | Komut | Yeni konum |
|---|---|---|---|
| `Elma armut · Kiraz vişne` (paragraf sonu `armut`) | 0 | Sonraki cümle | 2 (`Kiraz`) |
| `Dr. Ahmet geldi." Sonra gitti.` | 0 | Sonraki cümle | 3 (`Sonra`) — `Dr.` kısaltma, `geldi."` sınır |
| `Bir iki. Üç dört. Beş` | 3 (`dört.`) | Önceki cümle | 2 (`Üç`) |
| `Bir iki. Üç dört. Beş` | 2 (`Üç`) | Önceki cümle | 0 (`Bir`) |
| `Bir iki. Üç dört. Beş` | 2 (`Üç`) | Sonraki cümle | 4 (`Beş`) |

---

## 5. `play()` idempotency ve hata toparlama

- Aynı anda birden çok `play()` çağrısı tek döngü başlatır (`readingJob?.isActive` kontrolü, `@Synchronized` ile).
- Döngü gövdesindeki bir istisna (ör. saat/plan hatası) yakalanır; `finally` durumu temizler.
- Hata sonrası `isPlaying = false`, `waitingForPlan = false`, `readingJob = null`; bir sonraki `play()`
  temiz başlar.
- Doküman sonunda `pause()` çağrılır ve indeks `totalWords`'te kalır; `play()` yeniden başlatıldığında
  bilinçli olarak 0'dan başlar (mevcut UX kararı korundu).

---

## 6. Değişen / eklenen dosyalar

| Dosya | Değişiklik |
|-------|-----------|
| `domain/rsvp/EngineConfig.kt` | **Yeni.** Oynatma ayarlarının değişmez snapshot'ı. |
| `domain/rsvp/SpeedReadingEngine.kt` | `EngineConfig` alanları, `DocumentState`, `@Volatile` plan/job, `@Synchronized` `play`/`pause`/`togglePlayPause`, `runPlaybackLoop()` + `finally` teardown, yeniden yazılan `applySettings`/`setWpm`/`clearDocument`/`updateCurrentWord`, yeni cümle atlama metotları, `configSnapshot()`. |
| `domain/rsvp/RsvpPlaybackTiming.kt` | `RsvpGroupTiming` metotları `@Synchronized`; thread-safety notu. |
| `domain/rsvp/RsvpChunk.kt` | `RsvpChunk.init` tiling doğrulaması, `isSentenceEnding` public, boşluk toleranslı `computeChunk`. |
| `domain/model/ParsedDocument.kt` | Binary search (`nonEmptySections`, `sectionContaining`), boşluk-güvenli `getWordAt`/`getSectionAt`, yeni `normalized()`. |
| `data/parser/PdfParser.kt` | Çıktı `.normalized()`. |
| `data/parser/EpubParser.kt` | Çıktı `.normalized()`. |
| `app/src/test/.../rsvp/RsvpIndexingAndSeekTest.kt` | **Yeni.** 11 regresyon testi. |
| `SPEEDREADER_RSVP_LOGIC_HANDOFF.md` | Dosya haritası, §8 değişmezi ve §9 düzeltme durumu güncellendi. |

---

## 7. Testler

### 7.1 Yeni test sınıfı: `RsvpIndexingAndSeekTest`

1. `normalizedDocumentRemovesIndexGapsAndRemapsParagraphEnds` — boşluk temizliği, paragraf sonu remap, idempotent `normalized()`.
2. `lookupDoesNotLeakAcrossSectionsOrGaps` — bölüm sınırı ve `null` davranışı.
3. `chunkingTilesEveryWordExactlyOnceInEveryMode` — tüm modlarda tam döşeme.
4. `chunkingSkipsDocumentGapsWithoutBreakingTiling` — boşlukta sonraki kelimeye çözümleme, yarıda kesilen grup.
5. `nextSentenceStopsAfterParagraphEndWithoutPunctuation` — paragraf sonu sınırı, son cümlede no-op.
6. `nextSentenceRespectsAbbreviationAndClosingQuoteRules` — `Dr.` ve `geldi."` kuralları.
7. `previousSentenceMovesFromSentenceStartAndReturnsToGroupStart` — geri atlama kenarları.
8. `sentenceSeekUsesCurrentGroupBoundaryInsteadOfSkippingASentence` — sınır kelimesinden ileri atlama.
9. `repeatedPlayCallsDoNotStartASecondLoop` — tek döngü garantisi.
10. `failedPlaybackStepLeavesAConsistentStoppedState` — hata sonrası temiz durum ve yeniden başlatma.
11. `concurrentSettingsUpdatesAreNeverObservedPartially` — eşzamanlı yazıcı altında yırtık snapshot yok.

### 7.2 Tüm paket

```
.\gradlew.bat :app:testDebugUnitTest --offline
```

Sonuç: **BUILD SUCCESSFUL** — 15 test sınıfı, 128 test, 0 başarısız, 0 hata.
Mevcut testler (`SpeedReadingEngineTimingTest`, `RsvpLayoutAndChunkingTest`, `ReadingProgressTest`,
`RsvpGroupTimingTest`, …) değişmeden geçmektedir.

---

## 8. Davranış değişiklikleri ve uyumluluk notları

1. **İndeks kayması:** `normalized()` yalnızca indeks boşluğu olan dokümanlarda devreye girer ve indeksleri
   kaydırır. Bu tür kitaplarda eski sürümle kaydedilmiş okuma konumu birkaç kelime kayabilir;
   `totalWords` artık gerçek kelime sayısıdır.
2. **Katı `RsvpChunk`:** `words.size != span` olan bir chunk artık `IllegalArgumentException` fırlatır.
   Üretim yolları (chunker + Auto Fit planlayıcı) bu sözleşmeye uygundur; ihlal bir programlama hatasıdır.
3. **`applySettings` erken dönüş:** ayarlar gerçekten değişmediyse `currentChunk` yeniden hesaplanmaz ve
   kanallara sinyal gönderilmez (gereksiz yeniden zamanlama yok).
4. **`play()` doküman sonunda:** mevcut davranış korunur — 0'dan yeniden başlar.
5. **`setTypographyPlans`:** yalnızca ana thread'de (Compose `LaunchedEffect`) çağrılır; plan coroutine'i
   `withContext(Dispatchers.Default)` sonrası ana thread'e döner. `revision` kontrolü eskisi gibi eski
   planların yayınlanmasını engeller.

---

## 9. Açık kalan maddeler (handoff §9)

Aşağıdakiler bilinçli olarak bu değişiklik kapsamına alınmadı; inceleme için açıktır:

- **2** — `updateCurrentWord` kırpma (trim) süre matematiği.
- **4** — çok kelimeli chunk'ta paragraf durağının gruba bağlanması.
- **5** — `ReadingTimeEstimator` ile motorun paragraf çarpanı farkı.
- **7** — UI yeniden planlama tetikleyicileri / `rsvpFontSizeSp` anahtarının dışarıda olması.
- **9** — `measureRsvpPagePlan` O(n²) ölçüm maliyeti.
- **10** — doküman sonunda otomatik yeniden başlatma UX kararı.

---

## 10. İnceleyecek AI için kısa kontrol listesi

1. `runPlaybackLoop()` içinde her adımın tek `EngineConfig` snapshot'ı kullandığını doğrula.
2. `finally` teardown'ının `readingJob === job` kontrolünü ve `synchronized(this)` kapsamını incele.
3. `normalized()` sonrası `paragraphEndWordIndices`'in doğru taşındığını örneklerle doğrula.
4. `computeChunk`'ın boşluklu dokümanda dahi `words.size == endExclusiveIndex - startIndex`
   tuttuğunu kontrol et.
5. Cümle atlamanın chunker ile aynı sınır kümesini kullandığını (`isSentenceEnding` + paragraf sonu) doğrula.
6. `seekToNextSentence`'ın son cümlede ve doküman sonunda no-op olduğunu doğrula.

---

## 11. Hızlı doğrulama komutları

```
.\gradlew.bat :app:testDebugUnitTest --offline --tests "com.speedreader.app.domain.rsvp.RsvpIndexingAndSeekTest"
.\gradlew.bat :app:testDebugUnitTest --offline
```
