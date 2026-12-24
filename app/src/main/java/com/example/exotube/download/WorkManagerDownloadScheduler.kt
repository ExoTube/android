package com.example.exotube.download

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.exotube.domain.model.DownloadRequest
import com.example.exotube.domain.model.LikedDownload
import com.example.exotube.domain.repository.DownloadScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Implementa [DownloadScheduler] con WorkManager: la descarga sobrevive aunque el usuario
 * cierre la app o el sistema mate el proceso, y espera a que haya internet.
 */
class WorkManagerDownloadScheduler(context: Context) : DownloadScheduler {

    private val workManager = WorkManager.getInstance(context)

    override fun enqueue(request: DownloadRequest) {
        val work = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(request.toWorkData())
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .addTag(DownloadWorker.TAG_DOWNLOAD)
            .apply {
                request.likedKey?.let {
                    addTag(TAG_LIKED)
                    addTag(likedName(it))
                }
            }
            .build()

        // Nombre único: si el usuario toca dos veces el mismo formato, KEEP ignora el duplicado.
        // Las de "Me gusta" se llaman por su canción, para poder pararlas si se quita el corazón.
        val uniqueName = request.likedKey?.let(::likedName) ?: "download:${request.url}:${request.format.formatId}:${request.format.extension}"
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, work)
    }

    override fun observeLiked(): Flow<Map<String, LikedDownload>> =
        workManager.getWorkInfosByTagFlow(TAG_LIKED).map { works ->
            works.mapNotNull { work ->
                val key = work.tags.firstOrNull { it.startsWith(LIKED_PREFIX) }?.removePrefix(LIKED_PREFIX)
                val state = when (work.state) {
                    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> LikedDownload.WAITING
                    WorkInfo.State.RUNNING -> LikedDownload.RUNNING
                    else -> null // acabó, bien o mal: de lo que hay en el teléfono habla la biblioteca
                }
                if (key == null || state == null) null else key to state
            }.toMap()
        }.distinctUntilChanged()

    override fun cancelLiked(key: String) {
        workManager.cancelUniqueWork(likedName(key))
    }

    private companion object {
        const val TAG_LIKED = "me_gusta"
        const val LIKED_PREFIX = "me_gusta:"

        fun likedName(key: String) = LIKED_PREFIX + key
    }
}
