"""MOSS-SoundEffect v2.0 ile efekt, ortam ve döngü müziği denemeleri üretir (I4). Model Apache-2.0, yerelde, ücretsiz.

MOSS'un kendi sanal ortamıyla çalıştırılır (kurulum: docs/ses-uretimi.md §3 madde 4):
    C:\\ses-modelleri\\MOSS-TTS\\venv_moss\\Scripts\\python.exe tools/assetgen/scripts/moss_uret.py --eksikler --en-cok 1
        (kaldığı yerden sıradaki tek sesi üretir; bilgisayar kapanırsa aynı komutla sürer)
    ... --kimlik firtina_ev gece_bina --tohum 0 --adet 2
    ... --kimlik ozel --istem "..." --sure 5 --tohum 7 --adet 1     # listede olmayan bir istem

İstemler aşağıdaki ISTEMLER listesinde (docs/ses-uretimi.md §2.2, §2.3 ile aynı). Çıktılar
`C:\\ses-modelleri\\cikti\\moss\\<kimlik>\\<kimlik>_t<tohum>.wav`, kayıtlar aynı klasörde `kayit.jsonl` (istem, tohum, adım,
süre). İnsan dinler, seçer; seçilen ham `assets-src/_ham/<hikâye>/ses/<kimlik>.wav`'a kopyalanır, oyuna `ses_hazirla.py` ile girer.

**Ayarlar resmî olmalı:** 30 sn pencere (--en-uzun verme), 50 adım, cfg 4. Pencere 5 sn'ye indirilince sesler gürültülü ve bozuk
çıktı (2026-11-19). İşlemcide (Intel Arc kartlı ikinci bilgisayar, 16 GB RAM) bir ses ~15 dk; NVIDIA kartta çok daha hızlı. Resmî
deneme sayfası (huggingface.co/spaces/OpenMOSS-Team/MOSS-SoundEffect-v2.0) aynı modeli ekran kartında çalıştırır ama ücretsiz
hesabın kotası günde ancak iki üretime yetiyor.
"""
import os

os.environ.setdefault("TORCHDYNAMO_DISABLE", "1")  # torch.compile/Triton yalnız CUDA'da; CPU'da kapalı

import argparse  # noqa: E402
import json  # noqa: E402
import pathlib  # noqa: E402
import time  # noqa: E402

SONU = " No music, no voices."
SONU_MUZIK = " No voices, no drums."  # tür "muzik" (2026-11-27: döngü müzikleri de MOSS ile, insan kararı)


def sonu(tur):
    """İstemin sonuna eklenen kalıp: müziklerde "müzik yok" denmez."""
    return SONU_MUZIK if tur == "muzik" else SONU


