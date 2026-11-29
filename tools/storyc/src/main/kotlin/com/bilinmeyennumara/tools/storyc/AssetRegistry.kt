package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Region

/** Bölümde kullanılan bir görsel, ses ya da müzik. Türler docs/varliklar.md'deki "tür" sütunuyla aynıdır. */
data class AssetRef(val type: String, val id: String, val line: Int)

/**
 * docs/varliklar.md: projedeki bütün görsel, ses ve müziklerin listesi (biçim o dosyanın başında anlatılır).
 * Satır biçimi: `| <hikaye> | <tür> | <kimlik> | <durum> | <not> |`. Hikâye sütunu `*` ise varlık bütün hikâyelerde geçerlidir.
 */
class AssetRegistry(
    private val entries: Set<Triple<String, String, String>>,
    private val regions: Map<Triple<String, String, String>, Region> = emptyMap(),
    private val descriptions: Map<Triple<String, String, String>, String> = emptyMap(),
    private val doors: Map<Triple<String, String, String>, Region> = emptyMap(),
) {
    fun contains(storyId: String, type: String, id: String): Boolean =
        Triple(storyId, type, id) in entries || Triple("*", type, id) in entries

    /** Delil bölgesinin (`foto/bölge`) fotoğraftaki yeri; not sütununda `alan=x,y,genişlik,yükseklik` yoksa null. */
    fun region(storyId: String, id: String): Region? = regions[Triple(storyId, "bolge", id)] ?: regions[Triple("*", "bolge", id)]

    /** Görselin, delil bölgesinin ya da galeri durumunun betimlemesi (E9); not sütununda `betimleme="…"` yoksa null. */
    fun description(storyId: String, type: String, id: String): String? =
        descriptions[Triple(storyId, type, id)] ?: descriptions[Triple("*", type, id)]

    /** Telefon anı odasının görselindeki kapı aralığı (I2); `oda` satırının not sütununda `kapi=x,y,genişlik,yükseklik` yoksa null. */
    fun door(storyId: String, id: String): Region? = doors[Triple(storyId, "oda", id)] ?: doors[Triple("*", "oda", id)]

    companion object {
        val TYPES = setOf("gorsel", "oda", "ses", "muzik", "ortam", "efekt", "bolge", "galeri")

        fun parse(text: String): AssetRegistry {
            val rows =
                text
                    .lines()
                    .map { line -> line.trim().trim('|').split('|').map { it.trim() } }
                    .filter { cells -> cells.size >= MIN_CELLS && cells[1] in TYPES }
            val regions =
                rows
                    .filter { it[1] == "bolge" }
                    .mapNotNull { cells ->
                        regionOf(cells.getOrNull(NOTE_CELL).orEmpty())?.let { Triple(cells[0], cells[1], cells[2]) to it }
                    }
                    .toMap()
            val descriptions =
                rows
                    .mapNotNull { cells ->
                        descriptionOf(cells.getOrNull(NOTE_CELL).orEmpty())?.let { Triple(cells[0], cells[1], cells[2]) to it }
                    }
                    .toMap()
            val doors =
                rows
                    .filter { it[1] == "oda" }
                    .mapNotNull { cells ->
                        rectOf(DOOR, cells.getOrNull(NOTE_CELL).orEmpty())?.let { Triple(cells[0], cells[1], cells[2]) to it }
                    }
                    .toMap()
            return AssetRegistry(rows.map { cells -> Triple(cells[0], cells[1], cells[2]) }.toSet(), regions, descriptions, doors)
        }

        /** Not sütunundaki `betimleme="…"` (tırnak içinde; virgül ve Türkçe karakter serbest, `|` ve `"` olamaz). */
        private fun descriptionOf(note: String): String? = DESCRIPTION.find(note)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

        /** Not sütunundaki `alan=0.62,0.71,0.12,0.08` (fotoğrafın oranı olarak sol üst x, y, genişlik, yükseklik). */
        private fun regionOf(note: String): Region? = rectOf(REGION, note)

        /** `ad=x,y,genişlik,yükseklik` (görselin oranı olarak). */
        private fun rectOf(pattern: Regex, note: String): Region? {
            val m = pattern.find(note) ?: return null
            val v = m.groupValues.drop(1).map { it.toFloat() }
            return Region(x = v[0], y = v[1], width = v[2], height = v[3])
        }

        private val REGION = Regex("alan=([0-9.]+),([0-9.]+),([0-9.]+),([0-9.]+)")
        private val DOOR = Regex("kapi=([0-9.]+),([0-9.]+),([0-9.]+),([0-9.]+)")
        private val DESCRIPTION = Regex("betimleme=\"([^\"]*)\"")

        /** Betimlemenin en fazla uzunluğu (ekran okuyucu; E9 §6). */
        const val MAX_DESCRIPTION = 300
        private const val MIN_CELLS = 3
        private const val NOTE_CELL = 4

        /** Bir bölümün kullandığı bütün varlıklar. Delil bölgeleri `foto/bölge`, galeri durumları `öğe/durum` biçimindedir. */
        fun referencesOf(episode: CompiledEpisode): List<AssetRef> = episode.nodes.flatMap(::referencesOf)

        private fun referencesOf(node: Node): List<AssetRef> = when (node) {
            is Node.Scene ->
                listOfNotNull(
                    AssetRef("gorsel", node.imageId, node.line),
                    node.musicId?.let { AssetRef("muzik", it, node.line) },
                    node.ambienceId?.let { AssetRef("ortam", it, node.line) },
                )

            is Node.PhoneMoment -> listOf(AssetRef("oda", node.roomId, node.line))

            is Node.Music -> listOfNotNull(node.musicId?.let { AssetRef("muzik", it, node.line) })

            is Node.Sound -> listOf(AssetRef("efekt", node.soundId, node.line))

            is Node.Message -> attachmentRefs(node)

            is Node.Evidence ->
                listOf(AssetRef("gorsel", node.photoId, node.line), AssetRef("bolge", "${node.photoId}/${node.regionId}", node.line))

            is Node.GalleryChange -> listOf(AssetRef("galeri", "${node.itemId}/${node.stateId}", node.line))

            else -> emptyList()
        }

        /**
         * Ekran okuyucunun okuduğu, betimlemesi zorunlu varlıklar (E9 §6): mesajda gönderilen ve delil olan fotoğraflar,
         * delil bölgeleri, galeri durumları. Sahne arka planları süstür, burada yoktur.
         */
        fun describedReferencesOf(episode: CompiledEpisode): List<AssetRef> = episode.nodes.flatMap { node ->
            when (node) {
                is Node.Message -> attachmentRefs(node).filter { it.type == "gorsel" }
                is Node.Evidence, is Node.GalleryChange -> referencesOf(node)
                else -> emptyList()
            }
        }

        private fun attachmentRefs(node: Node.Message): List<AssetRef> = when (val a = node.attachment) {
            is Attachment.Photo -> listOf(AssetRef("gorsel", a.imageId, node.line))
            is Attachment.Voice -> listOf(AssetRef("ses", a.audioId, node.line))
            null -> emptyList()
        }
    }
}
