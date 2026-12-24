package com.example.exotube.share

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.exotube.ExoTubeApp
import com.example.exotube.R
import com.example.exotube.ui.components.BottomSheetDownload
import com.example.exotube.ui.components.rememberDownloadPermissionGate
import com.example.exotube.ui.theme.resolveLook
import com.example.exotube.ui.theme.ExoTubeTheme

/**
 * Destino del menú "Compartir". Es transparente (ver Theme.ExoTube.Translucent), así que el
 * usuario sigue viendo TikTok/YouTube detrás del Bottom Sheet.
 */
class ShareActivity : ComponentActivity() {

    private val viewModel: ShareViewModel by viewModels { ShareViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // También se ejecuta al rotar; el ViewModel ignora un enlace que ya está procesando.
        viewModel.onSharedText(intent.sharedText())

        setContent {
            // El tema elegido en Ajustes. Con fondo propio, sus colores: la hoja de descarga es
            // pequeña y va encima de otra app, así que la imagen en sí no se dibuja.
            val settings = (application as ExoTubeApp).container.settings
            val themeId by settings.themeId.collectAsStateWithLifecycle()
            val background by settings.customBackground.collectAsStateWithLifecycle()
            val shares by settings.shares.collectAsStateWithLifecycle()
            ExoTubeTheme(resolveLook(themeId, background, shares).colorScheme) {
                ShareRoute(viewModel = viewModel, onClose = ::finish)
            }
        }
    }
}

/** Texto de un Intent ACTION_SEND de tipo text/…; null si el Intent es de otro tipo. */
private fun Intent.sharedText(): String? {
    if (action != Intent.ACTION_SEND || type?.startsWith("text/") != true) return null
    // getCharSequenceExtra y no getStringExtra: algunas apps envían texto con formato (Spanned).
    return getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
}

/** Conecta el ViewModel con la UI "tonta" (BottomSheetDownload), que solo recibe estado y eventos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareRoute(viewModel: ShareViewModel, onClose: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    val startDownload = rememberDownloadPermissionGate(
        onReady = viewModel::onFormatSelected,
        onStorageDenied = {
            Toast.makeText(context, R.string.error_storage_permission, Toast.LENGTH_LONG).show()
        },
    )

    // Efecto de un solo disparo: al iniciar la descarga avisamos, bajamos la hoja y cerramos.
    LaunchedEffect(uiState) {
        val started = uiState as? ShareUiState.DownloadStarted ?: return@LaunchedEffect
        val message = context.getString(R.string.download_started, started.format.label)
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        sheetState.hide()
        onClose()
    }

    BottomSheetDownload(
        uiState = uiState,
        onFormatSelected = startDownload,
        onRetry = viewModel::onRetry,
        onDismiss = onClose,
        sheetState = sheetState,
    )
}
