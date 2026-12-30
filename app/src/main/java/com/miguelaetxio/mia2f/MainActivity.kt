package com.miguelaetxio.mia2f

import android.graphics.Color as AndroidColor
import android.os.Bundle
import com.miguelaetxio.mia2f.data.streak.StreakReminder
import com.miguelaetxio.mia2f.data.ranking.DuelRepository
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.access.AccessTier
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.sound.SoundSettings
import com.miguelaetxio.mia2f.data.study.StudySession
import com.miguelaetxio.mia2f.ui.access.AccessScreen
import com.miguelaetxio.mia2f.ui.access.AccessViewModel
import com.miguelaetxio.mia2f.ui.course.CourseScreen
import com.miguelaetxio.mia2f.ui.games.AuxiliaryGameScreen
import com.miguelaetxio.mia2f.ui.games.ConcordanceGameScreen
import com.miguelaetxio.mia2f.ui.games.QuickGameScreen
import com.miguelaetxio.mia2f.ui.games.SnakeGameScreen
import com.miguelaetxio.mia2f.ui.games.GameScreen
import com.miguelaetxio.mia2f.ui.games.GamesScreen
import com.miguelaetxio.mia2f.ui.history.HistoryScreen
import com.miguelaetxio.mia2f.ui.home.HomeScreen
import com.miguelaetxio.mia2f.ui.lesson.LessonScreen
import com.miguelaetxio.mia2f.ui.listening.ListeningScreen
import com.miguelaetxio.mia2f.ui.music.AppMusic
import com.miguelaetxio.mia2f.ui.music.LocalSoundEffects
import com.miguelaetxio.mia2f.ui.duel.DuelInviteBanner
import com.miguelaetxio.mia2f.ui.duel.DuelScreen
import com.miguelaetxio.mia2f.ui.duel.DuelViewModel
import com.miguelaetxio.mia2f.ui.streak.StreakBanner
import com.miguelaetxio.mia2f.ui.update.StartupUpdatePrompt
import com.miguelaetxio.mia2f.ui.music.MusicTrack
import com.miguelaetxio.mia2f.ui.practice.PracticePickerScreen
import com.miguelaetxio.mia2f.ui.profile.ProfileSetupScreen
import com.miguelaetxio.mia2f.ui.profile.ProfileViewModel
import com.miguelaetxio.mia2f.ui.progress.ProgressScreen
import com.miguelaetxio.mia2f.ui.pronunciation.PronunciationScreen
import com.miguelaetxio.mia2f.ui.settings.SettingsScreen
import com.miguelaetxio.mia2f.ui.theme.Mia2fTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Single entry point. Shows the first-run profile screen until the
 * student has a name, then the home screen.
 * ---
 * Punto de entrada único. Muestra la pantalla de perfil de primer
 * arranque hasta que el alumno tiene nombre, y después la de inicio.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var accessRepository: AccessRepository

    @Inject
    lateinit var soundSettings: SoundSettings

    @Inject
    lateinit var duelRepository: DuelRepository

    // Tocar un aviso de duelo (local o push) abre Duelos (S8).
    // ---
    // Tapping a duel notice (local or push) opens Duels (S8).
    private fun openFromNotice(intent: Intent?) {
        val kind = intent?.getStringExtra(StreakReminder.EXTRA_KIND)
        if (kind != null && kind != "streak") duelRepository.requestOpen()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromNotice(intent)
    }

    // Al volver a la app se mira de nuevo la fecha: un acceso que
    // caduca hoy la bloquea (H15).
    // ---
    // On return the date is checked again: an access ending today
    // locks the app (H15).
    override fun onResume() {
        super.onResume()
        accessRepository.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Iconos claros en las barras del sistema sobre el fondo oscuro;
        // los márgenes los pone la raíz (S5, H13).
        // ---
        // Light icons on the system bars over the dark background; the
        // root adds the margins (S5, H13).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openFromNotice(intent)
        setContent {
            Mia2fTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .imePadding(),
                ) {
                    val music by soundSettings.music.collectAsState()
                    val effects by soundSettings.effects.collectAsState()
                    CompositionLocalProvider(LocalSoundEffects provides effects) {
                        AppRoot(musicOn = music)
                        // Racha (S8, H16): avisos sobre cualquier pantalla.
                        // ---
                        // Streak (S8, H16): banners over any screen.
                        StreakBanner()
                        // Versión nueva al arrancar (S8).
                        // ---
                        // New version on start (S8).
                        StartupUpdatePrompt()
                        // Retos de duelo (S8, H16).
                        // ---
                        // Duel challenges (S8, H16).
                        DuelInviteBanner()
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    musicOn: Boolean,
    profileViewModel: ProfileViewModel = hiltViewModel(),
    accessViewModel: AccessViewModel = hiltViewModel(),
) {
    // Sin acceso (o caducado) solo se ve la activación por QR (H15).
    // ---
    // Without access (or expired) only the QR activation shows (H15).
    val access by accessViewModel.access.collectAsState()
    if (access.tier == AccessTier.NONE) {
        AccessScreen(accessViewModel)
        return
    }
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
    var quickGameId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSnakeGame by rememberSaveable { mutableStateOf(false) }
    // Duelos (S8, H16): desde Juegos o al aceptar un reto.
    // ---
    // Duels (S8, H16): from Games or when accepting a challenge.
    var showDuel by rememberSaveable { mutableStateOf(false) }
    val duelViewModel: DuelViewModel = hiltViewModel()
    val openDuel by duelViewModel.openRequested.collectAsState()
    LaunchedEffect(openDuel) {
        if (openDuel) {
            showDuel = true
            duelViewModel.consumeOpen()
        }
    }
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
            // Redacción (H15): la pantalla de clase con una sola tarea.
            // ---
            // Writing (H15): the class screen with a single task.
            StudySession.KIND_WRITING -> {
                lessonRun += 1
                lessonKind = if (isExam) StudySession.KIND_EXAM_WRITING
                else StudySession.KIND_WRITING
                showLesson = true
            }
        }
    }
    // Banda sonora (Miguel Ángel, S6): la del menú en el inicio, el
    // historial y el progreso; la de juegos en toda la sección de
    // juegos; silencio en el temario, los ajustes y cualquier clase o
    // ejercicio, que tienen su propio audio.
    // ---
    // Soundtrack (Miguel Ángel, S6): the menu one on home, history and
    // progress; the games one in the whole games section; silence in
    // the syllabus, the settings and any lesson or exercise, which have
    // their own audio.
    val isGames = gameKind != null || showAuxiliaryGame ||
        showConcordanceGame || quickGameId != null || showSnakeGame ||
        showGames || showDuel
    val isExercise = showSettings || showCourse || showLesson ||
        showPracticePicker || showPronunciation || showListening ||
        showReading
    AppMusic(
        when {
            name == null || !musicOn -> null
            isGames && !showSettings && !showCourse && !showLesson ->
                MusicTrack.GAMES
            isExercise -> null
            else -> MusicTrack.MENU
        },
    )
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
        showDuel -> DuelScreen(onBack = { showDuel = false })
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
        quickGameId != null -> QuickGameScreen(
            gameId = quickGameId.orEmpty(),
            onBack = { quickGameId = null },
            viewModel = hiltViewModel(key = "quick-$gameRun"),
        )
        showSnakeGame -> SnakeGameScreen(
            onBack = { showSnakeGame = false },
            viewModel = hiltViewModel(key = "snake-$gameRun"),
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
            onPlayQuick = { id ->
                gameRun += 1
                quickGameId = id
            },
            onPlaySnake = {
                gameRun += 1
                showSnakeGame = true
            },
            onDuel = { showDuel = true },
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
                            StudySession.KIND_EXAM_WRITING ->
                                StudySession.KIND_WRITING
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
