package com.example.exotube.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.exotube.ExoTubeApp
import com.example.exotube.data.history.youtubeIdOrNull
import com.example.exotube.domain.model.OnlineChannel
import com.example.exotube.domain.model.OnlineVideo
import com.example.exotube.domain.repository.LikesRepository
import com.example.exotube.domain.repository.VideoDetailsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Lo que hay debajo del reproductor: el canal de lo que suena y, con los videos en línea (los de
 * Explorar), qué poner después. Con la música del teléfono no hay relacionados.
 */
data class UpNextState(
    /** De qué es todo esto: así la pantalla no enseña lo del video anterior. */
    val mediaId: String? = null,
    val channel: OnlineChannel? = null,
    val related: List<OnlineVideo> = emptyList(),
    val isLoading: Boolean = false,
    val failed: Boolean = false,
)

/**
 * Busca el canal y los relacionados de lo que suena. Solo trabaja con el reproductor abierto
 * (es la pantalla quien llama a [show]): escuchando en segundo plano no se consulta nada.
 */
class UpNextViewModel(
    private val details: VideoDetailsRepository,
    private val likes: LikesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UpNextState())
    val uiState: StateFlow<UpNextState> = _uiState.asStateFlow()

    private var job: Job? = null
    private var current: String? = null

    fun show(mediaId: String) {
        val state = _uiState.value
        // Al bajar y volver a subir el reproductor no se repite nada, salvo que no llegara a haber nada.
        if (state.mediaId == mediaId && (job?.isActive == true || state.channel != null || state.related.isNotEmpty())) return
        load(mediaId)
    }

    fun retry() {
        current?.let(::load)
    }

    private fun load(mediaId: String) {
        current = mediaId
        job?.cancel()
        val onlineId = youtubeIdOrNull(mediaId)
        _uiState.value = UpNextState(mediaId, isLoading = onlineId != null)
        job = viewModelScope.launch {
            _uiState.value = if (onlineId != null) {
                details.about(onlineId).fold(
                    onSuccess = { UpNextState(mediaId, it.channel, it.related) },
                    onFailure = { UpNextState(mediaId, failed = true) },
                )
            } else {
                // Un archivo que se descargó con el corazón recuerda de qué video vino: se enseña su
                // canal, pero nada más. De cualquier otro archivo no se consulta nada.
                val origin = likes.find(mediaId)?.videoId
                UpNextState(mediaId, channel = origin?.let { details.about(it).getOrNull()?.channel })
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ExoTubeApp
                UpNextViewModel(app.container.videoDetails, app.container.likesRepository)
            }
        }
    }
}
