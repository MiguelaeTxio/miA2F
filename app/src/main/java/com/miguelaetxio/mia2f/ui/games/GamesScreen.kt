package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.miguelaetxio.mia2f.data.course.CourseGameGroup
import com.miguelaetxio.mia2f.data.course.CourseLanguage
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.games.QuickGame
import com.miguelaetxio.mia2f.data.games.QuickGameInfo
import com.miguelaetxio.mia2f.data.games.SnakeGame
import com.miguelaetxio.mia2f.data.games.TimeBank
import com.miguelaetxio.mia2f.data.ranking.RankingRepository
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassHeader
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * Gives the Games section access to the records.
 * ---
 * Da a la sección Juegos acceso a los récords.
 */
@HiltViewModel
class GamesViewModel @Inject constructor(
    val recordStore: GameRecordStore,
    courseRepository: CourseRepository,
    // Inyectado aquí para que suba los récords tras cada partida desde
    // la primera visita a Juegos (S8, H16).
    // ---
    // Injected here so it uploads the records after every game from
    // the first visit to Games (S8, H16).
    @Suppress("unused") private val rankingRepository: RankingRepository,
) : ViewModel() {

    /**
     * «Être o avoir» and «Concordancias» use French data of their own:
     * only for French courses (S6, H14).
     * ---
     * «Être o avoir» y «Concordancias» usan datos propios del francés:
     * solo con cursos de francés (S6, H14).
     */
    val hasFrenchGames: Boolean =
        CourseLanguage.of(courseRepository.course.value).code == FRENCH

    /**
     * "Elige rápido" games (S7): "Contrarreloj" and those of the course.
     * ---
     * Juegos «Elige rápido» (S7): «Contrarreloj» y los del curso.
     */
    val quickGames: List<QuickGameInfo> = listOf(QuickGame.BANK) +
        courseRepository.course.value?.games.orEmpty().map(QuickGame::info)

    /**
     * Folders of games of the course (S8): only those with games.
     * ---
     * Carpetas de juegos del curso (S8): solo las que tienen juegos.
     */
    val gameGroups: List<CourseGameGroup> =
        courseRepository.course.value?.gameGroups.orEmpty().filter { group ->
            quickGames.any { it.group == group.id }
        }

    private companion object {
        const val FRENCH = "fr"
    }
}

/**
 * One tile of the Games screen.
 * ---
 * Una ficha de la pantalla de Juegos.
 */
private data class GameTileData(
    val icon: String,
    val title: String,
    val record: String,
    val accent: Color,
    val onClick: () -> Unit,
)

/**
 * Games section (S4, H11; redesigned S5, H13; S7: grid of compact
 * tiles for the "Elige rápido" games and the "Arcade" row with the
 * snake): every game one tap away, no scrolling. Each game explains itself on its own intro.
 * ---
 * Sección Juegos (S4, H11; rediseñada S5, H13; S7: rejilla de fichas
 * compactas para los juegos «Elige rápido» y la fila «Arcade» con la
 * serpiente): cada juego a un toque, sin desplazar. Cada juego se explica en su propia presentación.
 */
