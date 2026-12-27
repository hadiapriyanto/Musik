package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.LrcParser
import com.example.audio.PlayerSnapshot
import com.example.data.model.LibraryFilter
import com.example.data.model.TrackEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TrackRow

@Composable
fun LibraryScreen(
    tracks: List<TrackEntity>,
    selectedFilter: LibraryFilter,
    playerState: PlayerSnapshot,
    offlineCount: Int,
    offlineStorageBytes: Long,
    downloadProgress: Map<String, Int>,
    onFilterSelected: (LibraryFilter) -> Unit,
    onPlayTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onDeleteOffline: (TrackEntity) -> Unit,
    onImportLocalClick: () -> Unit,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = bottomContentPadding + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.library_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Offline Storage Summary Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.offline_storage_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (offlineCount > 0) {
                                        "$offlineCount lagu tersimpan offline"
                                    } else {
                                        stringResource(R.string.offline_storage_empty)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = LrcParser.formatBytes(offlineStorageBytes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            // Filter Chips
            item {
                val filters = listOf(
                    LibraryFilter.ALL to R.string.filter_all,
                    LibraryFilter.LOCAL to R.string.filter_local,
                    LibraryFilter.STREAMING to R.string.filter_streaming,
                    LibraryFilter.OFFLINE to R.string.filter_offline,
                    LibraryFilter.FAVORITES to R.string.filter_favorites
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filters) { (filter, labelRes) ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onFilterSelected(filter) },
                            label = { Text(stringResource(labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("library_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (tracks.isEmpty()) {
                item {
                    val (icon, titleRes, descRes, showImport) = when (selectedFilter) {
                        LibraryFilter.LOCAL -> EmptyMeta(Icons.Rounded.FolderOpen, R.string.empty_local_title, R.string.empty_local_desc, true)
                        LibraryFilter.OFFLINE -> EmptyMeta(Icons.Rounded.CloudDone, R.string.empty_offline_title, R.string.empty_offline_desc, false)
                        LibraryFilter.FAVORITES -> EmptyMeta(Icons.Rounded.FavoriteBorder, R.string.empty_favorites_title, R.string.empty_favorites_desc, false)
                        else -> EmptyMeta(Icons.Rounded.LibraryMusic, R.string.empty_local_title, R.string.empty_local_desc, true)
                    }
                    EmptyStateCard(
                        icon = icon,
                        title = stringResource(titleRes),
                        description = stringResource(descRes),
                        actionLabel = if (showImport) stringResource(R.string.import_local_button) else null,
                        onAction = if (showImport) onImportLocalClick else null,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            } else {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playerState.currentTrack?.id == track.id,
                        isPlaying = playerState.isPlaying,
                        downloadProgress = downloadProgress[track.id],
                        onClick = { onPlayTrack(track, tracks) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onDownloadClick = { onDownloadTrack(track) },
                        onDeleteOfflineClick = { onDeleteOffline(track) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onImportLocalClick,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.import_local_button)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = bottomContentPadding + 14.dp)
                .testTag("import_local_fab")
        )
    }
}

private data class EmptyMeta(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val titleRes: Int,
    val descRes: Int,
    val showImport: Boolean
)
