import sqlite3
import re

conn = sqlite3.connect(r'C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\v5_db.sqlite')

rows = conn.execute("SELECT bookUri, text FROM page_cache WHERE text IS NOT NULL").fetchall()

corpus_words = []
sources = {}

for uri, text in rows:
    # clean multiple whitespaces
    w_list = text.split()
    book_name = uri.split("/")[-1] if "/" in uri else uri
    sources[book_name] = sources.get(book_name, 0) + len(w_list)
    corpus_words.extend(w_list)
    if len(corpus_words) >= 15000:
        break

print(f"Total extracted words: {len(corpus_words)}")
for b, count in list(sources.items())[:8]:
    print(f"  {b}: {count} words")

# Also add explicit modern journalism, academic text, extreme agglutinative words, quoted text
additional_text = """
Ekonomik göstergelerdeki dalgalanmalar, makroekonomik istikrar politikalarının ve yapısal reformların kararlılıkla sürdürülmesini zorunlu kılmaktadır.
Merkez Bankası Para Politikası Kurulu, enflasyon beklentilerini çıpalama ve fiyatlama davranışlarındaki bozulmayı engelleme amacıyla parasal sıkılaştırma adımlarını kararlılıkla sürdüreceğini açıklamıştır.
Akademik araştırmalar, foveal ve parafoveal görsel işlemleme süreçlerinin hızlı seri görsel sunum (RSVP) esnasında bilişsel yükü doğrudan etkilediğini ortaya koymaktadır.
Özellikle göz hareketlerinin (sakadlar) ortadan kaldırıldığı RSVP okuma modelinde, görsel sabitleme noktasının (optimal tanıma noktası - ORP) kaydırılması okuyucunun sözcüksel erişim hızını değiştirebilmektedir.
"Gerçek şu ki," dedi profesör, "Türkçenin zengin eklemlemeli yapısı (agglutinative morphology), kök ve ek sınırlarının görsel ayrıştırılmasını kritik hale getirmektedir!"
Çekoslovakyalılaştıramadıklarımızdanmışsınızcasına davranan bürokratik engelleri aşmak, muvaffakiyetsizleştiricileştiriveremeyebileceklerimizdenmişsinizcesine karmaşık süreçler doğurmaktadır.
Afyonkarahisarlılaştırabildiklerimizdenmişsinizcesine yapılan değerlendirmeler, kuyruksallayangillersizleştiricileştiriveremeyebileceklerimizden misali uç örnekler oluşturmaktadır.
Buna karşılık; "Ne zaman?", "Nasıl?", "Nerede!" gibi kısa soru öbekleri ve (veya, ile, de, da, ki, ama, fakat, lakin) bağlaçları hızlı görsel akışta sıkça gruplanmaktadır.
"""

extra_words = additional_text.split()
corpus_words.extend(extra_words)

print(f"Final combined corpus size: {len(corpus_words)} words.")

# Save corpus to file
with open(r"C:\Users\Administrator\Documents\Projeler\SpeedReaderApp\scratch\corpus_10k.txt", "w", encoding="utf-8") as f:
    f.write(" ".join(corpus_words))

print("Saved scratch/corpus_10k.txt")
