# Senaryo formatı (.numara) — sürüm 1

> Durum: ONAYLANDI (2026-11-11, C1). Bu belge, senarist skill'indeki taslak formatın yerine geçer.

Bilinmeyen Numara'nın bütün bölümleri `.numara` uzantılı düz metin dosyalarıyla yazılır. Bir dosya bir bölümdür. `tools/storyc` bu dosyaları okuyup doğrular ve uygulamanın oynattığı JSON'a çevirir. Bu belge formatın tek kaynağıdır: derleyici, doğrulayıcı, motor ve senarist skill'i buna uyar.

## 1. Temel fikir

- Dosya yukarıdan aşağı okunur; mesajlar yazıldıkları sırayla gelir.
- Akış **etiketlerle** (`== ad`) bölümlere ayrılır. Seçimler ve atlamalar etiketlere gider.
- Bir etiket bölümü **kendiliğinden bir sonrakine akmaz**: her bölüm bir seçimle, bir atlamayla (`@git`) ya da bir bitişle (`@bolum_sonu`, `@son`) kapanmak zorundadır. Bu kural, yanlışlıkla başka bir dala akmayı önler.
- Satır başındaki ilk karakter satırın türünü belirler. Boş satırlar yok sayılır.

| Satır | Türü |
| --- | --- |
| `# ...` | Yorum (yazara not; oyuncu görmez) |
| `@komut ...` | Komut |
| `== ad` | Etiket (dalın başlangıcı) |
| `? metin -> hedef` | Seçenek |
| `Ad: metin` | Mesaj |

## 2. Dosya başlığı

Her dosya başlık komutlarıyla başlar; başlık bitmeden mesaj ya da etiket gelemez.

```
@hikaye gece0312
@sezon 1
@bolum 1
@baslik Ayak sesleri
@karakter Selin sahip
@karakter Nermin
```

