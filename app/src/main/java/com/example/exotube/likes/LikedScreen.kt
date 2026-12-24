package com.example.exotube.likes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.exotube.R
import com.example.exotube.domain.model.LibraryItem
import com.example.exotube.domain.model.LikedDownload
import com.example.exotube.domain.model.LikedSong
import com.example.exotube.domain.model.MediaType
import com.example.exotube.domain.model.OnlineVideo
import com.example.exotube.ui.components.MediaArtwork
import com.example.exotube.ui.components.MediaRow
import com.example.exotube.ui.components.RowAction

/**
 * La playlist "Me gusta". Lo descargado suena como cualquier playlist, sin internet; lo que aún se
 * está bajando también sale, diciendo cómo va, y mientras tanto se puede escuchar en línea.
 */
@Composable
fun LikedScreen(
    state: LikedUiState,
    nowPlayingUri: String?,
    isPlaying: Boolean,
    /** El video en línea que se acaba de tocar y cuya dirección se está pidiendo. */
    openingId: String?,
    onPlay: (items: List<LibraryItem>, startIndex: Int, shuffle: Boolean) -> Unit,
    onPlayOnline: (OnlineVideo) -> Unit,
    onUnlike: (LikedSong) -> Unit,
    onDownload: (LikedSong) -> Unit,
    onAddToPlaylist: (LibraryItem) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val files = state.songs.mapNotNull { it.file }
    LazyColumn(contentPadding = contentPadding, modifier = modifier.fillMaxSize()) {
        item {
            IconButton(onClick = onBack, modifier = Modifier.padding(horizontal = 4.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.navigate_back))
            }
        }
        item {
            LikedHeader(
                songCount = state.songs.size,
                canPlay = files.isNotEmpty(),
                onPlay = { onPlay(files, 0, false) },
                onShuffle = { onPlay(files, 0, true) },
            )
        }
        when {
            state.isLoading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.songs.isEmpty() -> item {
                Text(
                    text = stringResource(R.string.liked_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 40.dp, vertical = 32.dp),
                )
            }
            else -> items(state.songs, key = { it.key }) { song ->
                val file = song.file
                if (file != null) {
                    MediaRow(
                        item = file,
                        // Puede estar sonando el archivo o, si se puso antes de bajarse, el video en línea.
                        isCurrent = nowPlayingUri == file.uri || nowPlayingUri == song.key,
                        onClick = { onPlay(files, files.indexOf(file), false) },
                        isPlaying = isPlaying,
                        actions = listOf(
                            RowAction(R.string.add_to_playlist, R.drawable.ic_playlist_add) { onAddToPlaylist(file) },
                            RowAction(R.string.liked_remove, R.drawable.ic_favorite) { onUnlike(song) },
                        ),
                    )
                } else {
                    PendingRow(
                        song = song,
                        isCurrent = nowPlayingUri == song.key,
                        isOpening = openingId != null && openingId == song.videoId,
                        onClick = { song.toOnlineVideo()?.let(onPlayOnline) },
                        onDownload = { onDownload(song) },
                        onUnlike = { onUnlike(song) },
                    )
                }
            }
        }
    }
}

/** El corazón sobre un degradado del tema: la portada de "Me gusta", aquí y en la pestaña Playlists. */
@Composable
fun LikedArtwork(modifier: Modifier = Modifier, cornerRadius: Dp = 12.dp, iconSize: Dp = 26.dp) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_favorite),
            contentDescription = null,
            tint = colors.onPrimary,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun LikedHeader(songCount: Int, canPlay: Boolean, onPlay: () -> Unit, onShuffle: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        LikedArtwork(Modifier.size(180.dp), cornerRadius = 20.dp, iconSize = 84.dp)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.liked_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            text = pluralStringResource(R.plurals.playlist_song_count, songCount, songCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onPlay, enabled = canPlay) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.playlist_play))
            }
            OutlinedButton(onClick = onShuffle, enabled = canPlay) {
                Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.playlist_shuffle))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Una canción que todavía no está en el teléfono: dice por qué, y tocarla la pone en línea. */
@Composable
private fun PendingRow(
    song: LikedSong,
    isCurrent: Boolean,
    isOpening: Boolean,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    onUnlike: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            MediaArtwork(song.thumbnailUrl, MediaType.AUDIO, Modifier.size(56.dp))
            if (isOpening) CircularProgressIndicator(Modifier.size(28.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    when (song.download) {
                        LikedDownload.RUNNING -> R.string.liked_status_downloading
                        LikedDownload.WAITING -> R.string.liked_status_waiting
                        null -> R.string.liked_status_missing
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (song.download == null) {
            IconButton(onClick = onDownload) {
                Icon(painterResource(R.drawable.ic_download), stringResource(R.string.liked_download_again), tint = colors.primary)
            }
        } else {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier
                    .padding(12.dp)
                    .size(20.dp),
            )
        }
        IconButton(onClick = onUnlike) {
            Icon(painterResource(R.drawable.ic_favorite), stringResource(R.string.liked_remove), tint = colors.primary)
        }
    }
}
