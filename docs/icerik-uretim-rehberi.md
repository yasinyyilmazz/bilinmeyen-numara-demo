# İçerik üretim rehberi: senaryo, görsel, ses

Bu rehber, Bilinmeyen Numara'nın içeriğinin **nasıl üretildiğini** baştan sona anlatır. Kimin için:

- projeye yeni katılan biri,
- yeni bir hikâye ya da yeni bir sezon ekleyecek olan,
- bu altyapıyla **benzer bir oyun** yapmak isteyen.

Burada yalnız "nasıl yapılır" var. Ayrıntılar ve geçmiş (hangi araç neden seçildi, hangi denemeler yapıldı) bağlantı verilen
belgelerde. Kararların gerekçesi: `docs/karar-kaydi.md`. Şu an nerede olduğumuz: `docs/ilerleme.md`.

> Son güncelleme: 2026-11-19. Bir yöntem değişince bu rehber de güncellenir (önce `docs/karar-kaydi.md`).

## 0. Büyük resim

```
fikir ─► canon + karakterler ─► sezon planı ─► bölüm özeti ─► .numara senaryo ─► storyc (derle, denetle, oynat)
                                                                   │
                                     varlık listesi (docs/varliklar.md): her görsel ve ses bir satır
                                                                   │
                         görseller (ChatGPT + kodla çizim) ─┐      │
                         sesler (Azure + kod + yapay zekâ) ─┴─► hazırlama betikleri ─► assets-src/ + uygulama
                                                                   │
                                     ./gradlew check ─► dal + PR ─► ana dal (main)
```

| Klasör | İçinde ne var |
| --- | --- |
| `stories/<hikâye>/` | Senaryolar: `canon.md`, `karakterler.md`, `sezon-<n>.md`, `s<n>/bNN-ozet.md`, `s<n>/bNN.numara` |
| `docs/varliklar.md` | Bütün görsel ve seslerin listesi ve durumu (`planlandi`, `uretildi`, `onaylandi`) |
| `assets-src/` | Üretilen görsel ve seslerin kaynakları (Git LFS). `_ham/` altında ham hâlleri |
| `composeApp/src/commonMain/composeResources/files/` | Uygulamaya gömülen içerik: `hikayeler/` (derlenmiş bölümler), `gorsel/`, `oda/`, `galeri/`, `ses/` |
| `tools/storyc/` | Senaryo derleyicisi ve denetleyicisi (Kotlin) |
| `tools/assetgen/scripts/` | Görsel ve ses hazırlama betikleri (Python) |
| `lisanslar.csv` | Uygulamaya giren her dış ya da üretilmiş dosyanın kaynağı ve lisansı |

**Üç değişmez kural** (ayrıntı `CLAUDE.md`):

- Hikâyeye özel hiçbir şey koda gömülmez; her şey `stories/` içeriğinden gelir.
- Görsel, ses, müzik, yazı tipi yalnız ticari kullanıma açık lisansla girer (OFL, Apache 2.0, MIT, CC0, CC BY). Her biri
  `lisanslar.csv`'ye yazılır.
- İnsanın onaylamadığı görsel ya da ses oyuna girmez.

## 1. Senaryo yazmak

Ayrıntı: `docs/senaryo-formati.md` (formatın tek kaynağı) ve `.claude/skills/senarist/SKILL.md` (yazım kuralları, kontrol listesi).
Claude Code'la çalışırken "senarist skill'iyle …" demek yeterli; skill bu adımları kendisi izler.

### 1.1 Yeni bir hikâye

1. **Fikir.** Tek cümle: kim, neden bilinmeyen bir numaraya yazıyor, gizem ne.
2. **`stories/<hikâye>/canon.md`:** dünyanın sabit gerçekleri ve **gizemin cevabı**. Senarist bununla çelişen bir şey yazmaz.
3. **`stories/<hikâye>/karakterler.md`:** her karakter kimdir, nasıl yazar (noktalama, emoji, kısaltma), ne saklar.
4. **`stories/<hikâye>/sezon-1.md`:** sezon planı.
   - Bölüm başına: olay, seçimler, bayraklar, bekleme, telefon anı, merak bırakan son (cliffhanger).
   - Sezon sonları ve koşulları.
   - İnsan onaylar.
