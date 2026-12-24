package com.example.exotube.di

import android.content.Context
import com.example.exotube.BuildConfig
import com.example.exotube.data.history.CachedRecommendations
import com.example.exotube.data.history.DisabledHistoryRepository
import com.example.exotube.data.history.SupabaseHistoryRepository
import com.example.exotube.data.audio.FFmpegAudioEditor
import com.example.exotube.data.audio.FFmpegRunner
import com.example.exotube.data.audio.WaveformReader
import com.example.exotube.data.library.ArtworkCache
import com.example.exotube.data.library.FilteredLibraryRepository
import com.example.exotube.data.library.MediaStoreDeleter
import com.example.exotube.data.library.MediaStoreLibraryRepository
import com.example.exotube.data.likes.RoomLikesRepository
import com.example.exotube.data.network.ConnectionInfo
import com.example.exotube.data.network.StreamHttpClient
import com.example.exotube.data.newpipe.NewPipeChannels
import com.example.exotube.data.newpipe.NewPipeMediaInfo
import com.example.exotube.data.newpipe.NewPipeSearch
import com.example.exotube.data.newpipe.NewPipeStreamResolver
import com.example.exotube.data.newpipe.NewPipeSuggestions
import com.example.exotube.data.newpipe.NewPipeVideoDetails
import com.example.exotube.data.newpipe.NewPipeVideoLists
import com.example.exotube.data.search.SharedPrefsSearchHistory
import com.example.exotube.data.playlist.ExoTubeDatabase
import com.example.exotube.data.settings.AppSettings
import com.example.exotube.data.settings.CustomBackgroundStore
import com.example.exotube.data.playlist.PlaylistCoverStore
import com.example.exotube.data.playlist.RoomPlaylistRepository
import com.example.exotube.data.update.ApkInstaller
import com.example.exotube.data.update.GitHubUpdateRepository
import com.example.exotube.data.update.UpdateSettings
import com.example.exotube.data.preview.LinkPreviewer
import com.example.exotube.data.ytdlp.InfoJsonCache
import com.example.exotube.data.ytdlp.MediaExtractorManager
import com.example.exotube.data.ytdlp.YtDlpCatalog
import com.example.exotube.data.ytdlp.YtDlpEngine
import com.example.exotube.data.ytdlp.YtDlpRecommendations
import com.example.exotube.domain.repository.AudioEditor
import com.example.exotube.domain.repository.ChannelRepository
import com.example.exotube.domain.repository.DownloadHistoryRepository
import com.example.exotube.domain.repository.DownloadScheduler
import com.example.exotube.domain.repository.LibraryRepository
import com.example.exotube.domain.repository.LikesRepository
import com.example.exotube.domain.repository.PlaylistRepository
import com.example.exotube.domain.repository.MediaDownloader
import com.example.exotube.domain.repository.MediaFileDeleter
import com.example.exotube.domain.repository.MediaRepository
import com.example.exotube.domain.repository.OnlineCatalogRepository
import com.example.exotube.domain.repository.RecommendationRepository
import com.example.exotube.domain.repository.SearchHistoryRepository
import com.example.exotube.domain.repository.SearchSuggestionRepository
import com.example.exotube.domain.repository.UpdateRepository
import com.example.exotube.download.MediaStoreSaver
import com.example.exotube.ui.tour.Tour
import com.example.exotube.player.AudioEffects
import com.example.exotube.download.WorkManagerDownloadScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.io.File

