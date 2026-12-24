package com.example.exotube.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Devuelve una función que, antes de llamar a [onReady], pide los permisos que falten:
 *  - Android 13+: notificaciones (opcional: sin él la descarga funciona, pero sin progreso visible).
 *  - Android 8-9: almacenamiento (obligatorio para guardar en Movies/Music).
 *
 * Lo que se le pasa a la función (el formato, la canción…) llega tal cual a [onReady].
 */
@Composable
fun <T : Any> rememberDownloadPermissionGate(
    onReady: (T) -> Unit,
    onStorageDenied: () -> Unit,
): (T) -> Unit {
    val context = LocalContext.current
    // Lo que se iba a descargar, mientras se muestra el diálogo del sistema.
    var pending by remember { mutableStateOf<T?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val wanted = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (results[Manifest.permission.WRITE_EXTERNAL_STORAGE] == false) onStorageDenied() else onReady(wanted)
    }

    return { wanted ->
        val missing = requiredDownloadPermissions().filterNot { context.hasPermission(it) }
        if (missing.isEmpty()) {
            onReady(wanted)
        } else {
            pending = wanted
            launcher.launch(missing.toTypedArray())
        }
    }
}

private fun requiredDownloadPermissions(): List<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
