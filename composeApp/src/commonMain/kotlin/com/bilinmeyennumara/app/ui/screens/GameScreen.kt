package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.game.GamePrompt
import com.bilinmeyennumara.app.game.GameUiState
import com.bilinmeyennumara.app.game.GameViewModel
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_battery
import com.bilinmeyennumara.app.resources.a11y_episode_label
import com.bilinmeyennumara.app.resources.action_back
import com.bilinmeyennumara.app.resources.game_episode_label
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.story.rememberStoryImage
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.design.LocalImageDescriptions
import com.bilinmeyennumara.app.ui.design.TypingIndicator
import com.bilinmeyennumara.app.ui.design.turkishUppercase
import com.bilinmeyennumara.app.ui.effects.LocalEffects
import com.bilinmeyennumara.app.ui.effects.RainLayer
import com.bilinmeyennumara.app.ui.effects.glitchTones
import com.bilinmeyennumara.app.ui.effects.parallax
import com.bilinmeyennumara.app.ui.effects.rememberParallax
import com.bilinmeyennumara.app.ui.effects.rememberScreenEffects
import com.bilinmeyennumara.app.ui.effects.screenEffects
import com.bilinmeyennumara.engine.save.HistoryEntry
import com.bilinmeyennumara.engine.save.Stage
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Oyun ekranı, sahne modu (E3). Rapor: tam ekran atmosferik sahne; mesajlar yarı saydam balonlarla süzülür,
 * seçimler altta büyük kartlar. Görseller (I2) gelene kadar sahne hikâyenin renginden bir geçiştir.
 *
 * @param developerTools geliştirme sürümünde beklemeyi atlama düğmesi görünür (gerçek atlama H2'de)
 */
@Composable
fun GameScreen(
    story: StoryInfo,
    navigation: GameNavigation,
    developerTools: Boolean,
    viewModel: GameViewModel = koinViewModel(key = "oyun-${story.id}") { parametersOf(story.id) },
) {
    val state by viewModel.state.collectAsState()
    val offer = rememberWaitOffer()
    val answerNotifications = rememberNotificationAnswer(viewModel)
    val send = rememberActionSender(viewModel)
    WaitSeen(state.prompt is GamePrompt.Wait)
    val viewing = remember { mutableStateOf<HistoryEntry.Message?>(null) }
    // Delil görüntüleyicisi açık mı; yeni soruda kapanır.
    val evidenceOpen = remember(state.promptId) { mutableStateOf(false) }
    val effects = LocalEffects.current
    val light = rememberLight(state.stage.lightOff, flicker = effects.lightFlicker)
    val parallax = rememberParallax(enabled = effects.parallax)
    val screen = rememberScreenEffects(state.effect)
    val tones = glitchTones(Bn.accent.accent)
    val voices = GameSound(story.id, state)
    Box(modifier = Modifier.fillMaxSize().background(Bn.colors.background).screenEffects(screen, tones)) {
        // Telefon anında bütün sohbet (üst çubuk, mesajlar, kartlar) odadaki telefonun ekranı olur.
        val room = state.stage.phoneRoomId
        PhoneMomentLayout(room = room?.let { PhoneRoom(it, state.doors[it]) }, light = light, parallax = parallax) {
            Box(modifier = Modifier.fillMaxSize().background(Bn.colors.background)) {
                Box(modifier = Modifier.fillMaxSize().parallax(parallax)) {
                    SceneBackground(state.stage.sceneId, light)
                    if (effects.particles && state.stage.raining()) RainLayer(modifier = Modifier.fillMaxSize())
                }
                Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    TopBar(story, state.battery, navigation.onBack, navigation.onOpenStoryCard)
                    CompositionLocalProvider(LocalStoryVoices provides voices) {
                        ChatLog(state, onOpenPhoto = { viewing.value = it }, modifier = Modifier.weight(1f))
                    }
                    // "Selin bunu hatırlayacak" (E8): oyuncunun son cevabının altında, sağda.
                    GameNotes(state, viewModel, modifier = Modifier.align(Alignment.End).padding(horizontal = BnSpacing.md))
                    BottomPanel(
                        state,
                        developerTools,
                        offer,
                        PanelCallbacks(
                            onAction = { action -> send(state.promptId, action) },
                            onOpenEvidence = { evidenceOpen.value = true },
                            onOpenStore = navigation.onOpenStore,
                            onOpenEndingCard = navigation.onOpenEndingCard,
                            onAnswerNotifications = { wants -> answerNotifications(state.promptId, wants) },
                            onOpenInbox = navigation.onOpenInbox,
                        ),
                    )
                }
            }
        }
        // Görsel betimlemeleri büyütülmüş fotoğrafa ve delile (E9 §6).
        CompositionLocalProvider(LocalImageDescriptions provides state.descriptions) {
            GameOverlays(state, viewModel, viewing, evidenceOpen)
        }
    }
}

