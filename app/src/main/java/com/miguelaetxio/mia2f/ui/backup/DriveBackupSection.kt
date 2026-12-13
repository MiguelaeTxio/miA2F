package com.miguelaetxio.mia2f.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import java.text.DateFormat
import java.time.LocalDate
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
    val isLocalOnly by viewModel.isLocalOnly.collectAsState()
    if (isLocalOnly || (!isPending && !isBusy)) return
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
 * Settings (S6): where the progress is kept, Drive or only this phone,
 * and copies to a file in both cases.
 * ---
 * Ajustes (S6): dónde se guarda el progreso, Drive o solo este móvil,
 * y copias en un archivo en los dos casos.
 */
@Composable
fun DriveBackupSection(viewModel: BackupViewModel) {
    ConsentLauncher(viewModel)
    val lastBackupAt by viewModel.lastBackupAt.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val message by viewModel.message.collectAsState()
    val isLocalOnly by viewModel.isLocalOnly.collectAsState()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(false to "☁️ Drive", true to "📱 Solo en el móvil")
            .forEach { (localOnly, label) ->
                val isChosen = isLocalOnly == localOnly
                GlassButtonBox(
                    onClick = { viewModel.setLocalOnly(localOnly) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    accent = if (isChosen) Mia2fColors.Mint else
                        Mia2fColors.Blue,
                ) {
                    Text(
                        (if (isChosen) "✓ " else "") + label,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
    }
    if (isLocalOnly) {
        Text(
            "El progreso se queda solo en este móvil y nunca se pide " +
                "la cuenta de Google. Guarda una copia en un archivo de " +
                "vez en cuando: si cambias de móvil o reinstalas la app, " +
                "con ese archivo lo recuperas.",
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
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
                "cada clase. Si usas la misma cuenta en varios " +
                "dispositivos (móvil y tablet), sus progresos se juntan: " +
                "no se pierde nada de ninguno. No incluye la clave de " +
                "Gemini ni los récords de los juegos.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (isBusy) {
        CircularProgressIndicator()
    } else {
        if (!isLocalOnly) {
            Button(onClick = viewModel::syncNow) {
                Text("Sincronizar ahora")
            }
        }
        FileBackupButtons(viewModel)
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
}

/**
 * Save a copy to a file (the student picks where: Downloads, a memory
 * card...) and bring one back; joining, never replacing.
 * ---
 * Guardar una copia en un archivo (el alumno elige dónde: Descargas,
 * una tarjeta...) y recuperar una; juntando, nunca sustituyendo.
 */
@Composable
private fun FileBackupButtons(viewModel: BackupViewModel) {
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(JSON_TYPE),
    ) { uri -> uri?.let(viewModel::exportTo) }
    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importFrom) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = {
            save.launch("miA2F progreso ${LocalDate.now()}.json")
        }) { Text("💾 Guardar copia") }
        OutlinedButton(onClick = {
            open.launch(arrayOf(JSON_TYPE, "application/octet-stream"))
        }) { Text("📂 Recuperar") }
    }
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
    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importFrom) }
    if (!show) return
    Card {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "¿Ya usabas miA2F en otro dispositivo? Puedes traer tu " +
                    "progreso desde tu Drive o desde un archivo de copia.",
                style = MaterialTheme.typography.bodyMedium,
            )
            message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            if (isBusy) {
                CircularProgressIndicator()
            } else {
                Button(onClick = viewModel::syncNow) {
                    Text("Recuperar mi progreso de Drive")
                }
                OutlinedButton(onClick = {
                    open.launch(arrayOf(JSON_TYPE, "application/octet-stream"))
                }) { Text("Recuperar de un archivo") }
                OutlinedButton(onClick = viewModel::dismissRestoreOffer) {
                    Text("No, empiezo de cero")
                }
            }
        }
    }
}

private const val JSON_TYPE = "application/json"

