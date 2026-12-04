package com.twilight.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import java.io.File

/** Custom covers (target key -> file), provided once at the top of the UI tree. */
val LocalCovers = compositionLocalOf<Map<String, File>> { emptyMap() }

/**
 * Shows a cover picture. While loading, or when a song has no artwork, a colorful
 * gradient with a music note shows through instead.
 */
@Composable
fun Artwork(
    model: Any?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    /**
     * Load the picture at this many pixels instead of the size it is drawn at. Needed when the
     * view grows after loading (the flying Now Playing cover), or the picture would look blurry.
     */
    loadSizePx: Int? = null,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val request = remember(model, loadSizePx) {
        if (model != null && loadSizePx != null) {
            ImageRequest.Builder(context).data(model).size(loadSizePx).build()
        } else {
            model
        }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = colors.onPrimaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxSize(0.4f),
        )
        if (model != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
