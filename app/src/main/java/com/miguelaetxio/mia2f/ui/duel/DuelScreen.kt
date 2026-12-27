package com.miguelaetxio.mia2f.ui.duel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.QuickGame
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.ui.streak.rememberNotificationRequest
import com.miguelaetxio.mia2f.data.ranking.DuelRankingReply
import com.miguelaetxio.mia2f.data.ranking.DuelRepository
import com.miguelaetxio.mia2f.data.ranking.DuelView
import com.miguelaetxio.mia2f.data.ranking.RankingResult
import com.miguelaetxio.mia2f.data.streak.StreakReminder
import com.miguelaetxio.mia2f.ui.games.DuelRoundSpec
import com.miguelaetxio.mia2f.ui.games.QuickGameScreen
import com.miguelaetxio.mia2f.ui.theme.FitText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DuelViewModel @Inject constructor(
    private val repository: DuelRepository,
    private val courseRepository: CourseRepository,
) : ViewModel() {

    val duel: StateFlow<DuelView?> = repository.active

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _table = MutableStateFlow<DuelRankingReply?>(null)
    val table: StateFlow<DuelRankingReply?> = _table.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val isRegistered: Boolean get() = repository.isRegistered

    // Aviso de reto: aceptar, rechazar y abrir la pantalla de duelos.
    // ---
    // Challenge banner: accept, decline and open the duels screen.
    val incoming = repository.incoming
    val openRequested: StateFlow<Boolean> = repository.openRequested

    suspend fun checkIncoming() = repository.checkIncoming()

    fun accept(duelId: String) {
        viewModelScope.launch {
            when (val result = repository.accept(duelId)) {
                is RankingResult.Ok -> repository.requestOpen()
                is RankingResult.Failed -> _message.value = result.message
            }
        }
    }

    fun decline() = repository.decline()

    fun consumeOpen() = repository.consumeOpen()

    fun gameTitle(gameId: String?): String {
        if (gameId == QuickGame.BANK_ID) return "⏱️ ${QuickGame.BANK.title}"
        val game = courseRepository.course.value?.games.orEmpty()
            .firstOrNull { it.id == gameId }
        return game?.let { "${it.icon} ${it.title}" } ?: "Juego"
    }

    fun loadTable() {
        viewModelScope.launch {
            val reply = repository.table()
            if (reply is RankingResult.Ok) _table.value = reply.value
        }
    }

    fun search() = act { repository.search() }

    fun challenge(alias: String) = act { repository.challenge(alias) }

    private fun act(block: suspend () -> RankingResult<DuelView>) {
        viewModelScope.launch {
            _busy.value = true
            _message.value = null
            val result = block()
            if (result is RankingResult.Failed) _message.value = result.message
            _busy.value = false
        }
    }

    suspend fun refresh() {
        repository.refresh()
    }

    fun sendRound(round: Int, score: Int) {
        viewModelScope.launch { repository.sendRound(round, score) }
    }

    fun cancel() {
        viewModelScope.launch { repository.cancel() }
    }

    /**
     * Leaves the screen: an expired, cancelled or finished duel is
     * forgotten; the table is reloaded.
     * ---
     * Sale de la pantalla: se olvida un duelo caducado, cancelado o
     * terminado; se recarga la tabla.
     */
    fun dismiss() {
        val status = repository.active.value?.status
        if (status != STATUS_PLAYING && status != STATUS_SEARCHING &&
            status != STATUS_CHALLENGED
        ) {
            repository.close()
            loadTable()
        }
    }

    fun expiredMessage(view: DuelView): String =
        if (view.rival != null) {
            "${view.rival} no ha aceptado el reto."
        } else {
            "No hay nadie de tu grupo buscando duelo ahora."
        }

    companion object {
        const val STATUS_SEARCHING = "searching"
        const val STATUS_CHALLENGED = "challenged"
        const val STATUS_PLAYING = "playing"
        const val STATUS_FINISHED = "finished"
        const val STATUS_EXPIRED = "expired"
        const val STATUS_CANCELLED = "cancelled"
    }
}

