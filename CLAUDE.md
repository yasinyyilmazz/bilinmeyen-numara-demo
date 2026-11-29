# Bilinmeyen Numara

Gerçek zamanlı mesajlaşmayla ilerleyen interaktif hikâye oyunu.
Kotlin + Compose Multiplatform (Android önce, sonra iOS). Oyun motoru yok.
Tam şartname: docs/proje-raporu.md — önce "Yapay zekâ ajanı için kılavuz" bölümünü oku.
Sıradaki iş: docs/ilerleme.md · Görsel üretimi: docs/gorsel-uretimi.md · Ses üretimi: docs/ses-uretimi.md
Nasıl yapılır (senaryo, görsel, ses; yeni hikâye ya da benzer oyun): docs/icerik-uretim-rehberi.md — yöntem değişince bu da güncellenir.

## Komutlar
- Android derleme: ./gradlew :androidApp:assembleDebug
- Motor testleri: ./gradlew :engine:jvmTest
- Tüm kontroller: ./gradlew check
- Senaryoları derle ve doğrula: ./gradlew :tools:storyc:run
- Senaryoları bütün yollarıyla otomatik oynat (sonlar, gösterilmeyen satırlar): ./gradlew :tools:storyc:oynat
- Dallanma haritaları (docs/haritalar/): ./gradlew :tools:storyc:haritalar
- Paketler ve manifest (build/paketler/): ./gradlew :tools:storyc:paketle

## Proje yapısı
- androidApp/ — Android uygulama kabuğu (AGP 9: KMP modülünden ayrı uygulama modülü)
- composeApp/ — paylaşılan ekranlar (Compose Multiplatform)
- engine/ — hikâye motoru (saf Kotlin; android, jvm, ios hedefleri)
- content/, data/, platform/ — içerik, kayıt, platform köprüleri
- tools/storyc, tools/assetgen — geliştirici araçları (JVM)
- stories/ — senaryolar; assets-src/ — üretilen görsel/ses (Git LFS)

## Kurallar
- Her seferinde tek adım (adım ID'si raporda). Kabul kriteri sağlanmadan geçme.
- Commit: Conventional Commits + adım ID'si, örn. feat(engine): bekleme zamanlayıcısı [D4]
- Gizli anahtar asla commit edilmez (.env, local.properties, *.jks, google-services.json).
- Testleri silerek ya da kapatarak build yeşillenmez.
- Kütüphane sürümü hafızadan yazılmaz; güncel kararlı sürüm doğrulanır (gradle/libs.versions.toml).
- Motor saate/rastgeleliğe doğrudan erişmez (Clock, Random enjekte edilir).
- Platform kodu sadece platform/ modülünde, expect/actual ile.
- Kullanıcıya görünen metin koda gömülmez (Compose Resources).
- Karar değişikliği: önce insana sor, sonra docs/karar-kaydi.md.
- Hikâye: senarist skill'i, 9+ kuralları, gerçek telefon numarası yok.
- Hikâyeler kesin değil: insan ileride "bu senaryoda şunu değiştir" diyebilir. Hikâyeye özel hiçbir şey koda gömülmez, her şey stories/ içeriğinden gelir. Değişiklik senarist skill'iyle yapılır, storyc ve oynat'tan hatasız geçer, karar-kaydi.md'ye yazılır; içerik değişince oyuncu kayıtları bozulmaz.
- Lisans: yazı tipi, görsel, ses, müzik, kütüphane sadece ticari kullanıma açık lisansla (OFL, Apache 2.0, MIT, CC0, CC BY; NC ya da "kişisel kullanım" asla). Seçimi ajan yapar, gerekçesini söyler; her dış varlık lisanslar.csv'ye yazılır.