/**
 * Inyección de dependencias manual: el único lugar donde se eligen las implementaciones.
 * Los ViewModels y Workers reciben interfaces, nunca clases concretas.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** Vive lo mismo que la app: para trabajo que no pertenece a ninguna pantalla. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** El motor yt-dlp, compartido por las descargas y por la pestaña Explorar. */
    val ytDlpEngine = YtDlpEngine(appContext)

    /** Descargas con yt-dlp; los enlaces de YouTube se reconocen antes con NewPipe. */
    private val mediaExtractor by lazy {
        MediaExtractorManager(
            engine = ytDlpEngine,
            quickInfo = NewPipeMediaInfo(streamHttpClient),
            previewer = LinkPreviewer(streamHttpClient),
            infoCache = InfoJsonCache(File(appContext.cacheDir, "analisis")),
        )
    }

    // Para diseñar la UI sin red ni yt-dlp, cámbialo por FakeMediaRepository().
    val mediaRepository: MediaRepository get() = mediaExtractor

    val mediaDownloader: MediaDownloader get() = mediaExtractor

    /**
     * La conexión de los videos en línea, compartida por quien pide el enlace (NewPipe) y quien
     * lo descarga (el reproductor): YouTube exige que sean "el mismo".
     */
    val streamHttpClient: OkHttpClient by lazy { StreamHttpClient.create() }

    /** Búsquedas y enlaces con NewPipe (rápido) y yt-dlp de respaldo; las descargas, con yt-dlp. */
    val onlineCatalog: OnlineCatalogRepository by lazy {
        YtDlpCatalog(
            engine = ytDlpEngine,
            quickResolver = NewPipeStreamResolver(streamHttpClient, onInfo = videoDetails::remember),
            quickSearch = NewPipeSearch(streamHttpClient),
        )
    }

    /** Lo que va debajo del reproductor: el canal del video y los relacionados. */
    val videoDetails: NewPipeVideoDetails by lazy {
        NewPipeVideoDetails(streamHttpClient, NewPipeVideoLists(streamHttpClient, NewPipeSearch(streamHttpClient)))
    }

    /** Las predicciones del buscador de Explorar, las mismas que da YouTube al escribir. */
    val searchSuggestions: SearchSuggestionRepository by lazy { NewPipeSuggestions(streamHttpClient) }

    /** Las últimas búsquedas de Explorar. Solo en este teléfono. */
    val searchHistory: SearchHistoryRepository by lazy { SharedPrefsSearchHistory(appContext) }

    /** Los canales de YouTube: su cabecera y sus videos, por páginas. */
    val channels: ChannelRepository by lazy { NewPipeChannels(streamHttpClient) }

    /** Wifi o datos: la calidad automática de los videos en línea depende de ello. */
    val connection: ConnectionInfo by lazy { ConnectionInfo(appContext) }

    val downloadScheduler: DownloadScheduler by lazy { WorkManagerDownloadScheduler(appContext) }

    val mediaSaver: MediaStoreSaver by lazy { MediaStoreSaver(appContext) }

    /** Compartido por el servicio de reproducción (que lo aplica) y la pantalla del ecualizador. */
    val audioEffects: AudioEffects by lazy { AudioEffects(appContext) }

    /** El tema de colores y el filtro de la biblioteca, que se eligen en Ajustes. */
    val settings: AppSettings by lazy { AppSettings(appContext, Tour.allIds) }

    /** La imagen del fondo propio (sus colores y demás, en [settings]). */
    val customBackgroundStore: CustomBackgroundStore by lazy { CustomBackgroundStore(appContext) }

    /** Todo el audio y video del teléfono, sin filtrar. Lo usan las playlists. */
    val allMedia: LibraryRepository by lazy { MediaStoreLibraryRepository(appContext) }

    /** La biblioteca y los álbumes: sin las notas de voz ni los audios cortos que esconde el filtro. */
    val libraryRepository: LibraryRepository by lazy {
        FilteredLibraryRepository(allMedia, settings.libraryVisibility)
    }

    /** Calcula la forma de onda que dibuja la barra del reproductor. Guarda las últimas. */
    val waveformReader: WaveformReader by lazy { WaveformReader(appContext) }

    /** Para olvidar la carátula guardada cuando se cambia la portada de una canción. */
    val artworkCache: ArtworkCache by lazy { ArtworkCache(appContext) }

    /** Recorta audio con el FFmpeg que ya viaja dentro de la app para las descargas. */
    val audioEditor: AudioEditor by lazy {
        FFmpegAudioEditor(appContext, FFmpegRunner(appContext, ytDlpEngine), mediaSaver)
    }

    // --- Actualizarse a sí misma (Fase 10) ---

    /** Compara con BuildConfig.VERSION_NAME: la versión que de verdad está instalada. */
    val updateRepository: UpdateRepository by lazy { GitHubUpdateRepository(BuildConfig.VERSION_NAME) }

    val updateSettings: UpdateSettings by lazy { UpdateSettings(appContext) }

    val apkInstaller: ApkInstaller by lazy { ApkInstaller(appContext) }

    private val database by lazy { ExoTubeDatabase.create(appContext) }

    /** El historial de escucha, que no sale nunca de este telefono. */
    val listeningDao by lazy { database.listeningDao() }

    /** "Para ti": recomienda a partir de ese historial, sin cuentas ni servidor propio. */
    val recommendations: RecommendationRepository by lazy {
        CachedRecommendations(
            source = YtDlpRecommendations(
                engine = ytDlpEngine,
                history = listeningDao,
                quick = NewPipeVideoLists(streamHttpClient, NewPipeSearch(streamHttpClient)),
            ),
            file = File(appContext.filesDir, "para_ti.json"),
        )
    }

    val playlistRepository: PlaylistRepository by lazy {
        RoomPlaylistRepository(database.playlistDao(), allMedia, PlaylistCoverStore(appContext))
    }

    /** "Me gusta": el corazón del reproductor, que además descarga lo que está en internet. */
    val likesRepository: LikesRepository by lazy {
        RoomLikesRepository(database.likedSongDao(), allMedia, downloadScheduler)
    }

    /** Borra descargas del teléfono y las olvida en playlists e historial. */
    val mediaFileDeleter: MediaFileDeleter by lazy {
        MediaStoreDeleter(appContext, database.playlistDao(), listeningDao, database.likedSongDao())
    }

    // Sin claves en local.properties la app funciona igual, solo que sin historial en la nube.
    val historyRepository: DownloadHistoryRepository by lazy {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_KEY.isBlank()) {
            DisabledHistoryRepository
        } else {
            SupabaseHistoryRepository.create(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY)
        }
    }
}
