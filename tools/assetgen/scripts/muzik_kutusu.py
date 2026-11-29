"""Gece 03.12'nin müzik kutusu (Selim'in melodisi): özgün beste, kodla müzik kutusu tınısında çalınır (I4).

Kullanım (deponun kökünden; yalnız numpy gerekir):
    python tools/assetgen/scripts/muzik_kutusu.py                      # bütün melodiler, varsayılan çıktı klasörü
    python tools/assetgen/scripts/muzik_kutusu.py --melodi a --tempo 88 --cikti C:/ses-modelleri/cikti/muzik_kutusu_beste

Hiçbir örnek (sample), SoundFont ya da dış kayıt kullanılmaz: her nota fiziksel bir modelden (titreşen metal dil + ahşap kutu)
hesaplanır, rastgelelik sabit tohumla. Aynı komut her bilgisayarda aynı dosyayı üretir. Melodiler ajanın yazdığı özgün bestedir
(insan kararı 2026-11-19: "Melodiyi yazıp çaldıralım"). Nermin'in mırıltısı da aynı notalardan üretileceği için melodi verisi burada.
"""
import argparse
import json
import pathlib
import time
import wave

import numpy as np

SR = 48000  # konuşma hamlarıyla aynı (Azure 48 kHz); karıştırırken yeniden örnekleme gerekmesin

# Melodiler: her ölçü (akor, [(nota, vuruş), ...]); 3/4, her ölçü 3 vuruş. La minör.
MELODILER = {
    # A: "iniş ve dönüş" — yukarıdan inen bir soru, ikinci yarıda yükselip evine dönen cevap.
    "a": [
        ("Am", [("A5", 1.5), ("G5", 0.5), ("E5", 1)]),
        ("Am", [("C5", 1), ("D5", 1), ("E5", 1)]),
        ("Dm", [("F5", 1.5), ("E5", 0.5), ("D5", 1)]),
        ("E", [("B4", 2), ("E5", 1)]),
        ("Am", [("A5", 1.5), ("G5", 0.5), ("E5", 1)]),
        ("F", [("F5", 1), ("A5", 1), ("C6", 1)]),
        ("E", [("B5", 1.5), ("A5", 0.5), ("G#5", 1)]),
        ("Am", [("A5", 3)]),
    ],
    # B: "iç çekiş" — küçük altılı sıçrayış ve uzun nota, sonra adım adım iniş; daha klasik, daha hüzünlü.
    "b": [
        ("Am", [("E5", 1), ("C6", 2)]),
        ("Am", [("B5", 1), ("A5", 1), ("E5", 1)]),
        ("Dm", [("F5", 1), ("D6", 2)]),
        ("E", [("C6", 1), ("B5", 1), ("G#5", 1)]),
        ("F", [("A5", 1), ("C6", 2)]),
        ("Dm", [("B5", 1), ("A5", 1), ("F5", 1)]),
        ("E", [("E5", 1.5), ("D5", 0.5), ("B4", 1)]),
        ("Am", [("A4", 3)]),
    ],
    # C: "ninni" — komşu notalar arasında sallanan, çocuk müzik kutusu gibi basit; en kolay mırıldanan.
    "c": [
        ("Am", [("A5", 1), ("E5", 1), ("A5", 1)]),
        ("Am", [("B5", 1.5), ("C6", 0.5), ("B5", 1)]),
        ("Dm", [("A5", 1), ("F5", 1), ("A5", 1)]),
        ("E", [("G#5", 2), ("E5", 1)]),
        ("Am", [("A5", 1), ("E5", 1), ("A5", 1)]),
        ("F", [("C6", 1.5), ("D6", 0.5), ("C6", 1)]),
        ("E", [("D6", 1), ("B5", 1), ("G#5", 1)]),
        ("Am", [("A5", 3)]),
    ],
}

AKORLAR = {"Am": ("A", "C", "E"), "Dm": ("D", "F", "A"), "E": ("E", "G#", "B"), "F": ("F", "A", "C"),
           "C": ("C", "E", "G"), "G": ("G", "B", "D")}
SINIF = {"C": 0, "C#": 1, "D": 2, "D#": 3, "E": 4, "F": 5, "F#": 6, "G": 7, "G#": 8, "A": 9, "A#": 10, "B": 11}


