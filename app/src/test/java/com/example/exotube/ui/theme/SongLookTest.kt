package com.example.exotube.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Con cualquier portada, los textos y los botones se tienen que leer encima del fondo. */
class SongLookTest {

    private val side = 32

    private val covers = mapOf(
        "blanca" to cover { _, _ -> Color.White },
        "negra" to cover { _, _ -> Color.Black },
        "gris" to cover { _, _ -> Color(0xFF808080) },
        "roja" to cover { _, _ -> Color.Red },
        "azul oscuro" to cover { _, _ -> Color(0xFF05103A) },
        "amarilla" to cover { _, _ -> Color.Yellow },
        "mitad y mitad" to cover { x, _ -> if (x < side / 2) Color.Cyan else Color(0xFFB00050) },
    )

    private fun cover(color: (x: Int, y: Int) -> Color) = IntArray(side * side) { color(it % side, it / side).toArgb() }

    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun `ningun fondo es tan claro que no se lea lo de encima`() {
        covers.forEach { (name, pixels) ->
            val scheme = songScheme(pixels)
            val brightest = songBackdrop(pixels, side).map { Color(it) }.maxBy { it.luminance() }
            // Los botones y pastillas son un cristal blanco al 10 % sobre ese fondo.
            assertTrue("$name: texto", contrast(scheme.onSurface, brightest) >= 7f)
            assertTrue("$name: texto secundario", contrast(scheme.onSurfaceVariant, brightest) >= 4.5f)
            assertTrue("$name: acento", contrast(scheme.primary, brightest) >= 4.4f)
            assertTrue("$name: texto del botón", contrast(scheme.onPrimary, scheme.primary) >= 4.5f)
        }
    }

    @Test
    fun `el fondo conserva el color de la portada y donde estaba`() {
        val backdrop = songBackdrop(covers.getValue("mitad y mitad"), side).map { Color(it) }
        val left = backdrop[side * (side / 2) + 1]
        val right = backdrop[side * (side / 2) + side - 2]
        assertTrue("a la izquierda manda el cian", left.blue > left.red && left.green > left.red)
        assertTrue("a la derecha manda el rojo", right.red > right.green)
    }

    @Test
    fun `el fondo es opaco y del mismo tamaño`() {
        covers.values.forEach { pixels ->
            val backdrop = songBackdrop(pixels, side)
            assertEquals(pixels.size, backdrop.size)
            assertTrue(backdrop.all { it ushr 24 == 0xFF })
        }
    }

    @Test
    fun `una portada en blanco y negro no pinta la app de ningun color`() {
        val primary = songScheme(covers.getValue("gris")).primary
        assertEquals(primary.red, primary.green, 0.02f)
        assertEquals(primary.green, primary.blue, 0.02f)
    }
}
