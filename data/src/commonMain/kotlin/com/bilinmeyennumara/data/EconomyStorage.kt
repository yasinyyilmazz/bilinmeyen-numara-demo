package com.bilinmeyennumara.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/** Ekonomi kaydının dosya adı (uygulamanın dosya klasöründe). */
const val ECONOMY_FILE_NAME = "ekonomi.json"

/**
 * Ekonomi kaydının deposu. Kayıt değerlidir (satın alınan anahtarlar burada): okunamazsa dosyaya dokunulmaz, akış ve
 * işlemler [EconomyUnreadableException] verir.
 */
interface EconomyRepository {
    val state: Flow<EconomyState>

    /**
     * Kaydı atomik değiştirir: [change] o anki kayıtla çalışır, dönen kayıt yazılır ve sonucu döner. Aynı anda gelen
     * iki işlem sırayla uygulanır (son anahtar iki kez harcanamaz).
     */
    suspend fun <T> transact(change: (EconomyState) -> EconomyChange<T>): T

    /** Hak kaldıysa bir tane düşer ve true döner; kalmadıysa hiçbir şey yazmaz ve false döner. */
    suspend fun useFreeSkip(limit: Int): Boolean = transact { it.useFreeSkip(limit) }
}

/** Ekonomi kaydı bozuk ya da uygulamanın daha yeni bir sürümüyle yazılmış; dosyaya dokunulmadı. */
class EconomyUnreadableException(cause: Throwable) : IllegalStateException("Ekonomi kaydı okunamadı", cause)

class DataStoreEconomyRepository(private val store: DataStore<EconomyState>) : EconomyRepository {
    override val state: Flow<EconomyState> = store.data.catch { throw it.readable() }

    override suspend fun <T> transact(change: (EconomyState) -> EconomyChange<T>): T {
        var result: T? = null
        try {
            store.updateData { current -> change(current).also { result = it.result }.state }
        } catch (e: CorruptionException) {
            throw EconomyUnreadableException(e)
        }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun Throwable.readable(): Throwable = if (this is CorruptionException) EconomyUnreadableException(this) else this
}

/**
 * [file] için DataStore. Bozulma işleyicisi bilerek yok: bozuk dosya varsayılanla değiştirilmez (kayıp anahtar olmasın).
 * Aynı dosyaya bir süreçte tek DataStore açılabilir; uygulamada [EconomyStorage] kullanılır.
 */
fun createEconomyDataStore(
    fileSystem: FileSystem,
    file: Path,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<EconomyState> = DataStoreFactory.create(storage = OkioStorage(fileSystem, EconomyStateSerializer) { file }, scope = scope)

/** Süreç boyunca tek ekonomi deposu (bkz. [SaveStorage]). Ana iş parçacığından çağrılır. */
object EconomyStorage {
    private var repository: EconomyRepository? = null

    fun repository(directory: String): EconomyRepository = repository
        ?: DataStoreEconomyRepository(createEconomyDataStore(FileSystem.SYSTEM, directory.toPath() / ECONOMY_FILE_NAME))
            .also { repository = it }
}

internal object EconomyStateSerializer : OkioSerializer<EconomyState> {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    override val defaultValue: EconomyState = EconomyState.empty()

    override suspend fun readFrom(source: BufferedSource): EconomyState {
        val state =
            try {
                json.decodeFromString(EconomyState.serializer(), source.readUtf8())
            } catch (e: SerializationException) {
                throw CorruptionException("Ekonomi kaydı okunamadı", e)
            } catch (e: IllegalArgumentException) {
                throw CorruptionException("Ekonomi kaydı okunamadı", e)
            }
        if (state.economyVersion > EconomyState.CURRENT_VERSION) {
            throw CorruptionException("Ekonomi kaydı daha yeni bir sürümle yazılmış: ${state.economyVersion}")
        }
        return state
    }

    override suspend fun writeTo(t: EconomyState, sink: BufferedSink) {
        sink.writeUtf8(json.encodeToString(EconomyState.serializer(), t))
    }
}
