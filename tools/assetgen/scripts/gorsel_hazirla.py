"""Üretilmiş bir görseli oyuna hazırlar (I2, docs/tasarim/i2-gorseller.md).

Görsel aracından (ChatGPT, FLUX…) gelen dosyayı türünün ölçüsüne kırpar ve ölçekler, WebP'ye çevirir ve 300 KB sınırını
denetler; orijinali ve sonucu varlık klasörüne (Git LFS) koyar, istenirse uygulamaya gömer ve lisans kaydını yazar.

    python tools/assetgen/scripts/gorsel_hazirla.py --hikaye gece0312 --tur sahne --kimlik merdiven_gece \
        --kaynak images/merdiven.png --yatay 0.6 --gom

Türler ve ölçüler (rapor: dikey 1080×2340, WebP, görsel başına < 300 KB):
    sahne  @sahne görseli            1080×2340  → assets-src/<hikaye>/gorsel/<kimlik>.webp
    oda    @telefon_ani odası         1080×2340  → assets-src/<hikaye>/oda/<kimlik>.webp
    foto   mesajdaki ya da delil foto 1080×1440 (3:4) → assets-src/<hikaye>/gorsel/<kimlik>.webp
    kapak  hikâye kartının kapağı     1600×1000 (16:10) → assets-src/<hikaye>/gorsel/kapak.webp
    galeri Arşiv öğesinin bir durumu  1080×1440 (3:4) → assets-src/<hikaye>/galeri/<öğe>/<durum>.webp
           (kimlik `öğe/durum`; uygulama `files/galeri/<hikaye>/<öğe>/<durum>.webp`'yi okur, storyc Packager aynı yeri arar)

--yatay / --dikey: kırpılan pencerenin konumu (0 sol/üst, 0,5 orta, 1 sağ/alt); önemli ayrıntı kenarda kalmasın diye.
--gom: sonucu uygulamaya da kopyalar (composeResources/files/<gorsel|oda|galeri>/<hikaye>/<kimlik>.webp).
Gereken: Pillow (pip install pillow; HPND lisansı, araç uygulamaya girmez).
"""

import argparse
import csv
import datetime
import io
import os
import shutil
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
BUNDLED = os.path.join(ROOT, "composeApp", "src", "commonMain", "composeResources", "files")
LICENSES = os.path.join(ROOT, "lisanslar.csv")
MAX_BYTES = 300 * 1024

# tür → (varlık klasörü, genişlik, yükseklik)
KINDS = {
    "sahne": ("gorsel", 1080, 2340),
    "oda": ("oda", 1080, 2340),
    "foto": ("gorsel", 1080, 1440),
    "kapak": ("gorsel", 1600, 1000),
    "galeri": ("galeri", 1080, 1440),
}

TOOLS = {
    "chatgpt": (
        "ChatGPT görsel üretimi (OpenAI); istem: docs/stil-kilavuzu.md",
        "OpenAI kullanım koşulları: çıktının hakları kullanıcıya devredilir; ticari kullanım serbest",
    ),
    "kod": (
        "Kodla çizildi: tools/assetgen/scripts/belge_ciz.py (projenin kendi kodu); yazı tipleri tools/assetgen/fonts ve uygulamanınkiler",
        "Projenin kendi çizimi; kullanılan yazı tipleri SIL OFL 1.1 (satırları lisanslar.csv'de)",
    ),
    "flux": (
        "FLUX.2 [pro] (Black Forest Labs API); istem: docs/stil-kilavuzu.md",
        "BFL API: üretilen görseller tam ticari kullanım hakkıyla",
    ),
}


def crop_to(image: Image.Image, width: int, height: int, horizontal: float, vertical: float) -> Image.Image:
    """Hedef orana kırpar (pencereyi [horizontal]/[vertical] konumuna kaydırarak), sonra hedef ölçüye ölçekler."""
    target = width / height
    w, h = image.size
    if w / h > target:
        crop_w, crop_h = round(h * target), h
    else:
        crop_w, crop_h = w, round(w / target)
    left = round((w - crop_w) * horizontal)
    top = round((h - crop_h) * vertical)
    return image.crop((left, top, left + crop_w, top + crop_h)).resize((width, height), Image.LANCZOS)


