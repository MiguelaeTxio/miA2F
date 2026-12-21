package com.miguelaetxio.mia2f.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.ui.backup.BackupViewModel
import com.miguelaetxio.mia2f.ui.backup.PendingBackupNotice
import com.miguelaetxio.mia2f.ui.backup.RestoreOffer
import com.miguelaetxio.mia2f.ui.course.CourseViewModel
import com.miguelaetxio.mia2f.ui.keytransfer.scanKeyQr
import com.miguelaetxio.mia2f.ui.settings.SettingsViewModel
import com.miguelaetxio.mia2f.ui.streak.StreakChip
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.GlassTile
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors

/**
 * Home (S5, H13): fits in one screen, no scrolling. "Continue
 * progress" as the main plaque saying what comes next, the rest of the
 * sections in a grid that shares out the height left, everything one
 * tap away.
 * ---
 * Inicio (S5, H13): cabe en una pantalla, sin desplazar. «Continuar
 * progreso» como placa principal que dice qué toca, el resto de
 * secciones en una rejilla que reparte el alto que queda, todo a un
 * toque.
 */
@Composable
fun HomeScreen(
    studentName: String,
    onOpenSettings: () -> Unit,
    onOpenCourse: () -> Unit,
    onStartLesson: () -> Unit,
    onStartSkill: (String) -> Unit,
    onStartExamPart: (String) -> Unit,
    onStartReview: () -> Unit,
    onStartPractice: () -> Unit,
    onOpenGames: () -> Unit,
    onStartPronunciation: () -> Unit,
    onStartListening: () -> Unit,
    onStartReading: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProgress: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    courseViewModel: CourseViewModel = hiltViewModel(),
    homeViewModel: HomeViewModel = hiltViewModel(),
    backupViewModel: BackupViewModel = hiltViewModel(),
) {
    val isReviewDue by homeViewModel.isReviewDue.collectAsState()
    val examStatus by homeViewModel.examStatus.collectAsState()
    val pendingSkill by homeViewModel.pendingSkill.collectAsState()
    val keySuffix by settingsViewModel.keySuffix.collectAsState()
    val course by courseViewModel.course.collectAsState()
    // Mientras sincroniza no se empieza nada: los id se renumeran.
    // ---
    // Nothing starts while syncing: ids are renumbered.
    val isSyncing by backupViewModel.isBusy.collectAsState()
    val canStart = course != null && !isSyncing
    val courseNotice by courseViewModel.refreshNotice.collectAsState()
    val context = LocalContext.current
    var scanError by rememberSaveable { mutableStateOf<String?>(null) }
    var showNextStep by rememberSaveable { mutableStateOf(false) }
    val nextExamPart = examStatus?.let { exam ->
        homeViewModel.examParts.firstOrNull { (kind, _) ->
            kind !in exam.passedKinds
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Ajustes arriba a la derecha, siempre a mano (Miguel Ángel, S4).
        // ---
        // Settings at the top right, always at hand (Miguel Ángel, S4).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "miA2F",
                    fontSize = 34.sp,
                    lineHeight = 39.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Bonjour, $studentName !",
                    style = MaterialTheme.typography.titleMedium,
                    color = Mia2fColors.TextSoft,
                )
            }
            // Racha (S8, H16): toca para ver el calendario en «Mi
            // progreso».
            // ---
            // Streak (S8, H16): tap to see the calendar in "Mi progreso".
            StreakChip(onClick = { if (course != null) onOpenProgress() })
            Spacer(modifier = Modifier.width(10.dp))
            GlassButtonBox(
                onClick = onOpenSettings,
                modifier = Modifier.size(52.dp),
                accent = Color.White,
                corner = 26.dp,
            ) {
                Text(
                    "⚙️",
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    modifier = Modifier.semantics {
                        contentDescription = "Ajustes"
                    },
                )
            }
        }
        courseNotice?.let {
            Text(
                it.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (it.isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    Mia2fColors.TextSoft
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Solo en la versión TOTAL, que usa su propia clave: la BÁSICA
        // no usa IA y la MEDIA trae la de la Escuela en el QR (S6).
        // ---
        // Only in the TOTAL version, which uses its own key: BASIC has
        // no AI and MEDIA brings the school's key in the QR (S6).
        if (keySuffix == null && settingsViewModel.isTotal) {
            // Primer arranque en el segundo móvil: la clave llega por QR
            // desde el móvil que ya la tiene, sin entrar en AI Studio.
            // ---
            // First run on the second phone: the key arrives by QR from
            // the phone that already has it, with no AI Studio needed.
            GlassPanel(accent = Mia2fColors.Amber) {
                Text(
                    "Falta un paso: en el otro móvil abre Ajustes → " +
                        "«Pasar la clave a otro móvil» y escanea aquí " +
                        "el código.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = {
                        scanError = null
                        scanKeyQr(
                            context = context,
                            onKey = settingsViewModel::saveKey,
                            onError = { scanError = it },
                        )
                    },
                ) {
                    Text("Escanear clave")
                }
                scanError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        RestoreOffer(backupViewModel)
        PendingBackupNotice(backupViewModel)
        // «Continuar progreso» (Miguel Ángel, S4): lleva siempre a lo
        // que toca. Bloque de destreza pendiente, luego examen, luego
        // clase (nueva o retomada). La placa ya dice qué toca.
        // ---
        // "Continue progress" (Miguel Ángel, S4): always leads to
        // what comes next. Pending skill block, then exam, then class
        // (new or resumed). The plaque already says what comes.
        GlassButtonBox(
            onClick = {
                if (pendingSkill != null || nextExamPart != null) {
                    showNextStep = true
                } else {
                    onStartLesson()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
            accent = Mia2fColors.Blue,
            enabled = canStart,
            corner = 28.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Continuar progreso",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            course == null -> "Descargando el temario…"
                            isSyncing -> "Sincronizando…"
                            pendingSkill != null -> "Sigue tu clase: " +
                                pendingSkill?.label?.lowercase()
                            nextExamPart != null -> "Examen de la " +
                                "Unidad ${examStatus?.unit?.number}: " +
                                nextExamPart.second.lowercase()
                            else -> "Tu siguiente clase"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Mia2fColors.TextSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("▶", fontSize = 30.sp)
                }
            }
        }
        if (isReviewDue && course != null) {
            // Destacado, pero sin bloquear «Continuar progreso».
            // ---
            // Highlighted, without blocking "Continue progress".
            GlassButtonBox(
                onClick = onStartReview,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                accent = Mia2fColors.Amber,
                enabled = canStart,
            ) {
                Text(
                    "📝  Toca repaso: 3 clases desde el último",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TileRow {
                Tile("🎯", "Práctica libre", "Por tema", Mia2fColors.Mint,
                    canStart, onStartPractice)
                Tile("🎮", "Juegos", "Contra el reloj", Mia2fColors.Rose,
                    canStart, onOpenGames)
            }
            TileRow {
                Tile("🎙️", "Pronunciación", "Repite y te corrige",
                    Mia2fColors.Violet, canStart, onStartPronunciation)
                Tile("🎧", "Escuchar", "Un diálogo", Mia2fColors.Cyan,
                    canStart, onStartListening)
            }
            TileRow {
                Tile("📖", "Leer", "Un texto", Mia2fColors.Amber,
                    canStart, onStartReading)
                Tile("📈", "Mi progreso", "Cómo vas", Mia2fColors.Blue,
                    course != null, onOpenProgress)
            }
            TileRow {
                Tile("🗂️", "Historial", "Clases hechas", Mia2fColors.Violet,
                    true, onOpenHistory)
                Tile("🗺️", "Temario", "Las unidades", Mia2fColors.Mint,
                    course != null, onOpenCourse)
            }
        }
    }
    if (showNextStep) {
        val skill = pendingSkill
        val exam = examStatus
        AlertDialog(
            onDismissRequest = { showNextStep = false },
            title = {
                Text(if (skill != null) "Tu clase sigue" else
                    "Te toca el examen")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (skill != null) {
                        Text(
                            "Ya hiciste la parte escrita de tu última " +
                                "clase. Ahora te toca el bloque de " +
                                "${skill.label.lowercase()}."
                        )
                    } else if (exam != null && nextExamPart != null) {
                        Text(
                            "Ya has hecho todas las clases de la " +
                                "Unidad ${exam.unit.number}: te toca " +
                                "el examen. ${homeViewModel.examParts.size} " +
                                "partes, un 80 % en " +
                                "cada una; si suspendes una, repites " +
                                "solo esa."
                        )
                        homeViewModel.examParts.forEach { (kind, label) ->
                            Text(
                                if (kind in exam.passedKinds) {
                                    "✓ $label (hecha)"
                                } else {
                                    "○ $label"
                                },
                            )
                        }
                        Text(
                            "Ahora te toca: " +
                                nextExamPart.second.lowercase() + ".",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNextStep = false
                        when {
                            skill != null -> onStartSkill(skill.kind)
                            nextExamPart != null ->
                                onStartExamPart(nextExamPart.first)
                        }
                    },
                ) { Text("Empezar") }
            },
            dismissButton = {
                TextButton(onClick = { showNextStep = false }) {
                    Text("Ahora no")
                }
            },
        )
    }
}

@Composable
private fun ColumnScope.TileRow(
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun RowScope.Tile(
    icon: String,
    title: String,
    subtitle: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    GlassTile(
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        accent = accent,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
    )
}
