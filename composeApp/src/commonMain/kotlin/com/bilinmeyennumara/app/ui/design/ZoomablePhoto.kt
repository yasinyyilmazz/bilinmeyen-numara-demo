package com.bilinmeyennumara.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_photo
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.PhotoRef
import com.bilinmeyennumara.app.story.rememberStoryImage
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.engine.model.Region
import org.jetbrains.compose.resources.stringResource

/** Fotoğrafların en-boy oranı (dikey). Görseller (I2) kendi oranlarıyla gelince oradan okunacak. */
const val PHOTO_ASPECT: Float = 3f / 4f

/** Yakınlaştırılabilir fotoğrafın test etiketi (duman testleri dokunuşu buraya verir). */
const val ZOOMABLE_PHOTO_TAG: String = "yakinlastirilabilir-foto"

/**
 * Görsel betimlemeleri (E9 §6): fotoğraf kimliği (`kapi_alti`, `öğe/durum`) → betimleme. Oyun ekranı ve Arşiv verir;
 * büyütülmüş fotoğraf ekran okuyucuya bununla okunur.
 */
val LocalImageDescriptions = staticCompositionLocalOf<Map<String, String>> { emptyMap() }

/**
 * Yakınlaştırılabilir fotoğraf (delil, Arşiv, sohbetteki fotoğraflar; E6): iki parmakla yakınlaştır ve kaydır,
 * çift dokununca yakınlaş ya da geri dön. [onMark] verilirse tek dokunuş fotoğrafta bir yeri işaretler.
 * Görseller (I2) gelene kadar yer tutucu çizilir; [highlight] yer tutucuda ayrıntının durduğu yerdir.
 *
 * @param mark işaretlenen yer, fotoğrafın oranı olarak (0..1); yakınlaştırınca fotoğrafla birlikte kayar
 * @param onMark (yer, parmak payı): ikisi de fotoğrafın oranı olarak; parmak payı o anki yakınlaştırmaya göre
 */
@Composable
fun ZoomablePhoto(
    photo: PhotoRef,
    modifier: Modifier = Modifier,
    highlight: Region? = null,
    mark: Offset? = null,
    onMark: ((point: Offset, tolerance: Float) -> Unit)? = null,
) {
    val photoId = photo.id
    var transform by remember(photoId) { mutableStateOf(PhotoTransform()) }
    val image = rememberStoryImage(photo.folder, photoId)
    val markHandler by rememberUpdatedState(onMark)
    val fingerPx = with(LocalDensity.current) { FINGER_RADIUS.toPx() }
    // Görselin betimlemesi (E9 §6, LocalImageDescriptions); yoksa "Fotoğraf".
    val description = LocalImageDescriptions.current[photoId] ?: stringResource(Res.string.a11y_photo)
    val markColor = Bn.accent.accent
    Box(
        modifier =
        modifier
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .background(Bn.colors.surface)
            .pointerInput(photoId) {
                detectTransformGestures { centroid, pan, zoom, _ -> transform = transform.zoomed(centroid, pan, zoom, size.toSize()) }
            }.pointerInput(photoId) {
                detectTapGestures(
                    onDoubleTap = { point -> transform = transform.toggled(point, size.toSize()) },
                    onTap = { point ->
                        val frame = size.toSize()
                        markHandler?.invoke(transform.toPhoto(point, frame), transform.tolerance(fingerPx, frame))
                    },
                )
            }.semantics { contentDescription = description }
            .testTag(ZOOMABLE_PHOTO_TAG),
    ) {
        // Ölçek ve kaydırma sadece çizim katmanında okunur: parmak hareketi ekranı yeniden oluşturmaz.
        val zoomed =
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = transform.scale
                scaleY = transform.scale
                translationX = transform.offset.x
                translationY = transform.offset.y
            }
        if (image != null) {
            // Gerçek fotoğraf (I2): ayrıntı görselin içinde; yer tutucudaki işaretli kutu çizilmez.
            Image(bitmap = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = zoomed)
        } else {
            PlaceholderPhoto(photoId = photoId, highlight = highlight, modifier = zoomed)
        }
        if (mark != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val at = transform.toFrame(mark, size)
                drawCircle(Color.Black, radius = MARK_RADIUS.toPx(), center = at, alpha = 0.35f, style = Stroke(6.dp.toPx()))
                drawCircle(markColor, radius = MARK_RADIUS.toPx(), center = at, style = Stroke(2.5.dp.toPx()))
                drawCircle(markColor, radius = 3.dp.toPx(), center = at)
            }
        }
    }
}

/**
 * Fotoğraf görseli (I2) gelene kadar yer tutucu: karanlık bir oda izlenimi (fotoğraf kimliğinden hep aynı), köşede
 * kimlik; [highlight] yerinde soluk bir ayrıntı.
 */
@Composable
internal fun PlaceholderPhoto(photoId: String, modifier: Modifier = Modifier, highlight: Region? = null) {
    val top = Bn.colors.surfaceRaised
    val bottom = Bn.colors.background
    val line = Bn.colors.textMuted
    val accent = Bn.accent.accent
    val seed = remember(photoId) { photoId.hashCode() }
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(top, bottom)))
            val stroke = Stroke(1.5.dp.toPx())
            val horizon = size.height * (0.55f + (seed and 0xF) / 100f)
            drawLine(line.copy(alpha = 0.5f), Offset(0f, horizon), Offset(size.width, horizon), strokeWidth = stroke.width)
            val doorLeft = size.width * (0.12f + ((seed shr 4) and 0x1F) / 100f)
            val door = Size(size.width * 0.3f, size.height * 0.42f)
            drawRect(line.copy(alpha = 0.35f), topLeft = Offset(doorLeft, horizon - door.height), size = door, style = stroke)
            if (highlight != null) {
                val corner = CornerRadius(2.dp.toPx())
                val at = Offset(highlight.x * size.width, highlight.y * size.height)
                val box = Size(highlight.width * size.width, highlight.height * size.height)
                drawRoundRect(accent.copy(alpha = 0.16f), topLeft = at, size = box, cornerRadius = corner)
                drawRoundRect(accent.copy(alpha = 0.4f), topLeft = at, size = box, cornerRadius = corner, style = Stroke(1.dp.toPx()))
            }
        }
        Text(
            text = photoId,
            style = Bn.typography.overline,
            color = line,
            modifier = Modifier.align(Alignment.BottomStart).padding(BnSpacing.sm),
        )
    }
}

/** Parmağın fotoğrafta kapladığı yarıçap (işaretin bölgeye ne kadar yakın sayılacağı). */
private val FINGER_RADIUS = 18.dp
private val MARK_RADIUS = 18.dp