@Composable
fun GamesScreen(
    onBack: () -> Unit,
    onPlay: (GameKind) -> Unit,
    onPlayAuxiliary: () -> Unit,
    onPlayConcordance: () -> Unit,
    onPlayQuick: (String) -> Unit,
    onPlaySnake: () -> Unit,
    onDuel: () -> Unit = {},
    viewModel: GamesViewModel = hiltViewModel(),
) {
    val records = viewModel.recordStore
    val pairTiles = GameKind.entries.map { kind ->
        GameTileData(
            icon = iconFor(kind),
            title = kind.title,
            record = shortRecord(records.bestGame(kind)),
            accent = accentFor(kind),
            onClick = { onPlay(kind) },
        )
    }
    val frenchTiles = if (viewModel.hasFrenchGames) {
        listOf(
            GameTileData(
                icon = "⚖️",
                title = "Être o avoir",
                record = shortRecord(records.bestAuxiliary()),
                accent = Mia2fColors.Amber,
                onClick = onPlayAuxiliary,
            ),
            GameTileData(
                icon = "🧩",
                title = "Concordancias",
                record = shortRecord(records.bestConcordance()),
                accent = Mia2fColors.Cyan,
                onClick = onPlayConcordance,
            ),
        )
    } else {
        emptyList()
    }
    // Carpeta abierta (S8): sus juegos en una rejilla propia.
    // ---
    // Open folder (S8): its games in a grid of their own.
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val groupIds = viewModel.gameGroups.map { it.id }.toSet()
    val quickTiles = viewModel.quickGames.mapIndexed { index, game ->
        game to GameTileData(
            icon = game.icon,
            title = game.title,
            record = shortRecord(records.bestQuick(game.id)),
            accent = QUICK_ACCENTS[index % QUICK_ACCENTS.size],
            onClick = { onPlayQuick(game.id) },
        )
    }
    val folder = viewModel.gameGroups.firstOrNull { it.id == openGroup }
    if (folder != null) {
        BackHandler { openGroup = null }
        GroupScreen(
            group = folder,
            tiles = quickTiles.filter { it.first.group == folder.id }
                .map { it.second },
            onBack = { openGroup = null },
        )
        return
    }
    val looseTiles = quickTiles.filter { it.first.group !in groupIds }
        .map { it.second }
    val folderTiles = viewModel.gameGroups.mapIndexed { index, group ->
        val count = quickTiles.count { it.first.group == group.id }
        GameTileData(
            icon = group.icon,
            title = group.title,
            record = "📂 $count juegos",
            accent = QUICK_ACCENTS[(index + 2) % QUICK_ACCENTS.size],
            onClick = { openGroup = group.id },
        )
    }
    // Serpiente (S7): de la app, común a todos los cursos.
    // ---
    // Snake (S7): the app's own, common to every course.
    val arcadeTiles = listOf(
        GameTileData(
            icon = "🐍",
            title = "Serpiente",
            record = shortRecord(records.bestQuick(SnakeGame.ID)),
            accent = Mia2fColors.Mint,
            onClick = onPlaySnake,
        ),
    )
    // Clasificaciones (S8, H16): todos los juegos con récord.
    // ---
    // Leaderboards (S8, H16): every game with records.
    var showRanking by rememberSaveable { mutableStateOf(false) }
    if (showRanking) {
        BackHandler { showRanking = false }
        val ranked = GameKind.entries.map {
            RankedGame(records.gameRecordKey(it), iconFor(it), it.title)
        } + (if (viewModel.hasFrenchGames) listOf(
            RankedGame(records.auxiliaryRecordKey, "⚖️", "Être o avoir"),
            RankedGame(records.concordanceRecordKey, "🧩", "Concordancias"),
        ) else emptyList()) + viewModel.quickGames.map {
            RankedGame(records.quickRecordKey(it.id), it.icon, it.title)
        } + RankedGame(records.quickRecordKey(SnakeGame.ID), "🐍",
            "Serpiente")
        RankingScreen(games = ranked, onBack = { showRanking = false })
        return
    }
    val pairRows = pairTiles.chunked(COLUMNS)
    val quickRows = (frenchTiles + looseTiles + folderTiles)
        .chunked(COLUMNS)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassHeader(
            title = "Juegos",
            onBack = onBack,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Duelos (S8, H16).
                    // ---
                    // Duels (S8, H16).
                    GlassButtonBox(
                        onClick = onDuel,
                        modifier = Modifier.size(48.dp),
                        accent = Mia2fColors.Rose,
                        corner = 24.dp,
                    ) {
                        Text("⚔️", fontSize = 22.sp)
                    }
                    GlassButtonBox(
                        onClick = { showRanking = true },
                        modifier = Modifier.size(48.dp),
                        accent = Mia2fColors.Amber,
                        corner = 24.dp,
                    ) {
                        Text("🏆", fontSize = 22.sp)
                    }
                }
            },
        )
        Section(
            "Parejas",
            "Empareja las dos columnas hasta que se acabe el tiempo.",
        )
        pairRows.forEach { GameRow(it) }
        Section(
            "Elige rápido",
            "${QuickGame.QUESTIONS} preguntas contra el reloj",
        )
        quickRows.forEach { GameRow(it) }
        Section("Arcade", "Los clásicos, con preguntas del curso")
        GameRow(arcadeTiles)
    }
}

