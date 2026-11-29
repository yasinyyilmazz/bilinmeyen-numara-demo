"""Yazı içeren görselleri kodla çizer (I2): ekran görüntüsü, noter belgesi, el yazısı not, gazete küpürleri, arşiv kartları.

Tasarım: docs/tasarim/i2-kodla-cizim.md. Yapay zekâ Türkçe metni bozduğu için bu görseller yazı tipleriyle çizilir; metin
değişirse görsel yeniden üretilir. Hepsi oyundaki fotoğraf/Arşiv ölçüsünde, 1080x1440 çizilir (gorsel_hazirla.py kırpmaz).

Kullanım (depo kökünden):
    python -X utf8 tools/assetgen/scripts/belge_ciz.py --hepsi
    python -X utf8 tools/assetgen/scripts/belge_ciz.py --is gece0312/vekalet
    python -X utf8 tools/assetgen/scripts/belge_ciz.py --liste

Çıktı: images/kodla/<hikâye>/<kimlik>.png (galeri öğesinde <öğe>__<durum>.png). Delil görsellerinde bölgenin
alan=x,y,genişlik,yükseklik değeri (görselin oranı olarak) yazdırılır; oyuna alınırken docs/varliklar.md'ye bu yazılır.
Rastgele dokular sabit tohumla üretilir: aynı betik aynı görseli verir.
"""
from __future__ import annotations

import argparse
import random
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Callable

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

KOK = Path(__file__).resolve().parents[3]
FONT_UYGULAMA = KOK / "composeApp" / "src" / "commonMain" / "composeResources" / "font"
FONT_ARAC = KOK / "tools" / "assetgen" / "fonts"
CIKTI_VARSAYILAN = KOK / "images" / "kodla"
GEN, YUK = 1080, 1440


# ---------------------------------------------------------------- yazı tipleri

def _agirlik_ayarla(font: ImageFont.FreeTypeFont, agirlik: int, opsz: float | None = None) -> ImageFont.FreeTypeFont:
    """Değişken yazı tipinde ağırlığı (ve varsa optik boyutu) ayarlar."""
    try:
        eksenler = font.get_variation_axes()
    except OSError:
        return font
    degerler = []
    for eksen in eksenler:
        ad = eksen.get("name", b"")
        ad = ad.decode() if isinstance(ad, bytes) else str(ad)
        if "eight" in ad or "wght" in ad:
            deger = agirlik
        elif ("ptical" in ad or "opsz" in ad) and opsz is not None:
            deger = opsz
        else:
            deger = eksen["default"]
        degerler.append(max(eksen["minimum"], min(eksen["maximum"], deger)))
    font.set_variation_by_axes(degerler)
    return font


def inter(boyut: int, agirlik: int = 400) -> ImageFont.FreeTypeFont:
    return _agirlik_ayarla(ImageFont.truetype(str(FONT_UYGULAMA / "inter_variable.ttf"), boyut), agirlik, min(32, boyut))


def mono(boyut: int, kalin: bool = False) -> ImageFont.FreeTypeFont:
    ad = "ibm_plex_mono_semibold.ttf" if kalin else "ibm_plex_mono_regular.ttf"
    return ImageFont.truetype(str(FONT_UYGULAMA / ad), boyut)


def serif(boyut: int, kalin: bool = False) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONT_ARAC / ("PTSerif-Bold.ttf" if kalin else "PTSerif-Regular.ttf")), boyut)


def el_yazisi(boyut: int, agirlik: int = 500) -> ImageFont.FreeTypeFont:
    return _agirlik_ayarla(ImageFont.truetype(str(FONT_ARAC / "Caveat-Variable.ttf"), boyut), agirlik)


# ---------------------------------------------------------------- yardımcılar

def satirlara_bol(metin: str, font: ImageFont.FreeTypeFont, genislik: int) -> list[str]:
    satirlar: list[str] = []
    for paragraf in metin.split("\n"):
        kelimeler, satir = paragraf.split(), ""
        for kelime in kelimeler:
            aday = f"{satir} {kelime}".strip()
            if font.getlength(aday) <= genislik:
                satir = aday
            else:
                satirlar.append(satir)
                satir = kelime
        satirlar.append(satir)
    return satirlar


def paragraf_yaz(ciz: ImageDraw.ImageDraw, xy: tuple[int, int], metin: str, font: ImageFont.FreeTypeFont,
                 genislik: int, renk, aralik: float = 1.35) -> int:
    """Metni sarar, yazar; son satırın altındaki y'yi döndürür."""
    x, y = xy
    yukseklik = font.size * aralik
    for satir in satirlara_bol(metin, font, genislik):
        ciz.text((x, y), satir, font=font, fill=renk)
        y += yukseklik
    return int(y)


