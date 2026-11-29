package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject

/** Format belgesindeki küçük sözdizimi parçaları: kimlikler, süreler, saatler, koşullar. */
internal object Syntax {
    private val ID = Regex("[a-z0-9_]+")
    private val DURATION = Regex("(\\d+)(sn|dk|sa)")
    private val CLOCK = Regex("(\\d{2}):(\\d{2})")
    private val COMPARE = Regex("(guven|sarj)\\s*(<=|>=|==|!=|<|>)\\s*(-?\\d+)")
    private val PREVIOUS_ENDING = Regex("onceki_son\\s*==\\s*([a-z0-9_]+)")
    private val TURKISH_LETTERS = setOf('ı', 'İ', 'ş', 'Ş', 'ğ', 'Ğ', 'ü', 'Ü', 'ö', 'Ö', 'ç', 'Ç')
    private val LONG_DIGITS = Regex("\\d{10,}")

    private const val SECONDS_PER_MINUTE = 60
    private const val SECONDS_PER_HOUR = 3600
    private const val MAX_HOUR = 23
    private const val MAX_MINUTE = 59

    fun isId(text: String): Boolean = ID.matches(text)

    /** `30sn`, `5dk`, `2sa` → saniye; geçersizse null. */
    fun durationSeconds(text: String): Int? {
        val m = DURATION.matchEntire(text) ?: return null
        val n = m.groupValues[1].toInt()
        return when (m.groupValues[2]) {
            "sn" -> n
            "dk" -> n * SECONDS_PER_MINUTE
            else -> n * SECONDS_PER_HOUR
        }
    }

    /** `21:00` → (21, 0); geçersizse null. */
    fun clock(text: String): Pair<Int, Int>? {
        val m = CLOCK.matchEntire(text) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        return if (h in 0..MAX_HOUR && min in 0..MAX_MINUTE) h to min else null
    }

    fun hasTurkishLetter(text: String): Boolean = text.any { it in TURKISH_LETTERS }

    fun hasUnmaskedPhoneNumber(text: String): Boolean = LONG_DIGITS.containsMatchIn(text)

    /**
     * Koşul ifadesi (§6). `ve` önceliklidir, parantez yoktur.
     * Hata durumunda [IllegalArgumentException] fırlatır; mesajı doğrudan kullanıcıya gösterilir.
     */
    fun condition(text: String): Condition {
        val orTerms = splitWords(text.trim(), "veya").map { orPart ->
            val andTerms = splitWords(orPart, "ve").map(::term)
            if (andTerms.size == 1) andTerms.single() else Condition.And(andTerms)
        }
        return if (orTerms.size == 1) orTerms.single() else Condition.Or(orTerms)
    }

    private fun splitWords(text: String, separator: String): List<String> {
        // Baştaki ya da sondaki ayırıcı da yakalansın ("a ve" → ["a", ""]); "veya" kelimesi "ve" ile karışmaz.
        val parts = text.split(Regex("(^|\\s+)$separator(\\s+|$)"))
        require(parts.none { it.isBlank() }) { "koşulda '$separator' yanında boş ifade var: '$text'" }
        return parts.map { it.trim() }
    }

    private fun term(text: String): Condition {
        val compare = COMPARE.matchEntire(text)
        val previous = PREVIOUS_ENDING.matchEntire(text)
        return when {
            compare != null ->
                compare.destructured.let { (subjectText, opText, value) ->
                    val subject = if (subjectText == "guven") Subject.TRUST else Subject.BATTERY
                    Condition.Compare(subject, Operator.entries.first { it.symbol == opText }, value.toInt())
                }

            previous != null -> Condition.PreviousEnding(previous.destructured.component1())

            else -> {
                val name = text.removePrefix("!")
                require(isId(name)) { "anlaşılamayan koşul: '$text'" }
                Condition.Flag(name, negated = text.startsWith("!"))
            }
        }
    }
}
