"""Google Play tanıtım görselini hazırlar (I6): ChatGPT ham görselini 1024×500'e kırpar, adı ve kısa cümleyi uygulamanın yazı tipleriyle
basar.

Kullanım (deponun kökünden):
    python tools/assetgen/scripts/tanitim_hazirla.py

Kaynak: `assets-src/_ham/magaza/tanitim_telefon.png` (ChatGPT, 2026-11-29; istem docs/gorsel-uretimi.md §0.6 "Tanıtım · Yorgandaki
telefon"; ajan seçti, insan "sen seç" dedi). Çıktı: `assets-src/magaza/play_tanitim_1024x500.png` (Play: 1024×500, 24 bit PNG, saydamlık
yok). Ad geçici: A3'te uygulamanın kesin adı belli olunca AD değiştirilip betik yeniden çalıştırılır.
Gereken: Pillow.
"""
import csv
import datetime
import pathlib

from PIL import Image, ImageDraw, ImageFilter, ImageFont

KOK = pathlib.Path(__file__).resolve().parents[3]
KAYNAK = KOK / "assets-src" / "_ham" / "magaza" / "tanitim_telefon.png"
CIKTI = KOK / "assets-src" / "magaza" / "play_tanitim_1024x500.png"
FONT = KOK / "composeApp" / "src" / "commonMain" / "composeResources" / "font"
LISANSLAR = KOK / "lisanslar.csv"

AD = "Bilinmeyen Numara"
CUMLE = "Gece yarısı bilinmeyen bir numara yazıyor."
ALT = "Gerçek zamanlı mesajlaşan gizem hikâyeleri"
W, H = 1024, 500
K = 2  # iki kat büyük çizilir, sonra küçültülür (kenar yumuşatma)
DIKEY = 0.55  # 16:9 kaynaktan 2,05:1 bant: bandın merkezi (telefon bantta kalsın)
METIN = (242, 242, 245)
SOLUK = (168, 176, 196)
TURUNCU = (242, 163, 58)


def font(ad, px, agirlik=None):
    f = ImageFont.truetype(str(FONT / ad), int(px * K))
    if agirlik:
        f.set_variation_by_name(agirlik)
    return f


def lisans_yaz(yol, not_):
    with open(LISANSLAR, encoding="utf-8", newline="") as f:
        satirlar = list(csv.reader(f))
    baslik, govde = satirlar[0], [s for s in satirlar[1:] if s and s[0] != yol]
    govde.append([yol, "ChatGPT görsel üretimi (OpenAI); istem: docs/gorsel-uretimi.md §0.6 (Tanıtım · Yorgandaki telefon); "
                       "yazılar kodla (Inter, IBM Plex Mono: SIL OFL 1.1)",
                  "OpenAI kullanım koşulları: çıktının hakları kullanıcıya devredilir; ticari kullanım serbest",
                  datetime.date.today().isoformat(), not_])
    with open(LISANSLAR, "w", encoding="utf-8", newline="") as f:
        yaz = csv.writer(f, lineterminator="\n")
        yaz.writerow(baslik)
        yaz.writerows(govde)


def main():
    im = Image.open(KAYNAK).convert("RGB")
    bant = round(im.width * H / W)
    y0 = min(max(0, round(DIKEY * im.height - bant / 2)), im.height - bant)
    im = im.crop((0, y0, im.width, y0 + bant)).resize((W * K, H * K), Image.LANCZOS)

    x, y = 64 * K, 196 * K
    ad_f = font("ibm_plex_mono_semibold.ttf", 50)
    # adın arkasında telefonun ışığıyla aynı renkte çok hafif bir hâle
    hale = Image.new("L", im.size, 0)
    ImageDraw.Draw(hale).text((x, y), AD, font=ad_f, fill=255, anchor="ls")
    hale = hale.filter(ImageFilter.GaussianBlur(16 * K)).point(lambda v: v * 45 // 100)
    im = Image.composite(Image.new("RGB", im.size, (110, 150, 220)), im, hale)

    d = ImageDraw.Draw(im)
    d.text((x, y), AD, font=ad_f, fill=METIN, anchor="ls")
    d.text((x + 2 * K, y + 44 * K), CUMLE, font=font("inter_variable.ttf", 23, b"Medium"), fill=METIN, anchor="ls")
    d.text((x + 2 * K, y + 78 * K), ALT, font=font("inter_variable.ttf", 19, b"Regular"), fill=SOLUK, anchor="ls")
    # turuncu ince çizgi: telefondaki yeni mesaj ışığının rengi
    d.rounded_rectangle([x + 2 * K, y + 98 * K, x + 58 * K, y + 102 * K], radius=2 * K, fill=TURUNCU)

    CIKTI.parent.mkdir(parents=True, exist_ok=True)
    im.resize((W, H), Image.LANCZOS).save(CIKTI, "PNG", optimize=True)
    yol = CIKTI.relative_to(KOK).as_posix()
    lisans_yaz(yol, f"Google Play tanıtım görseli 1024×500; ham: {KAYNAK.relative_to(KOK).as_posix()}; ad geçici (A3)")
    print(f"{yol} {W}×{H} {CIKTI.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
