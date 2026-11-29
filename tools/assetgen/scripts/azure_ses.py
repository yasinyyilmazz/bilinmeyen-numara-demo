"""Azure AI Speech ile sesli mesaj denemeleri üretir (I3, docs/ses-uretimi.md §1.1).

Anahtar deponun kökündeki `.env` dosyasından okunur (AZURE_SPEECH_KEY, AZURE_SPEECH_REGION); bu dosya git'e girmez.
Betiği **insan kendi terminalinde** çalıştırır: anahtar ekrana yazılmaz, ajana gösterilmez. Yalnız Python standart kütüphanesi.

    python -X utf8 tools/assetgen/scripts/azure_ses.py --sesler     # bu bölgedeki Türkçe ve fısıltı stilli sesleri listeler
    python -X utf8 tools/assetgen/scripts/azure_ses.py --dene 2     # 2. deneme setini üretir (setler: SETLER; varsayılan 1)

Çıktılar: C:\\ses-modelleri\\cikti\\konusma\\ (WAV, 48 kHz mono) ve aynı klasörde `sesler.json`, `kayit.jsonl`
(kullanılan ses, stil, karakter sayısı). Anahtar hiçbir dosyaya yazılmaz.
"""

import argparse
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from xml.sax.saxutils import escape

KOK = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
CIKTI = r"C:\ses-modelleri\cikti\konusma"
AJAN = "bilinmeyen-numara-assetgen"

# İlk deneme (docs/ses-uretimi.md §1.1): her karakter ayrı bir ses; Elif yalnız Selin'de.
SELIN_B01 = "dinle… ileri… geri… ileri… hep aynı yerde duruyor. sonra yine başlıyor."
NERMIN_B05 = "Kapıyı kapat kızım, cereyan yapıyor."
DENIZ_B05 = "kapının önündeyim… bir paket… kuru ekmek, peynir… bir de not…"
# Son set: senaryodaki [ses …] satırlarının konuşulan kısmı (parantez içi notlar okunmaz). selin_b03_01 ve selin_b06_01 konuşmasız
# kayıtlardır (müzik kutusu); b06'daki mırıldanma deneme olarak üretilir.
SELIN = ("de-DE-Mia:MAI-Voice-2.1", "whispering")
NERMIN = ("pt-BR-Luana:MAI-Voice-2.1", "softvoice")
DENIZ = ("it-IT-Luca:MAI-Voice-2.1", "fearful")
SETLER = {
    # (dosya adı, metin, ses, stil, prosody hızı, prosody perdesi)
    # 1. set (2026-11-19): insan Selin için Mia'nın fısıltısını seçti; Türkçe sesler (Aydın, Ahmet, Seda, Harper, Emel) duygusuz,
    # "haber spikeri gibi" bulundu.
    "1": [
        ("selin_b01_01__elif_saddisappointed", SELIN_B01, "tr-TR-Elif:MAI-Voice-2.1", "saddisappointed", None, None),
        ("selin_b01_01__elif_serious", SELIN_B01, "tr-TR-Elif:MAI-Voice-2.1", "serious", None, None),
        ("selin_b01_01__mia_whispering", SELIN_B01, "de-DE-Mia:MAI-Voice-2.1", "whispering", None, None),
        ("nermin_b05__seda_yavas_pes", NERMIN_B05, "tr-TR-Seda:DragonLatestNeural", None, "-15%", "-8%"),
        ("nermin_b05__harper_audiobook", NERMIN_B05, "tr-TR-Harper:MAI-Voice-2.1", "audiobook", None, None),
        ("nermin_b05__emel_yavas_pes", NERMIN_B05, "tr-TR-EmelNeural", None, "-20%", "-12%"),
        ("deniz_b05_01__aydin_serious", DENIZ_B05, "tr-TR-Aydin:MAI-Voice-2.1", "serious", None, None),
        ("deniz_b05_01__ahmet_dragon", DENIZ_B05, "tr-TR-Ahmet:DragonLatestNeural", None, None, None),
    ],
    # 2. set: duygu stilli (fearful, softvoice, sad…) çok dilli MAI sesleri Türkçe okur; Mia Selin'de olduğu için kullanılmaz.
    "2": [
        ("deniz_b05_01__klaus_fearful", DENIZ_B05, "de-DE-Klaus:MAI-Voice-2.1", "fearful", None, None),
        ("deniz_b05_01__klaus_softvoice", DENIZ_B05, "de-DE-Klaus:MAI-Voice-2.1", "softvoice", None, None),
        ("deniz_b05_01__ethan_fearful", DENIZ_B05, "en-US-Ethan:MAI-Voice-2.1", "fearful", None, None),
        ("deniz_b05_01__luca_fearful", DENIZ_B05, "it-IT-Luca:MAI-Voice-2.1", "fearful", None, None),
        ("deniz_b05_01__alejo_fearful", DENIZ_B05, "es-MX-Alejo:MAI-Voice-2.1", "fearful", None, None),
        ("nermin_b05__rosa_softvoice", NERMIN_B05, "it-IT-Rosa:MAI-Voice-2.1", "softvoice", None, None),
        ("nermin_b05__olivia_softvoice", NERMIN_B05, "en-US-Olivia:MAI-Voice-2.1", "softvoice", None, None),
        ("nermin_b05__soleil_softvoice", NERMIN_B05, "fr-FR-Soleil:MAI-Voice-2.1", "softvoice", None, None),
        ("nermin_b05__valeria_softvoice", NERMIN_B05, "es-MX-Valeria:MAI-Voice-2.1", "softvoice", None, None),
        ("nermin_b05__luana_softvoice", NERMIN_B05, "pt-BR-Luana:MAI-Voice-2.1", "softvoice", None, None),
    ],
    # Son set (2026-11-19): seçilen seslerle bütün konuşmalar (insan: Selin Mia, Deniz Luca, Nermin Luana).
    "son": [
        ("son__selin_b01_01", SELIN_B01, *SELIN, None, None),
        ("son__selin_b02_01", "nefesimi tutuyorum… tam önümden geçiyor… tepsiden çay kokusu geliyor.", *SELIN, None, None),
        ("son__selin_b04_01", "biri çıkıyor… barış… elinde küçük beyaz bir poşet var, üstünde kırmızı bir E.", *SELIN, None, None),
        ("son__selin_b05_01_selin", "kapı açılıyor… içerisi karanlık… bir kadın sesi:", *SELIN, None, None),
        ("son__selin_b05_01_nermin", NERMIN_B05, *NERMIN, None, None),
        ("son__selin_b08_01", "ışık söndü… herkes sustu… duyuyor musun… müzik…", *SELIN, None, None),
        ("son__deniz_b05_01", DENIZ_B05, *DENIZ, None, None),
        ("son__nermin_b06_mirilti_1", "Mmm… mmm mm mmm… mmm mm mmm…", *NERMIN, None, None),
        ("son__nermin_b06_mirilti_2", "Hmm hmm hmm… hmm hmm… hmmm…", NERMIN[0], "sad", None, None),
    ],
}


