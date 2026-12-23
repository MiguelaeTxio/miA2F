package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.data.ranking.RankingProfile
import com.miguelaetxio.mia2f.data.ranking.RankingReply
import com.miguelaetxio.mia2f.data.ranking.RankingRepository
import com.miguelaetxio.mia2f.data.ranking.RankingResult
import com.miguelaetxio.mia2f.ui.theme.FitText
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.GlassTabs
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * A game in the leaderboards: its record key, icon and title.
 * ---
 * Un juego en las clasificaciones: su clave de récord, icono y título.
 */
data class RankedGame(
    val key: String,
    val icon: String,
    val title: String,
) {
    companion object {
        // Entrada de la conjunta, la primera de la lista (S8).
        // ---
        // Entry of the overall board, the first of the list (S8).
        const val OVERALL = "overall"
    }
}

/**
 * State of the leaderboard being shown.
 * ---
 * Estado de la clasificación que se muestra.
 */
sealed class BoardState {
    data object Loading : BoardState()
    data class Ready(val reply: RankingReply) : BoardState()
    data class Failed(val message: String) : BoardState()
}

@HiltViewModel
class RankingViewModel @Inject constructor(
    private val repository: RankingRepository,
) : ViewModel() {

    val profile: StateFlow<RankingProfile> = repository.profile

    private val _board = MutableStateFlow<BoardState>(BoardState.Loading)
    val board: StateFlow<BoardState> = _board.asStateFlow()

    private val _signUpError = MutableStateFlow<String?>(null)
    val signUpError: StateFlow<String?> = _signUpError.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun register(alias: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            when (val result = repository.register(alias)) {
                is RankingResult.Ok -> {
                    _signUpError.value = null
                    onDone()
                }
                is RankingResult.Failed -> _signUpError.value = result.message
            }
            _busy.value = false
        }
    }

    fun load(key: String, everybody: Boolean, allKeys: List<String>) {
        viewModelScope.launch {
            _board.value = BoardState.Loading
            repository.uploadBests()
            val result = if (key == RankedGame.OVERALL) {
                repository.overall(allKeys, everybody)
            } else {
                repository.ranking(key, everybody)
            }
            _board.value = when (result) {
                is RankingResult.Ok -> BoardState.Ready(result.value)
                is RankingResult.Failed -> BoardState.Failed(result.message)
            }
        }
    }
}

/**
 * Leaderboards (S8, H16): one game at a time (◀ ▶), «Mi grupo» or
 * «General», the top 10 and the own position. Only aliases show.
 * ---
 * Clasificaciones (S8, H16): un juego cada vez (◀ ▶), «Mi grupo» o
 * «General», los 10 primeros y el puesto propio. Solo se ven alias.
 */
@Composable
fun RankingScreen(
    games: List<RankedGame>,
    onBack: () -> Unit,
    viewModel: RankingViewModel = hiltViewModel(),
) {
    val profile by viewModel.profile.collectAsState()
    var renaming by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassHeader(title = "🏆 Clasificaciones", onBack = onBack)
        if (!profile.isRegistered || renaming) {
            SignUp(
                viewModel = viewModel,
                current = profile.alias,
                onDone = { renaming = false },
            )
        } else {
            Board(
                games = games,
                profile = profile,
                viewModel = viewModel,
                onRename = { renaming = true },
            )
        }
    }
}

