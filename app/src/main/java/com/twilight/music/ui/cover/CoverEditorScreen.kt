package com.twilight.music.ui.cover

import android.content.Context
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.container
import com.twilight.music.data.CoverTarget
import com.twilight.music.data.Library
import com.twilight.music.data.hasCustomCover
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Everything the user has adjusted. Shared by the on-screen preview and the final render. */
private data class CoverTransform(
    val zoom: Float = 1f,
    val offset: Offset = Offset.Zero, // in screen pixels, relative to the frame centre
    val quarterTurns: Int = 0,
    val fineRotation: Float = 0f, // -45..45 degrees
    val flipped: Boolean = false,
) {
    val rotation: Float get() = quarterTurns * 90f + fineRotation
}

/**
 * Keeps the picture covering the whole crop frame, so no empty (black) area can end up in the cover.
 *
 * Zoom can't go below "just fills the frame" (a tilted picture needs a bit more zoom), and the
 * picture can only be moved until its edge reaches the frame's edge.
 */
private fun CoverTransform.clampedTo(imageW: Int, imageH: Int, frame: Float): CoverTransform {
    val theta = Math.toRadians(rotation.toDouble())
    val c = abs(cos(theta)).toFloat()
    val s = abs(sin(theta)).toFloat()
    val cover = c + s // how much bigger the frame's footprint is in the picture's own directions (1 when straight)
    val z = max(zoom, cover)
    val scale = frame / min(imageW, imageH) * z
    val reach = frame / 2f * cover // half the frame's footprint along each picture axis
    val limitX = max(0f, imageW * scale / 2f - reach)
    val limitY = max(0f, imageH * scale / 2f - reach)
    // Express "where the frame centre is on the picture" along the picture's own (rotated) axes.
    val cs = cos(theta).toFloat()
    val sn = sin(theta).toFloat()
    val vx = -offset.x
    val vy = -offset.y
    val u = (vx * cs + vy * sn).coerceIn(-limitX, limitX)
    val w = (-vx * sn + vy * cs).coerceIn(-limitY, limitY)
    val back = Offset(u * cs - w * sn, u * sn + w * cs)
    return copy(zoom = z, offset = -back)
}


@Composable
fun CoverEditorScreen(type: String, id: Long, library: Library, onDone: () -> Unit) {
    val context = LocalContext.current
    val container = context.container
    val scope = rememberCoroutineScope()
    val covers by container.covers.covers.collectAsStateWithLifecycle()

    val playlists by container.playlists.playlists.collectAsStateWithLifecycle()
    val target: CoverTarget = when (type) {
        "album" -> CoverTarget.ForAlbum(id)
        "playlist" -> CoverTarget.ForPlaylist(id)
        else -> CoverTarget.ForSong(id)
    }
    val title = when (type) {
        "album" -> stringResource(R.string.cover_album)
        "playlist" -> stringResource(R.string.cover_playlist)
        else -> stringResource(R.string.cover_song)
    }
    val subject = when (type) {
        "album" -> library.albumsById[id]?.title
        "playlist" -> playlists.firstOrNull { it.id == id }?.name
        else -> library.songsById[id]?.title
    }
    val hasCustom = covers.hasCustomCover(target)

    var sourceUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var transform by remember { mutableStateOf(CoverTransform()) }
    // Covers are always saved at 1024 × 1024 ("Medium"): sharp on any screen, small on disk.
    val outputSize = 1024
    var frameSidePx by remember { mutableFloatStateOf(1f) }
    fun update(t: CoverTransform) {
        val b = bitmap
        transform = if (b != null) t.clampedTo(b.width, b.height, frameSidePx) else t
    }
    var autoLaunched by rememberSaveable { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            sourceUri = uri
            transform = CoverTransform()
        }
    }
    fun pickImage() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    // Open the photo picker straight away the first time.
    LaunchedEffect(Unit) {
        if (!autoLaunched && sourceUri == null) {
            autoLaunched = true
            pickImage()
        }
    }
    LaunchedEffect(sourceUri) {
        val uri = sourceUri ?: return@LaunchedEffect
        loading = true
        bitmap = loadBitmap(context, uri)
        loading = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel)) }
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                subject?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Button(
                enabled = bitmap != null && !saving,
                onClick = {
                    val src = bitmap ?: return@Button
                    saving = true
                    scope.launch {
                        val result = withContext(Dispatchers.Default) {
                            renderCover(src, transform, frameSidePx, outputSize)
                        }
                        container.covers.save(target, result)
                        saving = false
                        onDone()
                    }
                },
            ) { Text(if (saving) stringResource(R.string.saving) else stringResource(R.string.save)) }
        }

        // Editing area
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                // The picture can be bigger than this area when zoomed; never draw it over the bars.
                .clipToBounds()
                .background(Color(0xFF16141A)),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val margin = with(density) { 28.dp.toPx() }
            val boxW = with(density) { maxWidth.toPx() }
            val boxH = with(density) { maxHeight.toPx() }
            val frame = min(boxW, boxH) - margin * 2
            frameSidePx = frame.coerceAtLeast(1f)

            val bmp = bitmap
            when {
                loading -> LoadingIndicator(Modifier.size(64.dp))
                bmp == null -> EmptyEditor(hasCustom, onPick = ::pickImage, onRemove = {
                    scope.launch { container.covers.remove(target); onDone() }
                })
                else -> CropCanvas(bmp, transform, frameSidePx, onChange = ::update)
            }
        }

        // Controls
        if (bitmap != null) {
            EditorControls(
                transform = transform,
                onTransform = ::update,
                onPick = ::pickImage,
                hasCustom = hasCustom,
                isAlbum = type == "album",
                onRemove = { scope.launch { container.covers.remove(target); onDone() } },
            )
        }
    }
}

