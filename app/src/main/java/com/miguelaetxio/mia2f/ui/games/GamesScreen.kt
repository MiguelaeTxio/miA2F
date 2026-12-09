package com.miguelaetxio.mia2f.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.miguelaetxio.mia2f.data.course.CourseLanguage
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.games.ConcordanceGame
import com.miguelaetxio.mia2f.data.games.AuxiliaryGame
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.games.GameRecordStore
import com.miguelaetxio.mia2f.data.games.GameRound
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

    private companion object {
        const val FRENCH = "fr"
    }
}

/**
 * Games section (S4, H11; redesigned S5, H13): the five games as glass
 * plaques in two groups, one tap each, no scrolling.
 * ---
 * Sección Juegos (S4, H11; rediseñada S5, H13): los cinco juegos como
 * placas de cristal en dos grupos, un toque cada uno, sin desplazar.
 */
@Composable
fun GamesScreen(
    onBack: () -> Unit,
    onPlay: (GameKind) -> Unit,
    onPlayAuxiliary: () -> Unit,
    onPlayConcordance: () -> Unit,
    viewModel: GamesViewModel = hiltViewModel(),
) {
    val records = viewModel.recordStore
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassHeader(title = "Juegos", onBack = onBack)
        Section(
            "Parejas",
            "Empareja las dos columnas. " +
                GameRound.ROUNDS.joinToString(" · ") {
                    "${it.rows} filas en ${it.seconds} s"
                },
        )
        GameRow(weight = 1.2f) {
            GameKind.entries.forEach { kind ->
                val best = records.bestGame(kind)
                GameTile(
                    icon = iconFor(kind),
                    title = kind.title,
                    description = null,
                    record = if (best == 0) "Sin récord" else "🏆 $best ptos",
                    accent = accentFor(kind),
                    onClick = { onPlay(kind) },
                )
            }
        }
        if (viewModel.hasFrenchGames) {
            Section(
                "Contra la banca",
                "${ConcordanceGame.QUESTIONS} preguntas · " +
                    "${AuxiliaryGame.START_MILLIS / 1000} s de banca · " +
                    "fallar resta el doble",
            )
            GameRow(weight = 1f) {
                val bestAux = records.bestAuxiliaryRight()
                GameTile(
                    icon = "⚖️",
                    title = "Être o avoir",
                    description = "¿Con qué auxiliar va el participio?",
                    record = if (bestAux > 0) "🏆 $bestAux aciertos" else
                        "Sin récord",
                    accent = Mia2fColors.Amber,
                    onClick = onPlayAuxiliary,
                )
                val bestConcord = records.bestConcordanceRight()
                GameTile(
                    icon = "🧩",
                    title = "Concordancias",
                    description = "«Elles sont allées»: la forma que concuerda",
                    record = if (bestConcord > 0) "🏆 $bestConcord aciertos"
                    else "Sin récord",
                    accent = Mia2fColors.Cyan,
                    onClick = onPlayConcordance,
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, detail: String) {
    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
        )
    }
}

@Composable
private fun ColumnScope.GameRow(
    weight: Float,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weight(weight),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun RowScope.GameTile(
    icon: String,
    title: String,
    description: String?,
    record: String,
    accent: Color,
    onClick: () -> Unit,
) {
    GlassButtonBox(
        onClick = onClick,
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        accent = accent,
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(icon, fontSize = 32.sp)
            // Tres placas por fila son estrechas: título más pequeño.
            // ---
            // Three plaques per row are narrow: smaller title.
            Text(
                title,
                style = if (description == null) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            description?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = Mia2fColors.TextSoft,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                record,
                style = MaterialTheme.typography.labelLarge,
                color = Mia2fColors.Amber,
                maxLines = 1,
            )
        }
    }
}

private fun iconFor(kind: GameKind): String = when (kind) {
    GameKind.RELATED -> "🔗"
    GameKind.BILINGUAL -> "🇪🇸"
    else -> "✍️"
}

private fun accentFor(kind: GameKind): Color = when (kind) {
    GameKind.RELATED -> Mia2fColors.Violet
    GameKind.BILINGUAL -> Mia2fColors.Rose
    else -> Mia2fColors.Mint
}
