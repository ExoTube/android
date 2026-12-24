package com.example.exotube.likes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.exotube.ExoTubeApp
import com.example.exotube.R
import com.example.exotube.domain.model.LikeTarget
import com.example.exotube.domain.model.LikedSong
import com.example.exotube.domain.repository.LikesRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LikedUiState(val songs: List<LikedSong> = emptyList(), val isLoading: Boolean = true)

/** El corazón: lo usan el reproductor, su barra pequeña y la lista "Me gusta". */
class LikesViewModel(private val likes: LikesRepository) : ViewModel() {

    val uiState: StateFlow<LikedUiState> = likes.observeLiked()
        .map { LikedUiState(it, isLoading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LikedUiState())

    private val _messages = Channel<Int>(Channel.CONFLATED)

    /** Avisos de una sola vez (un Toast): el id del texto. */
    val messages: Flow<Int> = _messages.receiveAsFlow()

    fun isLiked(mediaId: String): Flow<Boolean> = likes.observeIsLiked(mediaId)

    /** Pone el corazón y, si está en internet, lo descarga: solo el sonido con [audioOnly]. */
    fun like(target: LikeTarget, audioOnly: Boolean) {
        viewModelScope.launch {
            val isDownloading = likes.like(target, audioOnly)
            _messages.trySend(if (isDownloading) R.string.liked_added_downloading else R.string.liked_added)
        }
    }

    fun unlike(mediaId: String) {
        viewModelScope.launch {
            likes.unlike(mediaId)
            _messages.trySend(R.string.liked_removed)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ExoTubeApp
                LikesViewModel(app.container.likesRepository)
            }
        }
    }
}
