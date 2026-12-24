package com.example.exotube.player

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.state.rememberCurrentMediaItemState
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import coil3.compose.AsyncImage
import com.example.exotube.R
import com.example.exotube.domain.model.MediaType
import com.example.exotube.domain.model.OnlineChannel
import com.example.exotube.domain.model.OnlineVideo
import com.example.exotube.domain.model.VideoQuality
import com.example.exotube.ui.components.OnlineVideoRow
import com.example.exotube.ui.components.shareToSelf
import com.example.exotube.ui.formatCompactCount
import com.example.exotube.ui.theme.LocalWallpaper
import com.example.exotube.ui.theme.SongBackdrop
import com.example.exotube.ui.tour.TourSpot
import com.example.exotube.ui.tour.tourSpot

/** Lo que se puede tocar en [NowPlayingScreen] y no es del propio reproductor. */
class NowPlayingActions(
    val onCollapse: () -> Unit,
    val onOpenEqualizer: () -> Unit,
    val onCycleRepeat: () -> Unit,
    val onEnterFullscreen: () -> Unit,
    /** null si el teléfono no admite la ventana flotante. */
    val onEnterPictureInPicture: (() -> Unit)?,
    val onChangeQuality: (VideoQuality) -> Unit,
    val onAudioMode: (audioOnly: Boolean) -> Unit,
    val onToggleLike: () -> Unit,
    /** Un video de "Relacionados". */
    val onOpenVideo: (OnlineVideo) -> Unit,
    /** El canal, por su enlace o, si no se sabe, por el del video. */
    val onOpenChannel: (channelUrl: String?, videoUrl: String?, name: String) -> Unit,
    val onRetryRelated: () -> Unit,
)

/**
 * "Reproduciendo", con el orden de YouTube: el video (o la portada) arriba y, debajo, el título,
 * el canal, los controles y los videos relacionados. El video se queda fijo; lo demás se desplaza
 * por debajo, así se puede elegir el siguiente sin dejar de ver este.
 */
@Composable
fun NowPlayingScreen(
    player: Player,
    repeatPlan: RepeatPlan,
    /** El video en línea que suena, si lo es; null con los archivos del teléfono. */
    online: OnlinePlayback?,
    /** Un video del teléfono en modo "Audio": se ve su portada. */
    hidePicture: Boolean,
    isLiked: Boolean,
    upNext: UpNextState,
    /** El relacionado que se acaba de tocar y está a punto de sonar. */
    openingId: String?,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
    /** true mientras el video se ve a pantalla completa, encima de esta pantalla. */
    isVideoElsewhere: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val backdrop = LocalWallpaper.current?.takeIf { it.isSong }?.image

    // Esta pantalla se dibuja ENCIMA del Scaffold, fuera de cualquier Surface: sin este Surface,
    // Compose usaría el color de contenido por defecto (negro) y los textos serían invisibles.
    Surface(color = colors.background, modifier = modifier.fillMaxSize()) {
        if (backdrop != null) {
            SongBackdrop(backdrop)
        } else {
            // Sin portada (o con los colores de la canción apagados): un degradado muy sutil.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0f to colors.primaryContainer, 0.55f to colors.background)),
            )
        }
        NowPlayingContent(
            player, repeatPlan, online, hidePicture, isLiked, upNext, openingId, actions, isVideoElsewhere,
        )
    }
}

