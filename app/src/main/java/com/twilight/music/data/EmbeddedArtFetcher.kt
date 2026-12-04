package com.twilight.music.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import android.os.Build
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads the artwork embedded in an audio file, so Coil can show it like any other image. */
class EmbeddedArtFetcher(
    private val data: EmbeddedArt,
    private val options: Options,
    private val context: Context,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val target = options.size.width.pxOrElse { 512 }.coerceIn(64, 1024)
        val bitmap = loadThumbnail(target) ?: loadAlbumArt() ?: loadWithRetriever(target)
            ?: error("No artwork for ${data.songUri}")
        ImageFetchResult(image = bitmap.asImage(), isSampled = true, dataSource = DataSource.DISK)
    }

    private fun loadThumbnail(size: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            context.contentResolver.loadThumbnail(data.songUri, Size(size, size), null)
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun loadAlbumArt(): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return null
        val uri = ContentUris.withAppendedId("content://media/external/audio/albumart".toUri(), data.albumId)
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    private fun loadWithRetriever(size: Int): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, data.songUri)
            val bytes = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= size) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        } finally {
            retriever.release()
        }
    }.getOrNull()

    class Factory(private val context: Context) : Fetcher.Factory<EmbeddedArt> {
        override fun create(data: EmbeddedArt, options: Options, imageLoader: ImageLoader): Fetcher =
            EmbeddedArtFetcher(data, options, context.applicationContext)
    }
}

class EmbeddedArtKeyer : Keyer<EmbeddedArt> {
    override fun key(data: EmbeddedArt, options: Options): String = "embedded:${data.songUri}"
}
