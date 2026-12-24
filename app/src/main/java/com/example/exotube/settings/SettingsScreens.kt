package com.example.exotube.settings

import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.exotube.BuildConfig
import com.example.exotube.R
import com.example.exotube.data.settings.AppSettings
import com.example.exotube.data.settings.CustomBackground
import com.example.exotube.domain.model.LibraryVisibility
import com.example.exotube.ui.theme.AppTheme
import com.example.exotube.ui.theme.ExoTubeTheme
import com.example.exotube.ui.theme.ThemeGroup
import com.example.exotube.ui.theme.colors
import com.example.exotube.ui.theme.readableOn
import com.example.exotube.ui.tour.TourSpot
import com.example.exotube.ui.tour.tourSpot
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// Ajustes: la lista principal
// ---------------------------------------------------------------------------------------------

@Composable
fun SettingsRoute(
    onOpenTheme: () -> Unit,
    onOpenLibraryFilter: () -> Unit,
    onOpenGuide: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    SettingsScreen(
        state = state,
        onOpenTheme = onOpenTheme,
        onOpenLibraryFilter = onOpenLibraryFilter,
        onOpenGuide = onOpenGuide,
        onRestartTutorial = {
            viewModel.onRestartTutorial()
            Toast.makeText(context, R.string.settings_tutorial_restarted, Toast.LENGTH_LONG).show()
        },
        onBack = onBack,
        contentPadding = contentPadding,
    )
}

@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    onOpenTheme: () -> Unit,
    onOpenLibraryFilter: () -> Unit,
    onOpenGuide: () -> Unit,
    onRestartTutorial: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item { SettingsTopBar(stringResource(R.string.settings_title), onBack) }
        item {
            SettingsRow(
                icon = R.drawable.ic_palette,
                title = stringResource(R.string.settings_theme),
                summary = stringResource(if (state.usingBackground) R.string.theme_custom_title else state.theme.label),
                onClick = onOpenTheme,
                trailing = {
                    val bg = state.background
                    if (state.usingBackground && bg != null) {
                        val colors = bg.colors
                        ThemeDots(colors.background, listOf(colors.primary, colors.secondary, colors.tertiary))
                    } else {
                        ThemeDots(state.theme.background, listOf(state.theme.primary, state.theme.secondary, state.theme.tertiary))
                    }
                },
                modifier = Modifier.tourSpot(TourSpot.SETTINGS_THEME),
            )
        }
        item {
            val minSeconds = state.visibility.minAudioSeconds
            SettingsRow(
                icon = R.drawable.ic_tune,
                title = stringResource(R.string.settings_library_filter),
                summary = if (minSeconds == 0) {
                    stringResource(R.string.settings_filter_summary_off)
                } else {
                    stringResource(R.string.settings_filter_summary, minSeconds)
                },
                onClick = onOpenLibraryFilter,
                modifier = Modifier.tourSpot(TourSpot.SETTINGS_FILTER),
            )
        }
        item {
            SettingsRow(
                icon = R.drawable.ic_download,
                title = stringResource(R.string.settings_guide),
                summary = stringResource(R.string.settings_guide_summary),
                onClick = onOpenGuide,
                modifier = Modifier.tourSpot(TourSpot.SETTINGS_GUIDE),
            )
        }
        item {
            SettingsRow(
                icon = R.drawable.ic_help,
                title = stringResource(R.string.settings_tutorial),
                summary = stringResource(R.string.settings_tutorial_summary),
                onClick = onRestartTutorial,
                modifier = Modifier.tourSpot(TourSpot.SETTINGS_TUTORIAL),
            )
        }
        item {
            // Qué APK le toca a este teléfono: sirve para descargar el correcto desde la web.
            Text(
                text = stringResource(
                    R.string.settings_version,
                    BuildConfig.VERSION_NAME,
                    stringResource(phoneKindLabel(Build.SUPPORTED_ABIS.toList())),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            )
        }
    }
}