/**
 * Duels (S8, H16): lobby (search, challenge an alias, table), waiting,
 * the 3 rounds and the result. The state is polled every 2 s; that
 * also tells the server the player is still here.
 * ---
 * Duelos (S8, H16): sala (buscar, retar a un alias, tabla), espera, las
 * 3 rondas y el resultado. El estado se consulta cada 2 s; eso también
 * le dice al servidor que el jugador sigue ahí.
 */
@Composable
fun DuelScreen(
    onBack: () -> Unit,
    viewModel: DuelViewModel = hiltViewModel(),
) {
    val duel by viewModel.duel.collectAsState()
    var playingRound by remember { mutableStateOf<Int?>(null) }
    var sentRounds by remember { mutableStateOf(setOf<Int>()) }
    // Sin permiso de notificaciones no llega ningún aviso de duelo.
    // ---
    // Without the notification permission no duel notice arrives.
    val askNotifications = rememberNotificationRequest()
    LaunchedEffect(Unit) {
        viewModel.loadTable()
        askNotifications()
    }
    // Avisos con la app en segundo plano (S8): rival encontrado, tu
    // turno y resultado.
    // ---
    // Notifications with the app in the background (S8): rival found,
    // your turn and result.
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var previous by remember { mutableStateOf<DuelView?>(null) }
    LaunchedEffect(duel) {
        val now = duel
        val before = previous
        previous = now
        if (now == null || before == null ||
            before.duel_id != now.duel_id ||
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            return@LaunchedEffect
        }
        duelEvent(before, now, sentRounds)?.let { (title, text) ->
            StreakReminder.post(
                context, StreakReminder.CHANNEL_DUELS, DUEL_NOTIFICATION,
                title, text,
            )
        }
    }
    LaunchedEffect(duel?.duel_id) {
        while (duel != null) {
            viewModel.refresh()
            delay(POLL_MILLIS)
        }
    }
    val current = duel
    val round = playingRound
    if (current != null && round != null &&
        current.status == DuelViewModel.STATUS_PLAYING
    ) {
        // Ronda en juego: salir a medias la da por perdida (0 puntos).
        // ---
        // Round in play: leaving half way loses it (0 points).
        val leave = {
            if (round !in sentRounds) {
                sentRounds = sentRounds + round
                viewModel.sendRound(round, 0)
            }
            playingRound = null
        }
        BackHandler { leave() }
        QuickGameScreen(
            gameId = current.game.orEmpty(),
            onBack = leave,
            viewModel = hiltViewModel(key = "duel-${current.duel_id}-$round"),
            duel = DuelRoundSpec(current.unit, current.seed, round),
            onDuelRoundOver = { score ->
                if (round !in sentRounds) {
                    sentRounds = sentRounds + round
                    viewModel.sendRound(round, score)
                }
            },
        )
        return
    }
    val close = {
        viewModel.dismiss()
        onBack()
    }
    BackHandler { close() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassHeader(title = "⚔️ Duelos", onBack = close)
        when (current?.status) {
            null -> Lobby(viewModel)
            DuelViewModel.STATUS_SEARCHING,
            DuelViewModel.STATUS_CHALLENGED -> Waiting(current, viewModel)
            DuelViewModel.STATUS_PLAYING -> Rounds(
                duel = current,
                viewModel = viewModel,
                sentRounds = sentRounds,
                onPlay = { playingRound = it },
            )
            DuelViewModel.STATUS_FINISHED -> Finished(current, viewModel) {
                viewModel.dismiss()
                sentRounds = emptySet()
            }
            else -> Ended(
                text = if (current.status == DuelViewModel.STATUS_EXPIRED) {
                    viewModel.expiredMessage(current)
                } else {
                    "Duelo cancelado."
                },
                onOk = { viewModel.dismiss() },
            )
        }
    }
}