@Composable
private fun NowPlayingContent(
    player: Player,
    repeatPlan: RepeatPlan,
    online: OnlinePlayback?,
    hidePicture: Boolean,
    isLiked: Boolean,
    upNext: UpNextState,
    openingId: String?,
    actions: NowPlayingActions,
    isVideoElsewhere: Boolean,
) {
    val current = rememberCurrentMediaItemState(player)
    val metadata = current.mediaMetadata
    val mediaId = current.mediaItem?.mediaId
    val playPause = rememberPlayPauseButtonState(player)
    // showPlay es "toca mostrar el botón de reproducir", o sea: ahora mismo NO está sonando.
    val isPlaying = !playPause.showPlay
    val isVideo = metadata.toMediaType() == MediaType.VIDEO
    val onlineNow = online?.takeIf { it.video.url == mediaId }
    val isAudioMode = onlineNow?.audioOnly ?: hidePicture
    // Al elegir "Audio" la portada sale ya, aunque la dirección sin imagen esté de camino.
    val showsPicture = isVideo && !isAudioMode
    // Solo se elige calidad con un video en línea que traiga imagen: un archivo del teléfono
    // tiene la que tiene, y en modo audio no hay imagen que elegir.
    val canChooseQuality = showsPicture && onlineNow != null
    var showQuality by rememberSaveable { mutableStateOf(false) }
    val details = upNext.takeIf { it.mediaId == mediaId }

    val listState = rememberLazyListState()
    // Con otra canción se empieza otra vez por arriba: quien tocó un relacionado quiere ver qué puso.
    var shownId by rememberSaveable { mutableStateOf(mediaId) }
    LaunchedEffect(mediaId) {
        if (shownId != mediaId) listState.scrollToItem(0)
        shownId = mediaId
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        // Con el teléfono tumbado, el video a todo lo ancho taparía lo demás: media pantalla como mucho.
        val pictureWidth = minOf(maxWidth, maxHeight * 0.5f * (16f / 9f))
        val coverSize = minOf(maxWidth * 0.72f, 300.dp, maxHeight * 0.42f)

        Column(Modifier.fillMaxSize()) {
            PlayerTopBar(
                actions = actions,
                // Una canción del teléfono es solo sonido: no hay nada que elegir.
                mode = {
                    if (onlineNow != null || isVideo) {
                        ModeSwitch(isAudioMode, actions.onAudioMode, Modifier.tourSpot(TourSpot.PLAYER_MODE))
                    } else {
                        Text(stringResource(R.string.player_now_playing), style = MaterialTheme.typography.labelLarge)
                    }
                },
            )
            if (showsPicture) {
                VideoFrame(
                    player = player,
                    isLoadingStream = onlineNow?.isLoadingStream == true,
                    onOpenQuality = { showQuality = true }.takeIf { canChooseQuality },
                    onEnterPictureInPicture = actions.onEnterPictureInPicture,
                    onEnterFullscreen = actions.onEnterFullscreen,
                    showPicture = !isVideoElsewhere,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(pictureWidth),
                )
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                // Este hueco está siempre, también con video: si apareciera solo en modo audio, la
                // lista seguiría enseñando el título arriba y la portada quedaría escondida encima.
                item(key = "portada") {
                    if (showsPicture) {
                        Spacer(Modifier.height(1.dp))
                    } else {
                        Cover(
                            uri = metadata.artworkUri?.toString(),
                            // En línea la portada es ya una imagen; en un video del teléfono, un fotograma.
                            type = if (isVideo && onlineNow == null) MediaType.VIDEO else MediaType.AUDIO,
                            isPlaying = isPlaying,
                            isLoading = onlineNow?.isLoadingStream == true,
                            size = coverSize,
                        )
                    }
                }
                item(key = "título") {
                    TitleBlock(metadata.title?.toString().orEmpty(), onlineNow?.video?.viewCount)
                }
                item(key = "canal") {
                    ChannelRow(
                        name = details?.channel?.name?.takeIf { it.isNotBlank() } ?: metadata.artist?.toString(),
                        channel = details?.channel,
                        // Un artista de la música del teléfono no es un canal que se pueda abrir.
                        onOpen = if (onlineNow == null && details?.channel == null) null else {
                            { name ->
                                actions.onOpenChannel(
                                    details?.channel?.url ?: onlineNow?.video?.channelUrl,
                                    onlineNow?.video?.url,
                                    name,
                                )
                            }
                        },
                    )
                }
                item(key = "acciones") { ActionPills(isLiked, onlineNow?.video, actions.onToggleLike) }
                item(key = "barra") {
                    // La onda solo tiene sentido con la música: en un video lo que importa es la
                    // imagen, y además de un video en línea no hay archivo que leer.
                    Column(
                        Modifier
                            .padding(horizontal = 24.dp)
                            .padding(top = 12.dp)
                            .tourSpot(TourSpot.PLAYER_SEEK),
                    ) {
                        val isSoundOnly = !isVideo || (onlineNow != null && isAudioMode)
                        if (isSoundOnly) WaveformSeekBar(player, mediaId) else SeekBar(player)
                    }
                }
                item(key = "controles") {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        PlaybackControls(player, playPause, repeatPlan, actions.onCycleRepeat)
                    }
                }
                if (details != null) related(details, openingId, actions)
            }
        }
    }

    if (showQuality && canChooseQuality) {
        QualitySheet(
            player = player,
            selected = onlineNow.quality,
            onSelect = actions.onChangeQuality,
            onDismiss = { showQuality = false },
        )
    }
}