def _env_metni(yol: str) -> tuple[str, str]:
    """Dosyayı kodlamasını tahmin ederek okur (PowerShell `>` UTF-16 yazar). Döner: (metin, kodlama)."""
    ham = open(yol, "rb").read()
    if ham.startswith((b"\xff\xfe", b"\xfe\xff")):
        return ham.decode("utf-16"), "UTF-16"
    if b"\x00" in ham[:200]:
        return ham.decode("utf-16-le", "replace"), "UTF-16 (BOM'suz)"
    return ham.decode("utf-8-sig", "replace"), "UTF-8"


def env_oku() -> tuple[str, str]:
    degerler = {}
    yol = os.path.join(KOK, ".env")
    kodlama = None
    if os.path.exists(yol):
        metin, kodlama = _env_metni(yol)
        for satir in metin.splitlines():
            satir = satir.replace("﻿", "")
            m = re.match(r"\s*(?:export\s+|\$env:)?([A-Za-z_]+)\s*=\s*(.*?)\s*$", satir)
            if m:
                degerler[m.group(1).upper()] = m.group(2).strip().strip("\"'")
    anahtar = os.environ.get("AZURE_SPEECH_KEY") or degerler.get("AZURE_SPEECH_KEY", "")
    bolge = os.environ.get("AZURE_SPEECH_REGION") or degerler.get("AZURE_SPEECH_REGION", "")
    if not anahtar or not bolge:
        # Tanı: değerleri değil, yalnız dosyanın durumunu ve bulunan değişken ADLARINI yaz.
        if not os.path.exists(yol):
            ipucu = [f".env dosyası yok: {yol}"]
            ipucu += [f"  benzer dosya: {ad}" for ad in os.listdir(KOK) if "env" in ad.lower() and ad != ".env"]
        else:
            ipucu = [f".env var ({os.path.getsize(yol)} bayt, {kodlama}); bulunan adlar: {', '.join(sorted(degerler)) or 'hiç'}"]
        ipucu.append("Gerekli satırlar: AZURE_SPEECH_KEY=...  ve  AZURE_SPEECH_REGION=...")
        sys.exit("Azure anahtarı bulunamadı.\n" + "\n".join(ipucu))
    return anahtar, bolge


def istek(url: str, anahtar: str, govde: bytes | None = None, basliklar: dict | None = None) -> bytes:
    h = {"Ocp-Apim-Subscription-Key": anahtar, "User-Agent": AJAN}
    h.update(basliklar or {})
    req = urllib.request.Request(url, data=govde, headers=h, method="POST" if govde else "GET")
    for deneme in range(3):
        try:
            with urllib.request.urlopen(req, timeout=60) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            if e.code == 429 and deneme < 2:
                time.sleep(5 * (deneme + 1))
                continue
            ayrinti = e.read().decode("utf-8", "replace")[:300]
            raise RuntimeError(f"HTTP {e.code}: {ayrinti}") from None
    raise RuntimeError("tekrar denemeler bitti")


