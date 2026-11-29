package com.bilinmeyennumara.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import com.bilinmeyennumara.engine.save.PlayerSave
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/**
 * Oyuncu kaydının deposu (E2). Ekranlar [save] akışını izler; motorun ürettiği yeni ilerleme [update] ile yazılır.
 *
 * Kayıt okunamazsa akış hata verir ve dosyaya dokunulmaz:
 * - bozuk dosya: [SaveUnreadableException]
 * - uygulamanın daha yeni bir sürümüyle yazılmış kayıt: `UnsupportedSaveVersionException`
 */
interface SaveRepository {
    val save: Flow<PlayerSave>

    /** Kaydı atomik olarak günceller ve yeni hâlini döner. Aynı anda gelen güncellemeler sırayla uygulanır. */
    suspend fun update(transform: (PlayerSave) -> PlayerSave): PlayerSave
}

/** Kayıt dosyası bozuk; dosyaya dokunulmadı. */
class SaveUnreadableException(cause: Throwable) : IllegalStateException("Oyuncu kaydı okunamadı", cause)

/** DataStore üzerinde kayıt deposu: yazma geçici dosyaya yapılıp yerine taşınır, yarıda kalan yazma kaydı bozmaz. */
class DataStoreSaveRepository(private val store: DataStore<PlayerSave>) : SaveRepository {
    override val save: Flow<PlayerSave> = store.data.catch { throw it.readable() }

    override suspend fun update(transform: (PlayerSave) -> PlayerSave): PlayerSave = try {
        store.updateData { transform(it) }
    } catch (e: CorruptionException) {
        throw SaveUnreadableException(e)
    }

    private fun Throwable.readable(): Throwable = if (this is CorruptionException) SaveUnreadableException(this) else this
}