/** Minimizar, audio o video, y el ecualizador. Los dos botones pesan igual: lo de en medio queda centrado. */
@Composable
private fun PlayerTopBar(actions: NowPlayingActions, mode: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        IconButton(onClick = actions.onCollapse, modifier = Modifier.tourSpot(TourSpot.PLAYER_COLLAPSE)) {
            Icon(painterResource(R.drawable.ic_expand_more), stringResource(R.string.player_collapse))
        }
        mode()
        IconButton(onClick = actions.onOpenEqualizer, modifier = Modifier.tourSpot(TourSpot.PLAYER_EQUALIZER)) {
            Icon(painterResource(R.drawable.ic_tune), stringResource(R.string.equalizer_open))
        }
    }
}

/** "Audio | Video": siempre se ve cuál está puesto, y el otro está a un toque. */
@Composable
private fun ModeSwitch(audioOnly: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .clip(CircleShape)
            .background(colors.onSurface.copy(alpha = 0.1f))
            .padding(4.dp)
            .selectableGroup(),
    ) {
        listOf(true to R.string.mode_audio, false to R.string.mode_video).forEach { (isAudio, label) ->
            val isSelected = isAudio == audioOnly
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) colors.onPrimary else colors.onSurface,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) colors.primary else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onChange(isAudio) })
                    .padding(horizontal = 20.dp, vertical = 9.dp),
            )
        }
    }
}

/**
 * El video, con sus botones encima, donde los espera cualquiera que haya visto uno en un teléfono.
 *
 * Con [isLoadingStream] se está pidiendo a YouTube otra dirección (otra calidad, o recuperar un
 * fallo): una rueda en el centro dice que algo está pasando y que no hace falta tocar nada.
 */
@Composable
private fun VideoFrame(
    player: Player,
    isLoadingStream: Boolean,
    /** null si no hay calidad que elegir. */
    onOpenQuality: (() -> Unit)?,
    onEnterPictureInPicture: (() -> Unit)?,
    onEnterFullscreen: () -> Unit,
    /**
     * false mientras el video se ve en otro sitio (a pantalla completa). Un reproductor solo
     * dibuja en una superficie a la vez: si este recuadro siguiera aquí, al volver de la
     * pantalla completa se quedaría con la última imagen congelada y el sonido seguiría. Al
     * quitarlo y ponerlo de nuevo, el recuadro se vuelve a conectar al video.
     */
    showPicture: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .aspectRatio(16f / 9f)
            .background(Color.Black),
    ) {
        if (showPicture) ContentFrame(player = player, modifier = Modifier.fillMaxSize())
        if (isLoadingStream) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Row(Modifier.align(Alignment.TopEnd)) {
            if (onOpenQuality != null) {
                VideoButton(R.drawable.ic_hd, stringResource(R.string.quality_open), TourSpot.VIDEO_QUALITY, onOpenQuality)
            }
            if (onEnterPictureInPicture != null) {
                VideoButton(
                    icon = R.drawable.ic_picture_in_picture,
                    label = stringResource(R.string.player_picture_in_picture),
                    spot = TourSpot.VIDEO_FLOATING,
                    onClick = onEnterPictureInPicture,
                )
            }
        }
        VideoButton(
            icon = R.drawable.ic_fullscreen,
            label = stringResource(R.string.player_fullscreen),
            spot = TourSpot.VIDEO_FULLSCREEN,
            onClick = onEnterFullscreen,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

/** Un botón encima del video: blanco sobre un círculo oscuro, para verse también en escenas claras. */
@Composable
private fun VideoButton(
    @DrawableRes icon: Int,
    label: String,
    spot: TourSpot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = Color.Black.copy(alpha = 0.4f),
            contentColor = Color.White,
        ),
        modifier = modifier
            .padding(4.dp)
            .size(40.dp)
            .tourSpot(spot),
    ) {
        Icon(painterResource(icon), label)
    }
}

