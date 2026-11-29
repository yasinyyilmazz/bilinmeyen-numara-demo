"""Sesli mesajların kurgusu (I3): Azure konuşmaları + müzik kutusu + Nermin'in mırıltısı → her mesajın WAV'ı.

Kullanım (deponun kökünden; yalnız numpy gerekir):
    python tools/assetgen/scripts/sesli_mesaj.py                 # bütün mesajlar, varsayılan çıktı klasörü
    python tools/assetgen/scripts/sesli_mesaj.py --mesaj b06 --cikti C:/ses-modelleri/cikti/sesli_mesaj
Sonra oyuna: python tools/assetgen/scripts/ses_hazirla.py --gom

Girdiler: konuşmalar Azure hamlarından (`assets-src/_ham/<hikâye>/ses/*.wav`, insan onaylı 2026-11-19), müzik kutusu
`muzik_kutusu.py`'den (melodi C). Nermin'in mırıltısı burada, melodinin notalarından kodla üretilir (Azure'un mırıltıları
melodiyi izlemiyor). Konuşmalarda "…" duraklarının 0,7 sn'den uzunları 0,5 sn'ye iner, telefon kaydı tınısı eklenir.
Çıktılar 48 kHz mono WAV; ses yüksekliği ve MP3 `ses_hazirla.py`'de. Rastgelelik sabit tohumla: aynı komut aynı dosyaları üretir.
"""
import argparse
import json
import pathlib
import sys
import time
import wave

import numpy as np

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import muzik_kutusu as mk  # noqa: E402

SR = mk.SR
KOK = pathlib.Path(__file__).resolve().parents[3]
HAM = KOK / "assets-src" / "_ham" / "gece0312" / "ses"
MELODI, TEMPO, TOHUM = "c", 90.0, 312  # seçilen müzik kutusu (docs/ses-uretimi.md §6)


# --- yardımcılar ---------------------------------------------------------------------------------------------------------

def wav_oku(yol):
    with wave.open(str(yol)) as w:
        assert w.getframerate() == SR and w.getnchannels() == 1 and w.getsampwidth() == 2, yol
        return np.frombuffer(w.readframes(w.getnframes()), "<i2").astype(float) / 32768


def suz(x, yanit):
    """Sıfır fazlı süzgeç: spektrum yanit(f) ile çarpılır (dairesel taşma olmasın diye uzunca dolgu)."""
    n = 1 << int(np.ceil(np.log2(len(x) + SR)))
    f = np.fft.rfftfreq(n, 1 / SR)
    return np.fft.irfft(np.fft.rfft(x, n) * yanit(f), n)[: len(x)]


def alcak(fc, derece=2):
    return lambda f: 1 / np.sqrt(1 + (f / fc) ** (2 * derece))


def yuksek(fc, derece=2):
    return lambda f: 1 / np.sqrt(1 + (fc / np.maximum(f, 1e-3)) ** (2 * derece))


def zincir(*yanitlar):
    def y(f):
        g = np.ones_like(f)
        for r in yanitlar:
            g = g * r(f)
        return g
    return y


def yanki_ir(t60_alcak, t60_yuksek, sure, rng, on_gecikme=0.01, kesim=1500):
    """Oda yankısı: bas frekanslar t60_alcak, tizler t60_yuksek saniyede söner. Enerjisi 1."""
    n = int(sure * SR)
    t = np.arange(n) / SR
    g = rng.normal(0, 1, n)
    a = suz(g, alcak(kesim, 2))
    ir = a * np.exp(-6.91 * t / t60_alcak) + (g - a) * np.exp(-6.91 * t / t60_yuksek)
    ir /= np.sqrt(np.sum(ir ** 2))
    return np.concatenate([np.zeros(int(on_gecikme * SR)), ir])


def yanki(x, ir, kuru, islak):
    return kuru * x + islak * mk.fft_evrisim(x, ir)[: len(x)]


def pembe(n, rng):
    x = suz(rng.normal(0, 1, n), lambda f: 1 / np.sqrt(np.maximum(f, 20) / 20))
    return x / np.sqrt(np.mean(x ** 2))


def rms(x):
    return float(np.sqrt(np.mean(x ** 2)))