5. **Hikâye kimliği:** küçük harf, Türkçe karakter yok (ör. `gece0312`). Klasör adı, dosya yolları ve varlık listesi bunu kullanır.

### 1.2 Bir bölüm

1. **Özet** `stories/<h>/s1/bNN-ozet.md`:
   - 8–10 maddelik akış.
   - Seçimler ve bayraklar.
   - Bölümün kullanacağı görsel ve seslerin tablosu.
   - İnsan onaylar.
2. **Senaryo** `stories/<h>/s1/bNN.numara`. Yarım bölüm `bNN-taslak.numara` adıyla durur; denetlenir ama yayına girmez.
   Format kısaca:
   ```
   @hikaye gece0312
   @sezon 1
   @bolum 1
   @baslik Ayak sesleri
   @karakter Selin sahip

   @sahne selin_oda_gece muzik=gerilim_sessiz ortam=gece_bina
   Selin: orada mısın
   ? Kimsin? -> kimsin
   ? Yanlış numara. -> yanlis [guven -1]

   == kimsin
   Selin: [foto kapi_alti] bak
   Selin: [ses selin_b01_01] (fısıltı) dinle… ileri… geri…
   @ses ayak_sesleri
   @bekle 5dk "Selin kapının önüne çıktı"
   ```
   - Bütün komutlar (`@delil`, `@telefon_ani`, `@eger`, `@duraklat`…): `docs/senaryo-formati.md` §7.
   - Her komutu kullanan tam örnek: `docs/ornekler/ornek.numara`.
   - Uçtan uca test hikâyesi: `tools/storyc/src/test/resources/uctan-uca/`.
3. **Varlık listesi.** Bölümün kullandığı her görsel ve ses için `docs/varliklar.md`'ye bir satır, durum `planlandi`.
   - `storyc` listede olmayan kimliği yayın bölümünde hata sayar.
   - Fotoğraf ve delillere `betimleme="…"` yazılır (ekran okuyucu için).
4. **Denetle ve oyna:**
   ```
   ./gradlew :tools:storyc:run            # derle ve doğrula (hata/uyarı sayısı)
   ./gradlew :tools:storyc:oynat          # bütün yolları otomatik oynar: her son ulaşılabilir mi, gösterilmeyen satır var mı
   ./gradlew :tools:storyc:haritalar      # docs/haritalar/: her bölümün dallanma şeması (Mermaid)
   ./gradlew :tools:storyc:gomuluHikayeler  # yayın bölümlerini uygulamaya gömer (files/hikayeler)
   ./gradlew check                        # bütün testler
   ```
5. **Okunabilir sayfalar.** İsteğe bağlı: `python -X utf8 docs/senaryo-sayfalari/uret.py` iki HTML üretir, sonlar ve dallanma bir
   arada, 24 bölümün metni baştan sona (`docs/senaryo-sayfalari/README.md`).

### 1.3 Uygulamaya yeni hikâye eklemek

İçerik `stories/`'den gelir. Hikâye **kartı** ise şimdilik uygulamada (sunucudaki manifest gelince oradan gelecek):

- `composeApp/.../composeResources/values/strings.xml`: `story_<h>_title`, `story_<h>_tagline`, `story_<h>_number`. Numara
  maskeli ve uydurmadır; gerçek telefon numarası asla.
- `composeApp/.../app/story/StoryCatalog.kt`: listeye bir `StoryInfo`.
- `composeApp/.../app/theme/StoryAccents`: hikâyenin vurgu rengi.
- Görsel paleti: `docs/stil-kilavuzu.md` §3'e hikâyenin paleti.

### 1.4 Senaryo değişince

Hikâyeler kesin değildir.

- Değişiklik senarist skill'iyle yapılır ve `docs/karar-kaydi.md`'ye yazılır.
- `storyc run` ve `oynat`'tan hatasız geçmelidir.
- Oyuncu kayıtları bozulmamalıdır: etiket ve bayrak adlarını keyfî değiştirme.

