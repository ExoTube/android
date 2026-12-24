package com.example.exotube.ui.theme

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.scale
import androidx.media3.common.Player
import androidx.media3.ui.compose.state.rememberCurrentMediaItemState
import coil3.PlatformContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import coil3.video.videoFramePercent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.pow

/**
 * El aspecto que le da a la app la canción que suena: los colores de su portada y, de fondo, la
 * propia portada tan desenfocada que solo quedan manchas de color.
 */
class SongLook(val colorScheme: ColorScheme, val backdrop: ImageBitmap)

/**
 * El [SongLook] de lo que suena en [player]; null si no suena nada, si no tiene portada o si se
 * apagó en Ajustes.
 *
 * Mientras se lee la portada de la canción nueva se sigue viendo el de la anterior: si no, entre
 * canción y canción la app volvería un instante a su tema y parecería un parpadeo.
 */
@Composable
fun rememberSongLook(player: Player?, enabled: Boolean): SongLook? {
    val metadata = player?.let { rememberCurrentMediaItemState(it).mediaMetadata }
    val artwork = metadata?.artworkUri?.toString().takeIf { enabled }
    val context = LocalContext.current
    val look by produceState(artwork?.let(SongLooks::cached), artwork) {
        value = artwork?.let { SongLooks.load(context, it) }
    }
    // Al apagarlo en Ajustes (o al vaciarse la cola) se nota ya, sin esperar al efecto.
    return look.takeIf { artwork != null }
}