# kimlik: (hikâye, tür, süre sn, istem)
ISTEMLER = {
    "ayak_sesleri": ("gece0312", "efekt", 12, "Slow, heavy footsteps of one person walking back and forth on an old wooden floor in the "
                     "apartment above, heard muffled through the ceiling at night; a quiet room."),
    "kapi_kilit": ("gece0312", "efekt", 3, "An old apartment door lock turned twice with a metal key: two clear mechanical clicks, "
                   "close up, quiet stairwell."),
    "kapi_tik": ("gece0312", "efekt", 3, "Two soft, hesitant knocks on an old wooden apartment door, slightly muffled, quiet night."),
    "grup_bildirim": ("gece0312", "efekt", 2, "A short, soft, gentle two-note chime notification sound, clean and quiet, "
                      "warm glassy tone."),
    "isik_tik": ("gece0312", "efekt", 4, "The click of an old mechanical timer light switch in a stairwell, followed by the faint "
                 "ticking of its timer."),
    "telefon_dusme": ("gece0312", "efekt", 4, "A smartphone falling down a stone stairwell, hitting several steps and bouncing, "
                      "then silence."),
    "telsiz_parazit": ("kayipsinyal", "efekt", 6, "Old handheld two-way radio static and crackle, short bursts of white noise and "
                       "squelch."),
    "motor_uzak": ("kayipsinyal", "efekt", 15, "A pickup truck engine approaching from far away on a muddy mountain road at night, "
                   "passing slowly and fading away, with wind."),
    "kapi_vurus": ("kayipsinyal", "efekt", 4, "Three slow, heavy knocks on a thick wooden door of an old mountain house, heard from "
                   "inside, wind outside."),
    "kurtarma_motor": ("kayipsinyal", "efekt", 20, "A tracked rescue vehicle approaching slowly from far away up a mountain slope at "
                       "dawn: deep diesel rumble and clanking tracks growing louder, fog, light wind."),
    "gece_bina": ("gece0312", "ortam", 30, "Room tone of an old apartment building at night: a low electrical hum, distant city "
                  "traffic, an occasional faint creak of old wood; calm and steady."),
    "bina_gunduz": ("gece0312", "ortam", 30, "Stairwell of an old apartment building during the day: distant street noise through a "
                    "window, faint echoes, a door closing far away; calm and steady; no clear voices."),
    "bodrum": ("gece0312", "ortam", 30, "A windowless basement storage room: water pipes ticking and gurgling, a distant echo, a low "
               "hum, damp silence."),
    "sehir_gunduz": ("gece0312", "ortam", 30, "A quiet residential street in a big city during the day: distant traffic, birdsong, a "
                     "faint breeze; calm and steady; no clear voices."),
    "firtina_ev": ("kayipsinyal", "ortam", 30, "Inside an old wooden mountain house during a strong storm: howling wind, heavy rain "
                   "hitting a small window, old wooden beams creaking; steady."),
    "sis_dinginlik": ("kayipsinyal", "ortam", 30, "The calm right after a storm in the mountains: distant running water, slow "
                      "dripping, a light breeze, misty stillness."),
    "sehir_yagmur": ("kayipsinyal", "ortam", 30, "A city apartment on a rainy day: steady rain on the window glass, distant traffic, "
                     "calm."),
    "karsiyaka_gece": ("ayla1998", "ortam", 30, "A warm summer night in a coastal city neighbourhood in Turkey: crickets, a distant "
                       "ferry horn, faint street sounds far away; calm and steady; no clear voices."),
    # Sesli mesajların arka planı (tür "arka": oyunda tek başına çalmaz, sesli_mesaj.py'de konuşmanın altına karışır)
    "tepsi_merdiven": ("gece0312", "arka", 10, "Slow footsteps of one man climbing an old stone staircase and passing very close by, "
                       "carrying a metal tray; a single tea glass with a small spoon clinks softly with each step; quiet stairwell "
                       "during the day, the steps fade upward."),
    "merdiven_cikis": ("gece0312", "arka", 10, "Footsteps of one person slowly climbing an old stone staircase at night, a small "
                       "plastic bag rustling, heard muffled from behind a closed apartment door; quiet building."),
    "kapi_gicirti": ("gece0312", "arka", 4, "An old heavy wooden apartment door slowly creaking open on dry hinges: one long low "
                     "creak, then stillness; dark quiet stairwell at night."),
    "ruzgar_dis": ("kayipsinyal", "arka", 15, "Strong cold mountain wind outdoors at night: loud howling gusts and rain, wind "
                   "buffeting a phone microphone close up."),
    # Döngü müzikleri (tür "muzik", 30 sn; ses_hazirla.py döngü geçişiyle uzatır, −24 LUFS, ortamın altında çalar)
    "gerilim_sessiz": ("gece0312", "muzik", 30, "Dark ambient horror underscore for a night-time thriller: a deep, slowly "
                       "swelling low drone, dissonant sustained string clusters, a faint eerie high tone, and now and then a "
                       "single distant low piano note; slow, tense and unsettling, no rhythm, no melody."),
    "sis_gerilim": ("kayipsinyal", "muzik", 30, "Cold dark ambient underscore: a deep low drone, slowly shifting wind-like synth "
                    "pads, distant metallic resonances like a wire or a far bell ringing in the wind, mountain fog at night; "
                    "slow, tense, no rhythm."),
    "nostalji_1998": ("ayla1998", "muzik", 30, "Soft nostalgic late-1990s instrumental music: a warm electric piano playing a "
                      "slow, simple, melancholic melody over a warm analog synth pad, gentle tape hiss and a slight wobble like "
                      "an old cassette; slow and calm."),
}