@Composable
private fun Cover(uri: String?, type: MediaType, isPlaying: Boolean, isLoading: Boolean, size: Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
    ) {
        BreathingArtwork(uri, type, isPlaying, Modifier.size(size))
        if (isLoading) CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun TitleBlock(title: String, viewCount: Long?) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        viewCount?.let {
            Text(
                text = stringResource(R.string.explore_views, formatCompactCount(it)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Quién lo subió. El nombre sale al momento (viene con el video) y la foto y los suscriptores se
 * rellenan cuando llegan, sin que nada se mueva de sitio.
 */
@Composable
private fun ChannelRow(name: String?, channel: OnlineChannel?, onOpen: ((name: String) -> Unit)?) {
    if (name.isNullOrBlank()) {
        Spacer(Modifier.height(12.dp)) // para que el título no quede pegado a los botones
        return
    }
    val colors = MaterialTheme.colorScheme
    val openable = if (onOpen == null) Modifier else {
        Modifier
            .tourSpot(TourSpot.VIDEO_CHANNEL)
            .clickable(onClickLabel = stringResource(R.string.channel_open)) { onOpen(name) }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(openable)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        if (onOpen == null) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            return@Row
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.onSurface.copy(alpha = 0.12f)),
        ) {
            // Debajo de la foto, su inicial: se ve mientras carga, o si no hay foto.
            Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
            AsyncImage(
                model = channel?.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (channel?.isVerified == true) {
                    Icon(
                        painter = painterResource(R.drawable.ic_verified),
                        contentDescription = stringResource(R.string.channel_verified),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(14.dp),
                    )
                }
            }
            channel?.subscriberCount?.let {
                Text(
                    text = stringResource(R.string.channel_subscribers, formatCompactCount(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = colors.onSurfaceVariant)
    }
}

/** Me gusta y, con lo que está en internet, descargar y compartir. */
@Composable
private fun ActionPills(isLiked: Boolean, video: OnlineVideo?, onToggleLike: () -> Unit) {
    val context = LocalContext.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Pill(stringResource(R.string.liked_title), onToggleLike, Modifier.tourSpot(TourSpot.PLAYER_LIKE)) {
            LikeIcon(isLiked, Modifier.size(20.dp))
        }
        if (video != null) {
            Pill(stringResource(R.string.player_download), { context.startActivity(shareToSelf(video)) }) {
                Icon(painterResource(R.drawable.ic_download), contentDescription = null, Modifier.size(20.dp))
            }
            Pill(stringResource(R.string.player_share), { context.share(video) }) {
                Icon(painterResource(R.drawable.ic_share), contentDescription = null, Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = colors.onSurface.copy(alpha = 0.1f),
        contentColor = colors.onSurface,
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            icon()
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun Context.share(video: OnlineVideo) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, video.url)
    startActivity(Intent.createChooser(send, video.title))
}

/** "Relacionados": tocar uno lo pone a sonar; mientras llega, su fila enseña la rueda. */
private fun LazyListScope.related(
    details: UpNextState,
    openingId: String?,
    actions: NowPlayingActions,
) {
    if (!details.isLoading && !details.failed && details.related.isEmpty()) return
    item(key = "relacionados") {
        Text(
            text = stringResource(R.string.player_related),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
        )
    }
    when {
        details.isLoading -> item(key = "cargando") {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
            ) { CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp) }
        }
        details.failed -> item(key = "fallo") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 16.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_related_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = actions.onRetryRelated) { Text(stringResource(R.string.sheet_retry)) }
            }
        }
        else -> items(details.related, key = { "video:" + it.id }) { video ->
            val context = LocalContext.current
            OnlineVideoRow(
                video = video,
                isResolving = openingId == video.id,
                onClick = { actions.onOpenVideo(video) },
                onDownload = { context.startActivity(shareToSelf(video)) },
                onOpenChannel = { actions.onOpenChannel(video.channelUrl, video.url, video.channel.orEmpty()) },
            )
        }
    }
}