/** El fondo de la canción a pantalla completa. Al cambiar de canción, un color se funde en el otro. */
@Composable
fun SongBackdrop(image: ImageBitmap?, modifier: Modifier = Modifier) {
    Crossfade(image, modifier.fillMaxSize(), tween(CROSSFADE_MS), label = "fondo de la canción") { current ->
        if (current == null) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        } else {
            Image(
                bitmap = current,
                contentDescription = null,
                // Estirada, no recortada: son manchas de color y así se ven todas.
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Lee portadas y calcula sus colores; recuerda las últimas para volver a una canción al instante. */
private object SongLooks {

    private val cache = LruCache<String, SongLook>(24)

    fun cached(artwork: String): SongLook? = cache.get(artwork)

    /** null si la canción no tiene portada o no se pudo leer (sin internet, por ejemplo). */
    suspend fun load(context: PlatformContext, artwork: String): SongLook? {
        cached(artwork)?.let { return it }
        val request = ImageRequest.Builder(context)
            .data(artwork)
            .size(READ_SIZE)
            .allowHardware(false) // para poder leer sus píxeles
            .videoFramePercent(0.1) // en un video, el mismo fotograma que enseña su carátula
            .build()
        val cover = (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap() ?: return null
        return withContext(Dispatchers.Default) {
            SongLook(
                colorScheme = songScheme(cover.pixels(COLOR_SIZE)),
                backdrop = Bitmap.createBitmap(
                    songBackdrop(cover.pixels(BACKDROP_SIZE), BACKDROP_SIZE),
                    BACKDROP_SIZE, BACKDROP_SIZE, Bitmap.Config.ARGB_8888,
                ).asImageBitmap(),
            )
        }.also { cache.put(artwork, it) }
    }

    private fun Bitmap.pixels(side: Int): IntArray {
        val small = scale(side, side)
        return IntArray(side * side).also { small.getPixels(it, 0, side, 0, 0, side, side) }
    }

    private const val READ_SIZE = 160
    private const val COLOR_SIZE = 64
}

// --- Lógica pura (sin Android): se prueba con tests normales ---

/**
 * Los colores de la app para una portada, dada en [pixels] ARGB.
 *
 * Son los del fondo propio ([wallpaperColorsFrom]) pero más claros: aquí los textos van sobre el
 * color de la portada y no sobre casi negro, y tienen que seguir leyéndose. Una portada en blanco
 * y negro da una app en blanco y gris, no verde.
 */
internal fun songScheme(pixels: IntArray): ColorScheme {
    val found = wallpaperColorsFrom(pixels)
    val colors = if (found === WallpaperColors.Fallback) Monochrome else found
    val background = if (found === WallpaperColors.Fallback) Color(0xFF0E0E0E) else colors.background
    val primary = colors.primary.lightenedTo(READABLE_LUMINANCE)
    return schemeFrom(
        background = background,
        primary = primary,
        secondary = colors.secondary.lightenedTo(READABLE_LUMINANCE),
        tertiary = colors.tertiary.lightenedTo(READABLE_LUMINANCE),
    ).copy(
        onSurfaceVariant = lerp(Color(0xFFC8C8C8), primary, 0.15f),
        outlineVariant = Color.White.copy(alpha = 0.2f), // la parte de la barra que falta por sonar
    )
}

private val Monochrome = WallpaperColors(Color(0xFFEDEDED), Color(0xFFC9C9C9), Color(0xFFDADADA))

/** El mismo color, mezclado con blanco lo justo para llegar a [target] de luz. */
private fun Color.lightenedTo(target: Float): Color {
    var color = this
    var white = 0f
    while (color.luminance() < target && white < 1f) {
        white += 0.05f
        color = lerp(this, Color.White, white)
    }
    return color
}

/**
 * La portada (de [side] × [side] píxeles) convertida en fondo: muy desenfocada, con el color algo
 * más vivo y oscurecida para que encima se lea cualquier texto.
 *
 * Se desenfoca aquí y no con Modifier.blur porque eso solo existe desde Android 12. Con una imagen
 * tan pequeña es instantáneo, y al estirarla a toda la pantalla el degradado sale suave.
 */
internal fun songBackdrop(pixels: IntArray, side: Int): IntArray {
    val channels = Array(3) { c -> FloatArray(pixels.size) { i -> toLinear((pixels[i] shr (16 - 8 * c) and 0xFF) / 255f) } }
    repeat(BLUR_PASSES) { for (c in 0..2) channels[c] = blurOnce(blurOnce(channels[c], side, 1), side, side) }
    return IntArray(pixels.size) { i ->
        val rgb = FloatArray(3) { channels[it][i] }
        val light = lightOf(rgb)
        // Comprime en vez de recortar: lo claro sigue siendo más claro que lo oscuro, pero nada
        // pasa de MAX_BACKDROP_LUMINANCE.
        val wanted = MAX_BACKDROP_LUMINANCE * light / (light + 0.12f)
        val scale = if (light > 0f) wanted / light else 0f
        for (c in 0..2) rgb[c] = max(0f, light + (rgb[c] - light) * VIVIDNESS) * scale
        // Al avivar el color se puede ganar algo de luz: se devuelve a su sitio.
        val fix = lightOf(rgb).let { if (it > wanted && it > 0f) wanted / it else 1f }
        var argb = 0xFF
        for (c in 0..2) argb = (argb shl 8) or (toSrgb(rgb[c] * fix) * 255f).toInt().coerceIn(0, 255)
        argb
    }
}

/** Cada píxel pasa a ser la media de sus vecinos: en horizontal con [step] 1, en vertical con [step] = [side]. */
private fun blurOnce(values: FloatArray, side: Int, step: Int): FloatArray = FloatArray(values.size) { i ->
    val along = if (step == 1) i % side else i / side
    val start = i - along * step
    var sum = 0f
    for (d in -BLUR_RADIUS..BLUR_RADIUS) sum += values[start + (along + d).coerceIn(0, side - 1) * step]
    sum / (2 * BLUR_RADIUS + 1)
}

private fun lightOf(rgb: FloatArray) = 0.2126f * rgb[0] + 0.7152f * rgb[1] + 0.0722f * rgb[2]

// Los colores se guardan "comprimidos" para el ojo; para promediar luz hay que deshacerlo antes.
private fun toLinear(c: Float) = if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
private fun toSrgb(c: Float) = if (c <= 0.0031308f) c * 12.92f else 1.055f * c.pow(1 / 2.4f) - 0.055f

/** Lo más claro que puede ser el fondo, y lo menos claros que pueden ser los acentos: juntos, 4.5:1. */
internal const val MAX_BACKDROP_LUMINANCE = 0.055f
private const val READABLE_LUMINANCE = 0.43f

private const val BACKDROP_SIZE = 32
private const val BLUR_RADIUS = 4
private const val BLUR_PASSES = 3
private const val VIVIDNESS = 1.35f
private const val CROSSFADE_MS = 700
