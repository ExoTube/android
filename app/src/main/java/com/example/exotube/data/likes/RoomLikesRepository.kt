package com.example.exotube.data.likes

import com.example.exotube.data.history.youtubeIdOrNull
import com.example.exotube.domain.model.DownloadRequest
import com.example.exotube.domain.model.LibraryItem
import com.example.exotube.domain.model.LikeTarget
import com.example.exotube.domain.model.LikedDownload
import com.example.exotube.domain.model.LikedSong
import com.example.exotube.domain.model.MediaFormat
import com.example.exotube.domain.model.MediaType
import com.example.exotube.domain.model.Platform
import com.example.exotube.domain.repository.DownloadScheduler
import com.example.exotube.domain.repository.LibraryRepository
import com.example.exotube.domain.repository.LikesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Une tres fuentes: Room (qué gusta), la biblioteca (qué archivos existen de verdad) y las
 * descargas en marcha. Igual que las playlists, si se borra un archivo desde la galería la
 * canción deja de salir como descargada sin tener que avisar a nadie.
 */
class RoomLikesRepository(
    private val dao: LikedSongDao,
    private val library: LibraryRepository,
    private val downloads: DownloadScheduler,
    private val clock: () -> Long = System::currentTimeMillis,
) : LikesRepository {

    override fun observeLiked(): Flow<List<LikedSong>> =
        combine(dao.observeLiked(), library.observeDownloads(), downloads.observeLiked(), ::buildLikedSongs)

    override fun observeIsLiked(mediaId: String): Flow<Boolean> = dao.observeIsLiked(likeKey(mediaId))

    override suspend fun find(mediaId: String): LikedSong? =
        dao.find(likeKey(mediaId))?.let { buildLikedSongs(listOf(it), files(), emptyMap()).single() }

    override suspend fun like(target: LikeTarget, audioOnly: Boolean): Boolean {
        val known = dao.find(likeKey(target.mediaId))
        val song = known?.copy(isLiked = true, likedAt = clock()) ?: target.toEntity(clock())
        dao.save(song)

        if (song.videoId == null) return false // ya es un archivo del teléfono
        if (song.mediaUri != null && files().any { it.uri == song.mediaUri }) return false
        downloads.enqueue(likedDownloadRequest(song.songKey, song.title, audioOnly))
        return true
    }

    override suspend fun unlike(mediaId: String) {
        val song = dao.find(likeKey(mediaId)) ?: return
        dao.unlike(song.songKey)
        downloads.cancelLiked(song.songKey)
    }

    override suspend fun onDownloaded(key: String, mediaUri: String) = dao.setMediaUri(key, mediaUri)

    private suspend fun files(): List<LibraryItem> = library.observeDownloads().first()
}

// --- Lógica pura (sin Room ni Android) ---

/**
 * La clave de una canción en "Me gusta". El mismo video llega con enlaces distintos (youtu.be,
 * con una lista detrás, desde music.youtube.com…): todos dan la misma clave, así el corazón sale
 * puesto venga de donde venga. Un archivo del teléfono se identifica por su propia Uri.
 */
internal fun likeKey(mediaId: String): String =
    youtubeIdOrNull(mediaId)?.let { "https://www.youtube.com/watch?v=$it" } ?: mediaId

internal fun LikeTarget.toEntity(now: Long): LikedSongEntity {
    val videoId = youtubeIdOrNull(mediaId)
    return LikedSongEntity(
        songKey = likeKey(mediaId),
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        durationSeconds = durationSeconds,
        channelUrl = channelUrl,
        videoId = videoId,
        mediaUri = mediaId.takeIf { videoId == null },
        likedAt = now,
        isLiked = true,
    )
}

internal fun buildLikedSongs(
    songs: List<LikedSongEntity>,
    files: List<LibraryItem>,
    downloads: Map<String, LikedDownload>,
): List<LikedSong> {
    val filesByUri = files.associateBy { it.uri }
    return songs.mapNotNull { song ->
        val file = song.mediaUri?.let(filesByUri::get)
        // Un archivo del teléfono que ya no está no se puede escuchar de ninguna manera.
        if (file == null && song.videoId == null) return@mapNotNull null
        LikedSong(
            key = song.songKey,
            title = file?.title ?: song.title, // por si se le cambió el nombre en la biblioteca
            artist = song.artist ?: file?.artist,
            thumbnailUrl = song.thumbnailUrl,
            durationSeconds = song.durationSeconds,
            channelUrl = song.channelUrl,
            videoId = song.videoId,
            file = file,
            download = if (file == null) downloads[song.songKey] else null,
        )
    }
}

/**
 * Qué se descarga al poner el corazón: un MP3 si se estaba escuchando en modo audio, o el video
 * hasta 720p si se estaba viendo. Más calidad pesaría mucho para algo que se baja sin preguntar;
 * quien quiera 1080p la tiene en el botón Descargar.
 */
internal fun likedDownloadRequest(key: String, title: String, audioOnly: Boolean) = DownloadRequest(
    url = key,
    title = title,
    platform = Platform.YOUTUBE,
    format = if (audioOnly) {
        MediaFormat("ba/b", MediaType.AUDIO, "MP3", "mp3", sizeBytes = null)
    } else {
        MediaFormat(LIKED_VIDEO_FORMAT, MediaType.VIDEO, "720p", "mp4", sizeBytes = null)
    },
    likedKey = key,
)

/** Imagen H.264 hasta 720p, que se ve en cualquier teléfono; si no la hay, la que haya hasta ahí. */
private const val LIKED_VIDEO_FORMAT =
    "bv*[height<=720][vcodec^=avc1]+ba[ext=m4a]/bv*[height<=720]+ba/b[height<=720]/b"
