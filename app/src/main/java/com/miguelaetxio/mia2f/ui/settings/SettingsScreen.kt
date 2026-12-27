package com.miguelaetxio.mia2f.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.gemini.GeminiResult
import com.miguelaetxio.mia2f.ui.backup.BackupViewModel
import com.miguelaetxio.mia2f.ui.backup.DriveBackupSection
import com.miguelaetxio.mia2f.ui.common.MarkdownText
import com.miguelaetxio.mia2f.ui.access.AccessSection
import com.miguelaetxio.mia2f.ui.access.StudentQrSection
import com.miguelaetxio.mia2f.ui.access.TeacherQrSection
import com.miguelaetxio.mia2f.ui.course.CourseChoiceSection
import com.miguelaetxio.mia2f.ui.keytransfer.KeyQrDialog
import com.miguelaetxio.mia2f.ui.logs.DebugLogsSection
import com.miguelaetxio.mia2f.ui.keytransfer.scanKeyQr
import com.miguelaetxio.mia2f.ui.streak.rememberNotificationRequest
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.GlassTabs
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import com.miguelaetxio.mia2f.ui.update.UpdateCheckSection

/**
 * Settings screen: updates, course, Drive copy, Gemini API key (masked
 * input, stored encrypted), connection test and logs, one tab each.
 * ---
 * Pantalla de Ajustes: actualizaciones, curso, copia en Drive, clave
 * de la API de Gemini (entrada oculta, guardada cifrada), prueba de
 * conexión y logs, una pestaña cada una.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    backupViewModel: BackupViewModel = hiltViewModel(),
) {
    val keySuffix by viewModel.keySuffix.collectAsState()
    // El texto tecleado solo vive en memoria y se borra al guardar.
    // ---
    // Typed text only lives in memory and is cleared on save.
    var typedKey by remember { mutableStateOf("") }
    val testState by viewModel.testState.collectAsState()
    val context = LocalContext.current
    var qrKey by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var testSentence by remember {
        mutableStateOf(viewModel.defaultTestSentence)
    }

    // Una pestaña por sección en vez de apilarlas (S5, H13): cada una a
    // un toque y sin desplazar la pantalla. Actualizaciones primero,
    // como pidió Miguel Ángel en S4.
    // ---
    // One tab per section instead of stacking them (S5, H13): each one
    // tap away and no screen scrolling. Updates first, as Miguel Ángel
    // asked in S4.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Los ajustes técnicos solo en la versión TOTAL (H15); las demás
    // ven Actualizar, su copia en Drive y su acceso.
    // ---
    // Technical settings only in the TOTAL version (H15); the others
    // see Update, their Drive copy and their access.
    val tabs = if (viewModel.isTotal) {
        listOf(
            Tab.UPDATE, Tab.SOUND, Tab.COURSE, Tab.DRIVE, Tab.KEY,
            Tab.TEST, Tab.LOGS, Tab.STUDENT_QR,
        )
    } else if (viewModel.isTeacher) {
        listOf(
            Tab.UPDATE, Tab.SOUND, Tab.COURSE, Tab.DRIVE, Tab.ACCESS,
            Tab.STUDENT_QR,
        )
    } else {
        listOf(Tab.UPDATE, Tab.SOUND, Tab.DRIVE, Tab.ACCESS)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GlassHeader(title = "Ajustes", onBack = onBack)
        GlassTabs(
            tabs = tabs.map { it.icon to it.label },
            selected = tab,
            onSelect = { tab = it },
        )
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (tabs.getOrElse(tab) { Tab.UPDATE }) {
                    Tab.UPDATE -> {
                        SectionTitle("Actualizaciones")
                        UpdateCheckSection()
                    }
                    Tab.SOUND -> {
                        SectionTitle("Música y sonidos")
                        val music by viewModel.music.collectAsState()
                        val effects by viewModel.effects.collectAsState()
                        SoundSwitch(
                            title = "Música",
                            detail = "Bandas sonoras del menú y de los juegos",
                            checked = music,
                            onChange = viewModel::setMusic,
                        )
                        SoundSwitch(
                            title = "Sonidos",
                            detail = "Pitidos de los juegos: cuenta atrás, " +
                                "aciertos, fallos y últimos segundos",
                            checked = effects,
                            onChange = viewModel::setEffects,
                        )
                        val reminder by viewModel.streakReminder
                            .collectAsState()
                        val askNotifications = rememberNotificationRequest()
                        SoundSwitch(
                            title = "Avisos de racha",
                            detail = "A las 20 h y a las 22:30 si aún no " +
                                "has practicado, y por la mañana si se " +
                                "gastó un comodín o se perdió la racha",
                            checked = reminder,
                            onChange = { on ->
                                viewModel.setStreakReminder(on)
                                if (on) askNotifications()
                            },
                        )
                    }
                    Tab.COURSE -> {
                        SectionTitle("Curso")
                        CourseChoiceSection()
                    }
                    Tab.DRIVE -> {
                        SectionTitle("Copia de tu progreso")
                        DriveBackupSection(backupViewModel)
                    }
                    Tab.KEY -> {
                        SectionTitle("Clave de la API de Gemini")
                        Text(
                            text = keySuffix?.let {
                                "Clave guardada (termina en …$it)."
                            } ?: "No hay ninguna clave guardada.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedTextField(
                            value = typedKey,
                            onValueChange = { typedKey = it },
                            label = {
                                Text(
                                    if (keySuffix == null) "Pega la clave"
                                    else "Sustituir la clave"
                                )
                            },
                            singleLine = true,
                            visualTransformation =
                                PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    viewModel.saveKey(typedKey)
                                    typedKey = ""
                                },
                                enabled = typedKey.isNotBlank(),
                            ) {
                                Text("Guardar")
                            }
                            if (keySuffix != null) {
                                OutlinedButton(onClick = viewModel::deleteKey) {
                                    Text("Borrar clave")
                                }
                            }
                        }
                        if (keySuffix != null) {
                            OutlinedButton(
                                onClick = { qrKey = viewModel.keyForTransfer() },
                            ) {
                                Text("Pasar la clave a otro móvil")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    scanError = null
                                    scanKeyQr(
                                        context = context,
                                        onKey = viewModel::saveKey,
                                        onError = { scanError = it },
                                    )
                                },
                            ) {
                                Text("Escanear clave desde otro móvil")
                            }
                        }
                        scanError?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Tab.TEST -> {
                        SectionTitle("Probar conexión con Gemini")
                        OutlinedTextField(
                            value = testSentence,
                            onValueChange = { testSentence = it },
                            label = {
                                Text("Frase en ${viewModel.languageName}")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { viewModel.testConnection(testSentence) },
                            enabled = keySuffix != null &&
                                testSentence.isNotBlank() &&
                                testState !is ConnectionTestState.Running,
                        ) {
                            Text("Probar conexión")
                        }
                        when (val state = testState) {
                            is ConnectionTestState.Idle -> Unit
                            is ConnectionTestState.Running ->
                                CircularProgressIndicator()
                            is ConnectionTestState.Done ->
                                when (val result = state.result) {
                                    is GeminiResult.Success ->
                                        MarkdownText(result.text)
                                    is GeminiResult.Error -> Text(
                                        result.message,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                        }
                    }
                    Tab.LOGS -> {
                        SectionTitle("Logs de diagnóstico")
                        DebugLogsSection()
                    }
                    Tab.ACCESS -> {
                        SectionTitle("Tu acceso")
                        AccessSection()
                    }
                    Tab.STUDENT_QR -> {
                        SectionTitle("QR para los alumnos")
                        if (viewModel.isTeacher) {
                            TeacherQrSection()
                        } else {
                            StudentQrSection()
                        }
                    }
                }
            }
        }
    }
    qrKey?.let { key ->
        KeyQrDialog(apiKey = key, onDismiss = { qrKey = null })
    }
}

private enum class Tab(val icon: String, val label: String) {
    UPDATE("⬆️", "Actualizar"),
    SOUND("🔊", "Sonido"),
    COURSE("📚", "Curso"),
    DRIVE("💾", "Copia"),
    KEY("🔑", "Clave"),
    TEST("🧪", "Probar"),
    LOGS("🛠️", "Logs"),
    ACCESS("🎫", "Acceso"),
    STUDENT_QR("📲", "QR"),
}

@Composable
private fun SoundSwitch(
    title: String,
    detail: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}
