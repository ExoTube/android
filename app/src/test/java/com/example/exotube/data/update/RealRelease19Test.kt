package com.example.exotube.data.update

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La respuesta de verdad de GitHub el día que se publicó la 1.9, que llega por el actualizador a
 * quien tenga de la 1.2 a la 1.8.1. Ver [RealReleaseTest] para la idea de fondo.
 */
class RealRelease19Test {

    private val json = Json { ignoreUnknownKeys = true }

    private val release: ReleaseDto = json.decodeFromString(
        checkNotNull(javaClass.getResourceAsStream("/github-release-v1.9.json")) {
            "Falta el archivo de prueba con la respuesta de GitHub"
        }.reader().readText(),
    )

    @Test
    fun `la respuesta de GitHub encaja con lo que la app espera`() {
        assertEquals("v1.9", release.tagName)
        assertFalse(release.draft)
        assertFalse(release.prerelease)
        assertEquals(3, release.assets.size)
    }

    /** Quien tenga cualquier versión desde la 1.2 abre la app y tiene que ver la 1.9. */
    @Test
    fun `a quien tiene de la 1_2 a la 1_8_1 se le ofrece la 1_9`() {
        listOf("1.8.1", "1.8", "1.7", "1.6", "1.5", "1.4", "1.3", "1.2").forEach { installed ->
            val update = release.toUpdateOrNull(installed, abis = listOf("arm64-v8a", "armeabi-v7a"))

            assertNotNull(update)
            assertEquals("1.9", update?.versionName)
            assertTrue(update?.downloadUrl?.endsWith("/v1.9/ExoTube-1.9-arm64-v8a.apk") == true)
            assertTrue((update?.sizeBytes ?: 0) > 0)
        }
    }

    @Test
    fun `cada telefono recibe su APK`() {
        assertEquals("ExoTube-1.9-arm64-v8a.apk", release.assets.forAbi(listOf("arm64-v8a", "armeabi-v7a"))?.name)
        assertEquals("ExoTube-1.9-armeabi-v7a.apk", release.assets.forAbi(listOf("armeabi-v7a", "armeabi"))?.name)
        assertEquals("ExoTube-1.9-x86_64.apk", release.assets.forAbi(listOf("x86_64", "x86"))?.name)
    }

    @Test
    fun `las notas llegan limpias a la app`() {
        val notas = release.toUpdateOrNull("1.8.1", abis = listOf("arm64-v8a"))?.notes.orEmpty()

        assertFalse(notas.contains("#"))
        assertFalse(notas.contains("**"))
        assertTrue(notas.startsWith("Novedades"))
        assertTrue(notas.contains("Colores de la canción") && notas.contains("Me gusta"))
        assertTrue(notas.contains("e8153b5f7e6d78a0a596a95a11e81c6cd6bb77ec628c1c09652bade7755e4c62"))
    }

    @Test
    fun `a quien ya tiene la 1_9 no se le ofrece nada`() {
        assertNull(release.toUpdateOrNull("1.9", abis = listOf("arm64-v8a")))
    }
}
