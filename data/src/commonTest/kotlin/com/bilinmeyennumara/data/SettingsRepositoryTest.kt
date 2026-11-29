package com.bilinmeyennumara.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsRepositoryTest {
    private val fs = FakeFileSystem().apply { createDirectories("/veri".toPath()) }
    private val file = "/veri/$SETTINGS_FILE_NAME".toPath()

    private suspend fun <T> withRepository(block: suspend (SettingsRepository) -> T): T {
        val job = Job()
        try {
            return block(DataStoreSettingsRepository(createSettingsDataStore(fs, file, CoroutineScope(job))))
        } finally {
            job.cancel()
            job.join()
        }
    }

    @Test
    fun defaultsWithoutAFile() = runTest {
        assertEquals(AppSettings(reduceEffects = false), withRepository { it.settings.first() })
    }

    @Test
    fun changedSettingSurvivesReopening() = runTest {
        withRepository { repo -> repo.update { it.copy(reduceEffects = true) } }
        assertEquals(true, withRepository { it.settings.first() }.reduceEffects)
    }

    @Test
    fun brokenFileFallsBackToDefaults() = runTest {
        fs.write(file) { writeUtf8("{bozuk") }
        assertEquals(AppSettings(), withRepository { it.settings.first() })
    }

    @Test
    fun everySettingSurvivesReopening() = runTest {
        val changed =
            AppSettings(
                reduceEffects = true,
                notifications = false,
                quietHours = false,
                quietStartHour = 22,
                quietEndHour = 7,
                realTimeMode = true,
                music = false,
                sounds = false,
                vibration = false,
                textSize = TextSize.LARGEST,
                photosensitivityNoticeShown = true,
                notificationPromptShown = true,
            )
        withRepository { repo -> repo.update { changed } }
        assertEquals(changed, withRepository { it.settings.first() })
        assertTrue(fs.read(file) { readUtf8() }.contains(""""textSize":"cok_buyuk""""))
    }

    @Test
    fun oldFileOpensWithTheNewDefaults() = runTest {
        fs.write(file) { writeUtf8("""{"reduceEffects":true}""") }
        val settings = withRepository { it.settings.first() }
        assertEquals(AppSettings(reduceEffects = true), settings)
        assertEquals(23 to 9, settings.quietStartHour to settings.quietEndHour)
    }

    /** E8'den önce yazılmış dosya: uyarı ve bildirim sorusu henüz gösterilmemiş sayılır, diğer ayarlar korunur. */
    @Test
    fun oldFileWithoutTheNewFieldsKeepsItsValues() = runTest {
        fs.write(file) { writeUtf8("""{"reduceEffects":true,"textSize":"buyuk"}""") }
        val settings = withRepository { it.settings.first() }
        assertEquals(true, settings.reduceEffects)
        assertEquals(TextSize.LARGE, settings.textSize)
        assertEquals(false, settings.photosensitivityNoticeShown)
        assertEquals(false, settings.notificationPromptShown)
        assertEquals(false, settings.highContrast)
    }

    @Test
    fun highContrastSurvivesReopening() = runTest {
        withRepository { repo -> repo.update { it.copy(highContrast = true) } }
        assertEquals(true, withRepository { it.settings.first() }.highContrast)
    }

    @Test
    fun outOfRangeHoursAreCorrected() = runTest {
        fs.write(file) { writeUtf8("""{"quietStartHour":25,"quietEndHour":-1}""") }
        val settings = withRepository { it.settings.first() }
        assertEquals(1 to 23, settings.quietStartHour to settings.quietEndHour)
    }

    @Test
    fun unknownSettingsFromANewerVersionAreIgnored() = runTest {
        fs.write(file) { writeUtf8("""{"reduceEffects":true,"yeniAyar":42}""") }
        assertEquals(AppSettings(reduceEffects = true), withRepository { it.settings.first() })
    }
}