# --eksikler sırası: önce yayındaki Gece 03.12, sonra Kayıp Sinyal ve Ayla 1998
SIRA = ["kapi_tik", "ayak_sesleri", "kapi_kilit", "grup_bildirim", "isik_tik", "telefon_dusme", "gece_bina", "bina_gunduz",
        "bodrum", "sehir_gunduz", "telsiz_parazit", "kapi_vurus", "motor_uzak", "kurtarma_motor", "firtina_ev",
        "sis_dinginlik", "sehir_yagmur", "karsiyaka_gece",
        "tepsi_merdiven", "merdiven_cikis", "kapi_gicirti", "ruzgar_dis",
        "gerilim_sessiz", "sis_gerilim", "nostalji_1998"]
assert sorted(SIRA) == sorted(ISTEMLER)


def bellek_dostu_yukle(model_dir, istemler, fp32=True):
    """16 GB RAM'li bir bilgisayarda işlemci için yükleme (2026-11-19: olduğu gibi yükleyince ~19–23 GB isteyip diske taşıyor).

    1. Yazı kodlayıcı (Qwen3, ~4 GB) yalnız başına yüklenir, bütün istemler bir kez kodlanır, sonra bellekten atılır.
    2. Boru hattı yazı kodlayıcısız kurulur. Ses modeli (DiT) fp32=True ise tam hassasiyette ve autocast kapalı çalışır
       (işlemcide bf16 donanımla desteklenmiyor, fp32 daha hızlı; ~5,7 GB), değilse ağırlıklar bf16'ya çevrilir (~2,8 GB).
    3. Boru hattının istem adımı önceden kodlanmış istemleri kullanır.
    4. Ses çözücü (DAC) her durumda fp32 ve autocast kapalı çalışır: bf16'da işlemcide 5 sn'lik ses ~8 dk sürüyordu.
    """
    import gc

    import torch
    import moss_soundeffect_v2.diffsynth.pipelines.wan_audio as wa
    from moss_soundeffect_v2 import MossSoundEffectPipeline

    kodlayici = wa.Qwen3TextEncoder(os.path.join(model_dir, "text_encoder"), torch_dtype=torch.bfloat16)
    istemci = wa.WanPrompter(tokenizer_path=os.path.join(model_dir, "tokenizer"))
    istemci.fetch_models(kodlayici)
    onbellek = {}
    with torch.inference_mode():
        for s in sorted(set(istemler)) + [""]:  # "": boş olumsuz istem (sınıflandırıcısız yönlendirme)
            onbellek[s] = istemci.encode_prompt(s, positive=True, device="cpu").clone()
    del kodlayici, istemci
    gc.collect()

    class BosKodlayici(torch.nn.Module):
        def __init__(self, *a, **k):
            super().__init__()
            self.dim = 2048

    def onbellekten(self, pipe, prompt, positive):
        return {"context": onbellek[prompt if isinstance(prompt, str) else prompt[0]].to(pipe.torch_dtype)}

    gercek_coz = wa.DAC.decode

    def fp32_coz(self, z, *a, **k):
        with torch.autocast("cpu", enabled=False):
            return gercek_coz(self, z.float(), *a, **k)

    wa.DAC.decode = fp32_coz

    def bf16_oku(yol, device="cpu"):  # DiT ağırlık dosyası fp32 (5,7 GB): okurken bf16'ya çevir
        from safetensors import safe_open
        sd = {}
        with safe_open(yol, framework="pt") as f:
            for k in f.keys():
                sd[k] = f.get_tensor(k).to(torch.bfloat16)
        return sd

    gercek_kodlayici, gercek_oku = wa.Qwen3TextEncoder, wa.load_file
    wa.Qwen3TextEncoder, wa.load_file = BosKodlayici, bf16_oku
    wa.WanVideoUnit_PromptEmbedder.process = onbellekten
    try:
        pipe = MossSoundEffectPipeline.from_pretrained(model_dir, torch_dtype=torch.float32 if fp32 else torch.bfloat16,
                                                       device="cpu")
    finally:
        wa.Qwen3TextEncoder, wa.load_file = gercek_kodlayici, gercek_oku
    if fp32:
        import moss_soundeffect_v2.pipeline_moss_soundeffect as pm
        gercek_ac = torch.autocast

        class AutocastYok:  # boru hattının dış "autocast(cpu, bf16)" bloğu: işlemcide kapalı
            def __new__(cls, device_type, *a, **k):
                return gercek_ac(device_type, enabled=False) if device_type == "cpu" else gercek_ac(device_type, *a, **k)

        class TorchVekil:
            def __getattr__(self, ad):
                return AutocastYok if ad == "autocast" else getattr(torch, ad)

        pm.torch = TorchVekil()
    else:
        for p in pipe.engine.dit.parameters():
            p.data = p.data.to(torch.bfloat16)
    gc.collect()
    return pipe


