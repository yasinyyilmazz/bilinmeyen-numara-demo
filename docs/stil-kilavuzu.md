# Stil kılavuzu (I1)

> Durum: ONAYLANDI (2026-11-12). İnsan, Gece 03.12'nin beş deneme görselini onayladı (aşağıda "Onaylı örnekler"):
> "görselleri üretebiliyoruz, görselle ilgili sıkıntımız kalmadı". Kabul kriteri: 3 deneme sahnesi insan onaylı.

Bütün görseller bu kılavuzla üretilir. Amaç: üç hikâyenin her biri kendi içinde tek elden çıkmış gibi görünsün, oyun
bütünüyle tanınır bir dil konuşsun ve hiçbir görsel ticari kullanımda sorun çıkarmasın.

## 1. Araç ve lisans

| | |
| --- | --- |
| Şu anki araç | ChatGPT görsel üretimi (OpenAI), insan tarayıcıda üretir. Bir hikâyenin görselleri **aynı sohbette** üretilir (stil tutarlılığı). |
| Yerel üretim (denendi, **kullanılmaz**) | FLUX.1 [schnell] + ComfyUI 2026-11-12'de denendi, ChatGPT'nin gerisinde kaldı; insan kararıyla bırakıldı, betiği, istemleri ve deneme görselleri 2026-11-15'te silindi (`docs/karar-kaydi.md`). |
| Otomasyon (sonra) | FLUX.2 [pro] (Black Forest Labs API) ya da OpenAI görsel API'si; anahtar yalnız yerel `.env`'de. Karar: I2 otomasyonu başlarken. |
| Ticari kullanım | OpenAI koşulları çıktının haklarını kullanıcıya devreder; BFL API "tam ticari kullanım hakkı" verir. Başka araç ancak ücretli planının ticari kullanım izni doğrulanınca. |
| Kayıt | Her görsel `lisanslar.csv`'ye yazılır (araç, istem kaynağı, tarih); `tools/assetgen/scripts/gorsel_hazirla.py` bunu kendisi yapar. |

Yasaklar (istemde de, görselde de):
- Gerçek bir sanatçının, stüdyonun ya da eserin adı; "… tarzında" ifadesi.
- Gerçek marka, logo, tabela, plaka, okunabilir yazı ya da rakam (hikâyenin istediği tek rakam hariç, ör. kapıdaki 9).
- İnsan yüzü. İnsan gerekirse silüet, sırt, el değil; çoğu görselde hiç insan yok (rapor: yüz göstermemek korkuyu artırır ve
  karakter tutarlılığı sorununu ortadan kaldırır).
- 9+ kuralları: kan, yara, ceset, silah, şiddet yok; tehlike sezdirilir.

## 2. Ortak dil

- **Teknik:** Boyamaya yakın dijital illüstrasyon, yumuşak ve görünür fırça dokusu, bilerek az detay; sakin bir çizgi roman karesi gibi.
- **Işık:** Tek bir sıcak kaynak (sokak lambası, kapı altı, lamba) ve geniş karanlık; en parlak nokta hikâyenin ipucudur.
- **Ruh hâli:** Sessiz, yalnız, tedirgin; ürkütücü ama asla kanlı ya da şiddetli değil.
- **Yerleşim:** Metin ekranın altında okunur; dikey görsellerde alt üçte bir karanlık ve sakin kalır.

## 3. Hikâye paletleri

| Hikâye | Palet | Doku |
| --- | --- | --- |
| Gece 03.12 | Koyu lacivert ve mavi-siyah gölgeler, soğuk gri; tek sıcak vurgu **sokak lambası turuncusu** (uygulamadaki vurgu `#F2A33A`) | Eski apartman: iki tonlu boyalı duvar (üst gri-mavi, alt koyu lacivert), dökülen boya, taş zemin |
| Kayıp Sinyal | **Soğuk mavi** ağırlıklı; tek sıcak vurgu uzaktaki küçük ışıklar ve telefon ekranı | Dağ, orman, kayalık; sis ve rüzgâr; insan yapısı az |
| Ayla, 1998 | **Sepya** ve soluk renkler; **eski video kaseti** dokusu (hafif şerit, renk kayması) | 1998 Türkiye'si: tüplü televizyon, sabit telefon, gazete; geçmiş sahnelerinde sıcak, bugünkülerde soğuk |

## 4. Görsel türleri

