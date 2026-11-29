"""Seçilen sesleri oyuna hazırlar (I3, I4): ses yüksekliği eşitleme, 44,1 kHz MP3, depoya ve uygulamaya.

Kullanım (deponun kökünden):
    python tools/assetgen/scripts/sesli_mesaj.py               # önce sesli mesajların kurgusu (WAV)
    python tools/assetgen/scripts/ses_hazirla.py --gom         # hepsi: assets-src/... ve uygulamaya
    python tools/assetgen/scripts/ses_hazirla.py --kimlik selin_b03_01 muzik_kutusu --gom

Gerekir: ffmpeg (PATH'te; Windows'ta `winget install Gyan.FFmpeg`). Ses yüksekliği EBU R128 / ffmpeg `loudnorm`, iki geçiş
(önce ölçüm, sonra doğrusal kazanç). Hedefler (docs/ses-uretimi.md §4): sesli mesaj −16 LUFS, efekt −18, müzik −24, ortam −26;
tepe −1 dBTP. Çıktı: `assets-src/<hikâye>/<tür>/<kimlik>.mp3` (Git LFS) ve `--gom` ile
`composeApp/src/commonMain/composeResources/files/ses/<hikâye>/<kimlik>.mp3`.
"""
import argparse
import json
import pathlib
import re
import shutil
import subprocess
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import sesli_mesaj  # noqa: E402

KOK = pathlib.Path(__file__).resolve().parents[3]
HAM = KOK / "assets-src" / "_ham"
GOMULU = KOK / "composeApp" / "src" / "commonMain" / "composeResources" / "files" / "ses"

# tür: (hedef LUFS, MP3 kbps, kanal)
HEDEF = {"ses": (-16, 96, 1), "efekt": (-18, 96, 1), "muzik": (-24, 128, 2), "ortam": (-26, 128, 2)}
TEPE = -1.0
# sınırlayıcının en çok kaç dB çalışabileceği: konuşmada geniş (fısıltının tepeleri seyrek), efekt/müzik/ortamda dar
EN_COK_SINIR = {"ses": 12.0, "efekt": 3.0, "muzik": 1.0, "ortam": 1.0}
# döngüde çalan türler: sonun başa çapraz geçişi (sn)
DONGU = {"ortam": 2.0, "muzik": 4.0}

