package com.example.exotube.domain.repository

import com.example.exotube.domain.model.DownloadRequest
import com.example.exotube.domain.model.LikedDownload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Encola descargas para que ocurran en segundo plano, aunque el usuario cierre la app. */
interface DownloadScheduler {

    /** Vuelve de inmediato: el trabajo real lo hace otro componente más tarde. */
    fun enqueue(request: DownloadRequest)

    /** Las descargas automáticas de "Me gusta" que aún no han acabado, por la clave de su canción. */
    fun observeLiked(): Flow<Map<String, LikedDownload>> = flowOf(emptyMap())

    /** Se quitó el corazón: si la descarga de esa canción sigue pendiente, ya no hace falta. */
    fun cancelLiked(key: String) = Unit
}