@Composable
private fun CropCanvas(bitmap: Bitmap, transform: CoverTransform, frameSide: Float, onChange: (CoverTransform) -> Unit) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val baseScale = frameSide / min(bitmap.width, bitmap.height)
    val current by androidx.compose.runtime.rememberUpdatedState(transform)
    val density = LocalDensity.current
    val corner = with(density) { 28.dp.toPx() }

    Canvas(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onChange(CoverTransform(quarterTurns = current.quarterTurns, flipped = current.flipped)) })
            }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoomChange, rotationChange ->
                    val t = current
                    val newZoom = (t.zoom * zoomChange).coerceIn(1f, 10f)
                    val factor = newZoom / t.zoom
                    // Zoom around the fingers rather than the picture's centre.
                    val anchor = centroid - Offset(size.width / 2f, size.height / 2f)
                    onChange(
                        t.copy(
                            zoom = newZoom,
                            offset = (t.offset - anchor) * factor + anchor + pan,
                            fineRotation = (t.fineRotation + rotationChange).coerceIn(-45f, 45f),
                        ),
                    )
                }
            },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val scale = baseScale * transform.zoom

        withTransform({
            translate(center.x + transform.offset.x, center.y + transform.offset.y)
            rotate(transform.rotation, pivot = Offset.Zero)
            scale(if (transform.flipped) -scale else scale, scale, pivot = Offset.Zero)
            translate(-bitmap.width / 2f, -bitmap.height / 2f)
        }) {
            drawImage(image)
        }

        // Dim everything outside the square frame.
        val frameRect = Rect(center - Offset(frameSide / 2, frameSide / 2), Size(frameSide, frameSide))
        val shade = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addRoundRect(RoundRect(frameRect, CornerRadius(corner)))
        }
        drawPath(shade, Color.Black.copy(alpha = 0.6f))

        // Frame outline + rule-of-thirds guides.
        drawRoundRect(
            Color.White,
            topLeft = frameRect.topLeft,
            size = frameRect.size,
            cornerRadius = CornerRadius(corner),
            style = Stroke(width = 2.dp.toPx()),
        )
        val guide = Color.White.copy(alpha = 0.35f)
        for (i in 1..2) {
            val x = frameRect.left + frameSide * i / 3
            val y = frameRect.top + frameSide * i / 3
            drawLine(guide, Offset(x, frameRect.top), Offset(x, frameRect.bottom), strokeWidth = 1.dp.toPx())
            drawLine(guide, Offset(frameRect.left, y), Offset(frameRect.right, y), strokeWidth = 1.dp.toPx())
        }
    }
}

@Composable
private fun EmptyEditor(hasCustom: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
        Box(
            Modifier
                .size(120.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Flower.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.AddPhotoAlternate,
                null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(48.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.cover_pick_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(
            stringResource(R.string.cover_pick_body),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onPick, modifier = Modifier.height(52.dp)) {
            Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.cover_choose))
        }
        if (hasCustom) {
            TextButton(onClick = onRemove) { Text(stringResource(R.string.cover_remove_custom), color = Color.White) }
        }
    }
}

