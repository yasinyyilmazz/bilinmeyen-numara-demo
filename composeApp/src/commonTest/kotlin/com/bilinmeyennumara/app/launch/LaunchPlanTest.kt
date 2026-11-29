package com.bilinmeyennumara.app.launch

import com.bilinmeyennumara.content.EpisodeSource
import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.CharacterDef
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.StoryIndex
import com.bilinmeyennumara.engine.save.EpisodeRef
import com.bilinmeyennumara.engine.save.PlayerSave
import com.bilinmeyennumara.engine.save.Position
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Açılış kararı (E8 §4): tablonun her satırı; ilk hikâye seçimi ve bildirim önizlemesi. */
class LaunchPlanTest {
    private fun episode(storyId: String, nodes: List<Node>) = CompiledEpisode(
        formatVersion = Engine.STORY_FORMAT_VERSION,
        storyId = storyId,
        season = 1,
        episode = 1,
        title = "b1",
        characters = listOf(CharacterDef("Selin", owner = true)),
        nodes = nodes,
        labels = mapOf("giris" to 0),
    )

    /** Test hikâyesinin başı: `@sahne koridor · Selin: orada mısın · …` */
    private val first =
        FirstStory(
            "testhikaye",
            episode("testhikaye", listOf(Node.Scene(1, "koridor"), Node.Message(2, "Selin", "orada mısın"), Node.EndEpisode(3))),
        )

    private val s1b1 = EpisodeRef(1, 1)
    private val started = StoryProgress(position = Position(1, 1, 2))
    private val finished = StoryProgress(position = Position(1, 1, 2), completedEpisodes = setOf(s1b1))

    private fun save(vararg stories: Pair<String, StoryProgress>) = stories.fold(PlayerSave.empty()) { s, (id, p) -> s.withProgress(id, p) }

    @Test
    fun newInstallShowsTheWarningThenTheIntro() {
        assertEquals(
            LaunchPlan(true, LaunchDestination.Intro("testhikaye", NotificationPreview.Text("orada mısın"))),
            planLaunch(PlayerSave.empty(), warningShown = false, firstStory = first),
        )
    }

    @Test
    fun warningIsShownOnlyOnce() {
        assertEquals(false, planLaunch(PlayerSave.empty(), warningShown = true, firstStory = first).showWarning)
    }

    @Test
    fun halfPlayedFirstEpisodeOpensTheChat() {
        assertEquals(LaunchDestination.Chat("testhikaye"), planLaunch(save("testhikaye" to started), true, first).destination)
    }

    @Test
    fun finishedFirstEpisodeOpensTheInbox() {
        assertEquals(LaunchDestination.Inbox, planLaunch(save("testhikaye" to finished), true, first).destination)
    }

    @Test
    fun anotherStartedStoryEndsTheWelcome() {
        assertEquals(LaunchDestination.Inbox, planLaunch(save("kayipsinyal" to started), true, first).destination)
    }

    @Test
    fun withoutAPlayableStoryTheInboxOpens() {
        assertEquals(LaunchPlan(true, LaunchDestination.Inbox), planLaunch(PlayerSave.empty(), warningShown = false, firstStory = null))
    }

    @Test
    fun unreadableSaveOpensTheInbox() {
        assertEquals(LaunchDestination.Inbox, planLaunch(save = null, warningShown = true, firstStory = first).destination)
    }

    /** F1: bildirime dokunarak açılınca o sohbet açılır (karşılama sahnesi yok; uyarı gerekiyorsa önce uyarı). */
    @Test
    fun notificationOpensTheRequestedChat() {
        assertEquals(
            LaunchPlan(false, LaunchDestination.Chat("kayipsinyal")),
            planLaunch(save("testhikaye" to finished), warningShown = true, firstStory = first, requestedStory = "kayipsinyal"),
        )
        assertEquals(
            true,
            planLaunch(PlayerSave.empty(), warningShown = false, firstStory = first, requestedStory = "kayipsinyal").showWarning,
        )
        // Kayıt okunamıyorsa istek de mesaj kutusuna düşer (hata orada gösterilir).
        assertEquals(LaunchDestination.Inbox, planLaunch(null, true, first, requestedStory = "kayipsinyal").destination)
    }

    @Test
    fun previewIsTheFirstMessageEvenAfterAScene() {
        assertEquals(NotificationPreview.Text("orada mısın"), first.firstEpisode.notificationPreview())
    }

    @Test
    fun photoAndVoiceMessagesPreviewAsSuch() {
        val photo = episode("a", listOf(Node.Message(1, "Selin", "bak", Attachment.Photo("kapi"))))
        val voice = episode("a", listOf(Node.Message(1, "Selin", "dinle", Attachment.Voice("v"))))
        assertEquals(NotificationPreview.Photo, photo.notificationPreview())
        assertEquals(NotificationPreview.Voice, voice.notificationPreview())
    }

    @Test
    fun episodeWithoutMessagesOpensTheChatDirectly() {
        val silent = FirstStory("testhikaye", episode("testhikaye", listOf(Node.Scene(1, "koridor"), Node.EndEpisode(2))))
        assertNull(silent.firstEpisode.notificationPreview())
        assertEquals(LaunchDestination.Chat("testhikaye"), planLaunch(PlayerSave.empty(), true, silent).destination)
    }

    private class Episodes(private val available: Map<String, CompiledEpisode>, private val broken: Set<String> = emptySet()) :
        EpisodeSource {
        override suspend fun index(storyId: String): StoryIndex? = null

        override suspend fun episode(storyId: String, ref: EpisodeRef): CompiledEpisode? {
            check(storyId !in broken) { "bozuk bölüm" }
            return available[storyId]?.takeIf { ref == EpisodeRef(1, 1) }
        }
    }

    @Test
    fun firstStoryIsTheFirstWithAPublishedFirstEpisode() = runTest {
        val found = findFirstStory(listOf("gece0312", "kayipsinyal", "testhikaye"), Episodes(mapOf("testhikaye" to first.firstEpisode)))
        assertEquals("testhikaye", found?.id)
    }

    /** §4: ilk hikâyenin bölümü okunamıyorsa karşılama başka hikâyeyle başlamaz, açılış mesaj kutusudur. */
    @Test
    fun unreadableFirstEpisodeOpensTheInbox() = runTest {
        val gece = episode("gece0312", listOf(Node.Message(1, "Selin", "merhaba")))
        val episodes = Episodes(mapOf("gece0312" to gece, "testhikaye" to first.firstEpisode), broken = setOf("gece0312"))
        val found = findFirstStory(listOf("gece0312", "testhikaye"), episodes)
        assertNull(found)
        assertEquals(LaunchDestination.Inbox, planLaunch(PlayerSave.empty(), warningShown = true, firstStory = found).destination)
    }
}
