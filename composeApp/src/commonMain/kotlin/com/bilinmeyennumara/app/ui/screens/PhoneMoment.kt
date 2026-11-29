package com.bilinmeyennumara.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.rememberStoryImage
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.ui.effects.DustLayer
import com.bilinmeyennumara.app.ui.effects.LocalEffects
import com.bilinmeyennumara.app.ui.effects.ParallaxOffset
import com.bilinmeyennumara.app.ui.effects.parallax
import com.bilinmeyennumara.engine.model.Region
import kotlinx.coroutines.delay

/**
 * Telefon anı (E4). Rapor: kamera geri çekilir; karanlık bir odada elde tutulan stilize bir telefon görünür; oda
 * hikâyeye göre değişir: ışık söner, kapı aralığında bir gölge belirir.
 *
 * Sohbet (telefonun ekranı) [content] olarak verilir ve olduğu gibi çalışmaya devam eder. Kamera hareketi ve oda sadece
 * çizim katmanında (graphicsLayer, drawWithCache) değişir: animasyon sırasında düzen yeniden hesaplanmaz ve her karede
 * yeniden oluşturma (recomposition) olmaz. Oda görselleri (I2) gelene kadar oda çizimle kurulur.
 *
 * @param room telefon anındaki oda ve görselindeki kapı aralığı (I2); null ise sahne modu
 * @param light ışığın parlaklığı (0 karanlık, 1 açık), bkz. [rememberLight]
 */
@Composable
fun PhoneMomentLayout(
    room: PhoneRoom?,
    light: State<Float>,
    modifier: Modifier = Modifier,
    parallax: State<ParallaxOffset>? = null,
    content: @Composable () -> Unit,
) {
    val roomId = room?.id
    val camera = animateFloatAsState(if (roomId != null) 1f else 0f, tween(CAMERA_MILLIS, easing = FastOutSlowInEasing), label = "kamera")
    // Çıkış animasyonu sırasında oda kaybolmasın: son oda hatırlanır.
    var shownRoom by remember { mutableStateOf(room ?: PhoneRoom("")) }
    if (room != null && room != shownRoom) shownRoom = room
    val shadow = remember { Animatable(0f) }
    LaunchedEffect(roomId) {
        shadow.snapTo(0f)
        if (roomId != null) {
            delay(SHADOW_DELAY_MILLIS)
            shadow.animateTo(1f, tween(SHADOW_MILLIS))
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().then(parallax?.let { Modifier.parallax(it) } ?: Modifier)) {
            RoomBackground(shownRoom, camera, light, shadow.asState())
            // Lambanın ışığında süzülen toz; ışık sönünce kaybolur.
            if (LocalEffects.current.particles && roomId != null) {
                DustLayer(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = camera.value }, brightness = light)
            }
        }
        val bezel = Bn.colors.background
        Box(
            modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = phoneTransform(camera.value)
                    scaleX = t.scale
                    scaleY = t.scale
                    rotationZ = t.rotationDegrees
                    translationY = size.height * t.offsetFraction
                    shape = RoundedCornerShape(t.cornerDp.dp)
                    clip = camera.value > 0f
                    shadowElevation = PHONE_ELEVATION_DP.dp.toPx() * camera.value
                }.drawWithContent {
                    drawContent()
                    val p = camera.value
                    if (p > 0f) {
                        val width = BEZEL_DP.dp.toPx() * p
                        val corner = phoneTransform(p).cornerDp.dp.toPx()
                        drawRoundRect(
                            color = bezel,
                            topLeft = Offset(width / 2, width / 2),
                            size = Size(size.width - width, size.height - width),
                            cornerRadius = CornerRadius(corner - width / 2),
                            style = Stroke(width),
                        )
                    }
                },
        ) {
            content()
        }
    }
}

/**
 * Işığın parlaklığı. Işık sönerken ve yanarken birkaç kez titrer (bkz. [flickerSteps]); kayıttan açılınca titremeden
 * doğru durumda başlar. [flicker] false ise ("efektleri azalt") titremeden bir anda değişir.
 */
@Composable
fun rememberLight(lightOff: Boolean, flicker: Boolean = true): State<Float> {
    val light = remember { Animatable(if (lightOff) DARK else 1f) }
    LaunchedEffect(lightOff, flicker) {
        val target = if (lightOff) DARK else 1f
        when {
            light.value == target -> Unit

            // Efektleri azalt: yanıp sönme yok, ışık bir anda değişir (ışık hassasiyeti).
            !flicker -> light.snapTo(target)

            else -> flickerSteps(toDark = lightOff).forEach { (value, millis) -> light.animateTo(value, tween(millis)) }
        }
    }
    return light.asState()
}

