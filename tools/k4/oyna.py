"""K4 emülatör oynayıcısı: bölümleri geliştirme sürümünün hızlı test moduyla baştan sona oynar, önemli anlarda ekran görüntüsü alır.

Kullanım (deponun kökünden; emülatör açık, geliştirme APK'sı kurulu, ilk açılıştaki ışık uyarısı bir kez geçilmiş):
    py tools/k4/oyna.py <hikaye> <bolum|ilk-son> [--secim sira|ilk|son] [--delil bul|kacir]
    py tools/k4/pafta.py build/k4/<hikaye>/bNN      # bir bölümün ekran görüntüleri tek paftada
Her bölüm adb ile açılır (`--ez hizli_test true --es bolume_git hikaye:1:N`; docs/tasarim/k4-hizli-test-modu.md). Önemli anlar
kayıttan (run-as ile oyuncu_kaydi.json) ve ekran dökümünden (uiautomator) anlaşılır: sahne ve telefon anı değişimi, fotoğraf ve
sesli mesaj, galeri (Arşiv) değişimi, seçim, delil, bölüm ve sezon sonu. Ekran dökümü yalnız akış oyuncuyu beklerken alınır.
Seçim kuralı "sira": bölüm ve seçim sırasına göre dönen seçenek; her bölüm tek yolla oynanır (bütün dallar `storyc oynat` ile
denetlenir). "Bölüme git" önceki bölümlerin bayraklarını, güvenini, şarjını ve Arşiv'ini taşımaz.
Çıktı: build/k4/<hikaye>/bNN/*.png ve gunluk.json; build/k4/<hikaye>/ozet.json. Gereken: Pillow, adb (ANDROID_HOME ya da
varsayılan SDK yeri). Rapor: docs/k4-emulator-raporu.md.
"""
import json
import os
import pathlib
import re
import subprocess
import sys
import time

from PIL import Image

SDK = os.environ.get("ANDROID_HOME") or os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk")
ADB = os.path.join(SDK, "platform-tools", "adb.exe" if os.name == "nt" else "adb")
PKG = "com.bilinmeyennumara.app"
KOK = pathlib.Path(__file__).resolve().parents[2]
FILES = KOK / "composeApp/src/commonMain/composeResources/files/hikayeler"


def adb(*args, binary=False, timeout=30):
    r = subprocess.run([ADB, *args], capture_output=True, timeout=timeout)
    return r.stdout if binary else r.stdout.decode("utf-8", "replace")


NODE = re.compile(
    r'<node [^>]*?text="([^"]*)"[^>]*?content-desc="([^"]*)"[^>]*?clickable="(\w+)"[^>]*?enabled="(\w+)"[^>]*?'
    r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"'
)


def unescape(s):
    return s.replace("&quot;", '"').replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")


