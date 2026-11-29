package com.bilinmeyennumara.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.bilinmeyennumara.app.resources.Res
import com.bilinmeyennumara.app.resources.a11y_photo
import com.bilinmeyennumara.app.resources.archive_empty
import com.bilinmeyennumara.app.resources.archive_hint
import com.bilinmeyennumara.app.resources.archive_title
import com.bilinmeyennumara.app.story.GalleryItem
import com.bilinmeyennumara.app.story.ImageFolder
import com.bilinmeyennumara.app.story.StoryInfo
import com.bilinmeyennumara.app.story.rememberStoryImage
import com.bilinmeyennumara.app.theme.Bn
import com.bilinmeyennumara.app.theme.BnSpacing
import com.bilinmeyennumara.app.ui.components.InfoNote
import com.bilinmeyennumara.app.ui.components.ScreenScaffold
import com.bilinmeyennumara.app.ui.design.LocalImageDescriptions
import com.bilinmeyennumara.app.ui.design.PHOTO_ASPECT
import com.bilinmeyennumara.app.ui.design.PlaceholderPhoto
import org.jetbrains.compose.resources.stringResource

/**
 * Oyun içi galeri, Arşiv (E6): hikâyede değişen fotoğraflar ve gazete küpürleri, şu anki hâlleriyle (`@galeri`).
 * Dokununca tam ekran, yakınlaştırılabilir açılır.
 *
 * @param items yüklenirken null
 */
@Composable
fun ArchiveScreen(story: StoryInfo, items: List<GalleryItem>?, onBack: () -> Unit) {
    var viewing by remember { mutableStateOf<GalleryItem?>(null) }
    ScreenScaffold(title = stringResource(Res.string.archive_title), overline = stringResource(story.title), onBack = onBack) {
        when {
            items == null -> Unit

            items.isEmpty() -> InfoNote(stringResource(Res.string.archive_empty))

            else -> {
                Text(text = stringResource(Res.string.archive_hint), style = Bn.typography.body, color = Bn.colors.textSecondary)
                items.chunked(COLUMNS).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BnSpacing.sm)) {
                        row.forEach { item -> ArchiveTile(item, onOpen = { viewing = item }, modifier = Modifier.weight(1f)) }
                        repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
    viewing?.let { item ->
        val descriptions = item.description?.let { mapOf(item.photoId to it) }.orEmpty()
        CompositionLocalProvider(LocalImageDescriptions provides descriptions) {
            PhotoDialog(photoId = item.photoId, caption = null, onClose = { viewing = null }, folder = ImageFolder.GALLERY)
        }
    }
}

@Composable
private fun ArchiveTile(item: GalleryItem, onOpen: () -> Unit, modifier: Modifier) {
    val description = item.description ?: stringResource(Res.string.a11y_photo)
    val image = rememberStoryImage(ImageFolder.GALLERY, item.photoId)
    val tile =
        modifier
            .aspectRatio(PHOTO_ASPECT)
            .clip(RoundedCornerShape(BnSpacing.cardRadius))
            .clickable(role = Role.Image, onClick = onOpen)
            .semantics { contentDescription = description }
            .testTag("arsiv-${item.itemId}")
    if (image != null) {
        Image(bitmap = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = tile)
    } else {
        PlaceholderPhoto(photoId = item.photoId, modifier = tile)
    }
}

private const val COLUMNS = 2
