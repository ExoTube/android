package com.example.exotube.data.likes

import com.example.exotube.domain.model.DownloadRequest
import com.example.exotube.domain.model.LibraryItem
import com.example.exotube.domain.model.LikeTarget
import com.example.exotube.domain.model.LikedDownload
import com.example.exotube.domain.model.MediaType
import com.example.exotube.domain.repository.DownloadScheduler
import com.example.exotube.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** El corazón: qué se guarda, qué se descarga y qué pasa al quitarlo. */
class LikesTest {

    /** La tabla, en memoria y con las mismas reglas que las consultas de [LikedSongDao]. */
    private class FakeDao : LikedSongDao {
        val rows = MutableStateFlow(emptyMap<String, LikedSongEntity>())

        private fun change(match: (LikedSongEntity) -> Boolean, edit: (LikedSongEntity) -> LikedSongEntity) {
            rows.value = rows.value.mapValues { (_, row) -> if (match(row)) edit(row) else row }
        }

        override fun observeLiked() = rows.map { all -> all.values.filter { it.isLiked }.sortedByDescending { it.likedAt } }
        override fun observeIsLiked(id: String) =
            rows.map { all -> all.values.any { it.isLiked && (it.songKey == id || it.mediaUri == id) } }
        override suspend fun find(id: String) = rows.value.values.firstOrNull { it.songKey == id || it.mediaUri == id }
        override suspend fun save(song: LikedSongEntity) { rows.value += song.songKey to song }
        override suspend fun unlike(key: String) = change({ it.songKey == key }) { it.copy(isLiked = false) }
        override suspend fun setMediaUri(key: String, mediaUri: String) =
            change({ it.songKey == key }) { it.copy(mediaUri = mediaUri) }
        override suspend fun deleteLocal(mediaUri: String) { rows.value -= mediaUri }
        override suspend fun forgetFile(mediaUri: String) = change({ it.mediaUri == mediaUri }) { it.copy(mediaUri = null) }
    }

    private class FakeScheduler : DownloadScheduler {
        val enqueued = mutableListOf<DownloadRequest>()
        val cancelled = mutableListOf<String>()
        val running = MutableStateFlow(emptyMap<String, LikedDownload>())
        override fun enqueue(request: DownloadRequest) { enqueued += request }
        override fun observeLiked(): Flow<Map<String, LikedDownload>> = running
        override fun cancelLiked(key: String) { cancelled += key }
    }

    private val dao = FakeDao()
    private val scheduler = FakeScheduler()
    private val files = MutableStateFlow(emptyList<LibraryItem>())
    private val library = object : LibraryRepository {
        override fun observeDownloads(): Flow<List<LibraryItem>> = files
    }
    private var now = 0L
    private val likes = RoomLikesRepository(dao, library, scheduler) { ++now }

    private val online = LikeTarget("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "Canción", "Canal")
    private val key = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    private val fileUri = "content://media/external/audio/media/7"

    private fun file(uri: String = fileUri) = LibraryItem(7, uri, "Canción", null, MediaType.AUDIO, 1, 1, 1)

    @Test
    fun `el mismo video da la misma clave venga con el enlace que venga`() {
        listOf(
            "https://youtu.be/dQw4w9WgXcQ?si=abc",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RD123",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com/shorts/dQw4w9WgXcQ",
        ).forEach { assertEquals(key, likeKey(it)) }
        assertEquals(fileUri, likeKey(fileUri))
    }

    @Test
    fun `lo que esta en internet se descarga solo, en audio o en video segun se escuche`() = runTest {
        assertTrue(likes.like(online, audioOnly = true))
        assertTrue(likes.like(online.copy(mediaId = "https://youtu.be/aaaaaaaaaaa"), audioOnly = false))

        val (audio, video) = scheduler.enqueued
        assertEquals("mp3", audio.format.extension)
        assertEquals(key, audio.likedKey)
        assertEquals(MediaType.VIDEO, video.format.type)
        assertTrue("height<=720" in video.format.formatId)
    }

    @Test
    fun `un archivo del telefono gusta sin descargar nada`() = runTest {
        files.value = listOf(file())
        assertFalse(likes.like(LikeTarget(fileUri, "Canción", null), audioOnly = true))

        assertTrue(scheduler.enqueued.isEmpty())
        assertEquals(fileUri, likes.observeLiked().first().single().file?.uri)
    }

    @Test
    fun `una vez descargada, el corazon sale puesto en linea y en el archivo`() = runTest {
        likes.like(online, audioOnly = true)
        likes.onDownloaded(key, fileUri)
        files.value = listOf(file())

        assertTrue(likes.observeIsLiked("https://youtu.be/dQw4w9WgXcQ").first())
        assertTrue(likes.observeIsLiked(fileUri).first())
        assertEquals("dQw4w9WgXcQ", likes.find(fileUri)?.videoId)
    }

    @Test
    fun `quitar el corazon para la descarga y volver a ponerlo no la repite si el archivo sigue`() = runTest {
        likes.like(online, audioOnly = true)
        likes.onDownloaded(key, fileUri)
        files.value = listOf(file())

        likes.unlike(fileUri) // desde el archivo, no desde el enlace
        assertFalse(likes.observeIsLiked(key).first())
        assertEquals(listOf(key), scheduler.cancelled)
        assertTrue(likes.observeLiked().first().isEmpty())

        assertFalse(likes.like(online, audioOnly = true))
        assertEquals(1, scheduler.enqueued.size)
    }

    @Test
    fun `si se borro el archivo, volver a poner el corazon lo descarga otra vez`() = runTest {
        likes.like(online, audioOnly = true)
        likes.onDownloaded(key, fileUri)
        likes.unlike(key)

        assertTrue(likes.like(online, audioOnly = true))
        assertEquals(2, scheduler.enqueued.size)
    }

    @Test
    fun `mientras se descarga sale en la lista, y se puede escuchar en linea`() = runTest {
        likes.like(online, audioOnly = true)
        scheduler.running.value = mapOf(key to LikedDownload.RUNNING)

        val song = likes.observeLiked().first().single()
        assertNull(song.file)
        assertEquals(LikedDownload.RUNNING, song.download)
        assertEquals(key, song.toOnlineVideo()?.url)

        // En cuanto el archivo está, deja de salir como descarga aunque WorkManager tarde en decirlo.
        likes.onDownloaded(key, fileUri)
        files.value = listOf(file())
        assertNull(likes.observeLiked().first().single().download)
    }

    @Test
    fun `un archivo del telefono borrado desaparece de la lista`() = runTest {
        files.value = listOf(file())
        likes.like(LikeTarget(fileUri, "Canción", null), audioOnly = true)
        files.value = emptyList()

        assertTrue(likes.observeLiked().first().isEmpty())
    }

    @Test
    fun `lo ultimo que gusto sale primero`() = runTest {
        likes.like(online, audioOnly = true)
        likes.like(online.copy(mediaId = "https://youtu.be/aaaaaaaaaaa", title = "Otra"), audioOnly = true)

        assertEquals(listOf("Otra", "Canción"), likes.observeLiked().first().map { it.title })
    }
}