def db(x):
    return 10 ** (x / 20)


def sessizlik_kisalt(x, en_uzun=0.7, yeni=0.5, esik=0.01):
    """20 ms çerçevelerde en yüksek RMS'in %1'inin altı sessizlik; en_uzun'dan uzunsa ortasından kesilip yeni'ye iner."""
    c = int(0.02 * SR)
    e = np.array([rms(x[i:i + c]) for i in range(0, len(x) - c + 1, c)])
    sessiz = e < esik * e.max()
    parcalar, i, bas = [], 0, 0
    while i < len(sessiz):
        if sessiz[i]:
            j = i
            while j < len(sessiz) and sessiz[j]:
                j += 1
            if (j - i) * c / SR > en_uzun and i > 0 and j < len(sessiz):
                orta, yarim = (i + j) * c // 2, int(yeni * SR / 2)
                parcalar.append(x[bas: orta - yarim])
                bas = orta + yarim
            i = j
        else:
            i += 1
    parcalar.append(x[bas:])
    return np.concatenate(parcalar)


def telefon(x, rng, gurultu_db, hpf=110, lpf=9500):
    """Telefon mikrofonuyla kayıt: alt ve üst uçlar kısılır, kayıt gürültüsü eklenir (tepeye göre dB)."""
    y = suz(x, zincir(yuksek(hpf, 2), alcak(lpf, 3)))
    y *= 0.7 / np.abs(y).max()
    return y + pembe(len(y), rng) * db(gurultu_db) * 0.7


def bitir(x, giris=0.02, cikis=0.25):
    x = x.copy()
    a, b = int(giris * SR), int(cikis * SR)
    x[:a] *= np.linspace(0, 1, a)
    x[-b:] *= np.linspace(1, 0, b)
    return x * db(-3) / np.abs(x).max()


def kirp(x, esik=0.01, pay=0.08):
    """Baştaki ve sondaki sessizliği atar (20 ms çerçevelerde en yüksek RMS'in %1'i), pay kadar bırakır."""
    c = int(0.02 * SR)
    e = np.array([rms(x[i:i + c]) for i in range(0, len(x) - c + 1, c)])
    dolu = np.nonzero(e >= esik * e.max())[0]
    a = max(0, dolu[0] * c - int(pay * SR))
    z = min(len(x), (dolu[-1] + 1) * c + int(pay * SR))
    return x[a:z]


def konusma_hazirla(yol, hpf=100):
    return suz(kirp(sessizlik_kisalt(wav_oku(yol), en_uzun=0.7, yeni=0.5)), yuksek(hpf, 2))


def konusma(yol, rng, gurultu_db=-56, hpf=100):
    """Yalnız konuşma (arka plan efektleri MOSS/kodla gelince eklenecek): duraklar kısalır, telefon kaydı tınısı."""
    x = konusma_hazirla(yol, hpf)
    x = np.concatenate([np.zeros(int(0.25 * SR)), x, np.zeros(int(0.4 * SR))])
    return bitir(telefon(x, rng, gurultu_db=gurultu_db), cikis=0.15)