/**
 * Oyun ekranından çıkışlar. [onOpenEndingCard] sezon sonunda alınan sonun kartını açar; [onOpenInbox] bölüm sonundan
 * mesaj kutusuna döner (E8).
 */
data class GameNavigation(
    val onBack: () -> Unit,
    val onOpenStoryCard: () -> Unit,
    val onOpenStore: () -> Unit,
    val onOpenEndingCard: (season: Int, endingId: String) -> Unit,
    val onOpenInbox: () -> Unit,
)

/**
 * Sahne: `@sahne` görseli (I2), üstünde mesajların okunması için alta doğru koyulaşan bir perde; görseli yoksa vurgu renginden
 * karanlığa geçiş. Işık sönünce sahne kararır; mesajlar okunur kalır. Parlaklık sadece çizimde okunur.
 */
@Composable
private fun SceneBackground(sceneId: String?, light: State<Float>) {
    val image = rememberStoryImage(ImageFolder.IMAGE, sceneId)
    if (image != null && !Bn.highContrast) {
        val scrim = Brush.verticalGradient(0f to Color.Transparent, SCRIM_START to Color.Transparent, 1f to Bn.colors.background)
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                drawRect(scrim)
                drawRect(Color.Black, alpha = (1f - light.value) * SCENE_DARKNESS)
            },
        )
        return
    }
    // Yüksek kontrastta (E9 §5.3) renkli geçiş yerine düz koyu zemin: metnin arkası hep aynı.
    val stops =
        if (Bn.highContrast) {
            listOf(Bn.colors.background, Bn.colors.background)
        } else {
            listOf(Bn.accent.accentMuted, Bn.colors.surface, Bn.colors.sceneScrim, Bn.colors.background)
        }
    val gradient = Brush.verticalGradient(stops)
    Box(
        modifier =
        Modifier
            .fillMaxSize()
            .background(gradient)
            .drawWithContent {
                drawContent()
                drawRect(Color.Black, alpha = (1f - light.value) * SCENE_DARKNESS)
            },
    )
}

/**
 * Üst çubuk: geri, hikâye adı ve maskeli numara (hikâye kartını açar), şarj. Büyük yazıda ad alt satıra iner; "Geri" ve
 * şarj görünür kalır (E9 §4). Maskeli numara "Gizli numara, 47 ile bitiyor" diye okunur (E9 §3.1).
 */
@Composable
internal fun TopBar(story: StoryInfo, battery: Int?, onBack: () -> Unit, onOpenStoryCard: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = BnSpacing.sm, vertical = BnSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.action_back),
            style = Bn.typography.label,
            color = Bn.colors.textSecondary,
            maxLines = 1,
            modifier =
            Modifier
                .heightIn(min = BnSpacing.minTouch)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onBack)
                .wrapContentHeight()
                .padding(horizontal = BnSpacing.sm, vertical = 12.dp),
        )
        Column(
            modifier =
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onOpenStoryCard)
                .padding(horizontal = BnSpacing.sm, vertical = BnSpacing.xs),
        ) {
            Text(text = stringResource(story.title), style = Bn.typography.title, color = Bn.colors.textPrimary)
            MaskedNumber(story)
        }
        battery?.let { BatteryIndicator(it) }
    }
}

