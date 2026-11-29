package com.bilinmeyennumara.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import com.bilinmeyennumara.engine.save.InvalidSaveException
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.SaveCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/** Kayıt dosyasının adı (uygulamanın dosya klasöründe). */
const val SAVE_FILE_NAME = "oyuncu_kaydi.json"

/**
 * [file] için DataStore. Kayıt, D1'deki sürümlü JSON biçiminde ([SaveCodec]) yazılır; eski sürümler okunurken göç eder.
 * Aynı dosyaya bir süreçte tek DataStore açılabilir; uygulamada [SaveStorage] kullanılır.
 */
fun createSaveDataStore(
    fileSystem: FileSystem,
    file: Path,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<PlayerSave> = DataStoreFactory.create(storage = OkioStorage(fileSystem, PlayerSaveSerializer()) { file }, scope = scope)

/**
 * Süreç boyunca tek kayıt deposu. Ekran yeniden kurulsa (döndürme, tema değişimi) bile aynı DataStore kullanılır;
 * aynı dosyaya ikinci bir DataStore açmak DataStore'da hatadır. Ana iş parçacığından çağrılır.
 */
object SaveStorage {
    private var repository: SaveRepository? = null

    fun repository(directory: String): SaveRepository = repository
        ?: DataStoreSaveRepository(createSaveDataStore(FileSystem.SYSTEM, directory.toPath() / SAVE_FILE_NAME)).also { repository = it }
}

/** DataStore ile [SaveCodec] arasındaki köprü. Dosya yoksa boş kayıtla başlanır. */
internal class PlayerSaveSerializer(private val codec: SaveCodec = SaveCodec()) : OkioSerializer<PlayerSave> {
    override val defaultValue: PlayerSave = PlayerSave.empty()

    override suspend fun readFrom(source: BufferedSource): PlayerSave = try {
        codec.decode(source.readUtf8())
    } catch (e: InvalidSaveException) {
        throw CorruptionException("Oyuncu kaydı okunamadı", e)
    }

    override suspend fun writeTo(t: PlayerSave, sink: BufferedSink) {
        sink.writeUtf8(codec.encode(t))
    }
}