# Oyuna giren sesler: (hikâye, tür, kimlik, kaynak WAV). Yalnız insanın onayladıkları.
SESLER = [
    ("gece0312", "efekt", "muzik_kutusu", HAM / "gece0312" / "ses" / "muzik_kutusu.wav"),
    # MOSS-SoundEffect v2.0, resmî ayarlar (moss_uret.py); insan seçimi 2026-11-19, tohumlar docs/ses-uretimi.md §6
    ("gece0312", "efekt", "kapi_tik", HAM / "gece0312" / "ses" / "kapi_tik.wav"),
    ("gece0312", "efekt", "ayak_sesleri", HAM / "gece0312" / "ses" / "ayak_sesleri.wav"),
    ("gece0312", "efekt", "kapi_kilit", HAM / "gece0312" / "ses" / "kapi_kilit.wav"),
    ("gece0312", "efekt", "grup_bildirim", HAM / "gece0312" / "ses" / "grup_bildirim.wav"),
    ("gece0312", "efekt", "isik_tik", HAM / "gece0312" / "ses" / "isik_tik.wav"),
    ("gece0312", "efekt", "telefon_dusme", HAM / "gece0312" / "ses" / "telefon_dusme.wav"),
    ("gece0312", "ortam", "gece_bina", HAM / "gece0312" / "ses" / "gece_bina.wav"),
    ("gece0312", "ortam", "bina_gunduz", HAM / "gece0312" / "ses" / "bina_gunduz.wav"),
    ("gece0312", "ortam", "bodrum", HAM / "gece0312" / "ses" / "bodrum.wav"),
    ("gece0312", "ortam", "sehir_gunduz", HAM / "gece0312" / "ses" / "sehir_gunduz.wav"),
    ("kayipsinyal", "efekt", "telsiz_parazit", HAM / "kayipsinyal" / "ses" / "telsiz_parazit.wav"),
    ("kayipsinyal", "efekt", "kapi_vurus", HAM / "kayipsinyal" / "ses" / "kapi_vurus.wav"),
    ("kayipsinyal", "ortam", "sehir_yagmur", HAM / "kayipsinyal" / "ses" / "sehir_yagmur.wav"),
    ("kayipsinyal", "ortam", "sis_dinginlik", HAM / "kayipsinyal" / "ses" / "sis_dinginlik.wav"),
    ("kayipsinyal", "ortam", "firtina_ev", HAM / "kayipsinyal" / "ses" / "firtina_ev.wav"),
    ("kayipsinyal", "efekt", "kurtarma_motor", HAM / "kayipsinyal" / "ses" / "kurtarma_motor.wav"),
    ("kayipsinyal", "efekt", "motor_uzak", HAM / "kayipsinyal" / "ses" / "motor_uzak.wav"),
    ("ayla1998", "ortam", "karsiyaka_gece", HAM / "ayla1998" / "ses" / "karsiyaka_gece.wav"),
    # Döngü müzikleri: MOSS-SoundEffect v2.0, tür "muzik", 30 sn; insan seçimi 2026-11-28 (üçü de tohum 1), docs/ses-uretimi.md §6
    ("gece0312", "muzik", "gerilim_sessiz", HAM / "gece0312" / "ses" / "gerilim_sessiz.wav"),
    ("kayipsinyal", "muzik", "sis_gerilim", HAM / "kayipsinyal" / "ses" / "sis_gerilim.wav"),
    ("ayla1998", "muzik", "nostalji_1998", HAM / "ayla1998" / "ses" / "nostalji_1998.wav"),
] + [
    (hikaye, "ses", kimlik, pathlib.Path(sesli_mesaj.CIKTI) / f"{kimlik}.wav")
    for liste in sesli_mesaj.MESAJLAR.values() for hikaye, kimlik, _ in liste
]


def ffmpeg(*arg):
    r = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", *arg], capture_output=True, text=True, encoding="utf-8",
                       errors="replace")
    if r.returncode != 0:
        raise SystemExit(f"ffmpeg hata verdi:\n{r.stderr[-2000:]}")
    return r.stderr


def olc(yol, lufs):
    cikti = ffmpeg("-i", str(yol), "-af", f"loudnorm=I={lufs}:TP={TEPE}:LRA=11:print_format=json", "-f", "null", "-")
    return json.loads(re.findall(r"\{[^{}]*\}", cikti)[-1])


def dongu_yap(kaynak, gecis_sn):
    """Kesintisiz döngü: sesin son gecis_sn saniyesi eşit güçle başına karışır, sondan o kadar kısalır. Döngü noktasında
    son örnek ile ilk örnek aslında art arda gelen iki örnektir, tık olmaz. 16 bit PCM WAV bekler; sonuç geçici bir WAV."""
    import tempfile
    import wave

    import numpy as np

    with wave.open(str(kaynak)) as w:
        sr, ch, sw, n = w.getframerate(), w.getnchannels(), w.getsampwidth(), w.getnframes()
        if sw != 2:
            raise SystemExit(f"döngü için 16 bit PCM WAV gerekir: {kaynak}")
        x = np.frombuffer(w.readframes(n), "<i2").astype(np.float64).reshape(-1, ch)
    k = int(gecis_sn * sr)
    if len(x) < 3 * k:
        raise SystemExit(f"döngü için çok kısa: {kaynak}")
    acilan = np.sin(np.linspace(0, np.pi / 2, k))[:, None]
    kapanan = np.cos(np.linspace(0, np.pi / 2, k))[:, None]
    y = np.concatenate([x[:k] * acilan + x[-k:] * kapanan, x[k:-k]])
    yol = pathlib.Path(tempfile.mkdtemp()) / f"{pathlib.Path(kaynak).stem}_dongu.wav"
    with wave.open(str(yol), "wb") as w:
        w.setnchannels(ch)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes(np.clip(np.round(y), -32768, 32767).astype("<i2").tobytes())
    return yol