def sesleri_listele(anahtar: str, bolge: str) -> None:
    veri = json.loads(istek(f"https://{bolge}.tts.speech.microsoft.com/cognitiveservices/voices/list", anahtar))
    os.makedirs(CIKTI, exist_ok=True)
    turkce = [v for v in veri if v.get("Locale") == "tr-TR" or "tr-TR" in (v.get("SecondaryLocaleList") or [])]
    fisilti = [v for v in veri if "whispering" in (v.get("StyleList") or [])]
    ozet = {
        "bolge": bolge,
        "turkce": [{k: v.get(k) for k in ("ShortName", "Gender", "VoiceType", "StyleList", "Locale")} for v in turkce],
        "fisilti_stilli": [{k: v.get(k) for k in ("ShortName", "Gender", "Locale", "SecondaryLocaleList")} for v in fisilti],
    }
    with open(os.path.join(CIKTI, "sesler.json"), "w", encoding="utf-8") as f:
        json.dump(ozet, f, ensure_ascii=False, indent=1)
    print(f"Bölge: {bolge}. Türkçe konuşabilen {len(turkce)} ses, fısıltı stilli {len(fisilti)} ses.")
    for v in ozet["turkce"]:
        print(f"  {v['ShortName']:45} {v['Gender']:7} {v.get('VoiceType') or ''} {', '.join(v.get('StyleList') or [])}")
    for ad in sorted({d[2] for set_ in SETLER.values() for d in set_}):
        print(("  VAR   " if any(v.get("ShortName") == ad for v in veri) else "  YOK!  ") + ad)
    print(f"Liste: {os.path.join(CIKTI, 'sesler.json')}")


def ssml(metin: str, ses: str, stil: str | None, hiz: str | None, perde: str | None) -> str:
    ic = escape(metin)
    if hiz or perde:
        nitelik = "".join(f' {a}="{b}"' for a, b in (("rate", hiz), ("pitch", perde)) if b)
        ic = f"<prosody{nitelik}>{ic}</prosody>"
    if not ses.startswith("tr-TR"):
        ic = f'<lang xml:lang="tr-TR">{ic}</lang>'
    if stil:
        ic = f'<mstts:express-as style="{stil}">{ic}</mstts:express-as>'
    return (
        '<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xmlns:mstts="https://www.w3.org/2001/mstts" '
        f'xml:lang="tr-TR"><voice name="{escape(ses)}">{ic}</voice></speak>'
    )


def dene(anahtar: str, bolge: str, set_adi: str) -> None:
    os.makedirs(CIKTI, exist_ok=True)
    url = f"https://{bolge}.tts.speech.microsoft.com/cognitiveservices/v1"
    toplam = 0
    if set_adi not in SETLER:
        sys.exit(f"Böyle bir set yok: {set_adi} (var olanlar: {', '.join(SETLER)})")
    for ad, metin, ses, stil, hiz, perde in SETLER[set_adi]:
        govde = ssml(metin, ses, stil, hiz, perde).encode("utf-8")
        try:
            wav = istek(url, anahtar, govde, {"Content-Type": "application/ssml+xml", "X-Microsoft-OutputFormat": "riff-48khz-16bit-mono-pcm"})
        except RuntimeError as e:
            print(f"  HATA  {ad}: {e}")
            continue
        yol = os.path.join(CIKTI, f"{ad}.wav")
        with open(yol, "wb") as f:
            f.write(wav)
        toplam += len(metin)
        with open(os.path.join(CIKTI, "kayit.jsonl"), "a", encoding="utf-8") as f:
            f.write(json.dumps({"dosya": yol, "metin": metin, "ses": ses, "stil": stil, "hiz": hiz, "perde": perde,
                                "karakter": len(metin), "tarih": time.strftime("%Y-%m-%d %H:%M")}, ensure_ascii=False) + "\n")
        print(f"  TAMAM {ad}  ({len(wav) // 1024} KB)")
    print(f"Toplam {toplam} karakter okutuldu. Çıktılar: {CIKTI}")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--sesler", action="store_true")
    p.add_argument("--dene", nargs="?", const="1", default=None, help="deneme seti (varsayılan 1)")
    a = p.parse_args()
    if not (a.sesler or a.dene is not None):
        p.print_help()
        return
    anahtar, bolge = env_oku()
    if a.sesler:
        sesleri_listele(anahtar, bolge)
    if a.dene is not None:
        dene(anahtar, bolge, a.dene)


if __name__ == "__main__":
    main()