/** Oda: duvar, zemin, tavan lambası, aralık kapı ve kapı aralığında beliren gölge. Kamera geri çekildikçe görünür. */
@Composable
private fun Room(layout: RoomLayout, camera: State<Float>, light: State<Float>, shadow: State<Float>) {
    val accent = Bn.accent.accent
    val wallTop = Bn.colors.surface
    val wallBottom = Bn.colors.background
    Spacer(
        modifier =
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = camera.value }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val wall = Brush.verticalGradient(listOf(wallTop, wallBottom), endY = h * FLOOR_LINE)
                val floor = Brush.verticalGradient(listOf(Color.Black, wallBottom), startY = h * FLOOR_LINE, endY = h)
                val lampCenter = Offset(w / 2, h * LAMP_HEIGHT)
                val lamp = Brush.radialGradient(listOf(accent.copy(alpha = LAMP_GLOW), Color.Transparent), lampCenter, w * LAMP_REACH)
                val doorLeft = w * layout.doorX
                val doorTop = h * DOOR_TOP
                val doorSize = Size(w * DOOR_WIDTH, h * (FLOOR_LINE - DOOR_TOP))
                val gapX = if (layout.doorOnLeft) doorLeft + doorSize.width - w * GAP_WIDTH else doorLeft
                val gap = Brush.horizontalGradient(listOf(accent.copy(alpha = GAP_GLOW), accent), gapX, gapX + w * GAP_WIDTH)
                onDrawBehind {
                    val p = camera.value
                    if (p <= 0f) return@onDrawBehind
                    // Kamera geri çekilirken oda hafifçe uzaklaşır (yakından geniş açıya).
                    val zoom = ROOM_ZOOM + (1f - ROOM_ZOOM) * p
                    scale(zoom, zoom, pivot = center) {
                        drawRect(wall, size = Size(w, h * FLOOR_LINE))
                        drawRect(floor, topLeft = Offset(0f, h * FLOOR_LINE), size = Size(w, h * (1 - FLOOR_LINE)))
                        drawCircle(lamp, radius = w * LAMP_REACH, center = lampCenter, alpha = light.value)
                        // Işık söndükçe oda kararır; kapı aralığından sızan ışık karanlıkta tek ışık kalır.
                        drawRect(Color.Black, alpha = (1f - light.value) * DARKNESS)
                        drawRect(wallTop, topLeft = Offset(doorLeft, doorTop), size = doorSize, alpha = DOOR_ALPHA)
                        drawRect(gap, topLeft = Offset(gapX, doorTop), size = Size(w * GAP_WIDTH, doorSize.height))
                        // Gölge: aralıktaki ışığın önüne geçen biri.
                        val figureTop = doorTop + doorSize.height * FIGURE_TOP
                        drawRect(
                            Color.Black,
                            topLeft = Offset(gapX, figureTop),
                            size = Size(w * GAP_WIDTH, doorSize.height * FIGURE_HEIGHT),
                            alpha = shadow.value * FIGURE_ALPHA,
                        )
                    }
                }
            },
    )
}

/** Odanın görseli varsa o (I2), yoksa çizimle kurulan oda. */
@Composable
private fun RoomBackground(room: PhoneRoom, camera: State<Float>, light: State<Float>, shadow: State<Float>) {
    val image = rememberStoryImage(ImageFolder.ROOM, room.id.takeIf { it.isNotEmpty() })
    if (image != null) {
        ImageRoom(image, room.door, camera, light, shadow)
    } else {
        Room(roomLayout(room.id), camera, light, shadow)
    }
}

/**
 * Odanın görseli (I2): ekranı dolduracak şekilde kırpılır (ortası telefonun arkasında kalır), ışık söndükçe kararır;
 * kapı aralığı ([door], görselin oranı olarak) biliniyorsa gölge oraya çizilir.
 */
@Composable
private fun ImageRoom(image: ImageBitmap, door: Region?, camera: State<Float>, light: State<Float>, shadow: State<Float>) {
    Spacer(
        modifier =
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = camera.value }
            .drawWithCache {
                val crop = cropOf(image.width, image.height, size)
                val figure = door?.let { figureIn(it, crop, size) }
                onDrawBehind {
                    val p = camera.value
                    if (p <= 0f) return@onDrawBehind
                    val zoom = ROOM_ZOOM + (1f - ROOM_ZOOM) * p
                    scale(zoom, zoom, pivot = center) {
                        drawImage(
                            image,
                            srcOffset = crop.offset,
                            srcSize = crop.size,
                            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                        )
                        drawRect(Color.Black, alpha = (1f - light.value) * DARKNESS)
                        figure?.let { drawRect(Color.Black, topLeft = it.topLeft, size = it.size, alpha = shadow.value * FIGURE_ALPHA) }
                    }
                }
            },
    )
}

