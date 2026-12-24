package com.example.exotube.domain.repository

import com.example.exotube.domain.model.VideoDetails

/** Lo que YouTube enseña debajo de un video: quién lo subió y qué ver después. */
interface VideoDetailsRepository {

    /** El canal y los relacionados del video de YouTube [videoId]. */
    suspend fun about(videoId: String): Result<VideoDetails>
}
