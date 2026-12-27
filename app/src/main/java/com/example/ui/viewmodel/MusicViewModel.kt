package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AlunanApp
import com.example.audio.AudioPlayerEngine
import com.example.audio.LrcParser
import com.example.audio.PlayerSnapshot
import com.example.data.local.SeedCatalog
import com.example.data.model.AppDestination
import com.example.data.model.DownloadStatus
import com.example.data.model.EqPreset
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerSettings
import com.example.data.model.LibraryFilter
import com.example.data.model.LyricLine
import com.example.data.model.RepeatMode
import com.example.data.model.TrackEntity
import com.example.data.model.TrackSource
import com.example.data.remote.NetworkClient
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.LyricsScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Success(val tracks: List<TrackEntity>) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as AlunanApp).container
    private val trackDao = container.trackDao
    private val prefs = container.preferencesRepository
    private val downloadManager = container.downloadManager
    private val localImporter = container.localAudioImporter

    private val playerEngine = AudioPlayerEngine(
        context = application.applicationContext,
        scope = viewModelScope,
        onTrackCompleted = { handleTrackCompleted() }
    )

    val playerState: StateFlow<PlayerSnapshot> = playerEngine.state
    val downloadProgress: StateFlow<Map<String, Int>> = downloadManager.progressMap

    val themeId: StateFlow<AppThemeId> = prefs.themeId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeId.OBSIDIAN)

    val lyricsScale: StateFlow<LyricsScale> = prefs.lyricsScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LyricsScale.NORMAL)

    val equalizerSettings: StateFlow<EqualizerSettings> = prefs.equalizerSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EqualizerSettings())

    val shuffleEnabled: StateFlow<Boolean> = prefs.shuffleEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val repeatMode: StateFlow<RepeatMode> = prefs.repeatMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RepeatMode.OFF)

    val allTracks: StateFlow<List<TrackEntity>> = trackDao.observeAllTracks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineStorageBytes: StateFlow<Long> = trackDao.observeOfflineStorageBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _libraryFilter = MutableStateFlow(LibraryFilter.ALL)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _isFetchingLyrics = MutableStateFlow(false)
    val isFetchingLyrics: StateFlow<Boolean> = _isFetchingLyrics.asStateFlow()

    private val _queue = MutableStateFlow<List<TrackEntity>>(emptyList())
    val queue: StateFlow<List<TrackEntity>> = _queue.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val filteredLibraryTracks: StateFlow<List<TrackEntity>> = combine(
        allTracks,
        libraryFilter
    ) { tracks, filter ->
        when (filter) {
            LibraryFilter.ALL -> tracks
            LibraryFilter.LOCAL -> tracks.filter { it.source == TrackSource.LOCAL }
            LibraryFilter.STREAMING -> tracks.filter { it.source == TrackSource.STREAMING }
            LibraryFilter.OFFLINE -> tracks.filter { it.downloadStatus == DownloadStatus.DOWNLOADED }
            LibraryFilter.FAVORITES -> tracks.filter { it.isFavorite }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentLyricsLines: StateFlow<List<LyricLine>> = playerState
        .map { snap -> LrcParser.parse(snap.currentTrack?.lrcLyrics) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            if (trackDao.getTrackCount() == 0) {
                trackDao.insertAllIgnore(SeedCatalog.featuredStreamingTracks)
            }
        }
        viewModelScope.launch {
            equalizerSettings.collect { settings ->
                playerEngine.applyEqualizerSettings(settings)
            }
        }
        viewModelScope.launch {
            allTracks.collect { tracks ->
                val currentId = playerState.value.currentTrack?.id
                if (currentId != null) {
                    tracks.firstOrNull { it.id == currentId }?.let { updated ->
                        playerEngine.updateTrackMetadata(updated)
                    }
                }
            }
        }
        viewModelScope.launch {
            playerState.collect { snap ->
                val err = snap.errorMessage
                if (err != null) {
                    _messages.emit(err)
                    playerEngine.clearError()
                }
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _libraryFilter.value = filter
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _isPlayerExpanded.value = expanded
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchState.value = SearchUiState.Idle
        }
    }

    fun executeStreamingSearch() {
        val q = _searchQuery.value.trim()
        if (q.isEmpty()) {
            _searchState.value = SearchUiState.Idle
            return
        }
        viewModelScope.launch {
            _searchState.value = SearchUiState.Loading
            try {
                val response = withContext(Dispatchers.IO) {
                    NetworkClient.itunesApi.searchSongs(term = q, limit = 20)
                }
                val savedById = allTracks.value.associateBy { it.id }
                val mapped = response.results.mapNotNull { dto ->
                    val previewUrl = dto.previewUrl ?: return@mapNotNull null
                    val id = "itunes_${dto.trackId}"
                    val existing = savedById[id]
                    val hiResArt = dto.artworkUrl100
                        ?.replace("100x100bb", "500x500bb")
                        .orEmpty()
                    existing ?: TrackEntity(
                        id = id,
                        title = dto.trackName?.takeIf { it.isNotBlank() } ?: "Tanpa Judul",
                        artist = dto.artistName?.takeIf { it.isNotBlank() } ?: "Artis Tidak Diketahui",
                        album = dto.collectionName?.takeIf { it.isNotBlank() } ?: "Single Streaming",
                        durationMs = dto.trackTimeMillis ?: 30_000L,
                        source = TrackSource.STREAMING,
                        uriOrUrl = previewUrl,
                        artworkRef = hiResArt
                    )
                }
                _searchState.value = SearchUiState.Success(mapped)
            } catch (_: Exception) {
                _searchState.value = SearchUiState.Error("Gagal terhubung ke katalog streaming. Periksa koneksi internet Anda.")
            }
        }
    }

    fun clearSearch() {
        _searchQuery.value = ""
        _searchState.value = SearchUiState.Idle
    }

    fun playTrack(track: TrackEntity, queueContext: List<TrackEntity> = allTracks.value) {
        viewModelScope.launch {
            // Persist streaming search tracks when played so favorites/lyrics/offline work seamlessly
            val existing = trackDao.getTrackById(track.id)
            val resolvedTrack = existing ?: track.also { trackDao.upsert(it) }
            trackDao.updateLastPlayed(resolvedTrack.id, System.currentTimeMillis())

            val baseQueue = if (queueContext.isNotEmpty()) queueContext else listOf(resolvedTrack)
            _queue.value = if (baseQueue.any { it.id == resolvedTrack.id }) {
                baseQueue
            } else {
                listOf(resolvedTrack) + baseQueue
            }

            playerEngine.playTrack(resolvedTrack)

            // Auto-fetch synced lyrics in the background if track has no lyrics yet
            if (resolvedTrack.lrcLyrics.isNullOrBlank()) {
                fetchLyricsForTrack(resolvedTrack, silentIfMissing = true)
            }
        }
    }

    fun togglePlayPause() {
        if (playerState.value.currentTrack == null) {
            val first = allTracks.value.firstOrNull() ?: return
            playTrack(first, allTracks.value)
        } else {
            playerEngine.togglePlayPause()
        }
    }

    fun seekTo(positionMs: Long) {
        playerEngine.seekTo(positionMs)
    }

    fun playNext() {
        val currentQueue = _queue.value.ifEmpty { allTracks.value }
        if (currentQueue.isEmpty()) return
        val current = playerState.value.currentTrack
        val currentIndex = currentQueue.indexOfFirst { it.id == current?.id }
        val nextTrack = if (shuffleEnabled.value && currentQueue.size > 1) {
            currentQueue.filter { it.id != current?.id }.random()
        } else {
            val nextIndex = (currentIndex + 1) % currentQueue.size
            currentQueue[nextIndex]
        }
        playTrack(nextTrack, currentQueue)
    }

    fun playPrevious() {
        if (playerState.value.positionMs > 4_000L) {
            seekTo(0L)
            return
        }
        val currentQueue = _queue.value.ifEmpty { allTracks.value }
        if (currentQueue.isEmpty()) return
        val current = playerState.value.currentTrack
        val currentIndex = currentQueue.indexOfFirst { it.id == current?.id }
        val prevIndex = if (currentIndex <= 0) currentQueue.lastIndex else currentIndex - 1
        playTrack(currentQueue[prevIndex], currentQueue)
    }

    private fun handleTrackCompleted() {
        when (repeatMode.value) {
            RepeatMode.ONE -> {
                playerState.value.currentTrack?.let { playerEngine.playTrack(it) }
            }
            RepeatMode.ALL -> playNext()
            RepeatMode.OFF -> {
                val currentQueue = _queue.value.ifEmpty { allTracks.value }
                val idx = currentQueue.indexOfFirst { it.id == playerState.value.currentTrack?.id }
                if (idx in 0 until currentQueue.lastIndex) {
                    playNext()
                }
            }
        }
    }

    fun toggleShuffle() {
        viewModelScope.launch { prefs.setShuffle(!shuffleEnabled.value) }
    }

    fun cycleRepeatMode() {
        val next = when (repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        viewModelScope.launch { prefs.setRepeatMode(next) }
    }

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch {
            val existing = trackDao.getTrackById(track.id)
            val newValue = !(existing?.isFavorite ?: track.isFavorite)
            if (existing == null) {
                trackDao.upsert(track.copy(isFavorite = newValue))
            } else {
                trackDao.setFavorite(track.id, newValue)
            }
        }
    }

    fun downloadTrackForOffline(track: TrackEntity) {
        if (track.source != TrackSource.STREAMING) return
        if (downloadProgress.value.containsKey(track.id)) {
            downloadManager.cancelDownload(track.id)
            viewModelScope.launch { _messages.emit("Unduhan dibatalkan") }
            return
        }
        val job = viewModelScope.launch {
            val result = downloadManager.downloadTrack(track)
            result.onSuccess { size ->
                _messages.emit("Tersimpan offline (${LrcParser.formatBytes(size)})")
            }.onFailure {
                _messages.emit("Gagal mengunduh lagu streaming")
            }
        }
        downloadManager.registerJob(track.id, job)
    }

    fun removeOfflineTrack(track: TrackEntity) {
        viewModelScope.launch {
            downloadManager.removeOfflineCopy(track)
            _messages.emit("File offline dihapus")
        }
    }

    fun removeTrackFromLibrary(track: TrackEntity) {
        viewModelScope.launch {
            if (track.offlineFilePath != null) {
                runCatching { File(track.offlineFilePath).delete() }
            }
            trackDao.deleteById(track.id)
            _messages.emit("Lagu dihapus dari pustaka")
        }
    }

    fun importLocalFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            var firstImported: TrackEntity? = null
            uris.forEach { uri ->
                val track = localImporter.importAudioUri(uri)
                if (track != null) {
                    trackDao.upsert(track)
                    if (firstImported == null) firstImported = track
                    count++
                }
            }
            if (count > 0) {
                _messages.emit("$count lagu lokal ditambahkan")
                _libraryFilter.value = LibraryFilter.LOCAL
                if (playerState.value.currentTrack == null && firstImported != null) {
                    playTrack(firstImported!!, allTracks.value)
                }
            } else {
                _messages.emit("Tidak dapat membaca file audio yang dipilih")
            }
        }
    }

    fun importLyricsFile(uri: Uri) {
        val current = playerState.value.currentTrack ?: return
        viewModelScope.launch {
            val content = localImporter.readTextFromUri(uri)
            if (!content.isNullOrBlank()) {
                trackDao.updateLyrics(current.id, content)
                _messages.emit("Lirik .lrc berhasil diimpor")
            } else {
                _messages.emit("File lirik kosong atau tidak terbaca")
            }
        }
    }

    fun saveCustomLyrics(trackId: String, rawLrc: String) {
        viewModelScope.launch {
            trackDao.updateLyrics(trackId, rawLrc.trim().takeIf { it.isNotEmpty() })
            _messages.emit("Lirik berhasil disimpan")
        }
    }

    fun fetchLyricsForCurrentTrack() {
        val current = playerState.value.currentTrack ?: return
        fetchLyricsForTrack(current, silentIfMissing = false)
    }

    private fun fetchLyricsForTrack(track: TrackEntity, silentIfMissing: Boolean) {
        viewModelScope.launch {
            _isFetchingLyrics.value = true
            try {
                val results = withContext(Dispatchers.IO) {
                    NetworkClient.lrcLibApi.searchLyrics(
                        trackName = track.title,
                        artistName = track.artist.takeUnless { it.contains("Tidak Diketahui", ignoreCase = true) }
                    )
                }
                val best = results.firstOrNull { !it.syncedLyrics.isNullOrBlank() }
                    ?: results.firstOrNull { !it.plainLyrics.isNullOrBlank() }
                val lyrics = best?.syncedLyrics ?: best?.plainLyrics
                if (!lyrics.isNullOrBlank()) {
                    trackDao.updateLyrics(track.id, lyrics)
                    if (!silentIfMissing) {
                        val kind = if (!best?.syncedLyrics.isNullOrBlank()) "tersinkronisasi" else "teks"
                        _messages.emit("Lirik $kind ditemukan & disimpan offline")
                    }
                } else if (!silentIfMissing) {
                    _messages.emit("Lirik tidak ditemukan untuk lagu ini")
                }
            } catch (_: Exception) {
                if (!silentIfMissing) {
                    _messages.emit("Gagal mencari lirik online")
                }
            } finally {
                _isFetchingLyrics.value = false
            }
        }
    }

    fun setTheme(themeId: AppThemeId) {
        viewModelScope.launch { prefs.setTheme(themeId) }
    }

    fun setLyricsScale(scale: LyricsScale) {
        viewModelScope.launch { prefs.setLyricsScale(scale) }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.saveEqualizer(equalizerSettings.value.copy(enabled = enabled))
        }
    }

    fun applyEqPreset(preset: EqPreset) {
        viewModelScope.launch {
            prefs.saveEqualizer(
                equalizerSettings.value.copy(
                    enabled = true,
                    presetId = preset.id,
                    bandLevelsDb = preset.bandsDb,
                    bassBoostStrength = preset.bassBoost,
                    virtualizerStrength = preset.virtualizer
                )
            )
        }
    }

    fun updateEqBand(index: Int, valueDb: Float) {
        val current = equalizerSettings.value
        val updatedBands = current.bandLevelsDb.toMutableList()
        if (index in updatedBands.indices) {
            updatedBands[index] = valueDb.coerceIn(-12f, 12f)
            viewModelScope.launch {
                prefs.saveEqualizer(
                    current.copy(
                        enabled = true,
                        presetId = "custom",
                        bandLevelsDb = updatedBands
                    )
                )
            }
        }
    }

    fun updateBassBoost(strength: Int) {
        val current = equalizerSettings.value
        viewModelScope.launch {
            prefs.saveEqualizer(current.copy(enabled = true, bassBoostStrength = strength.coerceIn(0, 1000)))
        }
    }

    fun updateVirtualizer(strength: Int) {
        val current = equalizerSettings.value
        viewModelScope.launch {
            prefs.saveEqualizer(current.copy(enabled = true, virtualizerStrength = strength.coerceIn(0, 1000)))
        }
    }

    fun resetEqualizer() {
        applyEqPreset(EqPresets.Normal)
    }

    override fun onCleared() {
        super.onCleared()
        playerEngine.release()
    }
}