/**
 * A folder of games opened (S8): its games in rows of COLUMNS, with at
 * least FOLDER_ROWS rows so the tiles keep the size of the main grid.
 * ---
 * Una carpeta de juegos abierta (S8): sus juegos en filas de COLUMNS,
 * con FOLDER_ROWS filas como mínimo para que las fichas conserven el
 * tamaño de la rejilla principal.
 */
@Composable
private fun GroupScreen(
    group: CourseGameGroup,
    tiles: List<GameTileData>,
    onBack: () -> Unit,
) {
    val rows = tiles.chunked(COLUMNS)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassHeader(title = "${group.icon} ${group.title}", onBack = onBack)
        Section("Elige rápido", "${QuickGame.QUESTIONS} preguntas contra " +
            "el reloj")
        rows.forEach { GameRow(it) }
        repeat(FOLDER_ROWS - rows.size) { GameRow(emptyList()) }
    }
}

@Composable
private fun Section(title: String, detail: String) {
    Row(
        modifier = Modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Filas de COLUMNS fichas del mismo ancho; la última se completa con
// huecos para que no se ensanchen.
// ---
// Rows of COLUMNS tiles of the same width; the last one is padded with
// gaps so they do not widen.
@Composable
private fun ColumnScope.GameRow(tiles: List<GameTileData>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        tiles.forEach { GameTile(it) }
        repeat(COLUMNS - tiles.size) {
            Box(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun RowScope.GameTile(tile: GameTileData) {
    GlassButtonBox(
        onClick = tile.onClick,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        accent = tile.accent,
        corner = 18.dp,
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(tile.icon, fontSize = 24.sp, lineHeight = 28.sp)
            Text(
                tile.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                tile.record,
                style = MaterialTheme.typography.labelSmall,
                color = Mia2fColors.Amber,
                maxLines = 1,
            )
        }
    }
}

private fun iconFor(kind: GameKind): String = when (kind) {
    GameKind.RELATED -> "🔗"
    GameKind.BILINGUAL -> "🇪🇸"
    GameKind.PARTICIPLES -> "✍️"
    GameKind.FEMININE -> "⚥"
    GameKind.OPPOSITES -> "↔️"
}

private fun accentFor(kind: GameKind): Color = when (kind) {
    GameKind.RELATED -> Mia2fColors.Violet
    GameKind.BILINGUAL -> Mia2fColors.Rose
    GameKind.PARTICIPLES -> Mia2fColors.Mint
    GameKind.FEMININE -> Mia2fColors.Amber
    GameKind.OPPOSITES -> Mia2fColors.Cyan
}

// Récord corto para las fichas: nivel y número (TimeBank.score).
// ---
// Short record for the tiles: level and count (TimeBank.score).
private fun shortRecord(score: Int): String =
    if (score <= 0) {
        "—"
    } else {
        "🏆 ${TimeBank.levelOf(score)} · ${TimeBank.countOf(score)}"
    }

private const val COLUMNS = 4

private const val FOLDER_ROWS = 6

private val QUICK_ACCENTS = listOf(
    Mia2fColors.Blue, Mia2fColors.Violet, Mia2fColors.Rose,
    Mia2fColors.Mint, Mia2fColors.Amber, Mia2fColors.Cyan,
)