| Komut | Zorunlu | Anlamı |
| --- | --- | --- |
| `@hikaye <id>` | Evet | `stories/` altındaki klasör adı. Küçük harf, rakam, alt çizgi. |
| `@sezon <n>` | Evet | 1'den başlar. |
| `@bolum <n>` | Evet | Sezon içinde 1'den başlar. Dosya `stories/` altındaysa yolu `stories/<hikaye>/s<sezon>/b<nn>.numara` ile tutarlı olmalı (`nn` iki haneli: `b01`). |
| `@baslik <metin>` | Evet | Oyuncunun gördüğü bölüm adı. |
| `@karakter <Ad> [sahip] [ascii]` | En az 1 | Bu bölümde mesaj yazan karakter. `sahip`: numaranın sahibi (tam olarak bir karakter); güven puanı ona aittir. `ascii`: bu karakterin mesajlarında Türkçe karakter (ı, ş, ğ, ü, ö, ç, İ) kullanılmaz (Ayla'nın 1998 telefonu). |
| `@ozellik sarj [baslangic=<0-100>]` | Hayır | Hikâyede şarj mekaniği var (Kayıp Sinyal). Şarj kullanan her bölümün başlığında yazılır; `baslangic` sadece sezonun ilk bölümünde verilir, sonraki bölümler kaldığı yerden devam eder. |

`Sen` adı ayrılmıştır: oyuncunun kendi mesajlarıdır ve `@karakter` ile tanımlanmaz.

## 3. Mesajlar

```
Selin: orada mısın
Selin: [foto kapi_alti] bak bu sabah çektim
Selin: [ses selin_b01_01] dinle… ileri… geri…
Sen: buradayım
```

- `Ad:` bir `@karakter` adı ya da `Sen` olmalı. Ad ile `:` arasında boşluk olmaz, `:` sonrasında bir boşluk olur.
- Metin en fazla **200 karakter** (aşarsa uyarı). Uzun düşünce birden fazla mesaja bölünür.
- **Ekler** metnin başında köşeli parantezle verilir; mesajda en fazla bir ek olur:
    - `[foto <gorsel_id>]` — fotoğraf. Ardından gelen metin fotoğrafın altındaki yazıdır (boş olabilir).
    - `[ses <ses_id>]` — sesli mesaj. Ardından gelen metin sesin **yazılı hâlidir ve zorunludur** (erişilebilirlik).
- "Yazıyor…" süresi motor tarafından mesaj uzunluğundan hesaplanır; yazar belirlemez. Dramatik bir sessizlik gerekiyorsa `@duraklat` kullanılır.
- `Sen:` mesajları oyuncunun seçmediği, hikâyenin onun adına gönderdiği mesajlardır. Seyrek kullanılır; seçimden sonra seçilen metin zaten oyuncunun mesajı olarak gösterilir.

## 4. Seçimler

```
? Kimsin? -> kimsin
? Yanlış numara. -> yanlis [guven -1]
? Sana inanıyorum. -> inandi [bayrak inandi] [guven +1]
? Polisi ara. -> polis (eger !polisi_aradi)
```

- Art arda gelen `?` satırları bir **seçim grubudur**. Grup 2 ya da 3 seçenekten oluşur.
- Bir seçim grubu bulunduğu etiket bölümünü kapatır; grubun altına başka satır yazılmaz.
- Seçenek metni en fazla **40 karakter**dir ve oyuncunun ağzından yazılır.
- `-> hedef` zorunludur; hedef aynı dosyadaki bir etikettir.
- **Etkiler** (isteğe bağlı, sırası önemsiz), seçenek seçilince uygulanır:
    - `[guven +n]` / `[guven -n]` — sahibin güven puanı (0–10 arasında kırpılır).
    - `[bayrak ad]` — bayrağı açar. `[bayrak -ad]` — bayrağı kapatır.
- **Koşul** (isteğe bağlı): `(eger <koşul>)` — koşul sağlanmazsa seçenek gösterilmez. Gruptaki seçeneklerden en az biri her durumda görünür olmalıdır (doğrulayıcı kontrol eder).
- Her seçim grubu otomatik bir kimlik alır: `<etiket>#<sıra>` (etiketsiz giriş bölümü için `giris#<sıra>`). Seçim istatistikleri ("Oyuncuların %38'i…") bu kimlikle tutulur. Bir etiketin içindeki seçim grubunu sonradan taşımak istatistiği sıfırlar; yayından sonra dikkat edilir.

## 5. Etiketler ve akış

```
== kimsin
Selin: adım selin
@git ses

== ses
...
```

- `== ad` yeni bir etiket bölümü başlatır. Ad: küçük harf, rakam ve alt çizgi; dosya içinde benzersiz.
- Dosyanın ilk etiketten önceki kısmı **giriş** bölümüdür ve bölüm oradan başlar.
- Bir etiket bölümünün son satırı şunlardan biri olmak zorundadır: seçim grubu, `@git`, `@bolum_sonu`, `@son`.
- Ulaşılamayan etiket (hiçbir yerden gidilmeyen) hatadır.

## 6. Koşullar

Koşullar `@eger` komutunda ve seçeneklerin `(eger ...)` kısmında aynı biçimde yazılır:

```
polisi_aradi
!polisi_aradi
guven >= 6
sarj < 10
onceki_son == c
kutuyu_acti ve guven >= 7
!inandi veya guven <= 3
```

- Bayrak adı tek başına "açık mı" demektir; `!` önüne gelirse "kapalı mı".
- Karşılaştırmalar: `guven` ve `sarj` için `<`, `<=`, `>`, `>=`, `==`, `!=` ile tam sayı.
- `onceki_son == <son_id>`: bir önceki sezonda alınan son. Sadece sezonların ilk bölümünde kullanılır.
- `ve` / `veya` ile birleştirilir; `ve` önceliklidir. Parantez yoktur: karmaşık koşul gerekiyorsa ara bir etiketle iki adımda yazılır.
- Bayraklar **hikâye düzeyindedir**: bir bölümde açılan bayrak sonraki bölümlerde ve sezonlarda geçerlidir. Bir bayrak, kullanıldığı ilk dosyada açılmadan önce sorgulanırsa doğrulayıcı uyarı verir (yazım hatası olabilir).

## 7. Komutlar

### Akış

| Komut | Örnek | Anlamı |
| --- | --- | --- |
| `@git <etiket>` | `@git ses` | O etikete atlar. Bölümü kapatır. |
| `@eger <koşul> -> <etiket>` | `@eger polisi_aradi -> polis_sahnesi` | Koşul doğruysa atlar, değilse alttaki satırdan devam eder. |
| `@bolum_sonu` | `@bolum_sonu` | Bölüm biter (cliffhanger burada). Sezon finali dışındaki bölümler böyle biter. |
| `@son <son_id>` | `@son a` | Sezon finali; oyuncunun aldığı son kaydedilir. Sadece sezonun son bölümünde, en az iki farklı `@son` olur. `son_id`: küçük harf/rakam. |

### Zaman

| Komut | Örnek | Anlamı |
| --- | --- | --- |
| `@bekle <süre> "<bildirim>"` | `@bekle 5dk "Selin 5 dakika sonra yazacak"` | Gerçek zamanlı bekleme. Süre: `sn`, `dk`, `sa` (örn. `30sn`, `5dk`, `2sa`); en az 30sn, en fazla 4sa. Bildirim metni zorunlu, en fazla 80 karakter. Gece sessiz saatlerine denk gelirse motor bildirimi sabaha kaydırır. Oyuncu anahtar, reklam ya da Kulüp ile atlayabilir. |
| `@bekle <SS:DD> "<bildirim>"` | `@bekle 21:00 "Ayla yazdı"` | Belirli bir saate kadar bekler (bir sonraki o saate). "Gerçek saat modu" kapalıyken motor bunu en fazla 4 saatlik normal beklemeye çevirir. |
| `@duraklat <süre>` | `@duraklat 3sn` | Bildirimsiz kısa sessizlik; en fazla 10sn. Gerilim için. |
| `@gecikme <süre> -> <etiket>` | `@gecikme 3sa -> merak_etti` | Hemen altındaki seçim grubuna bağlıdır: oyuncu bu süre içinde seçim yapmazsa etikete gidilir. Oyuncunun cevapsız kalmasına karakterin tepki vermesi için. |

### Sahne, ses ve efekt

| Komut | Örnek | Anlamı |
| --- | --- | --- |
| `@sahne <gorsel_id> [muzik=<id>] [ortam=<id>]` | `@sahne koridor_gece muzik=gerilim_1 ortam=yagmur` | Sahne moduna geçer ya da sahneyi değiştirir. Müzik/ortam verilmezse öncekiler sürer. Her dosyanın girişinde bir `@sahne` olmalıdır. |
| `@telefon_ani <oda_id>` | `@telefon_ani oda_karanlik` | Kamera geri çekilir, oyun içi telefon görünümüne geçilir. Bir sonraki `@sahne` ile sahne moduna dönülür. |
| `@muzik <id>` / `@muzik dur` | `@muzik dur` | Müziği değiştirir ya da durdurur. |
| `@ses <ses_id>` | `@ses kapi_gicirti` | Tek seferlik efekt sesi (sesli mesaj değil). |
| `@efekt <ad>` | `@efekt glitch` | Görsel/dokunsal efekt: `titresim`, `glitch`, `sallanti`, `isik_soner`, `isik_yanar`. "Efektleri azalt" ayarı açıksa titreşim dışındakiler gösterilmez. |

### Oyun durumu

| Komut | Örnek | Anlamı |
| --- | --- | --- |
| `@bayrak <ad>` / `@bayrak -<ad>` | `@bayrak kutuyu_acti` | Bayrağı açar / kapatır. |
| `@guven +n` / `@guven -n` | `@guven -2` | Sahibin güven puanını değiştirir (0–10). |
| `@sarj -n` / `@sarj +n` | `@sarj -1` | Şarjı değiştirir (sadece `@ozellik sarj` olan hikâyelerde). Şarj 0'a düşerse motor bölümün kalanını bir sonraki sabah 08:00'e erteler. |

### Hikâyeye özel mekanikler

| Komut | Örnek | Anlamı |
| --- | --- | --- |
| `@delil <foto_id> ipucu=<bolge_id> -> <etiket>` | `@delil kapi_alti ipucu=sayac -> sayac_buldu` | Oyuncu fotoğrafta bir yere dokunur. Doğru bölgeye dokunursa etikete gider; yanlış yere dokunur ya da vazgeçerse alttan devam eder. Bölge koordinatları varlık listesinde (`docs/varliklar.md`, C4) tanımlıdır: `bolge` satırının not sütununda `alan=x,y,genişlik,yükseklik`. Koordinatsız delil yayına çıkamaz. |
| `@galeri <oge_id> <durum_id>` | `@galeri kayip_haberi liste_cumlesi` | Oyun içi galeri/Arşiv'deki bir öğeyi yeni hâline geçirir (Ayla hikâyesi). Oyuncu bir sonraki açışında değişimi görür. |

## 8. Doğrulama kuralları (storyc)

**Hata** (derleme durur):

1. Başlık komutları eksik ya da hatalı; `stories/` altındaki bir dosyanın yolu `@hikaye`/`@sezon`/`@bolum` ile uyuşmuyor.
2. Tanımsız karakter adı; `sahip` sayısı 1 değil.
3. Tanımsız ya da tekrar eden etiket; `-> hedef` / `@git` hedefi yok.
4. Bir etiket bölümü kapanmadan bitiyor (bölüm başka bir bölüme akıyor).
5. Ulaşılamayan etiket.
6. Seçim grubunda 2'den az ya da 3'ten fazla seçenek; seçenek metni 40 karakteri aşıyor; bütün seçenekleri koşullu ve hepsinin aynı anda gizlenebildiği bir grup.
7. `[ses]` ekinden sonra yazılı metin yok.
8. `@bekle` süresi sınır dışında ya da bildirim metni yok; `@duraklat` 10sn'yi aşıyor.
9. `@gecikme` altında seçim grubu yok.
10. `@son` sezon finali olmayan bölümde; finalde 2'den az farklı son; finalde `@bolum_sonu` kullanılmış (finalin her yolu bir `@son` ile biter). Hangi bölümün final olduğu sezon planı dosyasından (`sezon-<n>.md`, bölüm sayısı) okunur.
11. `@sarj` ama bölüm başlığında `@ozellik sarj` yok.
12. Girişte `@sahne` yok.
13. Bilinmeyen komut, bilinmeyen efekt adı, sözdizimi hatası.
14. Görünür metinde maskesiz telefon numarası (10 ya da daha fazla ardışık rakam).
15. `ascii` karakterin mesajında Türkçe karakter.

**Uyarı** (derleme sürer, rapor edilir):

1. Mesaj 200 karakteri aşıyor.
2. Bölümde 60'tan az ya da 120'den fazla mesaj; 3'ten az ya da 5'ten fazla seçim grubu; hiç `@bekle` ya da hiç `@telefon_ani` yok; 3'ten fazla `@bekle`.
3. Bayrak açılmadan sorgulanıyor (o ana kadar derlenen bölümlerde hiç açılmamış).
4. Varlık listesinde olmayan görsel, ses ya da müzik kimliği (C4'ten sonra hataya dönüşür).

Her hata ve uyarı dosya adı ve satır numarasıyla bildirilir: `gece0312/s1/b01.numara:42: hata: 'kimsn' etiketi tanımlı değil`.

## 9. Derleme çıktısı

`storyc`, her bölüm için bir JSON dosyası üretir: başlık bilgileri, karakterler, düğüm listesi (her mesaj, komut ve seçim bir düğüm) ve etiket→düğüm eşlemesi. JSON şemasının kesin tanımı C2'de `engine` modülündeki Kotlin veri modeliyle yapılır; bu belge yazarın gördüğü formatı tanımlar.

## 10. Taslak formattan farklar

Senarist skill'indeki ilk taslağa göre:

- Dosya başlığı yorum satırı yerine `@hikaye`, `@sezon`, `@bolum`, `@baslik`, `@karakter` komutlarıyla yazılır.
- Etiket bölümlerinin açıkça kapanma zorunluluğu eklendi.
- Seçeneklere koşul `(eger ...)` eklendi.
- Yeni komutlar: `@bekle <SS:DD>`, `@duraklat`, `@muzik`, `@ses`, `@efekt`, `@guven`, `@sarj`, `@galeri`, `@son`, `@ozellik`.
- `Sen:` ayrılmış adı eklendi.

## 11. Tam örnek

Bütün komutları kullanan küçük bir örnek: [`docs/ornekler/ornek.numara`](ornekler/ornek.numara). Gerçek bir hikâyenin parçası değildir; derleyici ve motor testlerinde kullanılır.

Bu dosya doğrulamadan **hatasız** geçmeli ve tam olarak şu iki uyarıyı vermelidir (bilerek kısa tutuldu): mesaj sayısı 60'ın altında, seçim grubu sayısı 3'ün altında. `@son` ve `onceki_son` sadece finalde ve sezon açılışında kullanılabildiği için örnekleri yukarıdaki tablolardadır.
