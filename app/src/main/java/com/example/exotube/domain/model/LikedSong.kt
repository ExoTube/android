package com.example.exotube.domain.model

/**
 * Lo que hay que saber de algo para poder ponerle "Me gusta": de un video en línea o de un archivo
 * del teléfono. Se guarda entero, así la lista "Me gusta" se puede enseñar sin internet.
 */
data class LikeTarget(
    /** El enlace público del video o la Uri del archivo: lo mismo que identifica lo que suena. */
    val mediaId: String,
    val title: String,
    val artist: String?,
    val thumbnailUrl: String? = null,
    val durationSeconds: Long? = null,
    val channelUrl: String? = null,
)

/** Una canción de la lista "Me gusta". */
data class LikedSong(
    /** Identifica la canción para siempre, aunque su archivo se borre y se vuelva a descargar. */
    val key: String,
    val title: String,
    val artist: String?,
    val thumbnailUrl: String?,
    val durationSeconds: Long?,
    val channelUrl: String?,
    /** El identificador de YouTube; null si es un archivo que no vino de un video en línea. */
    val videoId: String?,
    /** El archivo del teléfono, si ya está descargada. */
    val file: LibraryItem?,
    /** Cómo va su descarga automática; null si ya está descargada o si no hay ninguna en marcha. */
    val download: LikedDownload? = null,
) {
    /** Para escucharla con internet mientras no está descargada. null si no vino de internet. */
    fun toOnlineVideo(): OnlineVideo? = videoId?.let { id ->
        OnlineVideo(
            id = id,
            url = key,
            title = title,
            channel = artist,
            durationSeconds = durationSeconds,
            thumbnailUrl = thumbnailUrl,
            viewCount = null,
            channelUrl = channelUrl,
        )
    }
}

/** En qué punto está la descarga automática de una canción que gusta. */
enum class LikedDownload {
    /** En la cola: espera su turno, o a que haya internet. */
    WAITING,
    RUNNING,
}
