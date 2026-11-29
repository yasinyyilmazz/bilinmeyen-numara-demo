"""Uygulama ikonunu hazırlar (I6): ChatGPT ham görselinden Android uyarlanabilir ikonun arka plan katmanı ve Play Store ikonu.

Kullanım (deponun kökünden):
    python tools/assetgen/scripts/ikon_hazirla.py

Kaynak: `assets-src/_ham/magaza/ikon_telefon.png` (insanın seçtiği ChatGPT görseli, 2026-11-29; istem docs/gorsel-uretimi.md §0.6).
Çıktılar:
    androidApp/src/main/res/mipmap-<yoğunluk>/ic_launcher_background.webp   uyarlanabilir ikonun arka plan katmanı (108 dp)
    assets-src/magaza/play_ikon_512.png                                     Google Play'e yüklenecek ikon (512×512)
Uyarlanabilir ikonun XML'leri (`mipmap-anydpi/ic_launcher*.xml`, ön plan ve tek renkli tema katmanı) elle yazıldı.
Android katmanın yalnız ortadaki 72/108'ini gösterir: parlayan telefon görselde biraz sağda, kırpma onu ortalar.
Gereken: Pillow.
"""
import csv
import datetime
import io
import pathlib

from PIL import Image

KOK = pathlib.Path(__file__).resolve().parents[3]
KAYNAK = KOK / "assets-src" / "_ham" / "magaza" / "ikon_telefon.png"
RES = KOK / "androidApp" / "src" / "main" / "res"
PLAY = KOK / "assets-src" / "magaza" / "play_ikon_512.png"
LISANSLAR = KOK / "lisanslar.csv"

# katmanın kenarı (dp → px): mdpi 1×, hdpi 1,5×, xhdpi 2×, xxhdpi 3×, xxxhdpi 4×
YOGUNLUK = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
# kare kırpma: merkez (görselin oranı olarak) ve kenar (kısa kenara oran)
KATMAN_KIRPMA = (0.56, 0.50, 0.88)  # telefon katmanın tam ortasında
PLAY_KIRPMA = (0.55, 0.50, 0.80)  # Play ikonu küçük gösterilir: telefon büyük kalsın
ARAC = "ChatGPT görsel üretimi (OpenAI); istem: docs/gorsel-uretimi.md §0.6 (İkon · Yorganın altındaki telefon)"
LISANS = "OpenAI kullanım koşulları: çıktının hakları kullanıcıya devredilir; ticari kullanım serbest"


def kirp(im, cx, cy, oran):
    w, h = im.size
    k = int(min(w, h) * oran)
    x0 = min(max(0, round(cx * w - k / 2)), w - k)
    y0 = min(max(0, round(cy * h - k / 2)), h - k)
    return im.crop((x0, y0, x0 + k, y0 + k))


def lisans_yaz(yol, not_):
    with open(LISANSLAR, encoding="utf-8", newline="") as f:
        satirlar = list(csv.reader(f))
    baslik, govde = satirlar[0], [s for s in satirlar[1:] if s and s[0] != yol]
    govde.append([yol, ARAC, LISANS, datetime.date.today().isoformat(), not_])
    with open(LISANSLAR, "w", encoding="utf-8", newline="") as f:
        yaz = csv.writer(f, lineterminator="\n")
        yaz.writerow(baslik)
        yaz.writerows(govde)


def main():
    kaynak = Image.open(KAYNAK).convert("RGB")
    katman = kirp(kaynak, *KATMAN_KIRPMA)
    for ad, px in YOGUNLUK.items():
        hedef = RES / f"mipmap-{ad}" / "ic_launcher_background.webp"
        hedef.parent.mkdir(parents=True, exist_ok=True)
        tampon = io.BytesIO()
        katman.resize((px, px), Image.LANCZOS).save(tampon, "WEBP", quality=90, method=6)
        hedef.write_bytes(tampon.getvalue())
        yol = hedef.relative_to(KOK).as_posix()
        lisans_yaz(yol, f"uyarlanabilir ikonun arka plan katmanı {px}×{px}; ham: {KAYNAK.relative_to(KOK).as_posix()}")
        print(f"{yol} {px}×{px} {len(tampon.getvalue()) // 1024} KB")
    PLAY.parent.mkdir(parents=True, exist_ok=True)
    kirp(kaynak, *PLAY_KIRPMA).resize((512, 512), Image.LANCZOS).save(PLAY, "PNG", optimize=True)
    yol = PLAY.relative_to(KOK).as_posix()
    lisans_yaz(yol, f"Google Play ikonu 512×512; ham: {KAYNAK.relative_to(KOK).as_posix()}")
    print(f"{yol} 512×512 {PLAY.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
