import math

# Corpus from previous test
CORPUS = """
Mustafa Kemal Paşa Samsun'a çıktığı gün genel durum ve görünüş şöyleydi.
Osmanlı Devleti'nin içinde bulunduğu grup I. Dünya Savaşı'nda yenilmiş, Osmanlı ordusu her tarafta zedelenmiş, şartları ağır bir ateşkes anlaşması imzalanmıştı.
Büyük Savaş'ın uzun yılları boyunca millet yorgun ve fakir bir halde bulunuyordu.
Millet ve memleketi I. Dünya Savaşı'na sürükleyenler kendi hayatlarının kaygısına düşerek memleketten kaçmışlardı.
Padişah ve Halife olan Vahdettin soysuzlaşmış, kendini ve yalnız tahtını koruyabileceğini hayal ettiği alçakça tedbirler araştırmakta idi.
Damat Ferit Paşa'nın başkanlığındaki hükümet aciz, haysiyetsiz ve korkaktı.
Yalnız padişahın iradesine boyun eğmekte ve onunla birlikte kendilerini koruyabilecekleri herhangi bir duruma razı idi.
Ordunun elinden silahları ve cephanesi alınmıştı ve alınmakta idi.
İtilaf Devletleri ateşkes anlaşmasının hükümlerine uymayı gerekli görmüyorlardı.
Birer vesile ile İtilaf donanmaları ve askerleri İstanbul'da bulunuyordu.
Adana vilayeti Fransızlar, Urfa, Maraş, Ayıntap İngilizler tarafından işgal edilmişti.
Antalya ve Konya'da İtalyan askeri birlikleri, Merzifon ve Samsun'da İngiliz askerleri bulunuyordu.
Her tarafta yabancı subay ve memurlar ile özel ajanlar faaliyette idi.
Nihayet konuşmamıza başlangıç kabul ettiğimiz tarihten dört gün önce 15 Mayıs 1919'da Yunan ordusu İtilaf Devletleri'nin uygun bulmasıyla İzmir'e çıkarılmıştı.
Bundan başka memleketin her tarafında Hristiyan azınlıklar gizli veya açıktan açığa kendi özel amaç ve maksatlarını gerçekleştirmeye, devleti bir an önce çökertmeye çalışıyorlardı.
Gündüzleri kütüphanede saatlerce çalışan genç araştırmacılar, eski metinlerin çözümlenmesinde büyük zorluklarla karşılaşıyorlardı.
Özellikle Osmanlıca belgelerdeki karmaşık ifadeler ve bürokratik terimler, dönemin anlaşılmasını güçleştiriyordu.
Fakat sabırla yürütülen çalışmalar sonucunda, karanlıkta kalmış birçok tarihsel gerçek gün yüzüne çıkarılabildi.
Bugün geçmişe baktığımızda, verilen bu büyük mücadelenin ne denli hayati bir önem taşıdığını çok daha iyi anlayabiliyoruz.
Teknolojik gelişmelerin hız kazandığı çağımızda, dijital arşivlerin araştırmacılara sağladığı kolaylıklar yadsınamaz bir gerçektir.
Gelecek nesiller bu birikimden yararlanarak ülkemizi daha ileriye taşıyacak adımları kararlılıkla atacaktır.
"""

def optical_char_width(c):
    if c in "iıljftr!'.:,;|1":
        return 0.55
    elif c in "mwMW%@OQDBG":
        return 1.35
    elif c == ' ':
        return 0.55
    else:
        return 1.0

def calculate_orp(word):
    cleaned = ''.join(ch for ch in word if ch.isalnum() or ch in "çğıöşüÇĞİÖŞÜ")
    n = len(cleaned)
    if n <= 1:
        return 0
    raw = round(0.35 * n)
    return min(4, raw)

def get_optical_positions(text):
    starts, ends, centers = [], [], []
    curr = 0.0
    for c in text:
        w = optical_char_width(c)
        starts.append(curr)
        ends.append(curr + w)
        centers.append(curr + w / 2.0)
        curr += w
    return starts, ends, centers, curr

def simulate_hybrid_single_and_smart(corpus, base_font_sp=44.0, screen_w_px=1080.0, margin_dp=16.0, density=3.0, slack_px=24.0):
    safe_margin_px = margin_dp * density # 48px
    available_total_w = screen_w_px - 2 * safe_margin_px # 984px
    marker_x_px = screen_w_px / 2.0 # 540px
    half_width_px = marker_x_px - safe_margin_px # 492px
    unit_to_px_factor = (base_font_sp * density) * 0.53

    words = corpus.split()
    # Test single word mode with Hybrid Strategy E
    total_words = len(words)
    current_scaled = 0
    hybrid_scaled = 0
    shifted_count = 0
    slack_rescued_count = 0

    for w in words:
        starts, ends, centers, total_units = get_optical_positions(w)
        orp = calculate_orp(w)
        ax = centers[orp]
        max_extent_px = max(ax, total_units - ax) * unit_to_px_factor
        total_w_px = total_units * unit_to_px_factor

        # 1. Current behavior
        if max_extent_px > half_width_px:
            current_scaled += 1

        # 2. Hybrid behavior:
        # Step A: Dead zone slack (halfWidthPx + slack_px)
        if max_extent_px <= half_width_px + slack_px:
            # Fits within safe dead zone without scaling
            if max_extent_px > half_width_px:
                slack_rescued_count += 1
            continue

        # Step B: Focal shift (if total width fits on screen, try shifting focal index toward center)
        if total_w_px <= available_total_w:
            # Try shifting ORP by +1 or +2 toward center
            shift_success = False
            for shift in [1, 2]:
                cand_idx = orp + shift
                if cand_idx < len(w):
                    cand_ax = centers[cand_idx]
                    cand_extent_px = max(cand_ax, total_units - cand_ax) * unit_to_px_factor
                    if cand_extent_px <= half_width_px + slack_px:
                        shift_success = True
                        shifted_count += 1
                        break
            if shift_success:
                continue

        # Step C: Residual fallback scale
        hybrid_scaled += 1

    print("=== HYBRID STRATEGY E COUNTERFACTUAL RESULTS (SINGLE WORD) ===")
    print(f"Total Words: {total_words}")
    print(f"Current Scaling Chunks: {current_scaled} ({current_scaled / total_words * 100:.2f}%)")
    print(f"Rescued by Dead-Zone Slack (24px): {slack_rescued_count}")
    print(f"Rescued by Focal Shift (+1/+2 chars): {shifted_count}")
    print(f"Hybrid Remaining Scaled Chunks: {hybrid_scaled} ({hybrid_scaled / total_words * 100:.2f}%)")
    print(f"Scaling Reduction: {((current_scaled - hybrid_scaled) / current_scaled) * 100:.1f}% reduction in font changes!")

simulate_hybrid_single_and_smart(CORPUS)