@Composable
private fun SettingsTopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.navigate_back))
        }
        Text(text = title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    summary: String,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Los tres acentos de un tema en bolitas: se reconoce de un vistazo sin leer el nombre. */
@Composable
private fun ThemeDots(background: Color, accents: List<Color>) {
    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), modifier = Modifier.padding(end = 8.dp)) {
        accents.forEach { color ->
            Box(
                Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tema de colores
// ---------------------------------------------------------------------------------------------

@Composable
fun ThemeSettingsRoute(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preview by viewModel.backgroundPreview.collectAsStateWithLifecycle()
    val saving by viewModel.savingBackground.collectAsStateWithLifecycle()
    val songColors by viewModel.songColors.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }
    // Al volver de compartir por segunda vez: se celebra el desbloqueo.
    var sharesSeen by remember { mutableIntStateOf(state.shares) }
    LaunchedEffect(state.shares) {
        if (sharesSeen < AppSettings.SHARES_TO_UNLOCK && AppSettings.isBackgroundUnlocked(state.shares)) {
            Toast.makeText(context, R.string.theme_custom_unlocked, Toast.LENGTH_LONG).show()
        }
        sharesSeen = state.shares
    }
    // El menú de compartir se abre "esperando respuesta": así ExoTube se entera de cuándo se vuelve.
    val share = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onShareReturned()
    }
    // El selector de fotos de Android: no pide permisos y solo deja elegir imágenes.
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onBackgroundPicked)
    }
    ThemeSettingsScreen(
        state = state,
        preview = preview,
        saving = saving,
        songColors = songColors,
        onSongColorsChange = viewModel::onSongColorsChange,
        onThemeSelected = viewModel::onThemeSelected,
        onShare = {
            viewModel.onShareStarted()
            share.launch(shareExoTubeIntent(context))
        },
        onPickImage = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onUseBackground = viewModel::onUseBackground,
        onDimChange = viewModel::onBackgroundDimChange,
        onBack = onBack,
        contentPadding = contentPadding,
    )
}

@Composable
private fun ThemeSettingsScreen(
    state: SettingsUiState,
    preview: ImageBitmap?,
    saving: Boolean,
    songColors: Boolean,
    onSongColorsChange: (Boolean) -> Unit,
    onThemeSelected: (AppTheme) -> Unit,
    onShare: () -> Unit,
    onPickImage: () -> Unit,
    onUseBackground: () -> Unit,
    onDimChange: (Float) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    // Adaptive: dos columnas en un teléfono, más en una tableta o en horizontal.
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Lo que no es una tarjeta ocupa la fila entera (maxLineSpan).
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                SettingsTopBar(stringResource(R.string.theme_title), onBack)
                Text(
                    text = stringResource(R.string.theme_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SongColorsRow(songColors, onSongColorsChange) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            CustomBackgroundCard(state, preview, saving, onShare, onPickImage, onUseBackground, onDimChange)
        }
        ThemeGroup.entries.forEach { group ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(group.label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 12.dp),
                )
            }
            items(AppTheme.entries.filter { it.group == group }, key = { it.id }) { theme ->
                ThemeCard(theme, isSelected = !state.usingBackground && theme == state.theme, onClick = { onThemeSelected(theme) })
            }
        }
    }
}

/** El interruptor "Colores de la canción": la app entera sigue a la portada de lo que suena. */
@Composable
private fun SongColorsRow(isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 4.dp, vertical = 12.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(end = 16.dp),
        ) {
            Text(stringResource(R.string.theme_song_colors), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.theme_song_colors_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = isOn, onCheckedChange = null)
    }
}

/**
 * "Tu fondo": cualquier imagen de la galería como fondo de la app, con sus colores.
 *
 * Tiene tres estados: bloqueado (hay que compartir ExoTube), desbloqueado sin imagen y con imagen
 * (vista previa, "Usar mi fondo" y cuánto oscurecerla).
 */
