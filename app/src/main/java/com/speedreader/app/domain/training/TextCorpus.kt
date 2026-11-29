package com.speedreader.app.domain.training

object TextCorpus {
    
    val paragraphs = listOf(
        "Hızlı okuma becerisi, sadece gözleri sayfada daha hızlı gezdirmek değil, aynı zamanda anlama oranını da yüksek tutabilmektir.",
        "Göz kaslarımızı eğitmek, çevresel görüşümüzü genişleterek her bakışta daha fazla kelime algılamamıza yardımcı olur.",
        "Düzenli yapılan egzersizler sayesinde okuma hızı kalıcı olarak artabilir; ancak pratik yapmak şarttır.",
        "Metni okurken içimizden seslendirmek (subvokalizasyon), hızımızı konuşma hızımıza hapsederek yavaşlamamıza neden olur.",
        "Önemli olan her kelimeye tek tek odaklanmak yerine kelime gruplarını bir bütün olarak algılamayı başarmaktır.",
        "Gözler metin üzerinde kayarken sürekli duraksamalar yapar; bu duraksama noktalarına fiksasyon (odaklanma) denir.",
        "Fiksasyon süresini kısaltmak ve bir fiksasyonda görülen kelime sayısını artırmak hızlı okumanın temel taşıdır.",
        "Geriye dönüşler (regresyon), okuduğunu anlamadığını düşünerek sürekli önceki satırlara dönme eğilimidir ve engellenmelidir.",
        "Odaklanma seviyesi ne kadar yüksekse, okunan bilginin kısa süreli bellekten uzun süreli belleğe geçişi o kadar kolaylaşır.",
        "Sessiz okuma hızınızı artırmak istiyorsanız, kelimeleri seslendirmeyi bırakıp görsel olarak tanımaya çalışmalısınız."
    )

    fun getWords(): List<String> {
        return paragraphs.flatMap { it.split(Regex("\\s+")) }
            .filter { it.isNotBlank() }
    }

    fun getShuffledWords(): List<String> {
        return getWords().shuffled()
    }

    fun getSentences(): List<String> {
        return paragraphs
    }
}