def hazirla(hikaye, tur, kimlik, kaynak, gom):
    if not kaynak.exists():
        raise SystemExit(f"kaynak yok: {kaynak} (sesli mesajlar için önce sesli_mesaj.py)")
    lufs, kbps, kanal = HEDEF[tur]
    if tur in DONGU:
        kaynak = dongu_yap(kaynak, DONGU[tur])
    o = olc(kaynak, lufs)
    hedef = KOK / "assets-src" / hikaye / tur / f"{kimlik}.mp3"
    hedef.parent.mkdir(parents=True, exist_ok=True)
    # Doğrusal kazanç (loudnorm'un "dynamic" kipi sesi pompalıyor); tepe sınırı aşılacaksa hızlı bir sınırlayıcı.
    # Sınırlayıcı ses yüksekliğini biraz düşürür: sonuç ölçülür, kazanç en çok 3 kez düzeltilir.
    # Vuruş gibi seyrek, ani seslerde LUFS hedefi tepeleri ezer (2026-11-19: kapı sesinde 18 dB sınırlama): sınırlayıcı en çok
    # EN_COK_SINIR[tür] dB çalışsın; ses o zaman hedeften kısık kalır ama karakterini korur.
    tavan = (TEPE - 0.5) - float(o["input_tp"]) + EN_COK_SINIR[tur]
    kazanc = min(lufs - float(o["input_i"]), tavan)
    for _ in range(3):
        suzgec = f"volume={kazanc:.2f}dB"
        sinirli = float(o["input_tp"]) + kazanc > TEPE - 0.5
        if sinirli:
            suzgec += f",alimiter=limit={10 ** ((TEPE - 0.5) / 20):.4f}:attack=3:release=60:level=false"
        ffmpeg("-y", "-i", str(kaynak), "-af", suzgec, "-ar", "44100", "-ac", str(kanal), "-c:a", "libmp3lame",
               "-b:a", f"{kbps}k", "-map_metadata", "-1", "-id3v2_version", "0", str(hedef))
        son = olc(hedef, lufs)
        fark = lufs - float(son["input_i"])
        if abs(fark) < 0.3 or kazanc >= tavan - 0.05:
            break
        kazanc = min(kazanc + fark, tavan)
    tur_adi = f"kazanç {kazanc:+.1f} dB" + (f", sınırlayıcı ~{float(o['input_tp']) + kazanc - TEPE + 0.5:.1f} dB" if sinirli else "")
    satir = (f"{hikaye}/{tur}/{kimlik}.mp3: {float(o['input_i']):.1f} → {float(son['input_i']):.1f} LUFS, "
             f"tepe {float(son['input_tp']):.1f} dBTP, {tur_adi}, {hedef.stat().st_size // 1024} KB")
    if gom:
        g = GOMULU / hikaye / f"{kimlik}.mp3"
        g.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(hedef, g)
        satir += " (uygulamaya kondu)"
    print(satir)


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--kimlik", nargs="+", help="yalnız bu sesler (varsayılan: hepsi)")
    p.add_argument("--gom", action="store_true", help="uygulamaya da koy (composeResources/files/ses/<hikâye>/)")
    a = p.parse_args()
    secilen = [s for s in SESLER if not a.kimlik or s[2] in a.kimlik]
    if a.kimlik and len(secilen) != len(set(a.kimlik)):
        raise SystemExit(f"bilinmeyen kimlik: {sorted(set(a.kimlik) - {s[2] for s in secilen})}")
    if shutil.which("ffmpeg") is None:
        raise SystemExit("ffmpeg bulunamadı (Windows: winget install Gyan.FFmpeg, sonra yeni bir terminal)")
    for s in secilen:
        hazirla(*s, a.gom)


if __name__ == "__main__":
    main()