@Composable
private fun Lobby(viewModel: DuelViewModel) {
    val table by viewModel.table.collectAsState()
    val message by viewModel.message.collectAsState()
    val busy by viewModel.busy.collectAsState()
    if (!viewModel.isRegistered) {
        Note("Para jugar duelos, entra antes en 🏆 Clasificaciones con tu " +
            "alias.")
        return
    }
    BigButton(
        text = "🔍 Buscar rival",
        detail = "Alguien de tu grupo que busque a la vez (60 s)",
        enabled = !busy,
        onClick = viewModel::search,
    )
    message?.let { Note(it) }
    val players = table?.players.orEmpty()
    GlassPanel(modifier = Modifier.fillMaxWidth(), accent = Mia2fColors.Blue) {
        Text("Retar a alguien", fontWeight = FontWeight.SemiBold)
        if (players.isEmpty()) {
            Text(
                "Aún no hay nadie más de tu grupo en las clasificaciones.",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
        }
        players.forEach { alias ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(alias, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { viewModel.challenge(alias) },
                    enabled = !busy,
                ) { Text("⚔️ Retar") }
            }
        }
    }
    GlassPanel(modifier = Modifier.fillMaxWidth(), accent = Mia2fColors.Amber) {
        Text("Clasificación de duelos", fontWeight = FontWeight.SemiBold)
        val rows = table?.table.orEmpty()
        if (rows.isEmpty()) {
            Text(
                "Todavía no hay duelos terminados en tu grupo.",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
        }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            rows.forEach { row ->
                Row {
                    Text(
                        "${row.position}. ${row.alias}",
                        modifier = Modifier.weight(1f),
                        fontWeight = if (row.me) FontWeight.Bold else
                            FontWeight.Normal,
                        color = if (row.me) Mia2fColors.Amber else
                            Mia2fColors.Text,
                    )
                    Text("✅ ${row.won}  ➖ ${row.drawn}  ❌ ${row.lost}")
                }
            }
        }
    }
}

@Composable
private fun Waiting(duel: DuelView, viewModel: DuelViewModel) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), accent = Mia2fColors.Amber) {
        Text(
            if (duel.status == DuelViewModel.STATUS_CHALLENGED) {
                "Esperando a que ${duel.rival} acepte…"
            } else {
                "Buscando rival en tu grupo…"
            },
            style = MaterialTheme.typography.titleMedium,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = Mia2fColors.Text)
            Text(
                "  ${duel.seconds_left} s",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    BigButton(text = "Cancelar", onClick = viewModel::cancel)
}

@Composable
private fun Rounds(
    duel: DuelView,
    viewModel: DuelViewModel,
    sentRounds: Set<Int>,
    onPlay: (Int) -> Unit,
) {
    val rounds = duel.rounds.orEmpty()
    val myNext = rounds.indexOfFirst { it.you == null }.let {
        if (it < 0) null else it + 1
    }
    val canPlay = myNext != null && myNext !in sentRounds &&
        (myNext == 1 || rounds[myNext - 2].rival != null)
    Scoreboard(duel, viewModel)
    when {
        canPlay && myNext != null -> BigButton(
            text = "▶️ Jugar ronda $myNext de ${rounds.size}",
            detail = "Las mismas preguntas que ${duel.rival}",
            onClick = { onPlay(myNext) },
        )
        else -> Note("Esperando a ${duel.rival}…")
    }
    TextButton(onClick = viewModel::cancel) {
        Text("Abandonar el duelo (lo pierdes)")
    }
}

@Composable
private fun Scoreboard(duel: DuelView, viewModel: DuelViewModel) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), accent = Mia2fColors.Blue) {
        FitText(
            "Tú ${duel.wins?.you ?: 0} – ${duel.wins?.rival ?: 0} " +
                duel.rival.orEmpty(),
            modifier = Modifier.fillMaxWidth(),
            maxFontSize = 26.sp,
            minFontSize = 16.sp,
            maxLines = 1,
            fontWeight = FontWeight.Bold,
        )
        Text(
            viewModel.gameTitle(duel.game),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            color = Mia2fColors.TextSoft,
        )
        duel.rounds.orEmpty().forEachIndexed { index, round ->
            Row {
                Text("Ronda ${index + 1}", modifier = Modifier.weight(1f))
                Text(
                    "${points(round.you)}   ·   ${points(round.rival)}",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun Finished(
    duel: DuelView,
    viewModel: DuelViewModel,
    onOk: () -> Unit,
) {
    Scoreboard(duel, viewModel)
    val text = when (duel.result) {
        "win" -> if (duel.abandon == true) {
            "🏆 ¡Ganas! ${duel.rival} abandonó."
        } else {
            "🏆 ¡Ganas a ${duel.rival}!"
        }
        "lose" -> if (duel.abandon == true) {
            "Has abandonado: gana ${duel.rival}."
        } else {
            "Gana ${duel.rival}. ¡La próxima!"
        }
        else -> "🤝 Empate con ${duel.rival}."
    }
    GlassPanel(modifier = Modifier.fillMaxWidth(), accent = Mia2fColors.Amber) {
        FitText(
            text,
            modifier = Modifier.fillMaxWidth(),
            maxFontSize = 24.sp,
            minFontSize = 14.sp,
            maxLines = 2,
            fontWeight = FontWeight.Bold,
        )
    }
    BigButton(text = "Volver a la sala", onClick = onOk)
}

@Composable
private fun Ended(text: String, onOk: () -> Unit) {
    Note(text)
    BigButton(text = "Volver a la sala", onClick = onOk)
}

@Composable
private fun Note(text: String) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BigButton(
    text: String,
    onClick: () -> Unit,
    detail: String? = null,
    enabled: Boolean = true,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (detail != null) 76.dp else 60.dp),
        accent = Mia2fColors.Amber,
        enabled = enabled,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
                detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = Mia2fColors.TextSoft,
                    )
                }
            }
        }
    }
}