@Composable
private fun CustomBackgroundCard(
    state: SettingsUiState,
    preview: ImageBitmap?,
    saving: Boolean,
    onShare: () -> Unit,
    onPickImage: () -> Unit,
    onUseBackground: () -> Unit,
    onDimChange: (Float) -> Unit,
) {
    val background = state.background
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (state.usingBackground) 2.dp else 1.dp,
            color = if (state.usingBackground) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(if (state.backgroundUnlocked) R.drawable.ic_image else R.drawable.ic_lock),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.theme_custom_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                )
                if (state.usingBackground) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.theme_selected),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = stringResource(R.string.theme_custom_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
            when {
                !state.backgroundUnlocked -> {
                    Text(
                        text = stringResource(R.string.theme_custom_locked, AppSettings.SHARES_TO_UNLOCK),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) {
                        LinearProgressIndicator(
                            progress = { state.shares.toFloat() / AppSettings.SHARES_TO_UNLOCK },
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        Text(
                            text = stringResource(R.string.theme_custom_progress, state.shares, AppSettings.SHARES_TO_UNLOCK),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    Button(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                        Icon(painterResource(R.drawable.ic_share), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.theme_custom_share))
                    }
                }
                saving -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.theme_custom_saving), modifier = Modifier.padding(start = 12.dp))
                }
                background == null -> Button(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.ic_add_photo), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.theme_custom_pick))
                }
                else -> {
                    Row {
                        BackgroundThumbnail(preview, background)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp),
                        ) {
                            val colors = background.colors
                            ThemeDots(colors.background, listOf(colors.primary, colors.secondary, colors.tertiary))
                            if (!state.usingBackground) {
                                Button(onClick = onUseBackground, modifier = Modifier.fillMaxWidth()) {
                                    Text(stringResource(R.string.theme_custom_use))
                                }
                            }
                            OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.theme_custom_change))
                            }
                        }
                    }
                    // Se guarda al soltar: mientras se arrastra solo cambia la vista previa.
                    var dim by remember(background.dim) { mutableFloatStateOf(background.dim) }
                    Text(
                        text = stringResource(R.string.theme_custom_dim),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    Slider(
                        value = dim,
                        onValueChange = { dim = it },
                        onValueChangeFinished = { onDimChange(dim) },
                        valueRange = CustomBackground.MIN_DIM..CustomBackground.MAX_DIM,
                    )
                    Text(
                        text = stringResource(R.string.theme_custom_dim_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** La imagen en pequeño con una fila de canción encima, pintada con los colores que salieron de ella. */
@Composable
private fun BackgroundThumbnail(preview: ImageBitmap?, background: CustomBackground) {
    val colors = background.colors
    Box(
        Modifier
            .width(96.dp)
            .height(150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.background),
    ) {
        if (preview != null) {
            Image(preview, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = background.dim)),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            ) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null, tint = readableOn(colors.primary), modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FakeTextLine(Color(0xFFEDEDED), 0.55f)
                FakeTextLine(Color(0xFFA9A9A9), 0.35f)
            }
        }
    }
}

/**
 * Una miniatura del tema pintada con SUS colores (no con los del tema actual): así se ve cómo
 * quedaría la app antes de elegirlo.
 */