def midi(nota):
    """'G#5' -> 80"""
    ad, oktav = nota[:-1], int(nota[-1])
    return 12 * (oktav + 1) + SINIF[ad]


def frekans(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def aralikta(sinif, alt, ust):
    """Perde sınıfını [alt, ust] MIDI aralığına yerleştirir (en alttaki uygun oktav)."""
    m = alt + (SINIF[sinif] - alt) % 12
    return m if m <= ust else m - 12


def olaylari_kur(melodi):
    """Melodi + eşlik (vals: 1. vuruş bas, 2. vuruş ikili, 3. vuruş tek nota). Dönüş: [(vuruş, midi, şiddet), ...], toplam vuruş."""
    olaylar, vurus = [], 0.0
    for i, (akor, notalar) in enumerate(melodi):
        son_olcu = i == len(melodi) - 1
        melodi_perdeleri = {}
        b = vurus
        for nota, sure in notalar:
            olaylar.append((b, midi(nota), 1.0))
            melodi_perdeleri[round(b, 3)] = midi(nota)
            b += sure
        kok, ucuncu, besinci = AKORLAR[akor]
        bas = aralikta(kok, 52, 63)  # E3–D#4
        if son_olcu:
            # son akor yavaşça bozulur (arpej): bas, beşli, kök, üçlü
            for k, m in enumerate([bas, aralikta(besinci, 62, 73), aralikta(kok, 64, 76), aralikta(ucuncu, 69, 80)]):
                olaylar.append((vurus + 0.12 * k, m, 0.5 - 0.05 * k))
        else:
            ikili = sorted({aralikta(ucuncu, 57, 68), aralikta(besinci, 57, 68)})
            olaylar.append((vurus, bas, 0.50))
            for m in ikili:
                if melodi_perdeleri.get(round(vurus + 1, 3)) != m:
                    olaylar.append((vurus + 1, m, 0.30))
            ust = ikili[-1]
            if melodi_perdeleri.get(round(vurus + 2, 3)) != ust:
                olaylar.append((vurus + 2, ust, 0.24))
        vurus += 3
    return sorted(olaylar), vurus


def zaman_haritasi(toplam_vurus, tempo, rng):
    """Vuruş -> saniye. Yay gevşedikçe kutu çok hafif yavaşlar (%4), son ölçüde ritardando; küçük düzensizlik (mekanizma)."""
    adim = 0.01
    xs = np.arange(0, toplam_vurus + 3 + adim, adim)
    hiz = 1.0 - 0.04 * xs / toplam_vurus
    son = xs > toplam_vurus - 3
    hiz[son] *= 1.0 - 0.18 * ((xs[son] - (toplam_vurus - 3)) / 3) ** 1.5
    oynama = np.cumsum(rng.normal(0, 1, len(xs)))
    oynama = (oynama - np.linspace(oynama[0], oynama[-1], len(xs))) / (np.abs(oynama).max() + 1e-9)
    hiz *= 1.0 + 0.008 * oynama
    saniye = np.concatenate([[0.0], np.cumsum(adim * 60.0 / tempo / hiz[:-1])])
    return lambda b: float(np.interp(b, xs, saniye))


def dil_sesi(f, siddet, sure_siniri, rng):
    """Bir metal dilin (tarak dişi) çekilip bırakılması: modal sentez.
    Dişin titreşim kipleri (konsol kiriş) 1 : 6,27 : 17,55; yanında komşu dişin hafif akortsuzluğu (yavaş vuru) ve iğnenin tıkı."""
    t60 = float(np.clip(2.8 * (523.25 / f) ** 0.6, 0.9, 3.2))
    n = int(min(t60 * 1.05, sure_siniri) * SR)
    t = np.arange(n) / SR
    sapma = 2 ** (rng.uniform(-2.5, 2.5) / 1200)  # ±2,5 sent
    f = f * sapma
    vuru = 1 + rng.uniform(0.0003, 0.0012)
    s = np.exp(-6.91 * t / t60) * (np.sin(2 * np.pi * f * t) + 0.28 * np.sin(2 * np.pi * f * vuru * t + rng.uniform(0, 6.28)))
    s += 0.06 * np.exp(-6.91 * t / (t60 * 0.4)) * np.sin(2 * np.pi * 2 * f * t)
    # Kalın dişlerin (bas) 2. kipi melodinin aralığına düşer ve akortsuz duyulur; onlarda kısık tutulur.
    for oran, genlik, sonum in ((6.27, 0.45 if f >= 400 else 0.15, 0.40), (17.55, 0.15, 0.10)):
        if f * oran < 18000:
            s += genlik * np.exp(-6.91 * t / sonum) * np.sin(2 * np.pi * f * oran * t + rng.uniform(0, 6.28))
    tik_n = int(0.004 * SR)
    tik = np.diff(rng.normal(0, 1, tik_n + 1)) * np.exp(-np.arange(tik_n) / (0.0012 * SR))
    s[:tik_n] += 0.10 * tik
    s *= np.minimum(1.0, t / 0.0012)  # 1,2 ms saldırı
    if n < int(t60 * 1.05 * SR):  # aynı dişe yeniden basılıyor: sönümleyici keser
        k = min(n, int(0.02 * SR))
        s[-k:] *= np.linspace(1, 0, k)
    return siddet * (f / 880.0) ** -0.15 * s


def fft_evrisim(x, h):
    n = 1 << int(np.ceil(np.log2(len(x) + len(h))))
    return np.fft.irfft(np.fft.rfft(x, n) * np.fft.rfft(h, n), n)[: len(x) + len(h) - 1]


def kutu_ve_oda(rng):
    """Ahşap kutunun gövde kipleri + küçük bir odanın kısa yankısı (dürtü yanıtı)."""
    t = np.arange(int(0.25 * SR)) / SR
    govde = np.zeros(len(t))
    govde[0] = 1.0
    # her kip, tepesinde düz yanıta yaklaşık "tepe" kadar ekler (genlik = 2·tepe / (tau·SR)); hafif bir renk, uğultu değil
    for fr, tau, tepe in ((240, 0.040, 0.35), (480, 0.030, 0.45), (1100, 0.020, 0.40), (2300, 0.010, 0.30)):
        govde += 2 * tepe / (tau * SR) * np.exp(-t / tau) * np.sin(2 * np.pi * fr * t)
    n = int(0.9 * SR)
    oda = rng.normal(0, 1, n) * np.exp(-6.91 * np.arange(n) / (0.55 * SR))
    spektrum = np.fft.rfft(oda)
    spektrum *= 1 / (1 + (np.fft.rfftfreq(n, 1 / SR) / 5000) ** 2)
    oda = np.fft.irfft(spektrum, n)
    oda = np.concatenate([np.zeros(int(0.008 * SR)), oda / np.sqrt(np.sum(oda ** 2)) * 0.22])
    oda[0] += 1.0
    return fft_evrisim(govde, oda)


def mekanizma(n, bitis, rng):
    """Kurma yayının hız düzenleyicisinin (pervane) çok hafif vınlaması ve dişli tıkırtısı."""
    gurultu = rng.normal(0, 1, n)
    spektrum = np.fft.rfft(gurultu)
    fr = np.fft.rfftfreq(n, 1 / SR)
    spektrum *= np.exp(-((fr - 1800) / 900) ** 2)
    v = np.fft.irfft(spektrum, n)
    v /= np.abs(v).max() + 1e-9
    t = np.arange(n) / SR
    v *= 0.6 + 0.4 * np.sin(2 * np.pi * 17 * t + 0.6 * np.sin(2 * np.pi * 0.7 * t))
    zarf = np.clip((bitis + 0.25 - t) / 0.25, 0, 1) * np.minimum(1, t / 0.05)
    return 0.012 * v * zarf


def melodi_notalari(ad):
    """[(vuruş, süre_vuruş, midi), ...] — yalnız melodi (eşliksiz); mırıltı bunu izler."""
    notalar, vurus = [], 0.0
    for _, olcu in MELODILER[ad]:
        for nota, sure in olcu:
            notalar.append((vurus, sure, midi(nota)))
            vurus += sure
    return notalar


def uret(ad, tempo, tohum, mekanizma_acik, son_vurus=None, bilgi=None):
    """son_vurus: bu vuruştan sonra kutu durur (çalan dişler doğal sönümüyle biter).
    bilgi: sözlük verilirse melodi notalarının saniyeleri yazılır: bilgi["melodi"] = [(başlangıç, bitiş, midi), ...]."""
    rng = np.random.default_rng(tohum)
    olaylar, toplam = olaylari_kur(MELODILER[ad])
    saniye = zaman_haritasi(toplam, tempo, rng)
    bas_bosluk = 0.15
    if bilgi is not None:
        bilgi["melodi"] = [(bas_bosluk + saniye(b), bas_bosluk + saniye(b + s), m) for b, s, m in melodi_notalari(ad)
                           if son_vurus is None or b < son_vurus]
    if son_vurus is not None:
        olaylar = [o for o in olaylar if o[0] < son_vurus]
    zamanlar = [bas_bosluk + saniye(b) + rng.uniform(-0.004, 0.004) for b, _, _ in olaylar]
    toplam_sure = bas_bosluk + saniye(toplam) + 5.0
    cikti = np.zeros(int(toplam_sure * SR))
    for i, ((b, m, siddet), z) in enumerate(zip(olaylar, zamanlar)):
        sonraki = [zamanlar[j] for j in range(i + 1, len(olaylar)) if olaylar[j][1] == m]
        sinir = (min(sonraki) - z + 0.02) if sonraki else 10.0
        s = dil_sesi(frekans(m), siddet * rng.uniform(0.88, 1.0), sinir, rng)
        k = int(z * SR)
        cikti[k:k + len(s)] += s[: len(cikti) - k]
    son_nota = max(zamanlar)
    cikti = fft_evrisim(cikti, kutu_ve_oda(rng))[: len(cikti)]
    if mekanizma_acik:
        cikti += mekanizma(len(cikti), son_nota + 0.4, rng) * np.abs(cikti).max()
    # sessizleşince kes (−60 dB), 150 ms yumuşak bitiş, tepe −1 dBFS
    esik = np.abs(cikti).max() * 1e-3
    son = int(np.nonzero(np.abs(cikti) > esik)[0][-1])
    cikti = cikti[: son + int(0.05 * SR)]
    k = int(0.15 * SR)
    cikti[-k:] *= np.linspace(1, 0, k)
    cikti *= 0.891 / np.abs(cikti).max()
    return cikti, son_nota


def wav_yaz(yol, x):
    veri = (np.clip(x, -1, 1) * 32767).astype("<i2").tobytes()
    with wave.open(str(yol), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(veri)


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--melodi", nargs="+", default=sorted(MELODILER), choices=sorted(MELODILER))
    p.add_argument("--tempo", type=float, default=90.0, help="dakikada vuruş (dörtlük), varsayılan 90")
    p.add_argument("--tohum", type=int, default=312)
    p.add_argument("--mekanizma-yok", action="store_true", help="pervane vınlaması ve dişli tıkırtısı olmasın")
    p.add_argument("--cikti", default=r"C:\ses-modelleri\cikti\muzik_kutusu_beste")
    p.add_argument("--ek", default="", help="dosya adının sonuna eklenecek kısa not (ör. _t84)")
    a = p.parse_args()
    klasor = pathlib.Path(a.cikti)
    klasor.mkdir(parents=True, exist_ok=True)
    for ad in a.melodi:
        x, son_nota = uret(ad, a.tempo, a.tohum, not a.mekanizma_yok)
        yol = klasor / f"muzik_kutusu_{ad}{a.ek}.wav"
        wav_yaz(yol, x)
        kayit = {"zaman": time.strftime("%Y-%m-%d %H:%M:%S"), "dosya": yol.name, "melodi": ad, "tempo": a.tempo,
                 "tohum": a.tohum, "mekanizma": not a.mekanizma_yok, "sure_sn": round(len(x) / SR, 2),
                 "son_nota_sn": round(son_nota, 2), "notalar": MELODILER[ad]}
        with open(klasor / "kayit.jsonl", "a", encoding="utf-8") as f:
            f.write(json.dumps(kayit, ensure_ascii=False) + "\n")
        print(f"{yol}  ({len(x) / SR:.1f} sn)")


if __name__ == "__main__":
    main()
