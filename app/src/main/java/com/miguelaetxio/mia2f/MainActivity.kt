package com.miguelaetxio.mia2f

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.ui.profile.ProfileSetupScreen
import com.miguelaetxio.mia2f.ui.profile.ProfileViewModel
import com.miguelaetxio.mia2f.ui.course.CourseScreen
import com.miguelaetxio.mia2f.ui.course.CourseViewModel
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.ui.backup.BackupViewModel
import com.miguelaetxio.mia2f.ui.backup.PendingBackupNotice
import com.miguelaetxio.mia2f.ui.backup.RestoreOffer
import com.miguelaetxio.mia2f.ui.history.HistoryScreen
import com.miguelaetxio.mia2f.ui.home.HomeViewModel
import com.miguelaetxio.mia2f.ui.keytransfer.scanKeyQr
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.ui.games.AuxiliaryGameScreen
import com.miguelaetxio.mia2f.ui.games.ConcordanceGameScreen
import com.miguelaetxio.mia2f.ui.games.GameScreen
import com.miguelaetxio.mia2f.ui.games.GamesScreen
import com.miguelaetxio.mia2f.ui.lesson.LessonScreen
import com.miguelaetxio.mia2f.ui.practice.PracticePickerScreen
import com.miguelaetxio.mia2f.ui.listening.ListeningScreen
import com.miguelaetxio.mia2f.ui.progress.ProgressScreen
import com.miguelaetxio.mia2f.ui.pronunciation.PronunciationScreen
import com.miguelaetxio.mia2f.ui.settings.SettingsScreen
import com.miguelaetxio.mia2f.ui.settings.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single entry point. Shows the first-run profile screen until the
 * student has a name, then the home screen.
 * ---
 * Punto de entrada único. Muestra la pantalla de perfil de primer
 * arranque hasta que el alumno tiene nombre, y después la de inicio.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    profileViewModel: ProfileViewModel = hiltViewModel(),
) {
    val studentName by profileViewModel.studentName.collectAsState()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showCourse by rememberSaveable { mutableStateOf(false) }
    // Cada clase usa un ViewModel nuevo (clave distinta), porque sin
    // NavHost el ViewModel vive en la actividad.
    // ---
    // Each class gets a fresh ViewModel (new key): without NavHost the
    // ViewModel lives in the activity.
    var lessonRun by rememberSaveable { mutableStateOf(0) }
    var showLesson by rememberSaveable { mutableStateOf(false) }
    var lessonKind by rememberSaveable {
        mutableStateOf(StudySession.KIND_LESSON)
    }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showPracticePicker by rememberSaveable { mutableStateOf(false) }
    var showGames by rememberSaveable { mutableStateOf(false) }
    var gameKind by rememberSaveable { mutableStateOf<GameKind?>(null) }
    var gameRun by rememberSaveable { mutableStateOf(0) }
    var showAuxiliaryGame by rememberSaveable { mutableStateOf(false) }
    var showConcordanceGame by rememberSaveable { mutableStateOf(false) }
    var practiceIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    // Clave nueva en cada apertura para recalcular el progreso.
    // ---
    // New key on every opening so the progress is recomputed.
    var progressRun by rememberSaveable { mutableStateOf(0) }
    var pronunciationRun by rememberSaveable { mutableStateOf(0) }
    var showPronunciation by rememberSaveable { mutableStateOf(false) }
    var listeningRun by rememberSaveable { mutableStateOf(0) }
    var showListening by rememberSaveable { mutableStateOf(false) }
    var readingRun by rememberSaveable { mutableStateOf(0) }
    var isExamPart by rememberSaveable { mutableStateOf(false) }
    var showReading by rememberSaveable { mutableStateOf(false) }
    var showProgress by rememberSaveable { mutableStateOf(false) }
    val name = studentName
    // Bloque de destreza de la clase (S4): escucha, lectura o
    // pronunciación.
    // ---
    // Skill block of the class (S4): listening, reading or speaking.
    fun startSkill(kind: String, isExam: Boolean = false) {
        isExamPart = isExam
        when (kind) {
            StudySession.KIND_LISTENING -> {
                listeningRun += 1
                showListening = true
            }
            StudySession.KIND_READING -> {
                readingRun += 1
                showReading = true
            }
            StudySession.KIND_PRONUNCIATION -> {
                pronunciationRun += 1
                showPronunciation = true
            }
        }
    }
    when {
        name == null ->
            ProfileSetupScreen(onSave = profileViewModel::saveStudentName)
        showSettings -> SettingsScreen(onBack = { showSettings = false })
        showCourse -> CourseScreen(onBack = { showCourse = false })
        showLesson -> LessonScreen(
            onBack = { showLesson = false },
            kind = lessonKind,
            practiceConceptIds = practiceIds,
            onStartSkill = { kind ->
                showLesson = false
                startSkill(kind)
            },
            viewModel = hiltViewModel(key = "lesson-$lessonRun"),
        )
        gameKind != null -> GameScreen(
            kind = gameKind ?: GameKind.BILINGUAL,
            onBack = { gameKind = null },
            viewModel = hiltViewModel(key = "game-$gameRun"),
        )
        showAuxiliaryGame -> AuxiliaryGameScreen(
            onBack = { showAuxiliaryGame = false },
            viewModel = hiltViewModel(key = "auxiliary-$gameRun"),
        )
        showConcordanceGame -> ConcordanceGameScreen(
            onBack = { showConcordanceGame = false },
            viewModel = hiltViewModel(key = "concordance-$gameRun"),
        )
        showGames -> GamesScreen(
            onBack = { showGames = false },
            onPlay = { kind ->
                gameRun += 1
                gameKind = kind
            },
            onPlayAuxiliary = {
                gameRun += 1
                showAuxiliaryGame = true
            },
            onPlayConcordance = {
                gameRun += 1
                showConcordanceGame = true
            },
        )
        showPracticePicker -> PracticePickerScreen(
            onBack = { showPracticePicker = false },
            onStart = { ids ->
                practiceIds = ids
                lessonRun += 1
                lessonKind = StudySession.KIND_PRACTICE
                showPracticePicker = false
                showLesson = true
            },
        )
        showHistory -> HistoryScreen(onBack = { showHistory = false })
        showPronunciation -> PronunciationScreen(
            onBack = { showPronunciation = false },
            isExam = isExamPart,
            viewModel = hiltViewModel(key = "pronunciation-$pronunciationRun"),
        )
        showListening -> ListeningScreen(
            onBack = { showListening = false },
            isExam = isExamPart,
            viewModel = hiltViewModel(key = "listening-$listeningRun"),
        )
        showReading -> ListeningScreen(
            onBack = { showReading = false },
            isReading = true,
            isExam = isExamPart,
            viewModel = hiltViewModel(key = "reading-$readingRun"),
        )
        showProgress -> ProgressScreen(
            onBack = { showProgress = false },
            viewModel = hiltViewModel(key = "progress-$progressRun"),
        )
        else -> HomeScreen(
            studentName = name,
            onOpenSettings = { showSettings = true },
            onOpenCourse = { showCourse = true },
            onOpenHistory = { showHistory = true },
            onStartPronunciation = {
                pronunciationRun += 1
                showPronunciation = true
            },
            onStartListening = {
                listeningRun += 1
                showListening = true
            },
            onStartReading = {
                readingRun += 1
                showReading = true
            },
            onOpenProgress = {
                progressRun += 1
                showProgress = true
            },
            onStartLesson = {
                lessonRun += 1
                lessonKind = StudySession.KIND_LESSON
                showLesson = true
            },
            onStartSkill = { startSkill(it) },
            onStartExamPart = { kind ->
                if (kind == StudySession.KIND_TEST) {
                    lessonRun += 1
                    lessonKind = StudySession.KIND_TEST
                    showLesson = true
                } else {
                    isExamPart = true
                    startSkill(
                        when (kind) {
                            StudySession.KIND_EXAM_READING ->
                                StudySession.KIND_READING
                            StudySession.KIND_EXAM_LISTENING ->
                                StudySession.KIND_LISTENING
                            else -> StudySession.KIND_PRONUNCIATION
                        },
                        isExam = true,
                    )
                }
            },
            onStartReview = {
                lessonRun += 1
                lessonKind = StudySession.KIND_REVIEW
                showLesson = true
            },
            onStartPractice = { showPracticePicker = true },
            onOpenGames = { showGames = true },
        )
    }
}

