package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TrackSource {
    LOCAL,
    STREAMING
}

enum class DownloadStatus {
    NONE,
    DOWNLOADING,
    DOWNLOADED,
    FAILED
}

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val source: TrackSource,
    /** Either a content:// URI (local SAF import) or an HTTPS stream URL. */
    val uriOrUrl: String,
    /** Optional remote cover URL or local drawable key ("cover_midnight", "cover_sunset", "cover_emerald"). */
    val artworkRef: String = "",
    val isFavorite: Boolean = false,
    val downloadStatus: DownloadStatus = DownloadStatus.NONE,
    val offlineFilePath: String? = null,
    val offlineSizeBytes: Long = 0L,
    val lrcLyrics: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L
) {
    val isOfflineAvailable: Boolean
        get() = source == TrackSource.LOCAL || (downloadStatus == DownloadStatus.DOWNLOADED && !offlineFilePath.isNullOrBlank())
}

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class EqPreset(
    val id: String,
    val name: String,
    /** Five normalized band levels in dB, range -12f..+12f */
    val bandsDb: List<Float>,
    val bassBoost: Int,
    val virtualizer: Int
)

object EqPresets {
    val Normal = EqPreset("normal", "Normal", listOf(0f, 0f, 0f, 0f, 0f), bassBoost = 0, virtualizer = 0)
    val BassBoost = EqPreset("bass", "Bass Boost", listOf(8f, 5f, 0f, 1f, 2f), bassBoost = 700, virtualizer = 250)
    val Pop = EqPreset("pop", "Pop", listOf(-1f, 3f, 5f, 3f, -1f), bassBoost = 250, virtualizer = 300)
    val Rock = EqPreset("rock", "Rock", listOf(5f, 2f, -2f, 3f, 6f), bassBoost = 400, virtualizer = 400)
    val Jazz = EqPreset("jazz", "Jazz", listOf(4f, 2f, -1f, 2f, 4f), bassBoost = 200, virtualizer = 500)
    val Classic = EqPreset("classic", "Klasik", listOf(5f, 3f, -1f, 4f, 5f), bassBoost = 150, virtualizer = 600)
    val Vocal = EqPreset("vocal", "Vokal", listOf(-3f, 0f, 6f, 5f, 1f), bassBoost = 0, virtualizer = 200)

    val all: List<EqPreset> = listOf(Normal, BassBoost, Pop, Rock, Jazz, Classic, Vocal)

    fun fromId(id: String): EqPreset? = all.firstOrNull { it.id == id }
}

data class EqualizerSettings(
    val enabled: Boolean = true,
    val presetId: String = EqPresets.Normal.id,
    val bandLevelsDb: List<Float> = EqPresets.Normal.bandsDb,
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0 // 0..1000
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class LibraryFilter {
    ALL,
    LOCAL,
    STREAMING,
    OFFLINE,
    FAVORITES
}

enum class AppDestination {
    HOME,
    LIBRARY,
    EQUALIZER,
    THEMES
}