@Composable
private fun ThemeCard(theme: AppTheme, isSelected: Boolean, onClick: () -> Unit) {
    val scheme = theme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainer,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(scheme.background),
            ) {
                // Una "portada" con el degradado de los tres acentos.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Brush.horizontalGradient(listOf(theme.primary, theme.secondary, theme.tertiary))),
                )
                // Una fila de canción de mentira: carátula, título y artista.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_play),
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        FakeTextLine(scheme.onSurface, 0.8f)
                        FakeTextLine(scheme.onSurfaceVariant, 0.5f)
                    }
                }
                if (isSelected) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.theme_selected),
                        tint = readableOn(theme.primary),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(theme.primary)
                            .padding(3.dp),
                    )
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = stringResource(theme.label),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(theme.hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FakeTextLine(color: Color, widthFraction: Float) {
    Box(
        Modifier
            .width(80.dp * widthFraction)
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(color),
    )
}

// ---------------------------------------------------------------------------------------------
// Filtro de la biblioteca
// ---------------------------------------------------------------------------------------------

@Composable
fun LibraryFilterRoute(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryFilterScreen(state, viewModel::onVisibilityChange, onBack, contentPadding)
}

@Composable
private fun LibraryFilterScreen(
    state: SettingsUiState,
    onVisibilityChange: (LibraryVisibility) -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
) {
    val saved = state.visibility
    // Mientras se arrastra, el valor vive solo aquí; se guarda al soltar. Así no se reescribe el
    // archivo de ajustes decenas de veces por segundo, y la biblioteca se recalcula una sola vez.
    var dragging by remember(saved.minAudioSeconds) { mutableFloatStateOf(saved.minAudioSeconds.toFloat()) }
    val draft = saved.copy(minAudioSeconds = dragging.roundToInt())

    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item { SettingsTopBar(stringResource(R.string.filter_title), onBack) }

        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.filter_by_duration),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    // El número grande al lado del título: se lee mientras el dedo tapa la barra.
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            text = "${draft.minAudioSeconds} s",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    text = if (draft.minAudioSeconds == 0) {
                        stringResource(R.string.filter_by_duration_off)
                    } else {
                        stringResource(R.string.filter_by_duration_body, draft.minAudioSeconds)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Slider(
                    value = dragging,
                    onValueChange = { dragging = it },
                    onValueChangeFinished = { onVisibilityChange(draft) },
                    valueRange = 0f..LibraryVisibility.MAX_MIN_AUDIO_SECONDS.toFloat(),
                    modifier = Modifier.padding(top = 8.dp),
                )
                Row {
                    Text(
                        stringResource(R.string.filter_min),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.filter_max, LibraryVisibility.MAX_MIN_AUDIO_SECONDS),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant) }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    // Toda la fila es el interruptor: más fácil de tocar que el botoncito solo.
                    .toggleable(
                        value = saved.hideVoiceNotes,
                        role = Role.Switch,
                        onValueChange = { onVisibilityChange(draft.copy(hideVoiceNotes = it)) },
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                ) {
                    Text(stringResource(R.string.filter_voice_notes), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.filter_voice_notes_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = saved.hideVoiceNotes, onCheckedChange = null)
            }
        }

        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                val hidden = state.hiddenCount(draft)
                Text(
                    text = pluralStringResource(R.plurals.filter_hidden_count, hidden, hidden),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.filter_downloads_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Vistas previas
// ---------------------------------------------------------------------------------------------

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsScreenPreview() {
    ExoTubeTheme {
        SettingsScreen(SettingsUiState(theme = AppTheme.SPIDER), {}, {}, {}, {}, {}, PaddingValues())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, heightDp = 1200)
@Composable
private fun ThemeSettingsPreview() {
    ExoTubeTheme {
        ThemeSettingsScreen(SettingsUiState(shares = 1), null, false, true, {}, {}, {}, {}, {}, {}, {}, PaddingValues())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun LibraryFilterPreview() {
    ExoTubeTheme {
        LibraryFilterScreen(SettingsUiState(), {}, {}, PaddingValues())
    }
}

/**
 * Cómo es el teléfono por dentro, dicho como en la web de descarga. Cuenta el PRIMER procesador
 * de la lista de Android, que es el que de verdad usa el sistema: un teléfono con un procesador
 * de 64 bits pero Android de 32 (pasa en muchos baratos) dice "armeabi-v7a", y el APK de 64 bits
 * no le sirve.
 */
@StringRes
internal fun phoneKindLabel(abis: List<String>): Int = when (abis.firstOrNull()) {
    "arm64-v8a" -> R.string.phone_kind_arm64
    "armeabi-v7a", "armeabi" -> R.string.phone_kind_arm32
    "x86_64", "x86" -> R.string.phone_kind_intel
    else -> R.string.phone_kind_unknown
}
