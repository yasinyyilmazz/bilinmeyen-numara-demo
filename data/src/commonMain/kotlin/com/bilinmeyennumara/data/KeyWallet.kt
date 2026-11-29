package com.bilinmeyennumara.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Anahtar cüzdanı. İşlem kayıtlı, eksiye düşmeyen hâli H1'de gelecek; mesaj kutusu (E2) sadece bakiyeyi gösterir. */
interface KeyWallet {
    val balance: Flow<Int>
}

/** Ekonomi (H1) gelene kadar kullanılan cüzdan: anahtar yok. */
object EmptyKeyWallet : KeyWallet {
    override val balance: Flow<Int> = flowOf(0)
}
