package app.chompass.ui.progress

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import app.chompass.AppContainer
import app.chompass.R
import app.chompass.services.ProgressPhoto
import app.chompass.services.ProgressPhotoStore
import app.chompass.ui.components.AvenButton
import app.chompass.ui.components.AvenButtonVariant
import app.chompass.ui.components.ChompassConfirmDialog
import app.chompass.ui.components.InAppCameraCaptureDialog
import app.chompass.ui.components.contentMaxWidth
import app.chompass.ui.icons.AvenIcons
import app.chompass.ui.settings.SettingsTopBar
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Progress photos: a grid by date, newest first, with the camera (or a picked
 * image) to add one, a full-screen view and delete. [autoCapture] opens the
 * camera on arrival, for the Monday reminder's tap.
 */
@Composable
fun ProgressPhotosScreen(container: AppContainer, autoCapture: Boolean = false, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Bumped after every write so the grid re-reads the folder.
    var revision by remember { mutableIntStateOf(0) }
    val photos by produceState(initialValue = emptyList<ProgressPhoto>(), revision) {
        value = withContext(Dispatchers.IO) { ProgressPhotoStore.list(context) }
    }
    var showCamera by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<ProgressPhoto?>(null) }
    var deleting by remember { mutableStateOf<ProgressPhoto?>(null) }

    fun saveBytes(bytes: ByteArray) {
        scope.launch {
            withContext(Dispatchers.IO) { ProgressPhotoStore.save(context, bytes) }
            revision++
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showCamera = true
    }
    fun openCamera() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            showCamera = true
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes != null) saveBytes(bytes)
            }
        }
    }
    fun openGallery() {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // Once per arrival from the reminder, not again after rotation.
    var autoCaptureDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoCapture) {
        if (autoCapture && !autoCaptureDone) {
            autoCaptureDone = true
            openCamera()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            SettingsTopBar(
                title = stringResource(R.string.progress_photos_title),
                onBack = onBack,
                backContentDescription = stringResource(R.string.nav_progress),
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .contentMaxWidth()
                .padding(padding)
                .padding(horizontal = AvenSpace.s16),
            contentPadding = PaddingValues(top = AvenSpace.s12, bottom = AvenSpace.s32),
            horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
                    Text(
                        stringResource(R.string.progress_photos_hint),
                        style = AvenType.body,
                        color = AvenTheme.colors.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(AvenSpace.s8)) {
                        AvenButton(
                            text = stringResource(R.string.progress_photos_take),
                            onClick = ::openCamera,
                            icon = AvenIcons.Filled.PhotoCamera,
                        )
                        AvenButton(
                            text = stringResource(R.string.progress_photos_pick),
                            onClick = ::openGallery,
                            variant = AvenButtonVariant.Tonal,
                        )
                    }
                    if (photos.isEmpty()) {
                        Text(
                            stringResource(R.string.progress_photos_empty),
                            style = AvenType.body,
                            color = AvenTheme.colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = AvenSpace.s24).fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            items(photos, key = { it.file.name }) { photo ->
                ProgressPhotoTile(photo = photo, onClick = { viewing = photo })
            }
        }
    }

    if (showCamera) {
        InAppCameraCaptureDialog(
            onCapture = { bytes ->
                showCamera = false
                saveBytes(bytes)
            },
            onDismiss = { showCamera = false },
            onOpenGallery = {
                showCamera = false
                openGallery()
            },
        )
    }

    viewing?.let { photo ->
        ProgressPhotoViewer(
            photo = photo,
            onDismiss = { viewing = null },
            onDelete = { deleting = photo },
        )
    }

    deleting?.let { photo ->
        ChompassConfirmDialog(
            title = stringResource(R.string.progress_photos_delete_title),
            message = stringResource(R.string.progress_photos_delete_message),
            confirmText = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                deleting = null
                viewing = null
                scope.launch {
                    withContext(Dispatchers.IO) { ProgressPhotoStore.delete(photo) }
                    revision++
                }
            },
            onDismissRequest = { deleting = null },
        )
    }
}

/** A square thumbnail with its date under it. */
@Composable
private fun ProgressPhotoTile(photo: ProgressPhoto, onClick: () -> Unit) {
    val label = remember(photo.takenAt) { photoDateLabel(photo.takenAt) }
    Column(
        Modifier.clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(AvenSpace.s4),
    ) {
        PhotoBitmap(
            file = photo.thumbnail.takeIf { it.exists() } ?: photo.file,
            contentDescription = label,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(AvenRadius.md))
                .background(AvenTheme.colors.surfaceContainerHigh),
            contentScale = ContentScale.Crop,
        )
        Text(
            label,
            style = AvenType.labelSm,
            color = AvenTheme.colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** Full-screen photo on black, its date and Delete. */
@Composable
private fun ProgressPhotoViewer(photo: ProgressPhoto, onDismiss: () -> Unit, onDelete: () -> Unit) {
    val label = remember(photo.takenAt) { photoDateLabel(photo.takenAt, withYear = true) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(AvenSpace.s16),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s12),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = AvenType.titleSection, color = Color.White, modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AvenIcons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = Color.White)
                }
            }
            PhotoBitmap(
                file = photo.file,
                contentDescription = label,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentScale = ContentScale.Fit,
            )
            AvenButton(
                text = stringResource(R.string.action_delete),
                onClick = onDelete,
                variant = AvenButtonVariant.DangerText,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

/** Decodes [file] off the main thread; nothing while it loads. */
@Composable
internal fun PhotoBitmap(
    file: File,
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale,
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) { ProgressPhotoStore.loadBitmap(file) }
    }
    Box(modifier) {
        bitmap?.let {
            Image(
                it.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** "lun. 14 déc." (or with the year), in the device's own order. */
internal fun photoDateLabel(at: LocalDateTime, withYear: Boolean = false): String {
    val locale = Locale.getDefault()
    val skeleton = if (withYear) "EEEdMMMy" else "EEEdMMM"
    return at.format(
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale),
    )
}
