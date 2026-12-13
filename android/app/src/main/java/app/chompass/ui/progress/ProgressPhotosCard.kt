package app.chompass.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.chompass.R
import app.chompass.services.ProgressPhoto
import app.chompass.services.ProgressPhotoStore
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * « Photos de progression » card on Progress: the four latest photos and how
 * many there are, or an invitation to take the first one. The card opens the
 * full grid; « Prendre une photo » opens the camera directly.
 */
@Composable
internal fun ProgressPhotosCard(onOpen: () -> Unit, onTakePhoto: () -> Unit) {
    val context = LocalContext.current
    val photos by produceState(initialValue = emptyList<ProgressPhoto>()) {
        value = withContext(Dispatchers.IO) { ProgressPhotoStore.list(context) }
    }
    CardSection {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(AvenSpace.s16),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.progress_photos_title),
                    style = AvenType.titleSection,
                    color = AvenTheme.colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (photos.isNotEmpty()) {
                    Text(
                        stringResource(R.string.home_view_more),
                        style = AvenType.body,
                        fontWeight = FontWeight.Medium,
                        color = AvenTheme.colors.primary,
                    )
                }
            }
            if (photos.isEmpty()) {
                Text(
                    stringResource(R.string.progress_photos_card_empty),
                    style = AvenType.body,
                    color = AvenTheme.colors.onSurfaceVariant,
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                    val latest = photos.take(4)
                    latest.forEach { photo ->
                        PhotoBitmap(
                            file = photo.thumbnail.takeIf { it.exists() } ?: photo.file,
                            contentDescription = photoDateLabel(photo.takenAt),
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(3f / 4f)
                                .clip(RoundedCornerShape(AvenRadius.md))
                                .background(AvenTheme.colors.surfaceContainerHigh),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    // Keep four equal slots so one photo is not stretched wide.
                    repeat(4 - latest.size) { Spacer(Modifier.weight(1f)) }
                }
                Text(
                    pluralStringResource(
                        R.plurals.progress_photos_count,
                        photos.size,
                        photos.size,
                        photoDateLabel(photos.first().takenAt),
                    ),
                    style = AvenType.caption,
                    color = AvenTheme.colors.onSurfaceVariant,
                )
            }
            AvenButton(
                text = stringResource(R.string.progress_photos_take),
                onClick = onTakePhoto,
                variant = AvenButtonVariant.Tonal,
                icon = AvenIcons.Filled.PhotoCamera,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
