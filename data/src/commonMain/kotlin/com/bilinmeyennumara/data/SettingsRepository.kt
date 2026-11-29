package com.bilinmeyennumara.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * Oyuncunun ayarları (E5, E7). Yeni alanlar varsayılanlı eklenir: eski dosyalar varsayılanla açılır, bilinmeyen alanlar
 * yok sayılır. Aralık dışı değerler [sanitized] ile düzeltilir (elle bozulmuş dosya uygulamayı çökertmesin).
 */
@Serializable
data class AppSettings(
    /**
     * Rapor (erişilebilirlik): yanıp sönen ışık ve ekran sallanması kapatılabilir. Açıkken bozulma, sallanma, ışık titremesi,
     * parçacıklar ve hareketli arka plan çalışmaz; titreşim etkilenmez (senaryo formatı).
     */
    val reduceEffects: Boolean = false,
    /** Karakter yazınca bildirim (F1). */
    val notifications: Boolean = true,
    /** Gece sessiz saatleri: bu saatler arasında bildirim gelmez, bekleme biterse mesaj sabah gelir (rapor: 23.00–09.00). */
    val quietHours: Boolean = true,
    val quietStartHour: Int = DEFAULT_QUIET_START,
    val quietEndHour: Int = DEFAULT_QUIET_END,
    /** Gerçek saat modu: saat yazan beklemeler (`@bekle 03:12`) gerçek saatte biter. Rapor: isteğe bağlı, varsayılan kapalı. */
    val realTimeMode: Boolean = false,
    /** Müzik ve ortam sesi (F2). */
    val music: Boolean = true,
    /** Tek seferlik ses efektleri ve sesli mesajlar dışındaki sesler (F2). */
    val sounds: Boolean = true,
    /** Titreşim (`@efekt titresim`, mesaj düşünce kısa titreşim). */
    val vibration: Boolean = true,
    val textSize: TextSize = TextSize.NORMAL,
    /** Işık hassasiyeti uyarısı gösterildi ve cevaplandı (E8 §5.1): sadece ilk açılışta gösterilir. */
    val photosensitivityNoticeShown: Boolean = false,
    /** "X yazınca haber verelim mi?" soruldu ve cevaplandı (E8 §5.5): oyuncu başına bir kez. */
    val notificationPromptShown: Boolean = false,
    /** Yüksek kontrast (E9 §5.3): opak balon ve kartlar, düz sahne zemini, daha belirgin metin ve kenarlar. */
    val highContrast: Boolean = false,
    /** Değerlendirme penceresinin en son istendiği an (F7: 90 günde en fazla bir kez); hiç istenmediyse null. */
    val reviewRequestedAt: Long? = null,
) {
    fun sanitized(): AppSettings = copy(quietStartHour = quietStartHour.mod(HOURS), quietEndHour = quietEndHour.mod(HOURS))

    companion object {
        const val DEFAULT_QUIET_START = 23
        const val DEFAULT_QUIET_END = 9
        private const val HOURS = 24
    }
}

private const val SMALL_SCALE = 0.9f
private const val NORMAL_SCALE = 1f
private const val LARGE_SCALE = 1.15f
private const val LARGEST_SCALE = 1.3f

/** Yazı boyutu: sistemin yazı boyutunun üstüne uygulanan çarpan. */
@Serializable
enum class TextSize(val scale: Float) {
    @SerialName("kucuk")
    SMALL(SMALL_SCALE),

    @SerialName("normal")
    NORMAL(NORMAL_SCALE),

    @SerialName("buyuk")
    LARGE(LARGE_SCALE),

    @SerialName("cok_buyuk")
    LARGEST(LARGEST_SCALE),
}

/** Ayarların deposu. Ayarlar değerli değildir: dosya bozulursa varsayılanlarla yeniden başlanır. */
interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings
}

class DataStoreSettingsRepository(private val store: DataStore<AppSettings>) : SettingsRepository {
    override val settings: Flow<AppSettings> = store.data.map { it.sanitized() }

    override suspend fun update(transform: (AppSettings) -> AppSettings): AppSettings = store.updateData { transform(it) }
}

/** Ayar dosyasının adı (uygulamanın dosya klasöründe). */
const val SETTINGS_FILE_NAME = "ayarlar.json"

fun createSettingsDataStore(
    fileSystem: FileSystem,
    file: Path,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<AppSettings> = DataStoreFactory.create(
    storage = OkioStorage(fileSystem, AppSettingsSerializer) { file },
    corruptionHandler = ReplaceFileCorruptionHandler { AppSettings() },
    scope = scope,
)

/** Süreç boyunca tek ayar deposu (bkz. [SaveStorage]). Ana iş parçacığından çağrılır. */
object SettingsStorage {
    private var repository: SettingsRepository? = null

    fun repository(directory: String): SettingsRepository = repository
        ?: DataStoreSettingsRepository(createSettingsDataStore(FileSystem.SYSTEM, directory.toPath() / SETTINGS_FILE_NAME))
            .also { repository = it }
}

internal object AppSettingsSerializer : OkioSerializer<AppSettings> {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }

    override val defaultValue: AppSettings = AppSettings()

    override suspend fun readFrom(source: BufferedSource): AppSettings = try {
        json.decodeFromString(AppSettings.serializer(), source.readUtf8())
    } catch (e: SerializationException) {
        throw CorruptionException("Ayarlar okunamadı", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Ayarlar okunamadı", e)
    }

    override suspend fun writeTo(t: AppSettings, sink: BufferedSink) {
        sink.writeUtf8(json.encodeToString(AppSettings.serializer(), t))
    }
}
