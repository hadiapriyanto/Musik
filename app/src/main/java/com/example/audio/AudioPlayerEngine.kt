package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.PowerManager
import com.example.data.model.EqualizerSettings
import com.example.data.model.TrackEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlayerSnapshot(
    val currentTrack: TrackEntity? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlayingFromOfflineCache: Boolean = false,
    val hardwareEqAttached: Boolean = false,
    val eqBandLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    val errorMessage: String? = null
)

class AudioPlayerEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTrackCompleted: () -> Unit
) {
    private var mediaPlayer: MediaPlayer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var positionJob: Job? = null
    private var currentEqSettings: EqualizerSettings = EqualizerSettings()

    private val _state = MutableStateFlow(PlayerSnapshot())
    val state: StateFlow<PlayerSnapshot> = _state.asStateFlow()

    fun playTrack(track: TrackEntity) {
        releasePlayer()

        val offlineFile = track.offlineFilePath?.let { File(it) }
        val useOfflineFile = offlineFile != null && offlineFile.exists() && offlineFile.length() > 0L

        _state.update {
            it.copy(
                currentTrack = track,
                isPlaying = false,
                isBuffering = true,
                positionMs = 0L,
                durationMs = track.durationMs,
                isPlayingFromOfflineCache = useOfflineFile,
                errorMessage = null
            )
        }

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                runCatching { setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK) }
                setOnPreparedListener { player ->
                    attachAudioEffects(player.audioSessionId)
                    val realDuration = player.duration.toLong().takeIf { it > 0L } ?: track.durationMs
                    player.start()
                    _state.update {
                        it.copy(
                            isPlaying = true,
                            isBuffering = false,
                            durationMs = realDuration,
                            errorMessage = null
                        )
                    }
                    startPositionPolling()
                }
                setOnCompletionListener {
                    stopPositionPolling()
                    _state.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
                    onTrackCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    stopPositionPolling()
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "Tidak dapat memutar audio. Periksa file atau koneksi jaringan."
                        )
                    }
                    true
                }
            }

            when {
                useOfflineFile && offlineFile != null -> {
                    mp.setDataSource(offlineFile.absolutePath)
                }
                track.uriOrUrl.startsWith("content://") || track.uriOrUrl.startsWith("file://") -> {
                    mp.setDataSource(context, Uri.parse(track.uriOrUrl))
                }
                else -> {
                    mp.setDataSource(track.uriOrUrl)
                }
            }

            mediaPlayer = mp
            mp.prepareAsync()
        } catch (e: Exception) {
            releasePlayer()
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Gagal memuat lagu: ${e.localizedMessage ?: "kesalahan audio"}"
                )
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer
        val currentTrack = _state.value.currentTrack ?: return
        if (mp == null) {
            playTrack(currentTrack)
            return
        }
        try {
            if (_state.value.isBuffering) return
            if (mp.isPlaying) {
                mp.pause()
                stopPositionPolling()
                _state.update { it.copy(isPlaying = false) }
            } else {
                mp.start()
                startPositionPolling()
                _state.update { it.copy(isPlaying = true) }
            }
        } catch (_: Exception) {
            playTrack(currentTrack)
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val maxDuration = _state.value.durationMs.coerceAtLeast(1L)
        val target = positionMs.coerceIn(0L, maxDuration)
        runCatching {
            mp.seekTo(target.toInt())
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun updateTrackMetadata(updated: TrackEntity) {
        _state.update { snap ->
            if (snap.currentTrack?.id == updated.id) {
                snap.copy(currentTrack = updated)
            } else {
                snap
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun applyEqualizerSettings(settings: EqualizerSettings) {
        currentEqSettings = settings
        applyEffectsInternal()
    }

    private fun attachAudioEffects(audioSessionId: Int) {
        releaseEffects()
        var attached = false
        val labels = mutableListOf<String>()

        try {
            val eq = Equalizer(0, audioSessionId)
            val numBands = eq.numberOfBands.toInt()
            for (i in 0 until minOf(numBands, 5)) {
                val freqHz = eq.getCenterFreq(i.toShort()) / 1000
                labels.add(
                    if (freqHz >= 1000) {
                        val k = freqHz / 1000f
                        if (k % 1f == 0f) "${k.toInt()}kHz" else "%.1fkHz".format(k)
                    } else {
                        "${freqHz}Hz"
                    }
                )
            }
            equalizer = eq
            attached = true
        } catch (_: Exception) {
            equalizer = null
        }

        try {
            bassBoost = BassBoost(0, audioSessionId)
        } catch (_: Exception) {
            bassBoost = null
        }

        try {
            virtualizer = Virtualizer(0, audioSessionId)
        } catch (_: Exception) {
            virtualizer = null
        }

        _state.update {
            it.copy(
                hardwareEqAttached = attached,
                eqBandLabels = if (labels.size == 5) labels else it.eqBandLabels
            )
        }
        applyEffectsInternal()
    }

    private fun applyEffectsInternal() {
        val settings = currentEqSettings
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = settings.enabled
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                val count = minOf(eq.numberOfBands.toInt(), settings.bandLevelsDb.size)
                for (i in 0 until count) {
                    val normalized = (settings.bandLevelsDb[i] / 12f).coerceIn(-1f, 1f)
                    val targetMb = if (normalized >= 0f) {
                        (normalized * maxLevel).toInt()
                    } else {
                        (-normalized * minLevel).toInt()
                    }
                    eq.setBandLevel(i.toShort(), targetMb.coerceIn(minLevel, maxLevel).toShort())
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = settings.enabled && settings.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { virt ->
                virt.enabled = settings.enabled && settings.virtualizerStrength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    private fun startPositionPolling() {
        stopPositionPolling()
        positionJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    runCatching {
                        if (mp.isPlaying) {
                            _state.update {
                                it.copy(positionMs = mp.currentPosition.toLong().coerceAtLeast(0L))
                            }
                        }
                    }
                }
                delay(200L)
            }
        }
    }

    private fun stopPositionPolling() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        _state.update { it.copy(hardwareEqAttached = false) }
    }

    private fun releasePlayer() {
        stopPositionPolling()
        releaseEffects()
        mediaPlayer?.let { mp ->
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    fun release() {
        releasePlayer()
    }
}