/**
 * What changed in a duel that deserves a notification, if anything.
 * ---
 * Qué cambió en un duelo que merezca un aviso, si algo.
 */
private fun duelEvent(
    before: DuelView,
    now: DuelView,
    sentRounds: Set<Int>,
): Pair<String, String>? {
    val rival = now.rival ?: "Tu rival"
    val waiting = setOf(
        DuelViewModel.STATUS_SEARCHING, DuelViewModel.STATUS_CHALLENGED,
    )
    return when {
        before.status in waiting &&
            now.status == DuelViewModel.STATUS_PLAYING ->
            "⚔️ ¡Duelo contra $rival!" to "Empieza la ronda 1. Entra a jugar."
        before.status in waiting &&
            now.status == DuelViewModel.STATUS_EXPIRED ->
            "⚔️ Duelo sin rival" to if (before.status ==
                DuelViewModel.STATUS_CHALLENGED
            ) {
                "$rival no ha aceptado el reto."
            } else {
                "No había nadie de tu grupo buscando duelo."
            }
        before.status != DuelViewModel.STATUS_FINISHED &&
            now.status == DuelViewModel.STATUS_FINISHED -> {
            val score = "${now.wins?.you ?: 0}-${now.wins?.rival ?: 0}"
            when (now.result) {
                "win" -> "🏆 ¡Has ganado el duelo!" to
                    "Ganas $score a $rival."
                "lose" -> "⚔️ Duelo perdido" to "Gana $rival, $score."
                else -> "🤝 Empate" to "Empatas $score con $rival."
            }
        }
        now.status == DuelViewModel.STATUS_PLAYING -> {
            val next = myTurn(now, sentRounds)
            if (next != null && next != myTurn(before, sentRounds)) {
                "⚔️ Te toca la ronda $next" to
                    "$rival ya ha terminado. Entra a jugar."
            } else {
                null
            }
        }
        else -> null
    }
}

/**
 * The round this player can play now, or null.
 * ---
 * La ronda que este jugador puede jugar ahora, o null.
 */
private fun myTurn(duel: DuelView, sentRounds: Set<Int>): Int? {
    val rounds = duel.rounds.orEmpty()
    val index = rounds.indexOfFirst { it.you == null }
    if (index < 0 || index + 1 in sentRounds) return null
    val rivalDone = index == 0 || rounds[index - 1].rival != null
    return if (rivalDone) index + 1 else null
}

private fun points(score: Int?): String = when {
    score == null -> "—"
    score >= TimeBank.SCORE_PER_LEVEL ->
        "Niv. ${TimeBank.levelOf(score)} · ${TimeBank.countOf(score)}"
    else -> score.toString()
}

private const val POLL_MILLIS = 2_000L
private const val DUEL_NOTIFICATION = 2010
