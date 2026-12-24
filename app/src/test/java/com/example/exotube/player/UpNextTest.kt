package com.example.exotube.player

import com.example.exotube.domain.model.LikeTarget
import com.example.exotube.domain.model.LikedSong
import com.example.exotube.domain.model.MediaError
import com.example.exotube.domain.model.OnlineChannel
import com.example.exotube.domain.model.OnlineVideo
import com.example.exotube.domain.model.VideoDetails
import com.example.exotube.domain.repository.LikesRepository
import com.example.exotube.domain.repository.VideoDetailsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Lo que sale debajo del reproductor: de dónde se saca y cuándo se pide. */
@OptIn(ExperimentalCoroutinesApi::class)
class UpNextTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeDetails : VideoDetailsRepository {
        val asked = mutableListOf<String>()
        var fails = false
        override suspend fun about(videoId: String): Result<VideoDetails> {
            asked += videoId
            delay(1_000)
            if (fails) return Result.failure(MediaError.NoConnection)
            return Result.success(
                VideoDetails(
                    channel = OnlineChannel("https://c", "Canal", null, null, null, isVerified = false),
                    related = listOf(OnlineVideo("r-$videoId", "https://x", "Otro", null, null, null, null)),
                ),
            )
        }
    }

    private class FakeLikes(private val liked: LikedSong? = null) : LikesRepository {
        override fun observeLiked() = flowOf(listOfNotNull(liked))
        override fun observeIsLiked(mediaId: String) = flowOf(false)
        override suspend fun find(mediaId: String) = liked
        override suspend fun like(target: LikeTarget, audioOnly: Boolean) = false
        override suspend fun unlike(mediaId: String) = Unit
        override suspend fun onDownloaded(key: String, mediaUri: String) = Unit
    }

    private val details = FakeDetails()
    private val video = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    private val song = "content://media/external/audio/media/7"

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `de un video en linea se piden los suyos, y al reabrir el reproductor no se repite`() = runTest(dispatcher) {
        val viewModel = UpNextViewModel(details, FakeLikes())
        viewModel.show(video)
        assertTrue(viewModel.uiState.value.isLoading)
        advanceUntilIdle()
        viewModel.show(video)
        advanceUntilIdle()

        assertEquals(listOf("dQw4w9WgXcQ"), details.asked)
        assertEquals("r-dQw4w9WgXcQ", viewModel.uiState.value.related.single().id)
    }

    @Test
    fun `con un archivo del telefono no hay relacionados ni se consulta nada`() = runTest(dispatcher) {
        val viewModel = UpNextViewModel(details, FakeLikes())
        viewModel.show(song)
        assertFalse(viewModel.uiState.value.isLoading)
        advanceUntilIdle()

        assertTrue(details.asked.isEmpty())
        assertEquals(UpNextState(song), viewModel.uiState.value)
    }

    @Test
    fun `un archivo descargado con el corazon enseña su canal, pero no relacionados`() = runTest(dispatcher) {
        val origin = LikedSong("k", "Tema", null, null, null, null, videoId = "dQw4w9WgXcQ", file = null)
        val viewModel = UpNextViewModel(details, FakeLikes(origin))
        viewModel.show(song)
        advanceUntilIdle()

        assertEquals("Canal", viewModel.uiState.value.channel?.name)
        assertTrue(viewModel.uiState.value.related.isEmpty())
    }

    @Test
    fun `si se cambia de cancion, lo de la anterior no llega tarde`() = runTest(dispatcher) {
        val viewModel = UpNextViewModel(details, FakeLikes())
        viewModel.show(video)
        runCurrent()
        viewModel.show(song)
        advanceUntilIdle()

        assertEquals(UpNextState(song), viewModel.uiState.value)
    }

    @Test
    fun `sin internet se ofrece reintentar`() = runTest(dispatcher) {
        details.fails = true
        val viewModel = UpNextViewModel(details, FakeLikes())
        viewModel.show(video)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.failed)

        details.fails = false
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.related.size)
    }
}
