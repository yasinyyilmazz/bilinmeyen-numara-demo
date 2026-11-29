package com.bilinmeyennumara.tools.storyc

/** Sezon planındaki bir son: kimliği (`@son <id>`), oyuncunun göreceği adı ve gizli olup olmadığı. */
data class PlannedEnding(val id: String, val title: String, val hidden: Boolean)

/**
 * `stories/<hikaye>/sezon-<n>.md` dosyasından doğrulayıcının ihtiyaç duyduğu bilgiler:
 * bölüm sayısı (hangi bölüm final?), sonların adları ve gizli olup olmadıkları, sonlar tablosundaki devam notları.
 *
 * Beklenen biçim (senarist skill'inin ürettiği plan):
 * - Her bölüm bir `### B<n> — <başlık>` başlığıdır.
 * - `## Sonlar` bölümünde, ilk hücresi `**<Kimlik> — <ad>**` olan bir tablo vardır; son sütun "2. sezon nasıl açılır?".
 *   Kimlik küçük harfe çevrilir: `**A — Gerçek ortaya çıkar**` → `a`, `**Gizli — Nermin yazar**` → `gizli`.
 *   Gizli son: kimliği "gizli" ya da adı "Gizli" ile başlayan satır.
 */
data class SeasonPlan(val episodeCount: Int, val continuationNotes: Map<String, String>, val endings: List<PlannedEnding> = emptyList()) {
    companion object {
        private val EPISODE_HEADING = Regex("^###\\s+B\\d+\\b.*")
        private val ENDING_ROW = Regex("^\\|\\s*\\*\\*([^*]+?)\\s+—[^|]*\\*\\*\\s*\\|.*\\|\\s*$")

        fun parse(text: String): SeasonPlan {
            val lines = text.lines()
            val episodes = lines.count { EPISODE_HEADING.matches(it.trim()) }
            val endingsStart = lines.indexOfFirst { it.trim() == "## Sonlar" }
            val rows =
                if (endingsStart < 0) {
                    emptyList()
                } else {
                    lines
                        .drop(endingsStart + 1)
                        .takeWhile { !it.startsWith("## ") }
                        .mapNotNull { row -> ENDING_ROW.matchEntire(row.trim())?.let { m -> endingRow(row, m) } }
                }
            return SeasonPlan(episodes, rows.associate { it.first.id to it.second }, rows.map { it.first })
        }

        /** `| **A — Gerçek ortaya çıkar** | ... | devam notu |` → (son, devam notu). */
        private fun endingRow(row: String, m: MatchResult): Pair<PlannedEnding, String> {
            val cells = row.trim().trim('|').split('|').map { it.trim() }
            val id = m.groupValues[1].trim().lowercase()
            val title = cells.first().removePrefix("**").removeSuffix("**").substringAfter("—").trim()
            // Gizli son: kimliği "gizli" ya da adı "Gizli" ile başlayan satır (senarist skill'inin plan biçimi).
            val hidden = id.startsWith(HIDDEN_ID) || title.startsWith(HIDDEN_TITLE)
            return PlannedEnding(id, title, hidden) to cells.last()
        }

        private const val HIDDEN_ID = "gizli"
        private const val HIDDEN_TITLE = "Gizli"
    }
}