/** Görselin, [target]'ı kırparak dolduran parçası (ortadan; ContentScale.Crop gibi). */
internal data class ImageCrop(val offset: IntOffset, val size: IntSize)

internal fun cropOf(width: Int, height: Int, target: Size): ImageCrop {
    val scale = maxOf(target.width / width, target.height / height)
    val w = (target.width / scale).toInt().coerceIn(1, width)
    val h = (target.height / scale).toInt().coerceIn(1, height)
    return ImageCrop(IntOffset((width - w) / 2, (height - h) / 2), IntSize(w, h))
}

/** Kapı aralığında beliren gölge: aralığın ([door], görselin oranı) ekrandaki yerinin orta-alt kısmı. */
internal fun figureIn(door: Region, crop: ImageCrop, target: Size): Rect {
    val sx = target.width / crop.size.width
    val sy = target.height / crop.size.height
    val imageWidth = crop.size.width + crop.offset.x * 2
    val imageHeight = crop.size.height + crop.offset.y * 2
    val left = (door.x * imageWidth - crop.offset.x) * sx
    val top = (door.y * imageHeight - crop.offset.y) * sy
    val width = door.width * imageWidth * sx
    val height = door.height * imageHeight * sy
    return Rect(Offset(left, top + height * FIGURE_TOP), Size(width, height * FIGURE_HEIGHT))
}

/** Telefon anının odası: kimliği ve görselindeki kapı aralığı (hikâye dizininden, I2; yoksa çizimle kurulan oda). */
data class PhoneRoom(val id: String, val door: Region? = null)

/** Telefonun kamera ilerlemesine ([progress] 0 sahne, 1 telefon anı) göre duruşu. */
internal data class PhoneTransform(val scale: Float, val rotationDegrees: Float, val offsetFraction: Float, val cornerDp: Float)

internal fun phoneTransform(progress: Float): PhoneTransform {
    val p = progress.coerceIn(0f, 1f)
    return PhoneTransform(
        scale = 1f + (PHONE_SCALE - 1f) * p,
        rotationDegrees = PHONE_TILT * p,
        offsetFraction = PHONE_DROP * p,
        cornerDp = PHONE_CORNER_DP * p,
    )
}

/** Odanın yerleşimi. Oda görselleri (I2) gelene kadar odanın kimliğinden türetilir: aynı oda hep aynı görünür. */
internal data class RoomLayout(val doorOnLeft: Boolean) {
    val doorX: Float get() = if (doorOnLeft) DOOR_MARGIN else 1f - DOOR_MARGIN - DOOR_WIDTH
}

internal fun roomLayout(roomId: String): RoomLayout = RoomLayout(doorOnLeft = roomId.hashCode() and 1 == 0)

/** Işığın sönme ya da yanma titremesi: (parlaklık, süre ms) adımları; son adım hedef parlaklıktır. */
internal fun flickerSteps(toDark: Boolean): List<Pair<Float, Int>> = if (toDark) FLICKER_TO_DARK else FLICKER_TO_LIGHT

/** Işık sönükken kalan parlaklık. */
internal const val DARK = 0.08f

private val FLICKER_TO_DARK = listOf(0.35f to 60, 0.9f to 80, 0.2f to 50, 0.7f to 120, DARK to 260)
private val FLICKER_TO_LIGHT = listOf(0.5f to 80, 0.15f to 60, 0.85f to 90, 0.4f to 70, 1f to 220)

private const val CAMERA_MILLIS = 900
private const val SHADOW_DELAY_MILLIS = 4_000L
private const val SHADOW_MILLIS = 2_500
private const val PHONE_SCALE = 0.8f
private const val PHONE_TILT = -2.5f
private const val PHONE_DROP = 0.05f
private const val PHONE_CORNER_DP = 34f
private const val PHONE_ELEVATION_DP = 28f
private const val BEZEL_DP = 9f
private const val ROOM_ZOOM = 1.15f
private const val FLOOR_LINE = 0.74f
private const val LAMP_HEIGHT = 0.04f
private const val LAMP_REACH = 0.55f
private const val LAMP_GLOW = 0.45f
private const val DARKNESS = 0.85f
private const val DOOR_MARGIN = 0.012f
private const val DOOR_WIDTH = 0.1f
private const val DOOR_TOP = 0.3f
private const val DOOR_ALPHA = 0.9f
private const val GAP_WIDTH = 0.012f
private const val GAP_GLOW = 0.3f
private const val FIGURE_TOP = 0.18f
private const val FIGURE_HEIGHT = 0.62f
private const val FIGURE_ALPHA = 0.9f