@Composable
private fun HomeScreen(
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
    Column(
        modifier = Modifier
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Ajustes arriba a la derecha, siempre a mano (Miguel Ángel, S4).
        // ---
        // Settings at the top right, always at hand (Miguel Ángel, S4).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "miA2F",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSettings) {
                Text(
                    "⚙",
                    fontSize = 28.sp,
                    modifier = Modifier.semantics {
                        contentDescription = "Ajustes"
                    },
                )
            }
        }
        Text(
            text = "Bonjour, $studentName !",
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = course?.let {
                "${it.title} — versión ${it.version} del temario, " +
                    "${it.units.size} unidades."
            } ?: "Descargando el temario…",
            style = MaterialTheme.typography.bodyMedium,
        )
        courseNotice?.let {
            if (it.isError) {
                Text(it.message, color = MaterialTheme.colorScheme.error)
            } else {
                Text(
                    it.message,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (keySuffix == null) {
            // Primer arranque en el segundo móvil: la clave llega por QR
            // desde el móvil que ya la tiene, sin entrar en AI Studio.
            // ---
            // First run on the second phone: the key arrives by QR from
            // the phone that already has it, with no AI Studio needed.
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Falta un último paso: en el otro móvil, abre " +
                            "miA2F → Ajustes → «Pasar la clave a otro " +
                            "móvil», y aquí pulsa este botón y apunta la " +
                            "cámara al código que aparece.",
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
                        Text("Escanear clave desde otro móvil")
                    }
                    scanError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        RestoreOffer(backupViewModel)
        PendingBackupNotice(backupViewModel)
        if (isReviewDue && course != null) {
            // Destacado, pero sin bloquear «Continuar progreso».
            // ---
            // Highlighted, without blocking "Continue progress".
            Card(
                colors = CardDefaults.cardColors(
                    containerColor =
                        MaterialTheme.colorScheme.tertiaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Llevas 3 clases desde el último repaso. Toca " +
                            "comprobar lo que ya has trabajado.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = onStartReview,
                        colors = ButtonDefaults.buttonColors(
                            containerColor =
                                MaterialTheme.colorScheme.tertiary,
                        ),
                    ) {
                        Text("Hacer prueba de repaso")
                    }
                }
            }
        }
        // «Continuar progreso» (Miguel Ángel, S4): lleva siempre a lo
        // que toca. Bloque de destreza pendiente, luego examen, luego
        // clase (nueva o retomada). Para el bloque y el examen avisa
        // antes de qué toca y por qué.
        // ---
        // "Continue progress" (Miguel Ángel, S4): always leads to
        // what comes next. Pending skill block, then exam, then class
        // (new or resumed). For the block and the exam it first says
        // what comes and why.
        val nextExamPart = examStatus?.let { exam ->
            StudySession.EXAM_PARTS.firstOrNull { (kind, _) ->
                kind !in exam.passedKinds
            }
        }
        Button(
            onClick = {
                if (pendingSkill != null || nextExamPart != null) {
                    showNextStep = true
                } else {
                    onStartLesson()
                }
            },
            enabled = canStart,
        ) {
            Text("Continuar progreso")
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
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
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
                                    "el examen. Cuatro partes, un 80 % en " +
                                    "cada una; si suspendes una, repites " +
                                    "solo esa."
                            )
                            StudySession.EXAM_PARTS.forEach { (kind, label) ->
                                Text(
                                    (if (kind in exam.passedKinds) {
                                        "✓ $label (hecha)"
                                    } else {
                                        "○ $label"
                                    }),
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
        Button(onClick = onStartPractice, enabled = canStart) {
            Text("Práctica libre por tema")
        }
        Button(onClick = onOpenGames, enabled = canStart) {
            Text("Juegos")
        }
        Button(onClick = onStartPronunciation, enabled = canStart) {
            Text("Practicar pronunciación")
        }
        Button(onClick = onStartListening, enabled = canStart) {
            Text("Escuchar un diálogo")
        }
        Button(onClick = onStartReading, enabled = canStart) {
            Text("Leer un texto")
        }
        Button(onClick = onOpenProgress, enabled = course != null) {
            Text("Mi progreso")
        }
        Button(onClick = onOpenHistory) {
            Text("Historial de clases")
        }
        Button(onClick = onOpenCourse, enabled = course != null) {
            Text("Temario")
        }
    }
}
