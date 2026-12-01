"""Bir bölümün ekran görüntülerini (tools/k4/oyna.py) tek bir paftaya dizer: py tools/k4/pafta.py build/k4/<hikaye>/bNN"""
import pathlib, sys
from PIL import Image, ImageDraw, ImageFont
d = pathlib.Path(sys.argv[1])
ims = sorted(p for p in d.glob("*.png") if p.name != "pafta.png")
W, H, COLS = 270, 600, 6
rows = (len(ims) + COLS - 1) // COLS
sheet = Image.new("RGB", (COLS * W, rows * (H + 28)), (20, 20, 24))
try:
    f = ImageFont.truetype("arial.ttf", 15)
except OSError:
    f = ImageFont.load_default()
dr = ImageDraw.Draw(sheet)
for i, p in enumerate(ims):
    im = Image.open(p).convert("RGB"); im.thumbnail((W, H))
    x, y = (i % COLS) * W, (i // COLS) * (H + 28)
    sheet.paste(im, (x, y + 28))
    dr.text((x + 4, y + 6), p.stem[:34], fill=(240, 200, 120), font=f)
sheet.save(d / "pafta.png")
print(d / "pafta.png", len(ims))
