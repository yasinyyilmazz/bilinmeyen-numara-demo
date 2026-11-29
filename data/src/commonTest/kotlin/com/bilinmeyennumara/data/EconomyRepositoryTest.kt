package com.bilinmeyennumara.data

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

/** Ekonomi kaydı (E8 §6.2): ücretsiz atlama hakları; bozuk dosyaya dokunulmaz. */
class EconomyRepositoryTest {
    private val fs = FakeFileSystem().apply { createDirectories("/veri".toPath()) }
    private val file = "/veri/$ECONOMY_FILE_NAME".toPath()

    private suspend fun <T> withRepository(block: suspend (EconomyRepository) -> T): T {
        val job = Job()
        try {
            return block(DataStoreEconomyRepository(createEconomyDataStore(fs, file, CoroutineScope(job))))
        } finally {
            job.cancel()
            job.join()
        }
    }

    @Test
    fun startsWithNoFreeSkipsUsed() = runTest {
        val state = withRepository { it.state.first() }
        assertEquals(EconomyState.empty(), state)
        assertEquals(3, state.freeSkipsLeft(3))
    }

    @Test
    fun freeSkipsRunOutAtTheLimit() = runTest {
        val granted = withRepository { repo -> List(4) { repo.useFreeSkip(3) } }
        assertEquals(listOf(true, true, true, false), granted)
        assertEquals(3, withRepository { it.state.first() }.freeSkipsUsed)
    }

    @Test
    fun usedSkipsSurviveReopening() = runTest {
        withRepository { it.useFreeSkip(3) }
        assertEquals(1, withRepository { it.state.first() }.freeSkipsUsed)
    }

    @Test
    fun concurrentRequestsForTheLastSkipGrantOnlyOne() = runTest {
        val granted =
            withRepository { repo ->
                listOf(async { repo.useFreeSkip(1) }, async { repo.useFreeSkip(1) }).awaitAll()
            }
        assertEquals(1, granted.count { it })
        assertEquals(1, withRepository { it.state.first() }.freeSkipsUsed)
    }

    @Test
    fun brokenFileIsNotTouched() = runTest {
        fs.write(file) { writeUtf8("{bozuk") }
        withRepository { repo ->
            assertFailsWith<EconomyUnreadableException> { repo.state.first() }
            assertFailsWith<EconomyUnreadableException> { repo.useFreeSkip(3) }
        }
        assertEquals("{bozuk", fs.read(file) { readUtf8() })
    }

    @Test
    fun newerVersionIsUnreadable() = runTest {
        fs.write(file) { writeUtf8("""{"economyVersion":2}""") }
        withRepository { repo -> assertFailsWith<EconomyUnreadableException> { repo.state.first() } }
    }

    @Test
    fun outOfRangeValuesAreClamped() = runTest {
        fs.write(file) { writeUtf8("""{"economyVersion":1,"freeSkipsUsed":-4}""") }
        assertEquals(3, withRepository { it.state.first() }.freeSkipsLeft(3))
        fs.write(file) { writeUtf8("""{"economyVersion":1,"freeSkipsUsed":99}""") }
        withRepository { repo ->
            assertEquals(0, repo.state.first().freeSkipsLeft(3))
            assertEquals(false, repo.useFreeSkip(3))
        }
    }

    /** H1: aynı satın alma (işlem kimliği) iki kez sayılmaz. */
    @Test
    fun sameTransactionIsCreditedOnce() = runTest {
        val credited = withRepository { repo -> List(2) { repo.transact { it.credit("GPA.1", 10, KeyReason.PURCHASE, 5) } } }
        assertEquals(listOf(true, false), credited)
        assertEquals(10, withRepository { it.state.first() }.keys)
    }

    /** H1 kabul kriteri: eşzamanlı harcamada bakiye eksiye düşmez. */
    @Test
    fun concurrentSpendsNeverGoNegative() = runTest {
        val spent =
            withRepository { repo ->
                repo.transact { it.credit("hediye", 3, KeyReason.INSTALL_GIFT, 0) }
                List(5) { async { repo.transact { it.spend(2, KeyReason.SKIP, 1) } } }.awaitAll()
            }
        assertEquals(1, spent.count { it })
        val state = withRepository { it.state.first() }
        assertEquals(1, state.keys)
        assertEquals(listOf(3, -2), state.transactions.map { it.keys })
    }

    @Test
    fun everyEntryAndExitIsRecorded() = runTest {
        val state =
            withRepository { repo ->
                repo.transact { it.credit("kurulum", 5, KeyReason.INSTALL_GIFT, 1) }
                repo.transact { it.spend(1, KeyReason.SKIP, 2) }
                repo.transact { it.spend(1, KeyReason.REPLAY, 3) }
                repo.state.first()
            }
        assertEquals(listOf(KeyReason.INSTALL_GIFT, KeyReason.SKIP, KeyReason.REPLAY), state.transactions.map { it.reason })
        assertEquals(3, state.keys)
        assertEquals(3, state.transactions.map { it.id }.toSet().size)
    }

    /** F4: günde en fazla 10 reklam; gün değişince sayaç sıfırdan başlar. */
    @Test
    fun adsAreLimitedPerDay() = runTest {
        val counted = withRepository { repo -> List(11) { repo.transact { it.countAd("2026-11-12", 10) } } }
        assertEquals(10, counted.count { it })
        val next = withRepository { repo -> repo.transact { it.countAd("2026-11-13", 10) } }
        assertEquals(true, next)
        assertEquals(1, withRepository { it.state.first() }.adsWatchedOn("2026-11-13"))
    }

    /** E8'de yazılmış eski kayıt (yalnız ücretsiz haklar) taşımasız okunur. */
    @Test
    fun oldRecordReadsWithEmptyWallet() = runTest {
        fs.write(file) { writeUtf8("""{"economyVersion":1,"freeSkipsUsed":2}""") }
        val state = withRepository { it.state.first() }
        assertEquals(2, state.freeSkipsUsed)
        assertEquals(0, state.keys)
    }
}
