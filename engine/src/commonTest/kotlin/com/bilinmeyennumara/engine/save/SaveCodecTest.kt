package com.bilinmeyennumara.engine.save

import com.bilinmeyennumara.engine.model.Attachment
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SaveCodecTest {
    private val codec = SaveCodec()
    private val ep1 = EpisodeRef(1, 1)

    private val fullSave =
        PlayerSave.empty()
            .withProgress(
                "gece0312",
                StoryProgress(
                    position = Position(season = 1, episode = 2, nodeIndex = 17),
                    flags = setOf("inandi", "kutuyu_acti"),
                    trust = 7,
                    pendingWait = PendingWait(
                        untilEpochMillis = 1_800_000,
                        notification = "Selin yazacak",
                        startedAtEpochMillis = 1_500_000,
                    ),
                    history =
                    listOf(
                        HistoryEntry.Message(ep1, 1_000, "Selin", "orada mısın"),
                        HistoryEntry.Message(ep1, 1_100, "Selin", "bak", Attachment.Photo("kapi_alti")),
                        HistoryEntry.Choice(ep1, 1_200, "giris#1", 2, "Sana inanıyorum."),
                    ),
                    choices = mapOf(StoryProgress.choiceKey(ep1, "giris#1") to 2),
                    completedEpisodes = setOf(ep1),
                ),
            ).withProgress(
                "kayipsinyal",
                StoryProgress(
                    position = Position(1, 8, 40),
                    battery = 12,
                    pendingWait = PendingWait(2_000, "Deniz yazdı", 1_900, skippedBy = SkipMethod.AD, exactTime = true),
                    endings = listOf(EndingRecord(season = 1, endingId = "a", atEpochMillis = 3_000)),
                ),
            )

    @Test
    fun saveSurvivesRoundTrip() {
        assertEquals(fullSave, codec.decode(codec.encode(fullSave)))
    }

    @Test
    fun emptySaveRoundTripsAndStoriesStartFresh() {
        val empty = codec.decode(codec.encode(PlayerSave.empty()))
        assertEquals(PlayerSave.empty(), empty)
        assertEquals(StoryProgress(), empty.progress("ayla1998"))
        assertEquals(StoryProgress.DEFAULT_TRUST, empty.progress("ayla1998").trust)
    }

    @Test
    fun versionIsAlwaysWrittenAsCurrent() {
        val text = codec.encode(PlayerSave(saveVersion = 0))
        assertEquals(PlayerSave.CURRENT_VERSION, SaveCodecJson.version(text))
    }

    @Test
    fun choiceKeysIncludeTheEpisode() {
        assertEquals("s1b2:giris#1", StoryProgress.choiceKey(EpisodeRef(1, 2), "giris#1"))
    }

    @Test
    fun newerSaveIsRejected() {
        val newer = """{"saveVersion":${PlayerSave.CURRENT_VERSION + 1},"stories":{}}"""
        val e = assertFailsWith<UnsupportedSaveVersionException> { codec.decode(newer) }
        assertEquals(PlayerSave.CURRENT_VERSION + 1, e.found)
    }

    @Test
    fun brokenSavesFailWithAClearError() {
        assertFailsWith<InvalidSaveException> { codec.decode("{bozuk") }
        assertFailsWith<InvalidSaveException> { codec.decode("[1,2]") }
        assertFailsWith<InvalidSaveException> { codec.decode("""{"stories":{}}""") }
        assertFailsWith<InvalidSaveException> { codec.decode("""{"saveVersion":"bir"}""") }
        assertFailsWith<InvalidSaveException> { codec.decode("""{"saveVersion":1,"stories":{"g":{"trust":"çok"}}}""") }
    }

    @Test
    fun unknownFieldsAreIgnoredNotFatal() {
        val withExtra = """{"saveVersion":1,"yeniAlan":true,"stories":{"g":{"trust":8,"baska":1}}}"""
        assertEquals(8, codec.decode(withExtra).progress("g").trust)
    }

    @Test
    fun outOfRangeValuesAreClampedOnLoad() {
        val tampered = """{"saveVersion":1,"stories":{"g":{"trust":15,"battery":-3,"position":{"season":0,"episode":1,"nodeIndex":2}}}}"""
        val progress = codec.decode(tampered).progress("g")
        assertEquals(StoryProgress.MAX_TRUST, progress.trust)
        assertEquals(StoryProgress.MIN_BATTERY, progress.battery)
        assertEquals(null, progress.position)
    }

    @Test
    fun oldSaveIsMigratedStepByStep() {
        // Gerçek bir eski sürüm yok (1 ilk sürüm); mekanizma, uydurma bir 0→1→2 göç zinciriyle sınanır.
        // Sürüm 0'da güven "guven" adıyla ve 0–100 ölçeğinde tutuluyordu; sürüm 1 alanı "trust" yaptı,
        // sürüm 2 ölçeği 0–10'a indirdi.
        val renameField =
            SaveMigration { old ->
                val stories = old["stories"]!!.jsonObject.mapValues { (_, story) ->
                    val obj = story.jsonObject
                    JsonObject(obj - "guven" + ("trust" to obj["guven"]!!))
                }
                JsonObject(old + ("stories" to JsonObject(stories)))
            }
        val rescale =
            SaveMigration { old ->
                val stories = old["stories"]!!.jsonObject.mapValues { (_, story) ->
                    val obj = story.jsonObject
                    JsonObject(obj + ("trust" to JsonPrimitive(obj["trust"]!!.jsonPrimitive.int / 10)))
                }
                JsonObject(old + ("stories" to JsonObject(stories)))
            }
        val futureCodec = SaveCodec(currentVersion = 2, migrations = mapOf(0 to renameField, 1 to rescale))
        val v0 = """{"saveVersion":0,"stories":{"gece0312":{"guven":70,"flags":["inandi"]}}}"""
        val progress = futureCodec.decode(v0).progress("gece0312")
        assertEquals(7, progress.trust)
        assertEquals(setOf("inandi"), progress.flags)
    }

    @Test
    fun missingMigrationStepIsAnError() {
        val futureCodec = SaveCodec(currentVersion = 2, migrations = emptyMap())
        val e = assertFailsWith<InvalidSaveException> { futureCodec.decode("""{"saveVersion":1,"stories":{}}""") }
        assertTrue(e.message!!.contains("Sürüm 1 için göç tanımlı değil"))
    }
}

/** Testlerde kayıt JSON'undaki sürüm alanını okumak için. */
private object SaveCodecJson {
    fun version(text: String): Int = kotlinx.serialization.json.Json
        .parseToJsonElement(text)
        .jsonObject[SaveCodec.VERSION_KEY]!!
        .jsonPrimitive.int
}