def dump():
    for _ in range(4):
        adb("shell", "rm", "-f", "/sdcard/ui.xml")
        out = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        if "dumped" in out:
            xml = adb("shell", "cat", "/sdcard/ui.xml")
            nodes = []
            for m in NODE.finditer(xml):
                t, d, c, e, x1, y1, x2, y2 = m.groups()
                x1, y1, x2, y2 = map(int, (x1, y1, x2, y2))
                nodes.append(dict(t=unescape(t), d=unescape(d), c=c == "true", e=e == "true", b=(x1, y1, x2, y2),
                                  x=(x1 + x2) // 2, y=(y1 + y2) // 2))
            return nodes
        time.sleep(0.4)
    return []


def save():
    try:
        return json.loads(adb("shell", "run-as", PKG, "cat", "files/oyuncu_kaydi.json"))
    except (json.JSONDecodeError, subprocess.TimeoutExpired):
        return None


def tap(x, y):
    adb("shell", "input", "tap", str(x), str(y))


class Oyun:
    def __init__(self, story, ep, secim, delil):
        self.story, self.ep, self.secim_kural, self.delil = story, ep, secim, delil
        self.dir = KOK / "build/k4" / story / f"b{ep:02d}"
        self.dir.mkdir(parents=True, exist_ok=True)
        for f in self.dir.glob("*.png"):
            f.unlink()
        self.episode = json.loads((FILES / story / "s1" / f"b{ep:02d}.json").read_text(encoding="utf-8"))
        self.n = 0
        self.log = []
        self.secim_say = 0

    def not_(self, tur, **kw):
        kw = dict(t=round(time.time() - self.t0, 1), tur=tur, **kw)
        self.log.append(kw)
        print(json.dumps(kw, ensure_ascii=False))

    def shot(self, ad):
        self.n += 1
        yol = self.dir / f"{self.n:02d}_{ad}.png"
        png = adb("exec-out", "screencap", "-p", binary=True)
        yol.write_bytes(png)
        im = Image.open(yol)
        im.thumbnail((540, 1200))
        im.save(yol)
        return yol.name

    def secim(self, opts_visible):
        """Seçim kuralı: 'ilk', 'son' ya da 'sira' (bölüm ve seçim sayısına göre dönen)."""
        k = len(opts_visible)
        if self.secim_kural == "ilk":
            return 0
        if self.secim_kural == "son":
            return k - 1
        return (self.ep + self.secim_say) % k

    def oyna(self, sure=900):
        self.t0 = time.time()
        self.eski = (save() or {}).get("stories", {}).get(self.story, {})
        adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
        adb("shell", "am", "start", "-S", "-n", f"{PKG}/com.bilinmeyennumara.android.MainActivity",
            "--ez", "hizli_test", "true", "--es", "bolume_git", f"{self.story}:1:{self.ep}")
        self.atlamayi_bekle()
        son_sahne, son_galeri, gor_hist, son_soru = None, None, 0, None
        bitti = False
        while time.time() - self.t0 < sure and not bitti:
            s = (save() or {}).get("stories", {}).get(self.story, {})
            sahne = s.get("stage")
            hist = [h for h in s.get("history", []) if h.get("episode") == {"season": 1, "episode": self.ep}]
            if len(hist) < gor_hist:
                gor_hist = 0
            for h in hist[gor_hist:]:
                ek = h.get("attachment")
                if ek:
                    self.not_("ek", ek=ek, metin=h.get("text"), kim=h.get("speaker"))
                    if "photo" in json.dumps(ek).lower():
                        time.sleep(0.3)
                        self.not_("goruntu", dosya=self.shot(f"foto_{list(ek.values())[-1]}"))
            gor_hist = len(hist)
            if sahne and sahne != son_sahne:
                self.not_("sahne", sahne=sahne)
                def gorsel(st):
                    st = st or {}
                    return st.get("sceneId"), st.get("phoneRoomId"), st.get("lightOff")

                if gorsel(sahne) != gorsel(son_sahne):
                    time.sleep(0.6)  # geçiş animasyonu
                    ad = f"telefon_{sahne['phoneRoomId']}" if sahne.get("phoneRoomId") else f"sahne_{sahne.get('sceneId') or 'yok'}"
                    self.not_("goruntu", dosya=self.shot(ad + ("_isik_kapali" if sahne.get("lightOff") else "")))
                son_sahne = sahne
            galeri = s.get("gallery")
            if galeri != son_galeri:
                if galeri:
                    self.not_("galeri", galeri=galeri)
                son_galeri = galeri
            # Ekran dökümü pahalı (emülatörü de yavaşlatır): yalnız akış oyuncuyu beklerken alınır.
            pos = s.get("position") or {}
            dugum = self.episode["nodes"][pos["nodeIndex"]] if pos.get("episode") == self.ep and pos.get("nodeIndex") is not None else {}
            bitmis = {"season": 1, "episode": self.ep} in s.get("completedEpisodes", [])
            if not (dugum.get("type") in ("choice", "evidence", "wait") or bitmis or not hist):
                time.sleep(0.5)
                continue
            nodes = dump()
            metin = [n["t"] for n in nodes]
            tumu = " | ".join(metin + [n["d"] for n in nodes])
            if "Işık hassasiyeti uyarısı" in tumu:
                tap(*self.bul(nodes, "Devam et"))
            elif hist and "Şimdi değil" not in metin and (
                any(t in ("BÖLÜM BİTTİ", "Sonraki bölüm", "Yeni bölüm yakında.") or t.upper().startswith("SEZON SONU") for t in metin)
                or (bitmis and "Mesajlara git" in metin)
            ):
                time.sleep(0.8)
                self.not_("son", metinler=[t for t in metin if t][-8:], dosya=self.shot("bolum_sonu"))
                bitti = True
            elif "Şimdi değil" in metin:
                self.not_("bildirim_sorusu", dosya=self.shot("bildirim_sorusu"))
                tap(*self.bul(nodes, "Şimdi değil"))
            elif "Delile bak" in metin:
                self.delile_bak(nodes)
            elif "Beklemeyi atla (geliştirici)" in metin:
                self.not_("UYARI_bekleme_karti", dosya=self.shot("bekleme_karti"))
                tap(*self.bul(nodes, "Beklemeyi atla (geliştirici)"))
            elif dugum.get("type") == "choice" or any("Cevabını seç" in n["d"] for n in nodes):
                pos = s.get("position", {})
                soru = (pos.get("nodeIndex"), len(hist))
                if soru != son_soru and self.secim_yap(nodes, pos):
                    son_soru = soru
            time.sleep(0.4)
        if not bitti:
            self.not_("UYARI_zaman_asimi", dosya=self.shot("zaman_asimi"))
        (self.dir / "gunluk.json").write_text(json.dumps(self.log, ensure_ascii=False, indent=1), encoding="utf-8")
        return bitti

    def atlamayi_bekle(self, sure=60):
        """Atlama kayda yazılana kadar bekler; 2. bölümden sonrasında önceki bölümün sonu kartından "Sonraki bölüm"e dokunur."""
        hedef = None if self.ep == 1 else {"season": 1, "episode": self.ep - 1, "nodeIndex": 0}
        bas = time.time()
        while time.time() - bas < sure:
            s = (save() or {}).get("stories", {}).get(self.story, {})
            eski_n = len(self.eski.get("history", []))
            if (self.ep == 1 and (eski_n == 0 or len(s.get("history", [])) < eski_n)) or (
                hedef and s.get("position") == hedef and not s.get("history")
            ):
                break
            time.sleep(1)
        else:
            self.not_("UYARI_atlama_yazilmadi")
        self.not_("atlama", sn=round(time.time() - bas, 1))
        if self.ep == 1:
            return
        bas = time.time()
        while time.time() - bas < sure:
            nodes = dump()
            metin = [n["t"] for n in nodes]
            if "Işık hassasiyeti uyarısı" in " ".join(metin):
                tap(*self.bul(nodes, "Devam et"))
            elif "Şimdi değil" in metin:
                tap(*self.bul(nodes, "Şimdi değil"))
            elif "Sonraki bölüm" in metin:
                self.not_("onceki_bolum_sonu", dosya=self.shot("onceki_bolum_sonu"))
                tap(*self.bul(nodes, "Sonraki bölüm"))
                return
            time.sleep(1)
        self.not_("UYARI_sonraki_bolum_yok", dosya=self.shot("sonraki_bolum_yok"))

    def bul(self, nodes, text):
        for n in nodes:
            if n["t"] == text:
                return n["x"], n["y"]
        raise LookupError(text)

    def secim_yap(self, nodes, pos):
        node = self.episode["nodes"][pos["nodeIndex"]] if pos.get("nodeIndex") is not None else None
        secenekler = [o["text"] for o in node.get("options", [])] if node and node.get("type") == "choice" else []
        gorunen = [n for n in nodes if n["t"] and n["t"] in secenekler and n["y"] > 1300]
        if not gorunen:
            # Seçenek metni senaryodakinden farklı görünüyorsa (biçim), alt paneldeki metinlerden seç.
            gorunen = [n for n in nodes if n["t"] and n["y"] > 1500 and not n["t"].startswith("[")]
        gorunen.sort(key=lambda n: n["y"])
        if not gorunen:
            return False  # kartlar henüz çizilmedi: bir sonraki turda yeniden bakılır
        i = self.secim(gorunen)
        dosya = self.shot(f"secim{self.secim_say + 1}")
        self.not_("secim", secenekler=[n["t"] for n in gorunen], secilen=gorunen[i]["t"], dosya=dosya)
        time.sleep(0.5)
        tap(gorunen[i]["x"], gorunen[i]["y"])
        self.secim_say += 1
        return True

    def delile_bak(self, nodes):
        tap(*self.bul(nodes, "Delile bak"))
        time.sleep(1.2)
        v = dump()
        s = (save() or {}).get("stories", {}).get(self.story, {})
        node = self.episode["nodes"][s.get("position", {}).get("nodeIndex", 0)]
        region = node.get("region") if node.get("type") == "evidence" else None
        foto = max((n for n in v if n["d"]), key=lambda n: (n["b"][2] - n["b"][0]) * (n["b"][3] - n["b"][1]), default=None)
        dosya = self.shot(f"delil_{node.get('photoId', '?')}")
        if self.delil == "bul" and region and foto:
            x1, y1, x2, y2 = foto["b"]
            cx = x1 + (region["x"] + region["width"] / 2) * (x2 - x1)
            cy = y1 + (region["y"] + region["height"] / 2) * (y2 - y1)
            tap(int(cx), int(cy))
            time.sleep(0.8)
            isaret = self.shot("delil_isaret")
            tap(*self.bul(dump(), "Bunu göster"))
            self.not_("delil", foto=node.get("photoId"), bolge=node.get("regionId"), cevap="buldu", dosya=dosya, isaret=isaret,
                      aciklama=foto["d"][:120])
        elif self.delil == "bul" and not region:
            tap(*self.bul(v, "Bir şey buldum"))
            self.not_("delil", foto=node.get("photoId"), cevap="buldu (bölgesiz)", dosya=dosya)
        else:
            tap(*self.bul(v, "Göremedim"))
            self.not_("delil", foto=node.get("photoId"), cevap="göremedi", dosya=dosya)
        time.sleep(0.8)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    story, eps = sys.argv[1], sys.argv[2]
    a, _, b = eps.partition("-")
    secim = sys.argv[sys.argv.index("--secim") + 1] if "--secim" in sys.argv else "sira"
    delil = sys.argv[sys.argv.index("--delil") + 1] if "--delil" in sys.argv else "bul"
    ozet = {}
    for ep in range(int(a), int(b or a) + 1):
        print(f"=== {story} B{ep:02d} ===", flush=True)
        try:
            ozet[ep] = "bitti" if Oyun(story, ep, secim, delil).oyna() else "ZAMAN ASIMI"
        except Exception as e:  # bir bölümün hatası diğerlerini durdurmasın
            ozet[ep] = f"HATA: {e!r}"
        print(f"=== {story} B{ep:02d}: {ozet[ep]} ===", flush=True)
    (KOK / "build/k4" / story / "ozet.json").write_text(json.dumps(ozet, ensure_ascii=False, indent=1), encoding="utf-8")
    print(json.dumps(ozet, ensure_ascii=False))