## 2. Görsel üretmek

Ayrıntı: `docs/stil-kilavuzu.md` (stil, palet, istem şablonu, yasaklar) ve `docs/gorsel-uretimi.md` (bütün istemler ve geçmiş).

**Araç: ChatGPT** (çıktının hakları kullanıcıya geçer, ticari kullanım serbest). Yerel FLUX denendi, bırakıldı (karar kaydı).

### 2.1 Görsel türleri

| Tür | Nerede görünür | Ölçü | Senaryoda |
| --- | --- | --- | --- |
| `sahne` | Sohbetin arka planı | 1080×2340 | `@sahne <kimlik>` |
| `oda` | Telefon anı: oyuncunun odası | 1080×2340 | `@telefon_ani <kimlik>` |
| `foto` | Mesajdaki fotoğraf ya da delil | 1080×1440 (3:4) | `[foto <kimlik>]`, `@delil` |
| `kapak` | Hikâye kartı | 1600×1000 (16:10) | — |
| `galeri` | Arşiv öğesinin bir durumu | 1080×1440 | — |

WebP, görsel başına < 300 KB. İnsan, yüz, el, okunur yazı yok (stil kılavuzundaki istisnalar dışında).

### 2.2 Adımlar

1. **İstem:** `docs/stil-kilavuzu.md` §5 şablonuyla, İngilizce.
   - Hikâyenin ilk görselinde stil tam yazılır.
   - Aynı sohbetteki sonraki görseller "Same painterly style, palette and brushwork as the previous images" ile başlar; böylece
     hikâyenin görselleri birbirine benzer.
2. **Üret:** ChatGPT'de. Dosyayı `images/<kimlik>.png` olarak kaydet (`images/` git'e girmez).
3. **Bak:** stile uyuyor mu, delil görünüyor mu, yasak bir şey (yazı, yüz, filigran) var mı. Beğenilmezse istemi düzeltip yeniden.
4. **Oyuna al** (onaydan sonra):
   ```
   python tools/assetgen/scripts/gorsel_hazirla.py --hikaye <h> --tur <sahne|oda|foto|kapak|galeri> --kimlik <k> \
       --kaynak images/<k>.png [--yatay 0..1] [--dikey 0..1] --onizleme build/gorsel-deneme --gom
   ```
   - Betiğin yaptıkları:
     - kırpar ve ölçekler, WebP'ye çevirir, 300 KB'ı denetler;
     - hamı `assets-src/_ham/<h>/`'e, sonucu `assets-src/<h>/<tür>/`'e koyar;
     - `--gom` ile uygulamaya kopyalar ve `lisanslar.csv`'ye yazar.
   - `--yatay`/`--dikey`: kırpma penceresinin yeri; önemli ayrıntı kadrajda kalsın.
5. **Ölç ve yaz:** `docs/varliklar.md`'de durum `uretildi`.
   - Delil bölgesi `alan=x,y,genişlik,yükseklik`, telefon anı odasında kapı aralığı `kapi=…`. İkisi de görselin oranı
     olarak (0–1) yazılır.
   - Önizlemeden ölçülür.
6. `./gradlew :tools:storyc:gomuluHikayeler` ve `./gradlew check`.

### 2.3 Yazı içeren görseller: kodla

Yapay zekâ Türkçe yazıyı bozar. Ekran görüntüsü, belge, el yazısı not, gazete küpürü gibi görseller yazı tipleriyle **kodla
çizilir**:

```
python -X utf8 tools/assetgen/scripts/belge_ciz.py --liste
python -X utf8 tools/assetgen/scripts/belge_ciz.py --is gece0312/vekalet
```

Tasarım: `docs/tasarim/i2-kodla-cizim.md`. Çıktı `images/kodla/` altına iner, oyuna yine `gorsel_hazirla.py` ile girer.

## 3. Ses üretmek

Ayrıntı, denemeler ve geçmiş: `docs/ses-uretimi.md`. Ses türleri ve nerede çaldıkları:

