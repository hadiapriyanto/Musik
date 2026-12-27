package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppDestination
import com.example.data.model.DownloadStatus
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingOverlay
import com.example.ui.screens.ThemesScreen
import com.example.ui.theme.AlunanTheme
import com.example.ui.viewmodel.MusicViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlunanRoot()
        }
    }
}

private data class NavTab(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navTabs = listOf(
    NavTab(AppDestination.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab(AppDestination.LIBRARY, R.string.nav_library, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    NavTab(AppDestination.EQUALIZER, R.string.nav_equalizer, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    NavTab(AppDestination.THEMES, R.string.nav_themes, Icons.Rounded.Palette, Icons.Outlined.Palette)
)

@Composable
fun AlunanRoot(viewModel: MusicViewModel = viewModel()) {
    val themeId by viewModel.themeId.collectAsStateWithLifecycle()
    val lyricsScale by viewModel.lyricsScale.collectAsStateWithLifecycle()
    val eqSettings by viewModel.equalizerSettings.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val filteredLibraryTracks by viewModel.filteredLibraryTracks.collectAsStateWithLifecycle()
    val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
    val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val isPlayerExpanded by viewModel.isPlayerExpanded.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val offlineStorageBytes by viewModel.offlineStorageBytes.collectAsStateWithLifecycle()
    val lyricsLines by viewModel.currentLyricsLines.collectAsStateWithLifecycle()
    val isFetchingLyrics by viewModel.isFetchingLyrics.collectAsStateWithLifecycle()
    val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    // Zero-permission SAF picker for importing local audio files
    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importLocalFiles(uris)
        }
    }

    // Zero-permission SAF picker for importing .lrc / .txt lyrics files
    val lyricsFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLyricsFile(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back from secondary tabs returns to Beranda
    if (!isPlayerExpanded && currentDestination != AppDestination.HOME) {
        BackHandler { viewModel.navigateTo(AppDestination.HOME) }
    }

    val offlineCount = remember(allTracks) {
        allTracks.count { it.downloadStatus == DownloadStatus.DOWNLOADED }
    }

    AlunanTheme(themeId = themeId) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val miniPlayerSpace = if (playerState.currentTrack != null) 78.dp else 0.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = miniPlayerSpace)
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = playerState.currentTrack != null,
                                enter = slideInVertically { it } + fadeIn(),
                                exit = slideOutVertically { it } + fadeOut()
                            ) {
                                MiniPlayerBar(
                                    playerState = playerState,
                                    onExpand = { viewModel.setPlayerExpanded(true) },
                                    onPlayPause = { viewModel.togglePlayPause() },
                                    onNext = { viewModel.playNext() }
                                )
                            }
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                navTabs.forEach { tab ->
                                    val selected = currentDestination == tab.destination
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.navigateTo(tab.destination) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.destination.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentDestination == tab.destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.navigateTo(tab.destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("rail_${tab.destination.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val contentBottomPadding = if (useRail) miniPlayerSpace else 0.dp
                        when (currentDestination) {
                            AppDestination.HOME -> HomeScreen(
                                allTracks = allTracks,
                                playerState = playerState,
                                searchQuery = searchQuery,
                                searchState = searchState,
                                downloadProgress = downloadProgress,
                                offlineStorageBytes = offlineStorageBytes,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onExecuteSearch = viewModel::executeStreamingSearch,
                                onClearSearch = viewModel::clearSearch,
                                onPlayTrack = viewModel::playTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDownloadTrack = viewModel::downloadTrackForOffline,
                                onDeleteOffline = viewModel::removeOfflineTrack,
                                onImportLocalClick = { localAudioPicker.launch(arrayOf("audio/*")) },
                                onOpenDestination = { dest, filter ->
                                    if (filter != null) viewModel.setLibraryFilter(filter)
                                    viewModel.navigateTo(dest)
                                },
                                bottomContentPadding = contentBottomPadding
                            )
                            AppDestination.LIBRARY -> LibraryScreen(
                                tracks = filteredLibraryTracks,
                                selectedFilter = libraryFilter,
                                playerState = playerState,
                                offlineCount = offlineCount,
                                offlineStorageBytes = offlineStorageBytes,
                                downloadProgress = downloadProgress,
                                onFilterSelected = viewModel::setLibraryFilter,
                                onPlayTrack = viewModel::playTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDownloadTrack = viewModel::downloadTrackForOffline,
                                onDeleteOffline = viewModel::removeOfflineTrack,
                                onImportLocalClick = { localAudioPicker.launch(arrayOf("audio/*")) },
                                bottomContentPadding = contentBottomPadding
                            )
                            AppDestination.EQUALIZER -> EqualizerScreen(
                                settings = eqSettings,
                                bandLabels = playerState.eqBandLabels,
                                hardwareEqAttached = playerState.hardwareEqAttached,
                                onToggleEnabled = viewModel::setEqualizerEnabled,
                                onSelectPreset = viewModel::applyEqPreset,
                                onBandChange = viewModel::updateEqBand,
                                onBassBoostChange = viewModel::updateBassBoost,
                                onVirtualizerChange = viewModel::updateVirtualizer,
                                onReset = viewModel::resetEqualizer,
                                bottomContentPadding = contentBottomPadding
                            )
                            AppDestination.THEMES -> ThemesScreen(
                                selectedTheme = themeId,
                                selectedLyricsScale = lyricsScale,
                                onSelectTheme = viewModel::setTheme,
                                onSelectLyricsScale = viewModel::setLyricsScale,
                                bottomContentPadding = contentBottomPadding
                            )
                        }

                        if (useRail && playerState.currentTrack != null) {
                            MiniPlayerBar(
                                playerState = playerState,
                                onExpand = { viewModel.setPlayerExpanded(true) },
                                onPlayPause = { viewModel.togglePlayPause() },
                                onNext = { viewModel.playNext() },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            )
                        }
                    }
                }
            }

            // Full-Screen Now Playing & Real-Time Lyrics Overlay
            AnimatedVisibility(
                visible = isPlayerExpanded && playerState.currentTrack != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                NowPlayingOverlay(
                    playerState = playerState,
                    lyricsLines = lyricsLines,
                    lyricsScale = lyricsScale,
                    isFetchingLyrics = isFetchingLyrics,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    queue = queue,
                    downloadProgress = downloadProgress,
                    onClose = { viewModel.setPlayerExpanded(false) },
                    onPlayPause = viewModel::togglePlayPause,
                    onSeek = viewModel::seekTo,
                    onPrevious = viewModel::playPrevious,
                    onNext = viewModel::playNext,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onDownloadClick = viewModel::downloadTrackForOffline,
                    onDeleteOfflineClick = viewModel::removeOfflineTrack,
                    onOpenEqualizer = { viewModel.navigateTo(AppDestination.EQUALIZER) },
                    onFetchLyrics = viewModel::fetchLyricsForCurrentTrack,
                    onImportLyricsFile = { lyricsFilePicker.launch(arrayOf("text/*", "application/octet-stream")) },
                    onSaveCustomLyrics = viewModel::saveCustomLyrics,
                    onSelectQueueTrack = { track -> viewModel.playTrack(track, queue) }
                )
            }
        }
    }
}
