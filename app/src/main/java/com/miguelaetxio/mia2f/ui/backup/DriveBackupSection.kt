package com.miguelaetxio.mia2f.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

/**
 * Launches the Google permission screen whenever the ViewModel asks
 * for it and hands the result back.
 * ---
 * Lanza la pantalla de permiso de Google cuando el ViewModel la pide
 * y le devuelve el resultado.
 */
@Composable
private fun ConsentLauncher(viewModel: BackupViewModel) {
    val request by viewModel.consentRequest.collectAsState()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { viewModel.onConsentResult(it.data) }
    LaunchedEffect(request) {
        request?.let {
            viewModel.onConsentLaunched()
            launcher.launch(it)
        }
    }
}

/**
 * Home screen: syncs with Drive every time it shows up (S4, H12), and
 * only takes space while syncing or while something is pending.
 * ---
 * Inicio: sincroniza con Drive cada vez que se muestra (S4, H12), y
 * solo ocupa sitio mientras sincroniza o hay algo pendiente.
 */
@Composable
fun PendingBackupNotice(viewModel: BackupViewModel) {
    ConsentLauncher(viewModel)
    LaunchedEffect(Unit) { viewModel.syncOnHome() }
    val isPending by viewModel.isPending.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val message by viewModel.message.collectAsState()
    if (!isPending && !isBusy) return
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (isBusy) "Sincronizando con Drive…" else
                    "Hay progreso sin sincronizar con Drive.",
                style = MaterialTheme.typography.bodyMedium,
            )
            message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (isBusy) {
                CircularProgressIndicator()
            } else {
                OutlinedButton(onClick = viewModel::syncNow) {
                    Text("Sincronizar ahora")
                }
            }
        }
    }
}

/**
 * Settings: last sync and "Sync now".
 * ---
 * Ajustes: última sincronización y «Sincronizar ahora».
 */
@Composable
fun DriveBackupSection(viewModel: BackupViewModel) {
    ConsentLauncher(viewModel)
    val lastBackupAt by viewModel.lastBackupAt.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val message by viewModel.message.collectAsState()
    Text(
        lastBackupAt?.let {
            "Última sincronización: " + DateFormat
                .getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT)
                .format(Date(it))
        } ?: "Este dispositivo todavía no se ha sincronizado con Drive.",
        style = MaterialTheme.typography.bodyMedium,
    )
    Text(
        "El progreso se guarda en el Drive de la cuenta de Google que " +
            "elijas y se sincroniza solo al abrir la app y al terminar " +
            "cada clase. Si usas la misma cuenta en varios dispositivos " +
            "(móvil y tablet), sus progresos se juntan: no se pierde " +
            "nada de ninguno. No incluye la clave de Gemini ni los " +
            "récords de los juegos.",
        style = MaterialTheme.typography.bodySmall,
    )
    if (isBusy) {
        CircularProgressIndicator()
    } else {
        Button(onClick = viewModel::syncNow) { Text("Sincronizar ahora") }
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
}

/**
 * First run: offers to bring the progress of another device while this
 * one has no classes yet.
 * ---
 * Primer arranque: ofrece traer el progreso de otro dispositivo
 * mientras este no tenga ninguna clase.
 */
@Composable
fun RestoreOffer(viewModel: BackupViewModel) {
    val show by viewModel.showRestoreOffer.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val message by viewModel.message.collectAsState()
    if (!show) return
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "¿Ya usabas miA2F en otro dispositivo? Puedes traer tu " +
                    "progreso desde tu Drive.",
                style = MaterialTheme.typography.bodyMedium,
            )
            message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (isBusy) {
                CircularProgressIndicator()
            } else {
                Button(onClick = viewModel::syncNow) {
                    Text("Recuperar mi progreso")
                }
                OutlinedButton(onClick = viewModel::dismissRestoreOffer) {
                    Text("No, empiezo de cero")
                }
            }
        }
    }
}