def encode_webp(image: Image.Image) -> bytes:
    """300 KB'a sığan en yüksek kalitede WebP; sığmazsa hata."""
    for quality in range(86, 39, -4):
        out = io.BytesIO()
        image.save(out, "WEBP", quality=quality, method=6)
        if out.tell() <= MAX_BYTES:
            return out.getvalue()
    sys.exit(f"görsel 300 KB'a sığmadı (en düşük kalitede {out.tell() // 1024} KB)")


def record_license(path: str, tool: str, note: str) -> None:
    source, license_text = TOOLS[tool]
    rows = []
    if os.path.exists(LICENSES):
        with open(LICENSES, encoding="utf-8", newline="") as f:
            rows = list(csv.reader(f))
    header, body = rows[0], [r for r in rows[1:] if r and r[0] != path]
    body.append([path, source, license_text, datetime.date.today().isoformat(), note])
    with open(LICENSES, "w", encoding="utf-8", newline="") as f:
        writer = csv.writer(f, lineterminator="\n")
        writer.writerow(header)
        writer.writerows(body)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--hikaye", required=True)
    parser.add_argument("--tur", required=True, choices=sorted(KINDS))
    parser.add_argument("--kimlik", required=True)
    parser.add_argument("--kaynak", required=True, help="üretilen görsel dosyası")
    parser.add_argument("--yatay", type=float, default=0.5)
    parser.add_argument("--dikey", type=float, default=0.5)
    parser.add_argument("--arac", choices=sorted(TOOLS), default="chatgpt")
    parser.add_argument("--gom", action="store_true", help="uygulamaya da göm")
    parser.add_argument("--onizleme", help="sonucun PNG önizlemesini bu klasöre yaz (kontrol için)")
    args = parser.parse_args()
    if not (0 <= args.yatay <= 1 and 0 <= args.dikey <= 1):
        sys.exit("--yatay ve --dikey 0 ile 1 arasında olmalı")

    folder, width, height = KINDS[args.tur]
    source = Image.open(args.kaynak).convert("RGB")
    result = crop_to(source, width, height, args.yatay, args.dikey)
    webp = encode_webp(result)

    raw_ext = os.path.splitext(args.kaynak)[1].lower() or ".png"
    raw = os.path.join(ROOT, "assets-src", "_ham", args.hikaye, f"{args.kimlik}{raw_ext}")
    os.makedirs(os.path.dirname(raw), exist_ok=True)
    if not (os.path.exists(raw) and os.path.samefile(args.kaynak, raw)):  # ham dosya zaten yerindeyse kopyalama
        shutil.copyfile(args.kaynak, raw)

    rel_asset = f"assets-src/{args.hikaye}/{folder}/{args.kimlik}.webp"
    targets = [rel_asset]
    if args.gom:
        targets.append(f"composeApp/src/commonMain/composeResources/files/{folder}/{args.hikaye}/{args.kimlik}.webp")
    for rel in targets:
        path = os.path.join(ROOT, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(webp)
        note = f"{args.tur}; kaynak {source.size[0]}×{source.size[1]} → {width}×{height}, kırpma yatay {args.yatay} dikey {args.dikey}; ham: assets-src/_ham/{args.hikaye}/{args.kimlik}{raw_ext}"
        record_license(rel, args.arac, note)
    if args.onizleme:
        os.makedirs(args.onizleme, exist_ok=True)
        preview_name = args.kimlik.replace("/", "__")  # galeri kimliği `öğe/durum`
        result.save(os.path.join(args.onizleme, f"{args.hikaye}_{preview_name}.png"))
    print(f"{args.hikaye}/{folder}/{args.kimlik}.webp {width}×{height} {len(webp) // 1024} KB" + (" (gömüldü)" if args.gom else ""))


if __name__ == "__main__":
    main()
