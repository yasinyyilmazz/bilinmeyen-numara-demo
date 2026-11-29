package com.bilinmeyennumara.app.story

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class StoryCatalogTest {
    private val catalog = BuiltInStoryCatalog()

    @Test
    fun hasTheThreeLaunchStoriesInInboxOrder() {
        assertEquals(listOf("gece0312", "kayipsinyal", "ayla1998"), catalog.all().map { it.id })
    }

    @Test
    fun storyIdsAreUnique() {
        val ids = catalog.all().map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun eachStoryHasItsOwnAccent() {
        val accents = catalog.all().map { it.accent }
        assertEquals(accents.size, accents.toSet().size)
    }

    @Test
    fun testStoryOnlyInDeveloperBuildsAndLast() {
        assertNull(catalog.find(BuiltInStoryCatalog.TEST_STORY_ID))
        val developer = BuiltInStoryCatalog(includeTestStory = true)
        assertEquals(listOf("gece0312", "kayipsinyal", "ayla1998", "testhikaye"), developer.all().map { it.id })
        assertEquals(4, developer.all().map { it.accent }.toSet().size)
    }

    @Test
    fun findReturnsStoryOrNull() {
        assertNotNull(catalog.find("kayipsinyal"))
        assertNull(catalog.find("yok-boyle-bir-hikaye"))
    }
}
