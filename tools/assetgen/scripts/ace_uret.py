"""ACE-Step 1.5 ile enstrümantal müzik denemesi üretir (I4, docs/ses-uretimi.md §2.4 ve §3).

ACE-Step'in kendi sanal ortamıyla çalıştırılır (depo dışındaki kurulum, docs/ses-uretimi.md §3):

    C:\\ses-modelleri\\ACE-Step-1.5\\venv_xpu\\Scripts\\python.exe -X utf8 tools/assetgen/scripts/ace_uret.py ^
        --cihaz cpu --lm-yok --kimlik muzik_kutusu --istem "solo music box, ..." --sure 20 --adet 2 --bpm 72 --olcu 3 --ton "A minor"

Seçenekler:
    --ace     ACE-Step klasörü (varsayılan: ACE_STEP_DIR ortam değişkeni ya da C:\\ses-modelleri\\ACE-Step-1.5)
    --cikti   çıktı klasörü (varsayılan: ACE klasörünün yanındaki `cikti`); her deneme <cikti>/<kimlik>/ altına WAV olarak
    --cihaz   cpu | xpu | cuda. İkinci bilgisayarın Intel Arc A750'sinde xpu çöküyor (2026-11-17), cpu çalışıyor.
    --lm-yok  yardımcı dil modelini yükleme; istem olduğu gibi kullanılır, tempo/ölçü/ton elle verilir.
    --lm-cihaz yardımcı dil modelinin cihazı (ör. cpu). Dil modeli istemi yeniden yazar (bkz. §6: korku istemini hüzünlü
              bir çello parçasına çevirdi); yazdığı tarif günlükte `caption:` satırındadır.

Her denemenin istemi, ayarları, tohumu ve süresi <cikti>/kayit.jsonl'e eklenir; seçilen deneme aynı tohumla yeniden üretilebilir
(dil modeli açıkken yeniden yazılan tarif değişebilir: seçileni ham dosya olarak depoya koy).
"""

import argparse
import json
import os
import sys
import time

# Intel ekran kartı ayarları (ACE-Step'in start_gradio_ui_xpu.bat'ıyla aynı); başka cihazlarda zararsız
os.environ.setdefault("SYCL_CACHE_PERSISTENT", "1")
os.environ.setdefault("SYCL_PI_LEVEL_ZERO_USE_IMMEDIATE_COMMANDLISTS", "1")
os.environ.setdefault("TORCH_COMPILE_BACKEND", "eager")
os.environ.setdefault("TOKENIZERS_PARALLELISM", "false")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--ace", default=os.environ.get("ACE_STEP_DIR", r"C:\ses-modelleri\ACE-Step-1.5"))
    p.add_argument("--cikti", default=None)
    p.add_argument("--kimlik", required=True, help="varlık kimliği (docs/varliklar.md), ör. muzik_kutusu")
    p.add_argument("--istem", required=True, help="İngilizce tarif (en çok 512 karakter)")
    p.add_argument("--sure", type=float, default=30, help="saniye (10–600)")
    p.add_argument("--adet", type=int, default=1)
    p.add_argument("--tohum", type=int, default=-1, help="-1: rastgele")
    p.add_argument("--cihaz", default="cpu")
    p.add_argument("--lm", default="acestep-5Hz-lm-1.7B")
    p.add_argument("--lm-yok", action="store_true")
    p.add_argument("--lm-cihaz", default=None)
    p.add_argument("--dusunme", action="store_true", help="dil modelinin ses kodu üretme adımını da aç (varsayılan kapalı)")
    p.add_argument("--bpm", type=int, default=None)
    p.add_argument("--olcu", default="", help="3 → 3/4, 4 → 4/4")
    p.add_argument("--ton", default="", help="ör. 'A minor'")
    a = p.parse_args()

    ace = os.path.abspath(a.ace)
    cikti = os.path.abspath(a.cikti or os.path.join(os.path.dirname(ace), "cikti"))
    os.environ.setdefault("PYTORCH_DEVICE", a.cihaz)
    sys.path.insert(0, ace)
    from acestep.handler import AceStepHandler
    from acestep.inference import GenerationConfig, GenerationParams, generate_music
    from acestep.llm_inference import LLMHandler

    t0 = time.time()
    dit = AceStepHandler()
    durum, ok = dit.initialize_service(project_root=ace, config_path="acestep-v15-turbo", device=a.cihaz)
    print("DiT:", ok, durum[:300])
    if not ok:
        sys.exit(1)
    llm = None
    if not a.lm_yok:
        lm_cihaz = a.lm_cihaz or a.cihaz
        llm = LLMHandler()
        durum, ok = llm.initialize(
            checkpoint_dir=os.path.join(ace, "checkpoints"),
            lm_model_path=a.lm,
            backend="pt",
            device=lm_cihaz,
            offload_to_cpu=lm_cihaz != "cpu",
        )
        print("LM:", ok, str(durum)[:300])
    print(f"yükleme {time.time() - t0:.0f} sn")

    hedef = os.path.join(cikti, a.kimlik)
    os.makedirs(hedef, exist_ok=True)
    lm_var = llm is not None
    params = GenerationParams(
        caption=a.istem,
        lyrics="[Instrumental]",
        instrumental=True,
        duration=a.sure,
        seed=a.tohum,
        bpm=a.bpm,
        timesignature=a.olcu,
        keyscale=a.ton,
        thinking=a.dusunme and lm_var,
        use_cot_caption=lm_var,
        use_cot_language=False,
        use_cot_metas=lm_var,
    )
    config = GenerationConfig(batch_size=a.adet, audio_format="wav", use_random_seed=a.tohum < 0)
    t1 = time.time()
    sonuc = generate_music(dit, llm, params, config, save_dir=hedef)
    gecen = time.time() - t1
    if not sonuc.success:
        print("HATA:", sonuc.error)
        sys.exit(2)
    with open(os.path.join(cikti, "kayit.jsonl"), "a", encoding="utf-8") as f:
        for ses in sonuc.audios:
            kayit = {
                "kimlik": a.kimlik,
                "dosya": ses["path"],
                "istem": a.istem,
                "sure": a.sure,
                "tohum": ses["params"].get("seed"),
                "model": "ACE-Step 1.5 turbo" + ("" if a.lm_yok else f" + {a.lm} ({a.lm_cihaz or a.cihaz})"),
                "cihaz": a.cihaz,
                "bpm": a.bpm,
                "olcu": a.olcu,
                "ton": a.ton,
                "uretim_sn": round(gecen, 1),
                "tarih": time.strftime("%Y-%m-%d %H:%M"),
            }
            f.write(json.dumps(kayit, ensure_ascii=False) + "\n")
            print("ÜRETİLDİ:", ses["path"], "tohum", kayit["tohum"])
    print(f"üretim {gecen:.0f} sn ({a.adet} adet, {a.sure:.0f} sn)")


if __name__ == "__main__":
    main()
