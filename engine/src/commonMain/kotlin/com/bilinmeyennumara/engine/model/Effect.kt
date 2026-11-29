package com.bilinmeyennumara.engine.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Bir seçenek seçildiğinde uygulanan etkiler: `[guven +1]`, `[bayrak ad]`, `[bayrak -ad]` (docs/senaryo-formati.md §4). */
@Serializable
sealed interface Effect {
    @Serializable
    @SerialName("trust")
    data class TrustDelta(val delta: Int) : Effect

    @Serializable
    @SerialName("flag")
    data class SetFlag(val name: String, val value: Boolean) : Effect
}