def main():
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--kimlik", nargs="+", help="ISTEMLER'deki kimlikler ya da --istem ile tek bir yeni kimlik")
    p.add_argument("--eksikler", action="store_true",
                   help="kaldığı yerden: SIRA'daki (ya da --kimlik'teki) seslerin --tohumlar'dan henüz üretilmemiş olanları")
    p.add_argument("--tohumlar", type=int, nargs="+", default=[0, 1], help="--eksikler için tohumlar (varsayılan 0 1)")
    p.add_argument("--en-cok", type=int, default=None, help="--eksikler: bu çalıştırmada en çok kaç ses üretilsin")
    p.add_argument("--istem", help="listedeki istemin yerine (İngilizce); sonuna 'No music, no voices.' eklenir (müziklerde 'No voices, no drums.')")
    p.add_argument("--sure", type=float, help="saniye (en çok 30); varsayılan listedeki")
    p.add_argument("--adet", type=int, default=3)
    p.add_argument("--tohum", type=int, default=None, help="ilk tohum; verilmezse rastgele, kayda yazılır")
    p.add_argument("--adim", type=int, default=50, help="akış adımı (model varsayılanı 100; CPU'da 50 yarı sürede)")
    p.add_argument("--cfg", type=float, default=4.0)
    p.add_argument("--cihaz", default="cpu")
    p.add_argument("--en-uzun", type=int, default=None,
                   help="modelin hesapladığı pencere (sn). Model her zaman bu kadar üretip kırpar (varsayılan 30); kısa "
                        "efektlerde küçültmek işlemcide çok hızlandırır ama sonucu etkileyebilir")
    p.add_argument("--hassasiyet", choices=["fp32", "bf16"], default="fp32",
                   help="işlemcide ses modelinin hassasiyeti: fp32 (~8 GB RAM, daha hızlı) ya da bf16 (~5 GB RAM)")
    p.add_argument("--model", default=r"C:\ses-modelleri\modeller\MOSS-SoundEffect-v2.0")
    p.add_argument("--cikti", default=r"C:\ses-modelleri\cikti\moss")
    a = p.parse_args()

    import random

    import numpy as np
    import soundfile as sf
    import torch
    from moss_soundeffect_v2 import MossSoundEffectPipeline

    torch.set_num_threads(os.cpu_count() or 8)
    isler = []  # (kimlik, hikâye, tür, süre, istem, [tohumlar])
    for kimlik in (a.kimlik or SIRA):
        if a.istem:
            hikaye, tur, sure, istem = "?", "?", a.sure or 10, a.istem
        else:
            hikaye, tur, sure, istem = ISTEMLER[kimlik]
            sure = a.sure or sure
        if a.eksikler:
            # üretilmiş sayılır: dosyası duruyorsa ya da kayit.jsonl'de kaydı varsa (dinlenip silinmiş denemeler yeniden üretilmez)
            klasor = pathlib.Path(a.cikti) / kimlik
            kayitli = set()
            if (klasor / "kayit.jsonl").exists():
                for satir in (klasor / "kayit.jsonl").read_text(encoding="utf-8").splitlines():
                    if satir.strip():
                        kayitli.add(json.loads(satir).get("tohum"))
            tohumlar = [t for t in a.tohumlar if t not in kayitli and not (klasor / f"{kimlik}_t{t}.wav").exists()]
        else:
            ilk = a.tohum if a.tohum is not None else random.randrange(2 ** 31)
            tohumlar = [ilk + i for i in range(a.adet)]
        if tohumlar:
            isler.append((kimlik, hikaye, tur, round(float(sure), 1), istem.rstrip() + sonu(tur), tohumlar))
    if a.en_cok is not None:  # sırayla en çok N ses
        kalan, kirpik = a.en_cok, []
        for *bas, tohumlar in isler:
            if kalan > 0:
                kirpik.append((*bas, tohumlar[:kalan]))
                kalan -= len(kirpik[-1][-1])
        isler = kirpik
    if not isler:
        print("YAPILACAK YOK: istenen seslerin hepsi üretilmiş", flush=True)
        return

    t0 = time.time()
    if a.cihaz == "cpu":
        pipe = bellek_dostu_yukle(a.model, [f"{i} duration: {s:.1f}s" for _, _, _, s, i, _ in isler], a.hassasiyet == "fp32")
    else:
        pipe = MossSoundEffectPipeline.from_pretrained(a.model, torch_dtype=torch.bfloat16, device=a.cihaz)
    print(f"model yüklendi ({time.time() - t0:.0f} sn, {a.cihaz})", flush=True)

    for kimlik, hikaye, tur, sure, istem, tohumlar in isler:
        klasor = pathlib.Path(a.cikti) / kimlik
        klasor.mkdir(parents=True, exist_ok=True)
        for tohum in tohumlar:
            t1 = time.time()
            with torch.inference_mode():
                ses = pipe(prompt=istem, seconds=float(sure), num_inference_steps=a.adim, cfg_scale=a.cfg, seed=tohum,
                           max_inference_seconds=a.en_uzun)
            yol = klasor / f"{kimlik}_t{tohum}.wav"
            # torchaudio.save torchcodec istiyor (CUDA ekinde); soundfile ile 48 kHz WAV
            sf.write(str(yol), ses[0].float().cpu().numpy().T.astype(np.float32), pipe.sample_rate, subtype="PCM_16")
            gecen = time.time() - t1
            kayit = {"zaman": time.strftime("%Y-%m-%d %H:%M:%S"), "dosya": yol.name, "kimlik": kimlik, "hikaye": hikaye,
                     "tur": tur, "istem": istem, "sure_sn": sure, "tohum": tohum, "adim": a.adim, "cfg": a.cfg,
                     "en_uzun": a.en_uzun, "cihaz": a.cihaz, "uretim_sn": round(gecen)}
            with open(klasor / "kayit.jsonl", "a", encoding="utf-8") as f:
                f.write(json.dumps(kayit, ensure_ascii=False) + "\n")
            print(f"{yol}  ({sure} sn ses, {gecen:.0f} sn üretim, tohum {tohum})", flush=True)


if __name__ == "__main__":
    main()