@Composable
private fun BatteryIndicator(level: Int) {
    val description = stringResource(Res.string.a11y_battery, level)
    val color = if (level <= LOW_BATTERY) Bn.colors.danger else Bn.accent.accent
    Row(
        modifier = Modifier.padding(horizontal = BnSpacing.sm).semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(modifier = Modifier.size(width = 22.dp, height = 11.dp)) {
            val stroke = 1.5.dp.toPx()
            val tip = 2.dp.toPx()
            val body = Size(size.width - tip, size.height)
            drawRoundRect(color, size = body, cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(stroke))
            drawRect(color, topLeft = Offset(body.width, size.height / 3), size = Size(tip, size.height / 3))
            val inner = (body.width - 2 * stroke * 2) * level.coerceIn(0, 100) / 100f
            drawRect(color, topLeft = Offset(stroke * 2, stroke * 2), size = Size(inner, size.height - 4 * stroke))
        }
        Text(text = "%$level", style = Bn.typography.numeric, color = color)
    }
}

@Composable
private fun ChatLog(state: GameUiState, onOpenPhoto: (HistoryEntry.Message) -> Unit, modifier: Modifier) {
    // Ters liste: en yeni mesaj altta ve alt panel açılınca da görünür kalır.
    val list = rememberLazyListState()
    val count = state.history.size + if (state.typing != null) 1 else 0
    LaunchedEffect(count) {
        list.animateScrollToItem(0)
    }
    LazyColumn(
        state = list,
        reverseLayout = true,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = BnSpacing.md, vertical = BnSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(BnSpacing.sm),
    ) {
        state.typing?.let { speaker -> item(key = "yaziyor") { TypingIndicator(speaker = speaker) } }
        for (index in state.history.indices.reversed()) {
            val entry = state.history[index]
            val previous = state.history.getOrNull(index - 1)
            item(key = "m$index") {
                val newSpeaker = previous.speakerOrNull() != entry.speakerOrNull() || previous?.episode != entry.episode
                HistoryItem(entry, showSpeaker = newSpeaker, onOpenPhoto = onOpenPhoto, descriptions = state.descriptions)
            }
            if (previous == null || previous.episode != entry.episode) {
                item(key = "b$index") { EpisodeLabel(entry.episode.season, entry.episode.episode) }
            }
        }
    }
}

@Composable
internal fun EpisodeLabel(season: Int, episode: Int) {
    // Ekran okuyucuda başlık (bölümler arasında atlanır) ve büyük harfle değil, okunur biçimde (E9 §3.2).
    val spoken = stringResource(Res.string.a11y_episode_label, season, episode)
    Text(
        text = stringResource(Res.string.game_episode_label, season, episode).turkishUppercase(),
        style = Bn.typography.overline,
        color = Bn.colors.textMuted,
        modifier =
        Modifier
            .fillMaxWidth()
            .padding(vertical = BnSpacing.sm)
            .semantics {
                heading()
                contentDescription = spoken
            },
        textAlign = TextAlign.Center,
    )
}

/** Sahnenin ortam sesi yağmur mu (`@sahne ... ortam=yagmur`); yağmur parçacıkları buna göre. */
internal fun Stage.raining(): Boolean = ambienceId?.contains(RAIN_AMBIENCE) == true

/** Konuşan değişince adı gösterilir; oyuncunun satırları için null. */
private fun HistoryEntry?.speakerOrNull(): String? = (this as? HistoryEntry.Message)?.speaker

private const val LOW_BATTERY = 10
private const val RAIN_AMBIENCE = "yagmur"
private const val SCENE_DARKNESS = 0.7f

/** Sahne görselinin üst kısmı açık kalır; perde buradan sonra koyulaşır (mesajlar ekranın altında). */
private const val SCRIM_START = 0.35f