| Tür | Ne | Senaryoda | Hedef ses yüksekliği |
| --- | --- | --- | --- |
| `ses` | Karakterin sesli mesajı (oyuncu dokununca çalar) | `[ses <kimlik>] (not) yazılı hâli` | −16 LUFS |
| `efekt` | Tek seferlik ses (kapı, kilit, müzik kutusu) | `@ses <kimlik>` | −18 LUFS |
| `ortam` | Sahne boyunca döngü (bina uğultusu, fırtına) | `@sahne … ortam=<kimlik>` | −26 LUFS |
| `muzik` | Sahne boyunca döngü, alçak | `@sahne … muzik=<kimlik>` | −24 LUFS |

Bütün sesler 44,1 kHz MP3 (iOS Ogg çalmıyor). Uygulamaya `composeResources/files/ses/<h>/<kimlik>.mp3` olarak girer.

### 3.1 Araçlar (2026-11-19 itibarıyla)

| Ne | Nasıl | Betik |
| --- | --- | --- |
| Sesli mesajlar (konuşma) | **Azure AI Speech**, her karaktere ayrı, duygu stilli bir ses; metin Türkçe | `azure_ses.py` |
| Melodi (müzik kutusu) | Notalar kodda yazılır, müzik kutusu tınısıyla kodla çalınır | `muzik_kutusu.py` |
| Mesajların kurgusu | Duraklar kısalır, telefon tınısı, müzik kutusu ve mırıltı karıştırılır | `sesli_mesaj.py` |
| Efekt ve ortam | **MOSS-SoundEffect v2.0** (yapay zekâ, yerel, Apache-2.0); resmî ayarlarla, işlemcide ses başına ~15 dk | `moss_uret.py` |
| Döngü müzikleri | **MOSS-SoundEffect v2.0** (2026-11-27'den beri; efekt ve ortamla aynı yol, tür "muzik") | `moss_uret.py` |
| Oyuna hazırlama | Ses yüksekliği, MP3, uygulamaya kopyalama | `ses_hazirla.py` |

Denenip bırakılanlar:

- Efekt ve ortamı kodla üretmek: insan "çok kötü" dedi.
- Azure'un Türkçe sesleri: duygusuz bulundu.
- Müziği ACE-Step 1.5 ile üretmek: sonuçlar beğenilmedi ("hiç gerilimli değil").
- VoxCPM2: kurulmadı.

Hepsinin nedeni `docs/karar-kaydi.md`'de.

Kurulumlar deponun **dışında**, `C:\ses-modelleri\` altında. Adım adım: `docs/ses-uretimi.md` §3. Gerekenler:

- Python 3.12 ve numpy.
- ffmpeg (`winget install Gyan.FFmpeg`).
- Efekt, ortam ve müzik için MOSS'un kendi sanal ortamı.

### 3.2 Sesli mesaj

1. **Metin:** senaryodaki `[ses …]` satırının yazılı hâliyle **birebir aynı**. Parantez içindeki not (fısıltı) okunmaz.
2. **Anahtar:** deponun kökündeki `.env` dosyası. Git'e girmez, sohbete yapıştırılmaz. İnsan kendisi yazar:
   ```
   AZURE_SPEECH_KEY=...
   AZURE_SPEECH_REGION=eastus
   ```
   Azure F0 katmanı ayda 500.000 karakter ücretsiz.
3. **Üret:** `azure_ses.py`'deki `SETLER`'e metni ve karakterin sesini ekle. Betiği **kendi terminalinde** çalıştır; anahtar ekrana
   yazılmaz:
   ```
   python -X utf8 tools/assetgen/scripts/azure_ses.py --sesler      # kullanılabilir sesler
   python -X utf8 tools/assetgen/scripts/azure_ses.py --dene son
   ```
   - Karakter sesleri: Selin `de-DE-Mia:MAI-Voice-2.1` whispering, Nermin `pt-BR-Luana:MAI-Voice-2.1` softvoice, Deniz
     `it-IT-Luca:MAI-Voice-2.1` fearful.
   - Bu çok dilli sesler Türkçe okur; Türkçe seslerde fısıltı ve korku stili yok.
   - MAI sesleri önizlemede: mağaza yayınından önce kullanım koşulları yeniden doğrulanır.
4. **Dinle ve seç:** çıktılar `C:\ses-modelleri\cikti\konusma\`. Seçileni `assets-src/_ham/<h>/ses/<kimlik>.wav`'a kopyala.
5. **Kur:** `sesli_mesaj.py`'deki `MESAJLAR`'a bir satır ekle. Yalnız konuşmaysa `konusma(...)`, karışık bir kayıtsa
   `b03`/`b06`/`b08` gibi kendi işlevi. Sonra:
   ```
   python tools/assetgen/scripts/sesli_mesaj.py
   ```
6. **Oyuna al:** §3.5.

### 3.3 Efekt ve ortam (MOSS-SoundEffect)

1. **İstem:** İngilizce, sonuna "No music, no voices." eklenir. Hazır istemler `moss_uret.py`'deki `ISTEMLER`'de (aynısı
   `docs/ses-uretimi.md` §2.2–2.3). Ortamda süre 30 sn; efektte ne gerekiyorsa.
2. **Üret** (MOSS'un sanal ortamıyla). Resmî ayarlar şart: 30 sn pencere, 50 adım, cfg 4. Pencereyi hız için kısaltmak sesi
   bozuyor (2026-11-19). İşlemcide ses başına ~15 dk.
   ```
   C:\ses-modelleri\MOSS-TTS\venv_moss\Scripts\python.exe tools/assetgen/scripts/moss_uret.py --eksikler --en-cok 1
   C:\ses-modelleri\MOSS-TTS\venv_moss\Scripts\python.exe tools/assetgen/scripts/moss_uret.py --kimlik kapi_tik --tohum 0 --adet 2
   ```
   - İlk komut listedeki sıradan, henüz üretilmemiş tek bir sesi üretir; bilgisayar kapanırsa aynı komutla kaldığı yerden sürer.
   - Çıktılar `C:\ses-modelleri\cikti\moss\<kimlik>\<kimlik>_t<tohum>.wav`. Her denemenin istemi ve tohumu `kayit.jsonl`'de;
     seçilen aynı tohumla yeniden üretilebilir.
   - Hızlı deneme için resmî sayfa: huggingface.co/spaces/OpenMOSS-Team/MOSS-SoundEffect-v2.0. Aynı modeli ekran kartında,
     saniyeler içinde çalıştırır; ama ücretsiz hesabın kotası günde ancak iki üretime yetiyor.
3. **Dinle ve seç.** Seçileni `assets-src/_ham/<h>/ses/<kimlik>.wav`'a kopyala.
4. **Oyuna al:** `ses_hazirla.py`'deki `SESLER` listesine `(hikâye, tür, kimlik, kaynak)` ekle, sonra §3.5.
   - Ortam ve müzik döngüde çalar. `ses_hazirla.py` sesin sonunu başına eşit güçle karıştırır (ortamda 2 sn, müzikte 4 sn).
     Dikişte tık olmaz, ses o kadar kısalır.

### 3.4 Müzik (MOSS) ve melodiler (kod)

- **Döngü müzikleri:** §3.3'teki gibi MOSS ile; `ISTEMLER`'de tür "muzik", süre 30 sn. İstemin sonuna "No music" yerine
  "No voices, no drums." eklenir. Melodisiz, karanlık, uğultulu dokularda iyi; melodili müzikte zayıf kalabilir.
  ```
  C:\ses-modelleri\MOSS-TTS\venv_moss\Scripts\python.exe tools/assetgen/scripts/moss_uret.py --kimlik gerilim_sessiz --eksikler
  ```
  İstemler `docs/ses-uretimi.md` §2.4'te. `ses_hazirla.py` müziği 4 sn'lik geçişle döngüye çevirir.
- **Hikâyenin parçası olan melodi** (Selim'in müzik kutusu gibi): notalar `muzik_kutusu.py`'deki `MELODILER`'de yazılır, kodla
  çalınır. Örnek, SoundFont ya da dış kayıt kullanılmaz, lisans sorunu yoktur. Aynı komut her bilgisayarda aynı dosyayı üretir:
  ```
  python tools/assetgen/scripts/muzik_kutusu.py --melodi c
  ```

### 3.5 Oyuna almak (insan "ekle" deyince)

```
python tools/assetgen/scripts/ses_hazirla.py --gom                     # SESLER listesindeki hepsi
python tools/assetgen/scripts/ses_hazirla.py --kimlik selin_b03_01 --gom
```

1. Betiğin yaptıkları:
   - Ses yüksekliği ölçülür (EBU R128) ve kazanç doğrusal uygulanır. Tepe −1 dBTP'yi aşacaksa hızlı bir sınırlayıcı girer.
     Sınırlayıcı konuşmada en çok 12 dB, efektte 3 dB, müzik ve ortamda 1 dB çalışır. Vuruş gibi ani sesler bu yüzden hedeften
     kısık kalır ama ezilmez.
   - 44,1 kHz MP3 üretilir: mesaj ve efekt mono 96 kbps, müzik ve ortam stereo 128 kbps.
   - Sonuç `assets-src/<h>/<tür>/<kimlik>.mp3`'e, `--gom` ile uygulamaya kopyalanır.
2. `docs/varliklar.md`'de durumu `uretildi` yap.
3. `lisanslar.csv`'ye iki satır ekle: `assets-src/...` ve `composeApp/...`. Her satırda kaynak (model ya da betik), lisans ve tarih
   olur.
4. `./gradlew :tools:storyc:run`, `:tools:storyc:oynat`, `./gradlew check`.

## 4. Depoya göndermek

1. Ana dalda (main) değil, ayrı bir dalda çalış (ör. `ses/oyuna-ilk-sesler`).
2. Commit: Conventional Commits + adım kimliği, ör. `feat(assets): ilk sesler oyunda [I3]`. Gizli anahtar asla (gitleaks commit
   öncesi tarar).
3. PR aç. GitHub'daki kontroller (gizli anahtar taraması, `./gradlew check`, Android derlemesi) geçince ana dala birleştir.
4. Görsel ve sesler Git LFS'te: başka bilgisayarda `git pull` ve `git lfs pull`.

## 5. Bu altyapıyla benzer bir oyun

Yeniden kullanılabilir olanlar, hikâyeden bağımsız:

| Parça | Ne işe yarar |
| --- | --- |
| `engine/` | Hikâye motoru: mesaj akışı, seçimler, bayraklar, güven, beklemeler, kayıt (saf Kotlin, Android/iOS/JVM) |
| `tools/storyc/` | `.numara` derleyicisi, denetleyici, otomatik oynatıcı, haritalar, paketleyici, denge simülasyonu |
| `composeApp/`, `platform/`, `data/` | Ekranlar, ses ve bildirim köprüleri, kayıt |
| `tools/assetgen/scripts/` | Görsel ve ses hazırlama betikleri (`gorsel_hazirla.py`, `ses_hazirla.py` hikâyeden bağımsız) |
| `docs/senaryo-formati.md`, `.claude/skills/senarist/` | Senaryo formatı ve senarist kuralları (türe göre uyarlanır) |
| `docs/stil-kilavuzu.md` | Görsel stil kuralları ve istem şablonu (yeni oyunun stiline göre yeniden yazılır) |

Değiştirilecek olanlar:

- `stories/` (bütün hikâyeler), `docs/varliklar.md`, `assets-src/`, `lisanslar.csv`.
- Uygulamadaki hikâye kartları (§1.3).
- Uygulama adı ve kimliği (`androidApp/`).
- Hikâyeye özel betik parçaları: `azure_ses.py`'deki setler ve karakter sesleri, `sesli_mesaj.py`'deki mesajlar,
  `muzik_kutusu.py`'deki melodi, `moss_uret.py`'deki istemler, `belge_ciz.py`'deki belgeler.

Sıra: önce `docs/proje-raporu.md`'yi yeni oyuna göre yaz, sonra §1 (hikâye), §2 (görsel), §3 (ses).
