package com.bilinmeyennumara.engine.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Koşul ağacı (docs/senaryo-formati.md §6). `@eger` komutunda ve seçeneklerin `(eger ...)` kısmında kullanılır.
 * `ve` önceliklidir: "a veya b ve c" → Or(a, And(b, c)). Değerlendirme motorda (D3) yapılır.
 */
@Serializable
sealed interface Condition {
    /** Bayrak açık mı (`ad`) ya da kapalı mı (`!ad`). */
    @Serializable
    @SerialName("flag")
    data class Flag(val name: String, val negated: Boolean = false) : Condition

    /** `guven >= 6`, `sarj < 10` gibi karşılaştırmalar. */
    @Serializable
    @SerialName("compare")
    data class Compare(val subject: Subject, val op: Operator, val value: Int) : Condition

    /** `onceki_son == c` — bir önceki sezonda alınan son. Sadece sezon açılışlarında. */
    @Serializable
    @SerialName("previousEnding")
    data class PreviousEnding(val endingId: String) : Condition

    @Serializable
    @SerialName("and")
    data class And(val terms: List<Condition>) : Condition

    @Serializable
    @SerialName("or")
    data class Or(val terms: List<Condition>) : Condition
}

@Serializable
enum class Subject {
    @SerialName("guven")
    TRUST,

    @SerialName("sarj")
    BATTERY,
}

@Serializable
enum class Operator(val symbol: String) {
    @SerialName("<")
    LT("<"),

    @SerialName("<=")
    LE("<="),

    @SerialName(">")
    GT(">"),

    @SerialName(">=")
    GE(">="),

    @SerialName("==")
    EQ("=="),

    @SerialName("!=")
    NE("!="),
}