@Composable
private fun EditorControls(
    transform: CoverTransform,
    onTransform: (CoverTransform) -> Unit,
    onPick: () -> Unit,
    hasCustom: Boolean,
    isAlbum: Boolean,
    onRemove: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        // Tool buttons
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Tool(Icons.AutoMirrored.Rounded.RotateLeft, stringResource(R.string.cover_rotate_left)) { onTransform(transform.copy(quarterTurns = transform.quarterTurns - 1)) }
            Tool(Icons.AutoMirrored.Rounded.RotateRight, stringResource(R.string.cover_rotate_right)) { onTransform(transform.copy(quarterTurns = transform.quarterTurns + 1)) }
            Tool(Icons.Rounded.Flip, stringResource(R.string.cover_flip)) { onTransform(transform.copy(flipped = !transform.flipped)) }
            Tool(Icons.Rounded.RestartAlt, stringResource(R.string.cover_reset)) { onTransform(CoverTransform()) }
            Tool(Icons.Rounded.AddPhotoAlternate, stringResource(R.string.cover_new_photo), onPick)
        }
        Spacer(Modifier.height(8.dp))

        LabeledSlider(
            label = stringResource(R.string.cover_straighten),
            valueText = "${if (transform.fineRotation > 0) "+" else ""}${transform.fineRotation.roundToInt()}°",
            value = transform.fineRotation,
            range = -45f..45f,
            onChange = { onTransform(transform.copy(fineRotation = it)) },
            onReset = { onTransform(transform.copy(fineRotation = 0f)) },
            resetLabel = stringResource(R.string.cover_reset_angle),
        )
        LabeledSlider(
            label = stringResource(R.string.cover_zoom),
            valueText = "%.1f×".format(transform.zoom),
            value = transform.zoom.coerceIn(1f, 5f),
            range = 1f..5f,
            onChange = { onTransform(transform.copy(zoom = it)) },
            // Back to "just fills the frame" (a little more if the picture is tilted).
            onReset = { onTransform(transform.copy(zoom = 1f)) },
            resetLabel = stringResource(R.string.cover_reset_zoom),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (isAlbum) stringResource(R.string.cover_hint_album)
                else stringResource(R.string.cover_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(top = 8.dp),
            )
            if (hasCustom) {
                TextButton(onClick = onRemove) {
                    Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.remove))
                }
            }
        }
    }
}

@Composable
private fun Tool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(52.dp)) {
            Icon(icon, contentDescription = label)
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onReset: () -> Unit,
    resetLabel: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(84.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f).height(40.dp))
        Text(
            valueText,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(52.dp).padding(start = 8.dp),
        )
        IconButton(onClick = onReset, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = resetLabel, modifier = Modifier.size(20.dp))
        }
    }
}

/** Decodes the picked picture, shrinking very large photos so editing stays smooth. */
private suspend fun loadBitmap(context: Context, uri: Uri, maxSide: Int = 2560): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder also applies the photo's EXIF rotation for us.
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val ratio = maxSide.toFloat() / max(w, h)
                if (ratio < 1f) decoder.setTargetSize((w * ratio).toInt(), (h * ratio).toInt())
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
    }.getOrNull()
}

/**
 * Draws exactly what is inside the on-screen frame into a square bitmap of [outputSize] pixels.
 * Uses the same steps as the preview: centre the picture, scale, rotate, then move it.
 */
private fun renderCover(source: Bitmap, t: CoverTransform, frameSide: Float, outputSize: Int): Bitmap {
    val baseScale = frameSide / min(source.width, source.height)
    val scale = baseScale * t.zoom
    val matrix = Matrix().apply {
        postTranslate(-source.width / 2f, -source.height / 2f)
        postScale(if (t.flipped) -scale else scale, scale)
        postRotate(t.rotation)
        postTranslate(t.offset.x + frameSide / 2f, t.offset.y + frameSide / 2f)
        postScale(outputSize / frameSide, outputSize / frameSide)
    }
    val out = createBitmap(outputSize, outputSize)
    android.graphics.Canvas(out).apply {
        drawColor(android.graphics.Color.BLACK)
        drawBitmap(source, matrix, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }
    return out
}
