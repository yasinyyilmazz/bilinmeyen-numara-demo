package com.bilinmeyennumara.engine.save

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Bir kayıt sürümünden bir sonrakine geçiş. [from] sürümündeki JSON'u alır, [from] + 1 sürümündeki JSON'u döner.
 * Göçler JSON üzerinde çalışır: eski Kotlin sınıflarını kodda tutmak gerekmez.
 */
fun interface SaveMigration {
    fun migrate(old: JsonObject): JsonObject
}

/**
 * Oyuncu kaydını JSON'a yazar ve okur; eski sürümdeki kayıtları sırayla göç ettirir.
 *
 * Kurallar:
 * - Daha eski sürüm: `migrations[sürüm]` sırayla uygulanır (0→1→2…), sonra çözülür.
 * - Daha yeni sürüm: reddedilir ([UnsupportedSaveVersionException]); uygulama eski bir sürüme dönerse kayıt bozulmasın.
 * - Bozuk JSON: [InvalidSaveException]; uygulama kaydı silmez, yedeğe alır ve kullanıcıya bildirir (G4).
 * - Bilinmeyen alanlar yok sayılır: ilerlemeyi kaybetmek, fazladan bir alanı reddetmekten kötüdür.
 *
 * @param migrations sürüm → o sürümden bir sonrakine göç. Yeni bir kayıt sürümü çıkınca buraya eklenir.
 */
class SaveCodec(
    private val currentVersion: Int = PlayerSave.CURRENT_VERSION,
    private val migrations: Map<Int, SaveMigration> = MIGRATIONS,
) {
    fun encode(save: PlayerSave): String = json.encodeToString(PlayerSave.serializer(), save.copy(saveVersion = currentVersion))

    fun decode(text: String): PlayerSave {
        val root = parseObject(text)
        val version = readVersion(root)
        if (version > currentVersion) throw UnsupportedSaveVersionException(version, currentVersion)
        return decodeCurrent(migrate(root, version))
    }

    private fun parseObject(text: String): JsonObject = try {
        json.parseToJsonElement(text).jsonObject
    } catch (e: SerializationException) {
        throw InvalidSaveException("Kayıt JSON'u okunamadı: ${e.message}", e)
    } catch (e: IllegalArgumentException) {
        throw InvalidSaveException("Kayıt bir JSON nesnesi değil", e)
    }

    private fun readVersion(root: JsonObject): Int = root[VERSION_KEY]?.jsonPrimitive?.let { runCatching { it.int }.getOrNull() }
        ?: throw InvalidSaveException("Kayıtta geçerli bir '$VERSION_KEY' yok")

    private fun decodeCurrent(root: JsonObject): PlayerSave = try {
        json.decodeFromJsonElement(PlayerSave.serializer(), root).sanitized()
    } catch (e: SerializationException) {
        throw InvalidSaveException("Kayıt çözülemedi: ${e.message}", e)
    }

    private fun migrate(root: JsonObject, from: Int): JsonObject {
        var current = root
        for (version in from until currentVersion) {
            val step = migrations[version] ?: throw InvalidSaveException("Sürüm $version için göç tanımlı değil")
            current = JsonObject(step.migrate(current) + (VERSION_KEY to JsonPrimitive(version + 1)))
        }
        return current
    }

    companion object {
        const val VERSION_KEY = "saveVersion"

        /** Üretimdeki göçler. Sürüm 1 ilk sürüm olduğu için şimdilik boş. */
        val MIGRATIONS: Map<Int, SaveMigration> = emptyMap()

        private val json =
            Json {
                classDiscriminator = "type"
                encodeDefaults = false
                ignoreUnknownKeys = true
            }
    }
}

class InvalidSaveException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

class UnsupportedSaveVersionException(val found: Int, val supported: Int) :
    IllegalStateException("Kayıt sürümü $found, uygulama en fazla $supported okuyabiliyor")
