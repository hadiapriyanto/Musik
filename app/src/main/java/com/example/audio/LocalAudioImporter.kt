package com.example.audio

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.DownloadStatus
import com.example.data.model.TrackEntity
import com.example.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class LocalAudioImporter(private val context: Context) {
    private val artDir: File = File(context.filesDir, "local_art").apply {
        if (!exists()) mkdirs()
    }

    suspend fun importAudioUri(uri: Uri): TrackEntity? = withContext(Dispatchers.IO) {
        try {
            // Persist read permission for future app launches (zero broad storage permissions needed)
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val id = "local_${UUID.nameUUIDFromBytes(uri.toString().toByteArray())}"
            var title: String? = null
            var artist: String? = null
            var album: String? = null
            var durationMs = 0L
            var artworkPath = ""

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L

                val embedded = retriever.embeddedPicture
                if (embedded != null && embedded.isNotEmpty()) {
                    val outFile = File(artDir, "$id.jpg")
                    outFile.writeBytes(embedded)
                    artworkPath = outFile.absolutePath
                }
            } catch (_: Exception) {
                // Metadata extraction can fail on uncommon containers; fall back to display name
            } finally {
                runCatching { retriever.release() }
            }

            if (title.isNullOrBlank()) {
                title = queryDisplayName(uri)
                    ?.substringBeforeLast('.')
                    ?.replace('_', ' ')
                    ?.trim()
                    .takeUnless { it.isNullOrBlank() }
                    ?: "Lagu Lokal"
            }

            TrackEntity(
                id = id,
                title = title,
                artist = artist?.takeIf { it.isNotBlank() } ?: "Artis Tidak Diketahui",
                album = album?.takeIf { it.isNotBlank() } ?: "Penyimpanan Perangkat",
                durationMs = durationMs,
                source = TrackSource.LOCAL,
                uriOrUrl = uri.toString(),
                artworkRef = artworkPath,
                downloadStatus = DownloadStatus.NONE
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun readTextFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
                }
        }.getOrNull()
    }
}
