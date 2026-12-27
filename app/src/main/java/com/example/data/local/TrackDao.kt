package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.DownloadStatus
import com.example.data.model.TrackEntity
import com.example.data.model.TrackSource
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun getTrackCount(): Int

    @Query("SELECT * FROM tracks WHERE source = :source ORDER BY addedAt DESC")
    fun observeBySource(source: TrackSource): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE downloadStatus = :status ORDER BY addedAt DESC")
    fun observeDownloaded(status: DownloadStatus = DownloadStatus.DOWNLOADED): Flow<List<TrackEntity>>

    @Query("SELECT COALESCE(SUM(offlineSizeBytes), 0) FROM tracks WHERE downloadStatus = 'DOWNLOADED'")
    fun observeOfflineStorageBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(track: TrackEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE tracks SET downloadStatus = :status, offlineFilePath = :path, offlineSizeBytes = :sizeBytes WHERE id = :id")
    suspend fun updateDownloadState(id: String, status: DownloadStatus, path: String?, sizeBytes: Long)

    @Query("UPDATE tracks SET lrcLyrics = :lrc WHERE id = :id")
    suspend fun updateLyrics(id: String, lrc: String?)

    @Query("UPDATE tracks SET lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun updateLastPlayed(id: String, timestamp: Long)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteById(id: String)
}
