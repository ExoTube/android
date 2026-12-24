package com.example.exotube.data.newpipe

import android.util.Log
import android.util.LruCache
import com.example.exotube.data.ytdlp.YtDlpErrorMapper
import com.example.exotube.domain.model.MediaError
import com.example.exotube.domain.model.OnlineChannel
import com.example.exotube.domain.model.OnlineVideo
import com.example.exotube.domain.model.VideoDetails
import com.example.exotube.domain.repository.VideoDetailsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * El canal y los videos relacionados con NewPipeExtractor.
 *
 * Casi nunca hace falta preguntar nada: la consulta que da el enlace para reproducir ya trae todo
 * esto, y [remember] lo va guardando. Por eso la lista de relacionados suele salir al instante.
 */
class NewPipeVideoDetails(
    private val client: OkHttpClient,
    private val lists: NewPipeVideoLists,
) : VideoDetailsRepository {

    /** Por identificador de video. LruCache se puede usar desde varios hilos a la vez. */
    private val cache = LruCache<String, VideoDetails>(30)

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun remember(info: StreamInfo) {
        // Si algo de esto no se entendiera, el video tiene que poder verse igual.
        runCatching { cache.put(info.id, info.toDetails()) }
            .onFailure { Log.w(TAG, "No se guardaron los detalles de ${info.id}", it) }
    }

    override suspend fun about(videoId: String): Result<VideoDetails> = attempt {
        val details = cache.get(videoId) ?: runInterruptible(Dispatchers.IO) {
            NewPipeSetup.ensure(client)
            StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId").toDetails()
        }
        // Algunos videos llegan sin relacionados: el Mix de YouTube es la misma idea.
        val complete = if (details.related.isNotEmpty()) details else details.copy(related = mixWithout(videoId))
        complete.also { cache.put(videoId, it) }
    }

    /** El Mix empieza siempre por el propio video, que aquí sobra. Si falla, se queda vacío. */
    private suspend fun mixWithout(videoId: String): List<OnlineVideo> = try {
        lists.mix(videoId).filter { it.id != videoId }.distinctBy(OnlineVideo::id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        Log.i(TAG, "$videoId no tiene Mix", e)
        emptyList()
    }

    private fun StreamInfo.toDetails() = VideoDetails(
        channel = uploaderUrl?.takeIf { it.startsWith("http") }?.let { url ->
            OnlineChannel(
                url = url,
                name = uploaderName.orEmpty(),
                avatarUrl = uploaderAvatars.best(MAX_AVATAR_WIDTH),
                bannerUrl = null,
                subscriberCount = uploaderSubscriberCount.takeIf { it >= 0 },
                isVerified = isUploaderVerified,
            )
        },
        related = relatedItems.orEmpty().streamHits()
            .mapNotNull { it.toOnlineVideo() }
            .distinctBy(OnlineVideo::id) // la lista de la pantalla no admite dos iguales
            .filter { it.id != id },
    )

    /**
     * Con un límite: con mala red cada intento puede alargarse mucho, y la rueda no acabaría nunca.
     *
     * La consulta va en [background] y aquí solo se la espera. Una conexión atascada no hace caso
     * a la cancelación, y si se ejecutara aquí mismo el límite tendría que esperar por ella.
     */
    private suspend fun <T : Any> attempt(block: suspend () -> T): Result<T> = try {
        val work = background.async { block() }
        try {
            withTimeoutOrNull(TIMEOUT_MS) { work.await() }?.let { Result.success(it) }
                ?: Result.failure(MediaError.NoConnection)
        } finally {
            work.cancel()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Result.failure(MediaError.NoConnection)
    } catch (e: Exception) {
        Log.w(TAG, "No se pudieron traer los relacionados", e)
        Result.failure(YtDlpErrorMapper.map(e))
    }

    private companion object {
        const val TAG = "NewPipeVideoDetails"
        const val MAX_AVATAR_WIDTH = 240
        const val TIMEOUT_MS = 15_000L
    }
}
