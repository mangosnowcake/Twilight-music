package com.twilight.music.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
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
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads the artwork embedded in an audio file, so Coil can show it like any other image.
 *
 * A song without a picture of its own borrows one from another song on the same album (many albums
 * only have the cover embedded in some tracks). That also gives the album itself a cover even when
 * its first song has none.
 */
class EmbeddedArtFetcher(
    private val data: EmbeddedArt,
    private val options: Options,
    private val context: Context,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val target = options.size.width.pxOrElse { 512 }.coerceIn(64, 1024)
        // Already looked and found nothing: don't open the file again each time its row scrolls by.
        if (data.songUri in withoutArt) error("No artwork for ${data.songUri}")
        val bitmap = load(data.songUri, target) ?: loadFromAlbum(target)
        if (bitmap == null) {
            withoutArt += data.songUri
            error("No artwork for ${data.songUri}")
        }
        ImageFetchResult(image = bitmap.asImage(), isSampled = true, dataSource = DataSource.DISK)
    }

    private fun load(song: Uri, size: Int): Bitmap? = loadThumbnail(song, size) ?: loadWithRetriever(song, size)

    /** The cover of the first other song on this album that has one. */
    private fun loadFromAlbum(size: Int): Bitmap? {
        val cached = albumArtSong[data.albumId]
        if (cached != null) return cached.uri?.let { load(it, size) }
        // Look through the album once, then remember which song (if any) has the picture.
        var found: Uri? = null
        var bitmap: Bitmap? = null
        for (song in albumSongs().filter { it != data.songUri }.take(MAX_ALBUM_TRIES)) {
            bitmap = load(song, size)
            if (bitmap != null) { found = song; break }
        }
        albumArtSong[data.albumId] = AlbumArtSong(found)
        return bitmap
    }

    private fun albumSongs(): List<Uri> = runCatching {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.Audio.Media.ALBUM_ID} = ?",
            arrayOf(data.albumId.toString()),
            "${MediaStore.Audio.Media.TRACK} ASC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            buildList { while (c.moveToNext()) add(ContentUris.withAppendedId(collection, c.getLong(idCol))) }
        }.orEmpty()
    }.getOrDefault(emptyList())

    private fun loadThumbnail(song: Uri, size: Int): Bitmap? = runCatching {
        context.contentResolver.loadThumbnail(song, Size(size, size), null)
    }.getOrNull()

    private fun loadWithRetriever(song: Uri, size: Int): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, song)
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

    companion object {
        /** Don't read more than this many songs looking for an album's cover. */
        private const val MAX_ALBUM_TRIES = 20

        /** Which song holds each album's picture (uri null: none does), so the search runs once per album. */
        private class AlbumArtSong(val uri: Uri?)
        private val albumArtSong = ConcurrentHashMap<Long, AlbumArtSong>()

        /** Songs with no picture anywhere, neither their own nor on their album. */
        private val withoutArt: MutableSet<Uri> = ConcurrentHashMap.newKeySet()

        /** Forget what was found, e.g. after a rescan picked up new or changed files. */
        fun clearAlbumCache() {
            albumArtSong.clear()
            withoutArt.clear()
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<EmbeddedArt> {
        override fun create(data: EmbeddedArt, options: Options, imageLoader: ImageLoader): Fetcher =
            EmbeddedArtFetcher(data, options, context.applicationContext)
    }
}

class EmbeddedArtKeyer : Keyer<EmbeddedArt> {
    override fun key(data: EmbeddedArt, options: Options): String = "embedded:${data.songUri}"
}