def gurultu(boyut: tuple[int, int], tohum: int, olcek: int, bulanik: float) -> Image.Image:
    """Ölçeklenmiş, bulanıklaştırılmış gri gürültü (kâğıt lekesi, ışık dalgası)."""
    rnd = random.Random(tohum)
    w, h = max(1, boyut[0] // olcek), max(1, boyut[1] // olcek)
    kucuk = Image.new("L", (w, h))
    kucuk.putdata([rnd.randint(0, 255) for _ in range(w * h)])
    return kucuk.resize(boyut, Image.BICUBIC).filter(ImageFilter.GaussianBlur(bulanik))


def kagit(boyut: tuple[int, int], renk: tuple[int, int, int], tohum: int, eskilik: float) -> Image.Image:
    """Lifli, lekeli kâğıt dokusu. eskilik 0..1."""
    taban = Image.new("RGB", boyut, renk)
    leke = gurultu(boyut, tohum, 40, 18)
    koyu = Image.new("RGB", boyut, tuple(int(c * (0.80 - 0.10 * eskilik)) for c in renk))
    taban = Image.composite(koyu, taban, leke.point(lambda v: int(max(0, v - 120) * (0.9 * eskilik + 0.25))))
    lif = gurultu(boyut, tohum + 1, 2, 0.6)
    taban = Image.composite(Image.new("RGB", boyut, tuple(int(c * 0.9) for c in renk)), taban,
                            lif.point(lambda v: int(max(0, v - 150) * 0.5)))
    # kenarlara doğru sararma
    kenar = Image.new("L", boyut, 0)
    ImageDraw.Draw(kenar).rectangle([0, 0, boyut[0] - 1, boyut[1] - 1], outline=255, width=max(8, boyut[0] // 40))
    kenar = kenar.filter(ImageFilter.GaussianBlur(boyut[0] // 18))
    sari = Image.new("RGB", boyut, (int(renk[0] * 0.78), int(renk[1] * 0.68), int(renk[2] * 0.5)))
    return Image.composite(sari, taban, kenar.point(lambda v: int(v * (0.5 + 0.5 * eskilik))))


def gren(img: Image.Image, tohum: int, miktar: int) -> Image.Image:
    rnd = random.Random(tohum)
    g = Image.new("L", img.size)
    g.putdata([128 + rnd.randint(-miktar, miktar) for _ in range(img.size[0] * img.size[1])])
    g = g.filter(ImageFilter.GaussianBlur(0.5))
    return ImageChops.overlay(img.convert("RGB"), Image.merge("RGB", (g, g, g)))


def vinyet(img: Image.Image, guc: float) -> Image.Image:
    w, h = img.size
    maske = Image.new("L", (w, h), 0)
    ImageDraw.Draw(maske).ellipse([-w * 0.15, -h * 0.12, w * 1.15, h * 1.12], fill=255)
    maske = maske.filter(ImageFilter.GaussianBlur(w // 6))
    karanlik = Image.new("RGB", (w, h), (0, 0, 0))
    return Image.composite(img, Image.blend(img, karanlik, guc), maske)


def isik(img: Image.Image, renk: tuple[int, int, int], merkez: tuple[float, float], yaricap: float, guc: float) -> Image.Image:
    """Bir noktadan yayılan renkli ışık (fener, gün ışığı)."""
    w, h = img.size
    maske = Image.new("L", (w, h), 0)
    cx, cy, r = merkez[0] * w, merkez[1] * h, yaricap * max(w, h)
    ImageDraw.Draw(maske).ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    maske = maske.filter(ImageFilter.GaussianBlur(r * 0.6)).point(lambda v: int(v * guc))
    aydinlik = ImageChops.multiply(img, Image.new("RGB", (w, h), renk))
    karanlik = ImageChops.multiply(img, Image.new("RGB", (w, h), (90, 90, 100)))
    return Image.composite(aydinlik, karanlik, maske)


def yirtik_kenar(boyut: tuple[int, int], tohum: int, girinti: int) -> Image.Image:
    """Makasla kesilmiş, hafif düzensiz kenarlı maske."""
    rnd = random.Random(tohum)
    w, h = boyut
    noktalar = []
    for x in range(0, w + 1, 24):
        noktalar.append((x, rnd.randint(0, girinti)))
    for y in range(0, h + 1, 24):
        noktalar.append((w - rnd.randint(0, girinti), y))
    for x in range(w, -1, -24):
        noktalar.append((x, h - rnd.randint(0, girinti)))
    for y in range(h, -1, -24):
        noktalar.append((rnd.randint(0, girinti), y))
    maske = Image.new("L", boyut, 0)
    ImageDraw.Draw(maske).polygon(noktalar, fill=255)
    return maske


@dataclass
class Sonuc:
    gorsel: Image.Image
    bolge: tuple[float, float, float, float] | None = None  # oran olarak x, y, genişlik, yükseklik


def fotografla(belge: Image.Image, bolge_maskesi: Image.Image | None, zemin: Image.Image, aci: float,
               merkez: tuple[float, float], olcek: float, kenar_maskesi: Image.Image | None = None) -> Sonuc:
    """Belgeyi zemine eğik koyar; bölge maskesini aynı dönüşümden geçirip oranlı alanı hesaplar."""
    if olcek != 1.0:
        yeni = (int(belge.size[0] * olcek), int(belge.size[1] * olcek))
        belge = belge.resize(yeni, Image.LANCZOS)
        bolge_maskesi = bolge_maskesi.resize(yeni, Image.NEAREST) if bolge_maskesi else None
        kenar_maskesi = kenar_maskesi.resize(yeni, Image.LANCZOS) if kenar_maskesi else None
    alfa = kenar_maskesi if kenar_maskesi else Image.new("L", belge.size, 255)
    rgba = belge.convert("RGBA")
    rgba.putalpha(alfa)
    dondu = rgba.rotate(aci, resample=Image.BICUBIC, expand=True)
    # gölge
    golge = Image.new("RGBA", dondu.size, (0, 0, 0, 0))
    golge.putalpha(dondu.getchannel("A").point(lambda v: int(v * 0.55)))
    golge = golge.filter(ImageFilter.GaussianBlur(14))
    sonuc = zemin.convert("RGBA")
    x = int(merkez[0] * GEN - dondu.size[0] / 2)
    y = int(merkez[1] * YUK - dondu.size[1] / 2)
    sonuc.alpha_composite(golge, (x + 10, y + 14))
    sonuc.alpha_composite(dondu, (x, y))
    bolge = None
    if bolge_maskesi is not None:
        m = bolge_maskesi.rotate(aci, resample=Image.NEAREST, expand=True)
        tam = Image.new("L", (GEN, YUK), 0)
        tam.paste(m, (x, y))
        kutu = tam.getbbox()
        if kutu:
            bolge = (kutu[0] / GEN, kutu[1] / YUK, (kutu[2] - kutu[0]) / GEN, (kutu[3] - kutu[1]) / YUK)
    return Sonuc(sonuc.convert("RGB"), bolge)


def hex_renk(h: str) -> tuple[int, int, int]:
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


# ---------------------------------------------------------------- Gece 03.12

UYELER = [
    ("S", "Sen", "Daire 7", "çevrimiçi", True, None),
    ("T", "Tülay Hanım", "Daire 3", "çevrimiçi", True, "Yönetici"),
    ("B", "Barış", "Daire 2", "son görülme bugün 03.05", False, None),
    ("F", "Ferit Bey", "Daire 5", "son görülme dün 22.10", False, None),
    ("G", "Gül Hanım", "Daire 1", "son görülme dün 21.40", False, None),
    ("N", "Nihat Bey", "Daire 1", "son görülme bugün 07.15", False, None),
    ("M", "Mert", "Daire 4", "son görülme bugün 08.02", False, None),
    ("E", "Ece", "Daire 4", "son görülme dün 23.48", False, None),
    ("O", "Oya Hanım", "Daire 6", "son görülme bugün 06.30", False, None),
    ("S", "Sinan", "Daire 8", "son görülme dün 19.25", False, None),
    ("K", "Kader", "Daire 6", "son görülme 3 gün önce", False, None),
    ("9", "Daire 9", "", "son görülme dün 03.16", False, None),
]


def grup_uyeler() -> Sonuc:
    arka, yuzey, ayrac = hex_renk("0B0B0F"), hex_renk("15151B"), hex_renk("2A2A33")
    metin, ikincil, soluk, vurgu = hex_renk("F2F2F5"), hex_renk("9A9AA3"), hex_renk("6E6E78"), hex_renk("F2A33A")
    img = Image.new("RGB", (GEN, YUK), arka)
    c = ImageDraw.Draw(img)
    # durum çubuğu
    c.text((44, 22), "09.12", font=inter(30, 600), fill=metin)
    c.rounded_rectangle([GEN - 104, 30, GEN - 54, 52], radius=5, outline=metin, width=3)
    c.rectangle([GEN - 100, 34, GEN - 72, 48], fill=metin)
    c.rectangle([GEN - 52, 37, GEN - 47, 45], fill=metin)
    for i, yk in enumerate((10, 16, 22, 28)):
        c.rectangle([GEN - 170 + i * 12, 52 - yk, GEN - 162 + i * 12, 52], fill=metin if i < 3 else soluk)
    # başlık
    c.line([(52, 128), (70, 110)], fill=metin, width=4)
    c.line([(52, 128), (70, 146)], fill=metin, width=4)
    c.text((100, 106), "Grup bilgisi", font=inter(34, 600), fill=metin)
    # grup kartı
    c.ellipse([GEN // 2 - 64, 182, GEN // 2 + 64, 310], fill=hex_renk("3A2913"))
    c.text((GEN // 2, 246), "DA", font=inter(46, 700), fill=vurgu, anchor="mm")
    c.text((GEN // 2, 352), "Defne Apt. Sakinleri", font=inter(40, 700), fill=metin, anchor="mm")
    c.text((GEN // 2, 398), "Grup · 12 üye", font=inter(28, 400), fill=ikincil, anchor="mm")
    c.rectangle([0, 438, GEN, 446], fill=yuzey)
    c.text((44, 470), "12 ÜYE", font=inter(24, 600), fill=ikincil)
    # satırlar
    ust, satir_y = 516, 76
    bolge_maskesi = Image.new("L", (GEN, YUK), 0)
    for i, (bas, ad, daire, gorulme, cevrimici, rozet) in enumerate(UYELER):
        y = ust + i * satir_y
        c.ellipse([44, y + 8, 104, y + 68], fill=hex_renk("1E1E26"))
        c.text((74, y + 38), bas, font=inter(28, 700), fill=vurgu if bas == "9" else metin, anchor="mm")
        if daire:
            c.text((128, y + 6), ad, font=inter(30, 600), fill=metin)
            c.text((128, y + 42), daire, font=inter(24, 400), fill=soluk)
        else:
            c.text((128, y + 22), ad, font=inter(30, 600), fill=metin)
        if rozet:
            genislik = inter(30, 600).getlength(ad)
            c.rounded_rectangle([140 + genislik, y + 10, 140 + genislik + 132, y + 40], radius=12, fill=hex_renk("3A2913"))
            c.text((140 + genislik + 66, y + 25), rozet, font=inter(20, 600), fill=vurgu, anchor="mm")
        c.text((GEN - 44, y + 38), gorulme, font=inter(24, 400), fill=vurgu if cevrimici else ikincil, anchor="rm")
        if i < len(UYELER) - 1:
            c.line([(128, y + satir_y - 1), (GEN, y + satir_y - 1)], fill=ayrac, width=1)
        if ad == "Daire 9":
            ImageDraw.Draw(bolge_maskesi).rectangle([28, y, GEN - 28, y + satir_y - 2], fill=255)
    kutu = bolge_maskesi.getbbox()
    bolge = (kutu[0] / GEN, kutu[1] / YUK, (kutu[2] - kutu[0]) / GEN, (kutu[3] - kutu[1]) / YUK)
    return Sonuc(img, bolge)


VEKALET_GOVDE = (
    "Ben, aşağıda imzası bulunan Nermin SEZER; İstanbul ili, Kadıköy ilçesi, Kumru Sokak, Defne Apartmanı, Daire 9 "
    "adresindeki taşınmazımla ilgili olarak tapu müdürlükleri, belediyeler ve bütün resmî kurumlar nezdinde; kentsel "
    "dönüşüm kapsamındaki her türlü sözleşmeyi imzalamaya, kira, satış ve devir işlemlerini yürütmeye, ahzu kabza ve "
    "başkasını tevkile yetkili olmak üzere yeğenim Kaan ERTÜRK'ü vekil tayin ettim."
)


def vekalet() -> Sonuc:
    bw, bh = 880, 1210
    belge = kagit((bw, bh), (236, 229, 212), 11, 0.35)
    c = ImageDraw.Draw(belge)
    murekkep = (38, 36, 40)
    c.text((bw // 2, 92), "KUMRU NOTERLİĞİ", font=serif(46, True), fill=murekkep, anchor="mm")
    c.text((bw // 2, 140), "Kadıköy / İstanbul", font=serif(24), fill=(80, 76, 80), anchor="mm")
    c.line([(70, 178), (bw - 70, 178)], fill=murekkep, width=2)
    c.text((70, 206), "Yevmiye No : 00184", font=mono(24), fill=murekkep)
    tarih_kutu = c.textbbox((70, 246), "Tarih      : 02.01.2026", font=mono(24, True))
    c.text((70, 246), "Tarih      : 02.01.2026", font=mono(24, True), fill=murekkep)
    c.text((bw // 2, 340), "VEKÂLETNAME", font=serif(40, True), fill=murekkep, anchor="mm")
    c.text((bw // 2, 382), "( SURETİ )", font=mono(22), fill=(80, 76, 80), anchor="mm")
    y = paragraf_yaz(c, (70, 430), VEKALET_GOVDE, mono(22), bw - 140, murekkep, 1.5)
    y = paragraf_yaz(c, (70, y + 20), "Vekil eden, ekli sağlık raporu ile birlikte huzurumda okuyup içeriğini onayladı.",
                     mono(22), bw - 140, murekkep, 1.5)
    # imza ve mühür
    c.text((110, y + 70), "VEKİL EDEN", font=mono(20, True), fill=murekkep)
    c.text((bw - 250, y + 70), "NOTER", font=mono(20, True), fill=murekkep)
    imza = Image.new("RGBA", (360, 140), (0, 0, 0, 0))
    ImageDraw.Draw(imza).text((10, 10), "N. Sezer", font=el_yazisi(84, 600), fill=(34, 48, 110, 230))
    belge.paste(imza.rotate(6, resample=Image.BICUBIC), (96, y + 100), imza.rotate(6, resample=Image.BICUBIC))
    c = ImageDraw.Draw(belge)
    mx, my, mr = bw - 200, y + 170, 84
    muhur = (110, 70, 140)
    c.ellipse([mx - mr, my - mr, mx + mr, my + mr], outline=muhur, width=4)
    c.ellipse([mx - mr + 14, my - mr + 14, mx + mr - 14, my + mr - 14], outline=muhur, width=2)
    c.text((mx, my - 12), "KUMRU", font=serif(22, True), fill=muhur, anchor="mm")
    c.text((mx, my + 16), "NOTERLİĞİ", font=serif(15, True), fill=muhur, anchor="mm")
    c.text((bw // 2, bh - 70), "İşbu suret aslının aynıdır.", font=mono(22), fill=murekkep, anchor="mm")
    maske = Image.new("L", (bw, bh), 0)
    ImageDraw.Draw(maske).rectangle([tarih_kutu[0] - 10, tarih_kutu[1] - 8, tarih_kutu[2] + 10, tarih_kutu[3] + 8], fill=255)
    zemin = Image.new("RGB", (GEN, YUK), (52, 36, 24))
    zemin = Image.composite(Image.new("RGB", (GEN, YUK), (34, 23, 15)), zemin, gurultu((GEN, YUK), 12, 6, 2))
    sonuc = fotografla(belge, maske, zemin, aci=-2.5, merkez=(0.5, 0.5), olcek=1.08)
    img = isik(sonuc.gorsel, (255, 196, 120), (0.22, 0.18), 0.85, 1.0)
    img = gren(vinyet(img, 0.55), 13, 14)
    return Sonuc(img, sonuc.bolge)


# ---------------------------------------------------------------- Kayıp Sinyal

def not_rustem() -> Sonuc:
    bw, bh = 820, 1060
    belge = kagit((bw, bh), (228, 212, 172), 21, 0.15)
    c = ImageDraw.Draw(belge)
    # katlama izleri
    for kat in (bh // 3, 2 * bh // 3):
        c.line([(0, kat), (bw, kat + 6)], fill=(196, 182, 148), width=3)
        c.line([(0, kat + 3), (bw, kat + 9)], fill=(238, 228, 200), width=1)
    c.line([(bw // 2, 0), (bw // 2 + 8, bh)], fill=(200, 186, 152), width=2)
    # antet (soluk mavi baskı)
    antet = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    a = ImageDraw.Draw(antet)
    mavi = (70, 96, 140, 120)
    a.text((60, 58), "YUKARI SİSLİK MUHTARLIĞI", font=serif(30, True), fill=mavi)
    antet_kutu = a.textbbox((60, 58), "YUKARI SİSLİK MUHTARLIĞI", font=serif(30, True))
    a.line([(60, antet_kutu[3] + 12), (antet_kutu[2], antet_kutu[3] + 12)], fill=mavi, width=2)
    a.text((60, antet_kutu[3] + 22), "Sisli Yayla", font=serif(20), fill=(70, 96, 140, 90))
    antet = antet.filter(ImageFilter.GaussianBlur(0.7))
    belge = Image.alpha_composite(belge.convert("RGBA"), antet).convert("RGB")
    c = ImageDraw.Draw(belge)
    # kurşun kalem el yazısı: grenli, yer yer soluk
    yazi = Image.new("L", (bw, bh), 0)
    yc = ImageDraw.Draw(yazi)
    yc.text((110, 330), "Işıkları kapat.", font=el_yazisi(132, 500), fill=255)
    yc.text((bw - 330, 560), "Rüstem", font=el_yazisi(110, 500), fill=255)
    yazi = yazi.rotate(-2, resample=Image.BICUBIC)
    doku = gurultu((bw, bh), 22, 1, 0.4).point(lambda v: 150 + v * 105 // 255)
    yazi = ImageChops.multiply(yazi, doku)
    belge = Image.composite(Image.new("RGB", (bw, bh), (62, 62, 70)), belge, yazi)
    c = ImageDraw.Draw(belge)
    # çamur lekesi
    leke = gurultu((bw, bh), 23, 30, 20).point(lambda v: 255 if v > 175 else 0).filter(ImageFilter.GaussianBlur(18))
    alt = Image.new("L", (bw, bh), 0)
    ImageDraw.Draw(alt).ellipse([-120, bh - 300, bw * 0.7, bh + 160], fill=255)
    leke = ImageChops.multiply(leke, alt.filter(ImageFilter.GaussianBlur(60))).point(lambda v: int(v * 0.6))
    belge = Image.composite(Image.new("RGB", (bw, bh), (120, 98, 70)), belge, leke)
    maske = Image.new("L", (bw, bh), 0)
    ImageDraw.Draw(maske).rectangle([antet_kutu[0] - 14, antet_kutu[1] - 14, antet_kutu[2] + 14, antet_kutu[3] + 50], fill=255)
    zemin = Image.new("RGB", (GEN, YUK), (52, 46, 38))
    zemin = Image.composite(Image.new("RGB", (GEN, YUK), (30, 26, 22)), zemin, gurultu((GEN, YUK), 24, 5, 1.5))
    sonuc = fotografla(belge, maske, zemin, aci=3.5, merkez=(0.5, 0.47), olcek=1.12)
    img = isik(sonuc.gorsel, (238, 242, 250), (0.5, 0.1), 1.1, 1.0)
    img = gren(vinyet(img, 0.4), 25, 14)
    return Sonuc(img, sonuc.bolge)


# ---------------------------------------------------------------- Ayla 1998

KAYIP_P1 = ("Kaybolduğunda 19 yaşında olan Emre Demirtaş, o yaz Karşıyaka'da liman yakınındaki bir depoda çalışıyordu. "
            "Gece saatlerinde evden çıktığı ve son kez limanda görüldüğü belirlendi.")
KAYIP_P2 = "Yürütülen aramalarda tekne kazası ihtimali üzerinde duruldu, ancak gencin izine rastlanamadı."
KAYIP_P3 = "Annesi Gülsüm Demirtaş, oğlunu aramayı hiç bırakmadıklarını söyledi."
LISTE_CUMLESI = "Ailesi bir listeden bahsetti."
TELEFON_CUMLESI = "Kız kardeşi, ağabeyinin cep telefonunu evde bulduğunu söyledi."


def _kupur(tarih: str, ust_baslik: str | None, baslik: str, spot: str | None, paragraflar: list[str],
           tohum: int, eskilik: float, yukseklik: int | None = None) -> Image.Image:
    """Gazete küpürü; yükseklik verilmezse metnin bittiği yerden kesilir (önce ölçülür, sonra çizilir)."""
    if yukseklik is None:
        olcu = _kupur(tarih, ust_baslik, baslik, spot, paragraflar, tohum, eskilik, 2400)
        yukseklik = min(1240, olcu.info["metin_sonu"] + 60)
    bw = 880
    belge = kagit((bw, yukseklik), (232, 222, 196), tohum, eskilik)
    c = ImageDraw.Draw(belge)
    murekkep = (34, 30, 28)
    x, gen = 64, bw - 128
    c.text((x, 54), tarih.upper(), font=serif(22, True), fill=(70, 62, 56))
    c.line([(x, 92), (bw - x, 92)], fill=murekkep, width=2)
    c.line([(x, 97), (bw - x, 97)], fill=murekkep, width=1)
    y = 126
    if ust_baslik:
        c.text((x, y), ust_baslik, font=serif(24, True), fill=(120, 40, 34))
        y += 40
    y = paragraf_yaz(c, (x, y), baslik, serif(58, True), gen, murekkep, 1.12) + 14
    if spot:
        y = paragraf_yaz(c, (x, y), spot, serif(30, True), gen, murekkep, 1.3) + 16
        c.line([(x, y), (x + 160, y)], fill=murekkep, width=2)
        y += 24
    for p in paragraflar:
        y = paragraf_yaz(c, (x, y), p, serif(28), gen, murekkep, 1.45) + 18
    belge.info["metin_sonu"] = y
    return belge


def _ayla_cerceve(belge: Image.Image, tohum: int, aci: float) -> Image.Image:
    zemin = Image.new("RGB", (GEN, YUK), (28, 22, 17))
    zemin = Image.composite(Image.new("RGB", (GEN, YUK), (18, 14, 11)), zemin, gurultu((GEN, YUK), tohum, 8, 3))
    kenar = yirtik_kenar(belge.size, tohum + 7, 10)
    sonuc = fotografla(belge, None, zemin, aci=aci, merkez=(0.5, 0.5), olcek=1.08, kenar_maskesi=kenar)
    img = isik(sonuc.gorsel, (255, 226, 180), (0.45, 0.3), 1.0, 0.85)
    img = _sepya(img, 0.35)
    img = _vhs(img, tohum)
    return gren(vinyet(img, 0.45), tohum + 3, 12)


def _sepya(img: Image.Image, guc: float) -> Image.Image:
    gri = img.convert("L")
    sep = Image.merge("RGB", (gri.point(lambda v: min(255, int(v * 1.07))), gri.point(lambda v: int(v * 0.94)),
                              gri.point(lambda v: int(v * 0.76))))
    return Image.blend(img, sep, guc)


def _vhs(img: Image.Image, tohum: int) -> Image.Image:
    """Ayla paleti: çok hafif tarama çizgileri ve renk kayması."""
    r, g, b = img.split()
    r = ImageChops.offset(r, 1, 0)
    img = Image.merge("RGB", (r, g, b))
    cizgi = Image.new("L", img.size, 0)
    c = ImageDraw.Draw(cizgi)
    for y in range(0, img.size[1], 4):
        c.line([(0, y), (img.size[0], y)], fill=28)
    return Image.composite(Image.new("RGB", img.size, (0, 0, 0)), img, cizgi)


def kayip_haberi(durum: str) -> Sonuc:
    p2 = KAYIP_P2 + (" " + LISTE_CUMLESI if durum in ("liste_cumlesi", "telefon_cumlesi") else "")
    p3 = KAYIP_P3 + (" " + TELEFON_CUMLESI if durum == "telefon_cumlesi" else "")
    belge = _kupur("21 Ağustos 2024, Çarşamba", None, "Kayıp genç 26 yıldır aranıyor",
                   "21 Ağustos 1998 gecesi İzmir'de limanda son kez görülen Emre Demirtaş'tan 26 yıldır haber alınamıyor.",
                   [KAYIP_P1, p2, p3], 31, 0.45)
    return Sonuc(_ayla_cerceve(belge, 31, -1.8))


def sinema_ilani() -> Sonuc:
    bw, bh = 880, 1150
    belge = kagit((bw, bh), (228, 214, 180), 41, 0.95)
    c = ImageDraw.Draw(belge)
    murekkep = (36, 30, 26)
    x, gen = 64, bw - 128
    c.text((x, 54), "12 AĞUSTOS 1998, ÇARŞAMBA", font=serif(22, True), fill=(70, 62, 56))
    c.line([(x, 92), (bw - x, 92)], fill=murekkep, width=2)
    c.rectangle([x, 120, bw - x, 176], fill=murekkep)
    c.text((bw // 2, 148), "KISA HABERLER", font=serif(32, True), fill=(232, 222, 196), anchor="mm")
    y = 212
    haberler = [
        ("Sinemada seans iptali",
         "Karşıyaka'daki Yıldız Sineması dün akşamki son seansını yangın tatbikatı nedeniyle iptal etti. "
         "Seyircilere bilet ücretleri iade edildi."),
        ("Akşam vapurlarına ek sefer",
         "Karşıyaka iskelesinden kalkan akşam vapurlarına yaz boyunca ek sefer konuldu."),
        ("Sokakta boru yenileme",
         "Mahalledeki bir sokakta su borularının yenilenmesi nedeniyle trafik iki gün tek şeritten akacak."),
    ]
    for i, (baslik, metin) in enumerate(haberler):
        y = paragraf_yaz(c, (x, y), baslik, serif(36, True), gen, murekkep, 1.2) + 6
        y = paragraf_yaz(c, (x, y), metin, serif(28), gen, murekkep, 1.45) + 26
        if i < len(haberler) - 1:
            c.line([(x + 200, y - 8), (bw - x - 200, y - 8)], fill=(120, 110, 96), width=1)
            y += 22
    belge = belge.crop((0, 0, bw, min(bh, y + 30)))
    return Sonuc(_ayla_cerceve(belge, 41, 1.6))


def hakan_haberi(durum: str) -> Sonuc:
    if durum == "ilk":
        belge = _kupur("21 Ağustos 2018, Salı", "DOSYA", "Emre Demirtaş dosyası 20. yılında", None, [
            "Yirmi yıl önce Karşıyaka'da kaybolan 19 yaşındaki Emre Demirtaş'ın dosyasında yeni bir gelişme yok.",
            "Emre'nin en yakın arkadaşı Hakan Y., olaydan iki gün sonra şehirden ayrıldı; ifade vermedi.",
            "Dosya, yeni bir bilgi gelmediği için kapalı tutuluyor.",
        ], 51, 0.6)
        return Sonuc(_ayla_cerceve(belge, 51, -1.2))
    if durum == "mudur":
        belge = _kupur("14 Mayıs 2026, Perşembe", None, "Liman deposunun eski kayıtları arşivde", None, [
            "Liman güvenlik müdürü Hakan Yücel, liman çevresindeki eski depolara ait kayıtların arşive kazandırıldığını "
            "açıkladı.",
            "Yücel, kayıtların araştırmacıların incelemesine açılacağını söyledi.",
        ], 61, 0.1)
        return Sonuc(_ayla_cerceve(belge, 61, 1.0))
    return _arsiv_karti("Bu kayda artık ulaşılamıyor.", None, 71)


def kayip_haberi_soyadi() -> Sonuc:
    return _arsiv_karti("Bu habere ulaşılamıyor.", "Demirtaş ailesi, Eylül 1998: kayıtlar Ersoy soyadıyla yenilendi.", 81)


def _arsiv_karti(ana: str, alt: str | None, tohum: int) -> Sonuc:
    vurgu = hex_renk("C8A27A")
    img = Image.new("RGB", (GEN, YUK), (20, 16, 13))
    img = Image.composite(Image.new("RGB", (GEN, YUK), (14, 11, 9)), img, gurultu((GEN, YUK), tohum, 8, 3))
    c = ImageDraw.Draw(img)
    x0, y0, x1, y1 = 110, 430, GEN - 110, 1010
    c.rounded_rectangle([x0, y0, x1, y1], radius=28, fill=(38, 31, 24), outline=(90, 74, 56), width=3)
    # boş arşiv simgesi: kesik çizgili çerçeve
    for i in range(0, 220, 24):
        c.line([(GEN // 2 - 110 + i, 560), (GEN // 2 - 98 + i, 560)], fill=(110, 92, 70), width=3)
        c.line([(GEN // 2 - 110 + i, 700), (GEN // 2 - 98 + i, 700)], fill=(110, 92, 70), width=3)
    for j in range(0, 140, 24):
        c.line([(GEN // 2 - 110, 560 + j), (GEN // 2 - 110, 572 + j)], fill=(110, 92, 70), width=3)
        c.line([(GEN // 2 + 110, 560 + j), (GEN // 2 + 110, 572 + j)], fill=(110, 92, 70), width=3)
    c.text((GEN // 2, 790), ana, font=inter(40, 600), fill=vurgu, anchor="mm")
    if alt:
        satirlar = satirlara_bol(alt, inter(28, 400), x1 - x0 - 120)
        for i, s in enumerate(satirlar):
            c.text((GEN // 2, 880 + i * 40), s, font=inter(28, 400), fill=(150, 128, 104), anchor="mm")
    img = _vhs(img, tohum)
    return Sonuc(gren(vinyet(img, 0.4), tohum + 3, 8))


# ---------------------------------------------------------------- liste

ISLER: dict[str, Callable[[], Sonuc]] = {
    "gece0312/grup_uyeler": grup_uyeler,
    "gece0312/vekalet": vekalet,
    "kayipsinyal/not_rustem": not_rustem,
    "ayla1998/kayip_haberi/ilk": lambda: kayip_haberi("ilk"),
    "ayla1998/sinema_ilani/ilk": sinema_ilani,
    "ayla1998/kayip_haberi/liste_cumlesi": lambda: kayip_haberi("liste_cumlesi"),
    "ayla1998/hakan_haberi/ilk": lambda: hakan_haberi("ilk"),
    "ayla1998/hakan_haberi/mudur": lambda: hakan_haberi("mudur"),
    "ayla1998/hakan_haberi/kayit_yok": lambda: hakan_haberi("kayit_yok"),
    "ayla1998/kayip_haberi/telefon_cumlesi": lambda: kayip_haberi("telefon_cumlesi"),
    "ayla1998/kayip_haberi/soyadi": kayip_haberi_soyadi,
}
BOLGE_ADLARI = {"gece0312/grup_uyeler": "daire9", "gece0312/vekalet": "tarih", "kayipsinyal/not_rustem": "antet"}


def cikti_yolu(anahtar: str, kok: Path) -> Path:
    hikaye, *parcalar = anahtar.split("/")
    return kok / hikaye / ("__".join(parcalar) + ".png")


def calistir(anahtar: str, kok: Path) -> None:
    sonuc = ISLER[anahtar]()
    assert sonuc.gorsel.size == (GEN, YUK), sonuc.gorsel.size
    yol = cikti_yolu(anahtar, kok)
    yol.parent.mkdir(parents=True, exist_ok=True)
    sonuc.gorsel.save(yol, optimize=True)
    satir = f"TAMAM {yol.relative_to(KOK).as_posix()}"
    if sonuc.bolge:
        x, y, w, h = sonuc.bolge
        satir += f"  bolge {anahtar.split('/')[-1]}/{BOLGE_ADLARI[anahtar]}: alan={x:.3f},{y:.3f},{w:.3f},{h:.3f}"
    print(satir)


def main() -> None:
    p = argparse.ArgumentParser(description="Yazı içeren görselleri kodla çizer (docs/tasarim/i2-kodla-cizim.md).")
    g = p.add_mutually_exclusive_group(required=True)
    g.add_argument("--hepsi", action="store_true")
    g.add_argument("--is", dest="anahtar", help="ör. gece0312/vekalet ya da ayla1998/kayip_haberi/ilk")
    g.add_argument("--liste", action="store_true")
    p.add_argument("--cikti", type=Path, default=CIKTI_VARSAYILAN)
    a = p.parse_args()
    if a.liste:
        for anahtar in ISLER:
            print(anahtar)
        return
    if a.anahtar and a.anahtar not in ISLER:
        sys.exit(f"bilinmeyen iş: {a.anahtar}")
    for anahtar in ([a.anahtar] if a.anahtar else ISLER):
        calistir(anahtar, a.cikti)


if __name__ == "__main__":
    main()
