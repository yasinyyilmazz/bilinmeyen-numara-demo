package com.bilinmeyennumara.data

import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.SaveCodec
import com.bilinmeyennumara.engine.save.StoryProgress
import com.bilinmeyennumara.engine.save.UnsupportedSaveVersionException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SaveRepositoryTest {
    private val fs = FakeFileSystem().apply { createDirectories("/veri".toPath()) }
    private val file = "/veri/$SAVE_FILE_NAME".toPath()

    /** Bir DataStore açar, [block]'u çalıştırır, kapatır (aynı dosyaya sonra yenisi açılabilsin). */
    private suspend fun <T> withRepository(block: suspend (SaveRepository) -> T): T {
        val job = Job()
        try {
            return block(DataStoreSaveRepository(createSaveDataStore(fs, file, CoroutineScope(job))))
        } finally {
            job.cancel()
            job.join()
        }
    }

    private val progress = StoryProgress(position = Position(1, 2, 7), flags = setOf("inandi"), trust = 7)

    @Test
    fun withoutAFileTheSaveIsEmpty() = runTest {
        assertEquals(PlayerSave.empty(), withRepository { it.save.first() })
    }

    @Test
    fun writtenSaveIsReadBackAfterReopening() = runTest {
        val written = withRepository { repo -> repo.update { it.withProgress("gece0312", progress) } }
        assertEquals(progress, written.progress("gece0312"))
        // "Uygulama kapanıp açıldı": yeni DataStore aynı dosyadan okur.
        assertEquals(written, withRepository { it.save.first() })
        // Dosya D1'in sürümlü JSON biçiminde.
        assertEquals(written, SaveCodec().decode(fs.read(file) { readUtf8() }))
    }

    @Test
    fun concurrentUpdatesAreAllApplied() = runTest {
        val final =
            withRepository { repo ->
                (1..50)
                    .map { i -> async { repo.update { save -> save.withProgress("s$i", StoryProgress(trust = i % 11)) } } }
                    .awaitAll()
                repo.save.first()
            }
        assertEquals(50, final.stories.size)
    }

    @Test
    fun corruptFileIsReportedAndLeftAlone() = runTest {
        fs.write(file) { writeUtf8("{bozuk") }
        assertFailsWith<SaveUnreadableException> { withRepository { it.save.first() } }
        assertFailsWith<SaveUnreadableException> { withRepository { repo -> repo.update { it } } }
        assertEquals("{bozuk", fs.read(file) { readUtf8() })
    }

    @Test
    fun saveFromANewerAppVersionIsReportedAndLeftAlone() = runTest {
        val newer = """{"saveVersion":${PlayerSave.CURRENT_VERSION + 1},"stories":{}}"""
        fs.write(file) { writeUtf8(newer) }
        assertFailsWith<UnsupportedSaveVersionException> { withRepository { it.save.first() } }
        assertEquals(newer, fs.read(file) { readUtf8() })
    }

    @Test
    fun walletIsEmptyUntilTheEconomyExists() = runTest {
        assertEquals(0, EmptyKeyWallet.balance.first())
    }
}
