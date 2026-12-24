package com.example.exotube.domain.repository

import com.example.exotube.domain.model.LikeTarget
import com.example.exotube.domain.model.LikedSong
import kotlinx.coroutines.flow.Flow

/** La lista "Me gusta": el corazón del reproductor. */
interface LikesRepository {

    /** Lo que gusta ahora mismo, lo último primero. */
    fun observeLiked(): Flow<List<LikedSong>>

    /** Si lo que se reproduce con [mediaId] (enlace o Uri del archivo) tiene el corazón puesto. */
    fun observeIsLiked(mediaId: String): Flow<Boolean>

    /** La canción de "Me gusta" a la que pertenece [mediaId], también si ya se le quitó el corazón. */
    suspend fun find(mediaId: String): LikedSong?

    /**
     * Pone el corazón. Si está en internet y aún no se tiene el archivo, lo descarga sola: el
     * sonido con [audioOnly], o el video si no.
     *
     * @return true si ha empezado una descarga.
     */
    suspend fun like(target: LikeTarget, audioOnly: Boolean): Boolean

    /**
     * Quita el corazón y para la descarga si aún no había acabado. El archivo ya descargado NO se
     * borra: sigue en la biblioteca, que es de donde se borran las cosas.
     */
    suspend fun unlike(mediaId: String)

    /** La descarga automática de [key] terminó y el archivo está en [mediaUri]. */
    suspend fun onDownloaded(key: String, mediaUri: String)
}
