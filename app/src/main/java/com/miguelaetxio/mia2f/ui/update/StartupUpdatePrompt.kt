package com.miguelaetxio.mia2f.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.BuildConfig

/**
 * On app start (S8), a quiet check for a new version: if there is
 * one, a window offers to download and install it (the same flow as
 * Settings → Actualizar). With no update or no connection, nothing
 * shows.
 * ---
 * Al arrancar la app (S8), comprobación silenciosa de versión nueva:
 * si la hay, una ventana ofrece descargarla e instalarla (el mismo
 * flujo que Ajustes → Actualizar). Sin actualización o sin conexión,
 * no sale nada.
 */
@Composable
fun StartupUpdatePrompt(viewModel: AppUpdateViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    var started by rememberSaveable { mutableStateOf(false) }
    var silent by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (!started) {
            started = true
            viewModel.checkForUpdate(BuildConfig.VERSION_CODE)
        }
    }
    LaunchedEffect(state) {
        if (!silent) return@LaunchedEffect
        when (state) {
            // Sin novedades: se deja Ajustes como estaba.
            // ---
            // Nothing new: Settings is left as it was.
            UpdateUiState.UpToDate, is UpdateUiState.Error -> {
                silent = false
                viewModel.dismiss()
            }
            is UpdateUiState.UpdateAvailable,
            is UpdateUiState.ReadyToInstall -> silent = false
            else -> Unit
        }
    }
    val show = !silent && when (state) {
        is UpdateUiState.UpdateAvailable,
        is UpdateUiState.Downloading,
        is UpdateUiState.ReadyToInstall,
        is UpdateUiState.Error -> true
        else -> false
    }
    if (show) {
        Dialog(onDismissRequest = viewModel::dismiss) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "⬆️ Versión nueva de miA2F",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    UpdateCheckSection(viewModel)
                }
            }
        }
    }
}
