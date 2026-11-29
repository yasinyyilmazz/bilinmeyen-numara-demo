"""Kullanım: python tools/assetgen/scripts/test_tonlari.py composeApp/src/commonMain/composeResources/files/ses/testhikaye

Test hikâyesi için kendi ürettiğimiz kısa test tonları (F2). Tek kaynaklı, rastgele tohumu sabit: aynı dosyalar üretilir."""
import math
import pathlib
import random
import struct
import sys

RATE = 16000
OUT = pathlib.Path(sys.argv[1])
OUT.mkdir(parents=True, exist_ok=True)


def write(name, samples):
    data = b"".join(struct.pack("<h", max(-32767, min(32767, int(s * 32767)))) for s in samples)
    header = b"RIFF" + struct.pack("<I", 36 + len(data)) + b"WAVEfmt " + struct.pack("<IHHIIHH", 16, 1, 1, RATE, RATE * 2, 2, 16)
    (OUT / name).write_bytes(header + b"data" + struct.pack("<I", len(data)) + data)


def fade(samples, ms):
    n = int(RATE * ms / 1000)
    for i in range(min(n, len(samples))):
        k = i / n
        samples[i] *= k
        samples[-1 - i] *= k
    return samples


# gerilim: 4 sn kesintisiz döngü (55 Hz ve 82,5 Hz, 4 sn'de tam devir; 0,25 Hz nefes)
n = RATE * 4
write("gerilim.wav", [
    0.22 * (0.6 + 0.4 * math.sin(2 * math.pi * 0.25 * t / RATE)) *
    (math.sin(2 * math.pi * 55 * t / RATE) + 0.5 * math.sin(2 * math.pi * 82.5 * t / RATE))
    for t in range(n)
])

# yagmur: 3 sn süzülmüş gürültü, uçlarında kısa geçiş
rnd = random.Random(312)
y, out = 0.0, []
for _ in range(RATE * 3):
    y += 0.25 * (rnd.uniform(-1, 1) - y)
    out.append(0.35 * y)
write("yagmur.wav", fade(out, 30))

# kerem_01: 2 sn konuşma benzeri heceler (yer tutucu sesli mesaj)
out = []
for i in range(RATE * 2):
    t = i / RATE
    syllable = int(t / 0.25)
    pitch = 150 + 40 * ((syllable * 7) % 5) / 4
    env = math.sin(math.pi * ((t % 0.25) / 0.25)) ** 2
    out.append(0.3 * env * (math.sin(2 * math.pi * pitch * t) + 0.3 * math.sin(4 * math.pi * pitch * t)))
write("kerem_01.wav", fade(out, 10))

# kapi_gicirti: 0,7 sn yükselen gıcırtı
out = []
phase = 0.0
for i in range(int(RATE * 0.7)):
    t = i / RATE
    f = 600 + 800 * (t / 0.7) + 40 * math.sin(2 * math.pi * 23 * t)
    phase += 2 * math.pi * f / RATE
    out.append(0.25 * math.sin(phase) * (1 if math.sin(2 * math.pi * 31 * t) > -0.6 else 0.3))
write("kapi_gicirti.wav", fade(out, 15))
print(sorted(p.name + " " + str(p.stat().st_size) for p in OUT.iterdir()))
