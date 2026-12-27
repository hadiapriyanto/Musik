package com.example.data.remote

import android.content.Context
import com.example.data.local.TrackDao
import com.example.data.model.DownloadStatus
import com.example.data.model.TrackEntity
import com.example.data.model.TrackSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

class OfflineDownloadManager(
    context: Context,
    private val trackDao: TrackDao,
    private val okHttpClient: OkHttpClient = NetworkClient.okHttpClient
) {
    private val offlineDir: File = File(context.filesDir, "offline_tracks").apply {
        if (!exists()) mkdirs()
    }

    private val _progressMap = MutableStateFlow<Map<String, Int>>(emptyMap())
    val progressMap: StateFlow<Map<String, Int>> = _progressMap.asStateFlow()

    private val activeJobs = mutableMapOf<String, Job>()

    fun registerJob(trackId: String, job: Job) {
        activeJobs[trackId] = job
        job.invokeOnCompletion { activeJobs.remove(trackId) }
    }

    fun cancelDownload(trackId: String) {
        activeJobs[trackId]?.cancel()
        activeJobs.remove(trackId)
        _progressMap.update { it - trackId }
    }

    suspend fun downloadTrack(track: TrackEntity): Result<Long> = withContext(Dispatchers.IO) {
        if (track.source != TrackSource.STREAMING) {
            return@withContext Result.failure(IllegalArgumentException("Hanya lagu streaming yang dapat diunduh."))
        }

        val safeName = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val tempFile = File(offlineDir, "$safeName.part")
        val targetFile = File(offlineDir, "$safeName.audio")

        try {
            // Ensure track record exists in Room before updating download status
            trackDao.upsert(track.copy(downloadStatus = DownloadStatus.DOWNLOADING))
            _progressMap.update { it + (track.id to 0) }

            val request = Request.Builder().url(track.uriOrUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                val body = response.body ?: throw IllegalStateException("Respons kosong")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastReportedProgress = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (!coroutineContext.isActive) {
                                throw CancellationException("Unduhan dibatalkan")
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val pct = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            } else {
                                ((downloaded / (1024 * 64)) % 95).toInt()
                            }
                            if (pct != lastReportedProgress) {
                                lastReportedProgress = pct
                                _progressMap.update { it + (track.id to pct) }
                            }
                        }
                        output.flush()
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val finalSize = targetFile.length()
                trackDao.updateDownloadState(
                    id = track.id,
                    status = DownloadStatus.DOWNLOADED,
                    path = targetFile.absolutePath,
                    sizeBytes = finalSize
                )
                _progressMap.update { it - track.id }
                Result.success(finalSize)
            }
        } catch (ce: CancellationException) {
            tempFile.delete()
            trackDao.updateDownloadState(track.id, DownloadStatus.NONE, null, 0L)
            _progressMap.update { it - track.id }
            throw ce
        } catch (e: Exception) {
            tempFile.delete()
            trackDao.updateDownloadState(track.id, DownloadStatus.FAILED, null, 0L)
            _progressMap.update { it - track.id }
            Result.failure(e)
        }
    }

    suspend fun removeOfflineCopy(track: TrackEntity) = withContext(Dispatchers.IO) {
        track.offlineFilePath?.let { path ->
            runCatching {
                val file = File(path)
                if (file.exists()) file.delete()
            }
        }
        trackDao.updateDownloadState(
            id = track.id,
            status = DownloadStatus.NONE,
            path = null,
            sizeBytes = 0L
        )
    }

    suspend fun clearAllOfflineFiles() = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { runCatching { it.delete() } }
    }
}