@Composable
private fun SignUp(
    viewModel: RankingViewModel,
    current: String?,
    onDone: () -> Unit,
) {
    val error by viewModel.signUpError.collectAsState()
    val busy by viewModel.busy.collectAsState()
    var alias by rememberSaveable { mutableStateOf(current.orEmpty()) }
    GlassPanel(modifier = Modifier.fillMaxWidth(), accent = Mia2fColors.Amber) {
        Text(
            if (current == null) "Elige tu alias" else "Cambiar el alias",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Es lo único que verán los demás: no pongas tu nombre " +
                "completo. De 3 a 20 letras o números.",
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
        )
        OutlinedTextField(
            value = alias,
            onValueChange = { alias = it.take(20) },
            singleLine = true,
            label = { Text("Alias") },
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        GlassButtonBox(
            onClick = { viewModel.register(alias, onDone) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            accent = Mia2fColors.Amber,
            enabled = !busy && alias.trim().length >= 3,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Mia2fColors.Text,
                )
            } else {
                Text(
                    if (current == null) "Entrar en las clasificaciones" else
                        "Guardar",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (current != null) {
            TextButton(onClick = onDone) { Text("Cancelar") }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Board(
    games: List<RankedGame>,
    profile: RankingProfile,
    viewModel: RankingViewModel,
    onRename: () -> Unit,
) {
    var index by rememberSaveable { mutableStateOf(0) }
    var everybody by rememberSaveable { mutableStateOf(false) }
    val entries = listOf(
        RankedGame(RankedGame.OVERALL, "👑", "Recordman de todos los juegos"),
    ) + games
    val game = entries[index.coerceIn(0, entries.size - 1)]
    val board by viewModel.board.collectAsState()
    LaunchedEffect(game.key, everybody) {
        viewModel.load(game.key, everybody, games.map { it.key })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Tu alias: ${profile.alias}",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = Mia2fColors.TextSoft,
        )
        TextButton(onClick = onRename) { Text("Cambiar") }
    }
    GlassTabs(
        tabs = listOf("👥" to "Mi grupo", "🌍" to "General"),
        selected = if (everybody) 1 else 0,
        onSelect = { everybody = it == 1 },
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArrowButton("◀") { index = (index - 1 + entries.size) % entries.size }
        GlassPanel(modifier = Modifier.weight(1f), accent = Mia2fColors.Blue) {
            FitText(
                "${game.icon} ${game.title}",
                modifier = Modifier.fillMaxWidth(),
                maxFontSize = 18.sp,
                minFontSize = 12.sp,
                maxLines = 2,
                fontWeight = FontWeight.SemiBold,
            )
        }
        ArrowButton("▶") { index = (index + 1) % entries.size }
    }
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        accent = Mia2fColors.Amber,
    ) {
        when (val state = board) {
            BoardState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Mia2fColors.Text)
            }
            is BoardState.Failed -> Text(state.message)
            is BoardState.Ready -> BoardRows(
                reply = state.reply,
                overall = game.key == RankedGame.OVERALL,
                games = games,
            )
        }
    }
}

@Composable
private fun BoardRows(
    reply: RankingReply,
    overall: Boolean,
    games: List<RankedGame>,
) {
    val top = reply.top.orEmpty()
    val text: (Int) -> String = if (overall) {
        { points -> "$points pts" }
    } else {
        ::scoreText
    }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (top.isEmpty()) {
            Text(
                "Aún no hay récords en este juego. ¡Sé el primero!",
                color = Mia2fColors.TextSoft,
            )
        }
        if (overall) {
            Text(
                "Cada juego da 10, 8, 6, 5, 4, 3, 2 o 1 puntos por puesto, " +
                    "más el nivel alcanzado.",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
        }
        top.forEach { row ->
            RowLine(row.position, row.alias.orEmpty(), text(row.score), row.me)
        }
        val me = reply.me
        if (me != null && top.none { it.me }) {
            Text("…", color = Mia2fColors.TextSoft)
            RowLine(me.position, "Tú", text(me.score), true)
        }
        // Desglose propio en la conjunta: de qué juegos salen los puntos.
        // ---
        // Own breakdown in the overall board: where the points come from.
        val mine = me?.games.orEmpty()
        if (overall && mine.isNotEmpty()) {
            Text(
                "Tus puntos",
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp),
            )
            games.filter { it.key in mine }.sortedByDescending {
                mine.getValue(it.key).let { p -> p.position + p.level }
            }.forEach { entry ->
                val p = mine.getValue(entry.key)
                Text(
                    "${entry.icon} ${entry.title}: ${p.position} por puesto" +
                        " + ${p.level} de nivel",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (me == null) {
            Text(
                "Juega una partida para aparecer aquí.",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
        }
    }
}

@Composable
private fun RowLine(position: Int, alias: String, score: String, me: Boolean) {
    val medal = when (position) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> "$position."
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            medal,
            modifier = Modifier.padding(end = 10.dp),
            fontWeight = FontWeight.Bold,
        )
        Text(
            alias,
            modifier = Modifier.weight(1f),
            fontWeight = if (me) FontWeight.Bold else FontWeight.Normal,
            color = if (me) Mia2fColors.Amber else Mia2fColors.Text,
        )
        Text(
            score,
            fontWeight = FontWeight.SemiBold,
            color = if (me) Mia2fColors.Amber else Mia2fColors.Text,
        )
    }
}

@Composable
private fun ArrowButton(text: String, onClick: () -> Unit) {
    GlassButtonBox(
        onClick = onClick,
        modifier = Modifier.size(52.dp),
        accent = Color.White,
        corner = 26.dp,
    ) {
        Text(text, fontSize = 20.sp)
    }
}

/**
 * Level and count, as in the game records; plain number for scores
 * without levels (the snake's).
 * ---
 * Nivel y número, como en los récords de los juegos; número sin más
 * para puntuaciones sin niveles (la serpiente).
 */
private fun scoreText(score: Int): String =
    if (score >= TimeBank.SCORE_PER_LEVEL) {
        "Niv. ${TimeBank.levelOf(score)} · ${TimeBank.countOf(score)}"
    } else {
        score.toString()
    }
