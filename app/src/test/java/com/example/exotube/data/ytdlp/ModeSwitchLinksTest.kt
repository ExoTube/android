package com.example.exotube.data.ytdlp

import com.example.exotube.data.newpipe.StreamFormats
import com.example.exotube.data.newpipe.StreamOption
import com.example.exotube.domain.model.StreamSource
import com.example.exotube.domain.model.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cambiar entre audio y video no puede costar otra consulta a YouTube: su primera respuesta ya
 * trae los enlaces de los dos modos y de todas las calidades.
 */
class ModeSwitchLinksTest {

    private fun video(height: Int) = StreamOption("v$height", height, isMostCompatible = true, bitrate = height * 1_000)

    private val sound = StreamOption("sonido", 0, isMostCompatible = true, bitrate = 128_000)

    private val formats = StreamFormats(
        videoOnly = listOf(144, 360, 480, 720, 1080).map(::video),
        audio = listOf(sound),
        muxed = emptyList(),
    )

    @Test
    fun `una sola respuesta deja listos el audio y el video`() {
        val streams = allStreams(formats, maxHeight = 720)

        assertEquals(StreamSource.Single("sonido", hasVideo = false), streams[streamKey(audioOnly = true, 720)])
        assertEquals(StreamSource.Separate("v720", "sonido"), streams[streamKey(audioOnly = false, 720)])
    }

    /** Con wifi, con datos y con cualquier calidad que se elija a mano. */
    @Test
    fun `queda guardado el enlace de cada calidad que ofrece la app`() {
        val streams = allStreams(formats, maxHeight = 720)

        VideoQuality.entries.flatMap { listOf(it.heightFor(true), it.heightFor(false)) }.forEach { height ->
            assertEquals(StreamSource.Separate("v$height", "sonido"), streams[streamKey(audioOnly = false, height)])
        }
    }

    @Test
    fun `se guarda tambien la calidad pedida aunque no sea de la lista`() {
        val streams = allStreams(formats, maxHeight = 500)

        assertEquals(StreamSource.Separate("v480", "sonido"), streams[streamKey(audioOnly = false, 500)])
    }

    /** Sin sonido aparte no se inventa un enlace de audio: ese modo se pedirá a yt-dlp. */
    @Test
    fun `lo que YouTube no ofrece no se guarda`() {
        val onlyMuxed = StreamFormats(emptyList(), emptyList(), listOf(StreamOption("todo", 360, true, 500_000)))

        val streams = allStreams(onlyMuxed, maxHeight = 480)

        assertFalse(streamKey(audioOnly = true, 480) in streams)
        assertTrue(streams.values.all { it == StreamSource.Single("todo", hasVideo = true) })
    }
}
