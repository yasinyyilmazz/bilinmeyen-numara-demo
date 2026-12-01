package com.bilinmeyennumara.app.navigation

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** Rotalar uygulama yeniden başlatıldığında geri yüklenebilmeli: kaydet → oku aynı rotayı vermeli. */
class RoutesTest {
    @Test
    fun parameterizedRoutesSurviveSerialization() {
        val game = GameRoute("gece0312")
        assertEquals(game, Json.decodeFromString<GameRoute>(Json.encodeToString(game)))

        val archive = ArchiveRoute("ayla1998")
        assertEquals(archive, Json.decodeFromString<ArchiveRoute>(Json.encodeToString(archive)))

        val endingCard = EndingCardRoute("ayla1998", 1, "gizli")
        assertEquals(endingCard, Json.decodeFromString<EndingCardRoute>(Json.encodeToString(endingCard)))
    }

    @Test
    fun objectRoutesSurviveSerialization() {
        assertEquals(InboxRoute, Json.decodeFromString<InboxRoute>(Json.encodeToString(InboxRoute)))
        assertEquals(SettingsRoute, Json.decodeFromString<SettingsRoute>(Json.encodeToString(SettingsRoute)))
        assertEquals(DesignPreviewRoute, Json.decodeFromString<DesignPreviewRoute>(Json.encodeToString(DesignPreviewRoute)))
        assertEquals(JumpToEpisodeRoute, Json.decodeFromString<JumpToEpisodeRoute>(Json.encodeToString(JumpToEpisodeRoute)))
    }
}
