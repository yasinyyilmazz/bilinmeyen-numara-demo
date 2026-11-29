# Bilinmeyen Numara

Gerçek zamanlı mesajlaşmayla ilerleyen, gerilim ve gizem türünde interaktif hikâye oyunu (Android ve iOS). Kişisel proje, henüz yayınlanmadı.

Bu depo, özel geliştirme deposunun kod ağırlıklı herkese açık bir kopyasıdır. Hikâye içerikleri (senaryolar, derlenmiş bölümler, görseller, sesler) ve iç planlama belgeleri bu kopyada yer almaz; bu yüzden proje bu haliyle oynanabilir bir oyun olarak derlenmez.

## In English

**Bilinmeyen Numara** ("Unknown Number") is a mobile mystery and thriller story game played through real-time text messages from unknown numbers. It is a personal project and has not been released yet.

This is a code-focused public snapshot of a private repository. Story content (scripts, compiled episodes, images, audio) and internal planning documents are not included, so the project does not build into a playable game from this snapshot.

What is in this repository:

- **Kotlin + Compose Multiplatform app** for Android and iOS, with its own story engine and no game engine. Modules: `engine`, `content`, `data`, `platform`, `composeApp`, `androidApp`.
- **`.numara` script language and the `storyc` compiler** (`tools/storyc`): compiles episodes, validates them and auto-plays every path (choices, evidence, timeouts) to catch dead ends and lines that are never shown. The format is described in `docs/senaryo-formati.md`.
- **AI content pipeline** (`tools/assetgen`): scripts for generating voice messages with Azure AI Speech and sound effects and music with local generative models (MOSS-SoundEffect, ACE-Step), and for cropping images and normalising audio.
- **Built with Claude Code:** agent rules in `CLAUDE.md` and a custom scriptwriting skill in `.claude/skills/senarist`. I direct the agent, review what it produces and let tests and CI decide what gets merged.

## Rehberler

- İçerik üretim rehberi: [docs/icerik-uretim-rehberi.md](docs/icerik-uretim-rehberi.md)
- Senaryo formatı (`.numara`): [docs/senaryo-formati.md](docs/senaryo-formati.md)
- Senarist kuralları: [.claude/skills/senarist/SKILL.md](.claude/skills/senarist/SKILL.md)
- Görsel stil kılavuzu: [docs/stil-kilavuzu.md](docs/stil-kilavuzu.md)
- Yapay zekâ ajanı kuralları: [CLAUDE.md](CLAUDE.md)

## Lisans

Tüm hakları saklıdır. Bu depo incelenmek için herkese açık paylaşılmıştır; izinsiz kopyalanamaz, dağıtılamaz.