def uzat(x, n, gecis=1.0):
    """Arka planı n örneğe tamamlar: kısaysa sonu başına çapraz geçişle eklenerek döngüyle uzar."""
    if len(x) >= n:
        return x[:n]
    k = min(int(gecis * SR), len(x) // 3)
    acilan, kapanan = np.sin(np.linspace(0, np.pi / 2, k)), np.cos(np.linspace(0, np.pi / 2, k))
    y = x.copy()
    while len(y) < n:
        y = np.concatenate([y[:-k], y[-k:] * kapanan + x[:k] * acilan, x[k:]])
    return y[:n]


def arkali(ses, yatak, rng, yatak_db, on=1.0, son=0.8, gurultu_db=-54, ses_on=None):
    """Konuşma + arka plan: arka plan konuşmadan `on` sn önce başlar, `son` sn sonra biter (gerekirse döngüyle uzar).
    yatak_db: arka planın konuşmaya göre seviyesi (RMS). ses_on: konuşmanın başladığı an (verilmezse `on`)."""
    bas = int((on if ses_on is None else ses_on) * SR)
    n = max(bas + len(ses) + int(son * SR), int(on * SR))
    yatak = uzat(yatak, n)
    sesyolu = np.zeros(n)
    sesyolu[bas:bas + len(ses)] = ses
    karisim = sesyolu / rms(ses) + yatak / rms(yatak) * db(yatak_db)
    return bitir(telefon(karisim, rng, gurultu_db=gurultu_db), giris=0.3, cikis=0.5)


def b01(rng, yatak_yolu=None):
    """Gece, Selin'in odası: fısıldıyor; tavandan, boş olması gereken daireden ağır ayak sesleri (MOSS `ayak_sesleri`)."""
    ses = konusma_hazirla(HAM / "selin_b01_01.wav")
    yatak = wav_oku(yatak_yolu or HAM / "ayak_sesleri.wav")
    yatak = suz(yatak, zincir(yuksek(60, 2), alcak(1800, 2)))  # tavanın ardından
    yatak = yanki(yatak, yanki_ir(0.5, 0.3, 0.8, rng), 1.0, 0.2)  # küçük oda
    return arkali(ses, yatak, rng, yatak_db=-4, on=1.2)  # "dinle…": adımlar açıkça duyulmalı


def b02(rng, yatak_yolu=None):
    """Gündüz, 4. kat merdiven boşluğu: Selin saklanmış fısıldıyor; Hüsnü tepsiyle önünden geçip yukarı çıkıyor
    (MOSS `tepsi_merdiven`: yakından geçen adımlar, tepside tek çay bardağı ve kaşık)."""
    ses = konusma_hazirla(HAM / "selin_b02_01.wav")
    yatak = wav_oku(yatak_yolu or HAM / "tepsi_merdiven.wav")
    yatak = suz(yatak, yuksek(60, 2))
    yatak = yanki(yatak, yanki_ir(1.2, 0.6, 1.6, rng, on_gecikme=0.015), 1.0, 0.18)  # taş merdiven boşluğu
    return arkali(ses, yatak, rng, yatak_db=-6, on=0.8)


def b04(rng, yatak_yolu=None):
    """Gece 3, Selin kapısının arkasında göz deliğinden bakıyor; Barış merdiveni çıkıyor, elinde poşet
    (MOSS `merdiven_cikis`: kapının ardından boğuk adımlar, poşet hışırtısı)."""
    ses = konusma_hazirla(HAM / "selin_b04_01.wav")
    yatak = wav_oku(yatak_yolu or HAM / "merdiven_cikis.wav")
    yatak = suz(yatak, zincir(yuksek(60, 2), alcak(2500, 2)))  # kapının ardından
    yatak = yanki(yatak, yanki_ir(1.4, 0.6, 1.8, rng, on_gecikme=0.02), 1.0, 0.15)  # gece, taş merdiven boşluğu
    return arkali(ses, yatak, rng, yatak_db=-6, on=1.0)


def kutu(son_vurus=None, mekanizma=True):
    bilgi = {}
    x, _ = mk.uret(MELODI, TEMPO, TOHUM, mekanizma, son_vurus=son_vurus, bilgi=bilgi)
    return x, bilgi["melodi"]


# --- Nermin'in mırıltısı -------------------------------------------------------------------------------------------------

def nazal_zarf(f):
    """Kapalı dudakla "mmm": ~280 Hz'de güçlü genizsi tepe, ~1 kHz'de dudak kapanmasının çukuru, üstte zayıf tepeler."""
    h = np.ones_like(f)
    for F, B in ((280, 90), (1150, 220), (2350, 260), (2900, 320)):
        h = h / np.sqrt((1 - (f / F) ** 2) ** 2 + (f * B / F ** 2) ** 2)
    Fz, Bz = 1000, 180
    return h * np.sqrt((1 - (f / Fz) ** 2) ** 2 + (f * Bz / Fz ** 2) ** 2)


def yumusat(x, sn):
    k = max(3, int(sn * SR) | 1)
    w = np.hanning(k)
    return mk.fft_evrisim(np.pad(x, (k // 2, k // 2), mode="edge"), w / w.sum())[k - 1: k - 1 + len(x)]


def mirilti(notalar, oktav, rng, gecikme=0.06, nefes_once=None):
    """81 yaşında bir kadının melodiyi kapalı ağızla mırıldanması (kaynak-süzgeç sentezi).
    notalar: [(başlangıç_sn, bitiş_sn, midi)]; oktav: kaç oktav aşağıda; nefes_once: bu nota sırasından önce nefes alır."""
    son = notalar[-1][1] + 1.2
    n = int((son + 0.5) * SR)
    t = np.arange(n) / SR
    hedef = np.full(n, notalar[0][2] - 12.0 * oktav)  # ilk notadan önce de aynı perde: girişte aşağıdan uzun kayma olmasın
    acik = np.zeros(n)
    kaymalar = np.zeros(n)
    for i, (b, e, m) in enumerate(notalar):
        b = b + gecikme + rng.uniform(-0.02, 0.035)
        e = notalar[i + 1][0] + gecikme if i + 1 < len(notalar) else e + 1.0
        if nefes_once is not None and i + 1 == nefes_once:
            e = b + (e - b) * 0.45  # nefes için erken bırakır
        a, z = int(b * SR), int(e * SR)
        hedef[a:] = m - 12 * oktav + rng.uniform(-0.08, 0.08)  # küçük entonasyon kusurları (±8 sent)
        acik[a:z] = 1.0
        if i == 0 or (nefes_once is not None and i == nefes_once):
            k = int(0.14 * SR)  # cümle başında aşağıdan kayarak girer
            kaymalar[a:a + k] -= 0.8 * np.linspace(1, 0, k) ** 1.5
    perde = yumusat(hedef, 0.09) + kaymalar
    # vibrato: notanın ilk 0,25 sn'sinde yok, sonra açılır; yaşlı sesin biraz geniş ve düzensiz titremesi
    dal = np.zeros(n)
    for b, e, _ in notalar:
        a = int((b + gecikme + 0.25) * SR)
        z = min(n, int((e + gecikme + 0.05) * SR))
        if z > a:
            dal[a:z] = np.minimum(1, np.arange(z - a) / (0.4 * SR))
    hiz = 5.0 + 0.6 * yumusat(rng.normal(0, 1, n), 0.3) / 0.05
    perde += 0.32 * yumusat(dal, 0.05) * np.sin(2 * np.pi * np.cumsum(hiz) / SR)
    perde += 0.07 * yumusat(rng.normal(0, 1, n), 0.03) / 0.08  # titreşim düzensizliği
    f0 = 440 * 2 ** ((perde - 69) / 12)
    faz = 2 * np.pi * np.cumsum(f0) / SR
    # genlik: legato, cümle boyunca hafif kabarma, ritmik olmayan küçük dalgalanmalar
    zarf = yumusat(acik, 0.07)
    zarf *= 0.8 + 0.2 * np.sin(np.pi * np.clip(t / son, 0, 1))
    zarf *= 1 + 0.06 * yumusat(rng.normal(0, 1, n), 0.05) / 0.06
    s = np.zeros(n)
    for k in range(1, 40):
        fk = k * f0
        if fk.min() > 5000:
            break
        s += (k ** -1.6) * nazal_zarf(fk) * np.sin(k * faz)
    # nefeslilik: zarfla açılan, genizden geçen hafif hava sesi
    hava = suz(rng.normal(0, 1, n), lambda f: nazal_zarf(f) * yuksek(300)(f))
    s = s / rms(s[zarf > 0.5]) + 0.06 * hava / rms(hava)
    s *= zarf
    # cümle başlarında "h" ile giriş ve aradaki nefes alma
    for i in [0] + ([nefes_once] if nefes_once is not None else []):
        b = notalar[i][0] + gecikme
        uz = 0.07 if i == 0 else 0.38
        a = int((b - uz - 0.02) * SR)
        k = int(uz * SR)
        h = suz(rng.normal(0, 1, k + SR // 10), zincir(yuksek(500), alcak(2600)))[:k]
        seviye = 0.10 if i == 0 else 0.07
        s[a:a + k] += seviye * h / rms(h) * np.sin(np.pi * np.linspace(0, 1, k)) ** 2
    return s


# --- mesajlar ------------------------------------------------------------------------------------------------------------

def b03(rng):
    """Karanlık bodrum, yukarıdan (havalandırma boşluğundan) ince bir müzik kutusu: birkaç nota, sonra kutu duruyor."""
    x, _ = kutu(son_vurus=6.5, mekanizma=False)  # A E A | B C B | A ... ve durur
    x = suz(x, zincir(yuksek(260, 2), alcak(1700, 2)))
    d1, d2 = int(0.0027 * SR), int(0.0043 * SR)  # dar boşluğun boru rengi
    x = x + 0.45 * np.concatenate([np.zeros(d1), x[:-d1]]) + 0.3 * np.concatenate([np.zeros(d2), x[:-d2]])
    x = np.concatenate([np.zeros(int(1.0 * SR)), x, np.zeros(int(2.5 * SR))])
    x = yanki(x, yanki_ir(1.6, 0.7, 2.2, rng, on_gecikme=0.03), 0.35, 0.9)  # beton bodrum, uzak kaynak
    x = telefon(x, rng, gurultu_db=-42)
    return bitir(x[: int(8.5 * SR)], cikis=0.6)


def b06(rng, oktav):
    """Daire 9'un salonu, gece: müzik kutusu telefonun hemen yanında, Nermin aynı melodiyi mırıldanıyor."""
    x, notalar = kutu()
    oda = yanki_ir(0.55, 0.3, 1.0, rng)
    x = yanki(x, oda, 1.0, 0.18)
    m = mirilti(notalar, oktav, rng, nefes_once=11)  # 11. nota (0'dan): 5. ölçünün başı, ikinci cümle
    m = suz(m, yuksek(120 if oktav == 2 else 180, 2))
    m = yanki(m, oda, 1.0, 0.30)
    n = max(len(x), len(m))
    x = np.pad(x, (0, n - len(x)))
    m = np.pad(m, (0, n - len(m)))
    karisim = x / rms(x) + m / rms(m) * db(-5)
    return bitir(telefon(karisim, rng, gurultu_db=-52), cikis=0.8)


def b08(rng):
    """Karanlık sahanlık: Selin fısıldıyor; Daire 9'un kapısının ardından müzik kutusu."""
    ses = sessizlik_kisalt(wav_oku(HAM / "selin_b08_01.wav"), en_uzun=0.7, yeni=0.5)
    ses = suz(ses, yuksek(100, 2))
    x, _ = kutu()
    x = suz(x, zincir(yuksek(220, 2), alcak(1200, 2)))  # kalın ahşap kapının ardından
    x = yanki(x, yanki_ir(1.8, 0.9, 2.4, rng, on_gecikme=0.02), 0.5, 0.8)  # taş merdiven boşluğu
    on = int(1.2 * SR)
    n = on + len(ses) + int(1.6 * SR)
    yatak = np.zeros(n)
    yatak[: min(n, len(x))] = x[:n]
    sesyolu = np.zeros(n)
    sesyolu[on:on + len(ses)] = ses
    karisim = sesyolu / rms(ses) + yatak / rms(yatak[: on + len(ses)]) * db(-8)
    return bitir(telefon(karisim, rng, gurultu_db=-50), cikis=0.35)


def etkin_rms(x, esik_db=-40):
    """Sesin yalnız duyulan kısmının RMS'i (seyrek sesleri, gıcırtı gibi, sessiz kısımları saymadan ölçmek için)."""
    c = int(0.02 * SR)
    e = np.array([rms(x[i:i + c]) for i in range(0, len(x) - c + 1, c)])
    dolu = e[e >= e.max() * db(esik_db)]
    return float(np.sqrt(np.mean(dolu ** 2)))


def b05(rng, gicirti_yolu=None, gicirti=True):
    """Daire 9'un kapısı: Selin fısıldıyor ("kapı açılıyor…"), eski kapı gıcırdayarak açılıyor (MOSS `kapi_gicirti`),
    sonra karanlık dairenin içinden Nermin'in sakin sesi."""
    s = konusma_hazirla(HAM / "selin_b05_01_selin.wav")
    n = konusma_hazirla(HAM / "selin_b05_01_nermin.wav", hpf=120)
    n = np.concatenate([n, np.zeros(int(0.5 * SR))])
    n = yanki(n, yanki_ir(0.7, 0.35, 1.2, rng), 0.85, 0.35)  # birkaç adım içeride, eşyalı karanlık oda
    bas = 0.25 if not gicirti else 0.6
    x = np.concatenate([np.zeros(int(bas * SR)), s / rms(s), np.zeros(int(0.45 * SR)), n / rms(n) * db(-2),
                        np.zeros(int(0.2 * SR))])
    if gicirti:
        g = wav_oku(gicirti_yolu or HAM / "kapi_gicirti.wav")
        g = suz(g, yuksek(80, 2))
        g = yanki(np.concatenate([g, np.zeros(SR)]), yanki_ir(1.3, 0.6, 1.6, rng, on_gecikme=0.015), 1.0, 0.2)  # merdiven
        g = g / etkin_rms(g) * db(-8)  # gıcırtı fısıltının altında ama net
        a = int(0.35 * SR)  # "kapı açılıyor…" ile birlikte başlar
        b = min(len(x), a + len(g))
        x[a:b] += g[: b - a]
    return bitir(telefon(x, rng, gurultu_db=-56), cikis=0.15)


def ks_b05(rng, yatak_yolu=None):
    """Kayıp Sinyal: Deniz fırtınada evin kapısının önünde, nefes nefese konuşuyor; dışarıda güçlü rüzgâr ve yağmur,
    rüzgâr telefonun mikrofonuna çarpıyor (MOSS `ruzgar_dis`)."""
    ses = konusma_hazirla(KS_HAM / "deniz_b05_01.wav", hpf=120)
    yatak = wav_oku(yatak_yolu or KS_HAM / "ruzgar_dis.wav")
    yatak = suz(yatak, yuksek(40, 2))
    return arkali(ses, yatak, rng, yatak_db=-6, on=0.8, gurultu_db=-50)


KS_HAM = KOK / "assets-src" / "_ham" / "kayipsinyal" / "ses"

# anahtar: --mesaj adı; değer: [(hikâye, kimlik, kurucu)]
MESAJLAR = {
    "b01": [("gece0312", "selin_b01_01", lambda rng: b01(rng))],
    "b02": [("gece0312", "selin_b02_01", lambda rng: b02(rng))],
    "b03": [("gece0312", "selin_b03_01", lambda rng: b03(rng))],
    "b04": [("gece0312", "selin_b04_01", lambda rng: b04(rng))],
    "b05": [("gece0312", "selin_b05_01", lambda rng: b05(rng))],
    # mırıltı 1 oktav aşağıda (insan seçimi 2026-11-19; 2 oktav aşağıdaki deneme elendi: b06(rng, 2))
    "b06": [("gece0312", "selin_b06_01", lambda rng: b06(rng, 1))],
    "b08": [("gece0312", "selin_b08_01", lambda rng: b08(rng))],
    "ks_b05": [("kayipsinyal", "deniz_b05_01", lambda rng: ks_b05(rng))],
}
CIKTI = r"C:\ses-modelleri\cikti\sesli_mesaj"


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--mesaj", nargs="+", default=sorted(MESAJLAR), choices=sorted(MESAJLAR))
    p.add_argument("--cikti", default=CIKTI)
    a = p.parse_args()
    klasor = pathlib.Path(a.cikti)
    klasor.mkdir(parents=True, exist_ok=True)
    for ad in a.mesaj:
        for _, kimlik, yap in MESAJLAR[ad]:
            x = yap(np.random.default_rng(TOHUM))
            yol = klasor / f"{kimlik}.wav"
            mk.wav_yaz(yol, x)
            kayit = {"zaman": time.strftime("%Y-%m-%d %H:%M:%S"), "dosya": yol.name, "melodi": MELODI, "tempo": TEMPO,
                     "tohum": TOHUM, "sure_sn": round(len(x) / SR, 2)}
            with open(klasor / "kayit.jsonl", "a", encoding="utf-8") as f:
                f.write(json.dumps(kayit, ensure_ascii=False) + "\n")
            print(f"{yol}  ({len(x) / SR:.1f} sn)")


if __name__ == "__main__":
    main()