| Tür (varlık listesi) | Oran ve ölçü (oyunda) | Kompozisyon kuralı |
| --- | --- | --- |
| Sahne (`gorsel`, `@sahne`) | Dikey 9:16 üretilir → 1080×2340 | Önemli ayrıntı üst yarıda; alt üçte bir karanlık ve boş (mesajlar) |
| Fotoğraf (`gorsel`, `[foto …]`, `@delil`) | 3:4 üretilir ya da 9:16'dan kırpılır → 1080×1440 | Karakterin aceleyle çektiği telefon fotoğrafı gibi: hafif eğik, gren, flaşsız; **delil ayrıntısı net seçilir**, gölgede kalmaz |
| Telefon anı odası (`oda`) | Dikey 9:16 → 1080×2340 | Ortası telefonun arkasında kalır: **orta boş**; lamba üst kenarda, pencere bir kenarda, **aralık kapı diğer kenarda** (uygulama gölgeyi aralığa çizer). Oyuncunun odası: kimliğini ima eden eşya yok |
| Kapak (`gorsel` `kapak`) | Yatay 3:2 üretilir → 1600×1000 (16:10) | Hikâyenin tek karede özeti; **sol alt çeyrek boş** (başlık oraya yazılır); görselde yazı yok |
| Arşiv / küpür (`galeri`) | 3:4 → 1080×1440 | Yalnız kâğıt dokusu ve fotoğraf; gazete metni **kodla** basılır (yapay zekâ Türkçe metni bozar) |

Belgeler, apartman grubu ekran görüntüleri ve küpürlerdeki metin hiçbir zaman görsele ürettirilmez: arka planı görsel aracı,
metni uygulama ya da `assetgen` basar.

## 5. İstem şablonu

İstemler İngilizce yazılır (araçlar İngilizceyle daha tutarlı). Bir hikâyenin ilk görselinde stil tam yazılır; aynı sohbetteki
sonraki görsellere "Same painterly style, palette and brushwork as the previous images" ile başlanır.

```
Painterly digital illustration with soft, visible brush strokes and deliberately minimal detail, like a quiet panel from a
moody graphic novel. Scene: <YER, SAAT, HİKÂYE ANI>. <ANA NESNELER VE YERLERİ>. <TEK SICAK IŞIK KAYNAĞI VE NEREYE DÜŞTÜĞÜ>.
Color palette: <HİKÂYE PALETİ (§3)>; <EN PARLAK NOKTA>. Mood: <DUYGU>; unsettling but not gory or violent.
Composition: <TÜRÜN KURALI (§4)>. No people, no faces, no hands, no silhouettes, no readable text, letters or numbers
<İSTİSNA VARSA>, no watermark, no logo.
```

## 6. Süreç

1. Senaryo onaylanır; bölümün kullandığı görseller `docs/varliklar.md`'de `planlandi` olarak yazılıdır.
2. İstem bu şablonla yazılır; görsel üretilir ve insan onaylar.
3. `python tools/assetgen/scripts/gorsel_hazirla.py --hikaye <h> --tur <sahne|foto|oda|kapak> --kimlik <k> --kaynak <dosya> [--yatay 0..1] [--dikey 0..1] --gom`
   - Kırpma penceresi `--yatay`/`--dikey` ile önemli ayrıntı kadrajda kalacak şekilde kaydırılır.
   - Araç: orijinali `assets-src/_ham/`'a, WebP'yi `assets-src/<h>/<tür>/`'e (Git LFS) ve `--gom` ile uygulamaya koyar; 300 KB
     sınırını denetler; `lisanslar.csv`'yi yazar. `--onizleme build/gorsel-deneme` ile kırpılmış hâli görülür.
4. Önizlemeden ölçülür ve varlık listesine yazılır: delil bölgesi `alan=x,y,genişlik,yükseklik`, telefon anı odasında kapı aralığı
   `kapi=…` (görselin oranı olarak). Durum `uretildi` olur.
5. `./gradlew :tools:storyc:gomuluHikayeler` (gömülü bölümler) ve `./gradlew check`.

## 7. Onaylı örnekler (Gece 03.12, S1 B01)

Ham dosyalar `assets-src/_ham/gece0312/`; oyundaki hâlleri `assets-src/gece0312/`. Yeni Gece 03.12 görselleri bunlara referans
olarak üretilir.

| Kimlik | Tür | Ne gösteriyor |
| --- | --- | --- |
| `merdiven_gece` | sahne | 5. kat sahanlığı: kapıda 9, kapı altından turuncu ışık, sağda sayaç, solda karanlığa inen merdiven |
| `selin_oda_gece` | sahne | Selin'in odası yataktan: çatlak tavan, sönük lamba, masada çizimler, yorganda parlayan telefon |
| `kapi_alti` | fotoğraf (delil) | Kapının alt yarısı ve altından sızan ışık; sağ üstte net seçilen elektrik sayacı |
| `oda_karanlik` | oda | Oyuncunun odası: üstte lamba, ortası boş, sağ kenarda aralık kapı |
| `kapak` | kapak | Defne Apartmanı gece: en üst katta sıcak ışık, altında telefon ışığı, sağda sokak lambası, sol alt karanlık |
