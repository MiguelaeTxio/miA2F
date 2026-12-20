package com.miguelaetxio.mia2f.data.course

/**
 * miCursos format v1 (see miCursos/README.md). Field names must
 * match the JSON exactly.
 * ---
 * Formato v1 de miCursos (ver miCursos/README.md). Los nombres de
 * campo deben coincidir exactamente con el JSON.
 */
data class CourseIndex(
    val schemaVersion: Int,
    val courses: List<CourseEntry>,
)

data class CourseEntry(
    val id: String,
    val language: String,
    val level: String,
    val title: String,
    val path: String,
    val version: Int,
)

data class Course(
    val schemaVersion: Int,
    val id: String,
    val language: String,
    val instructionLanguage: String,
    val level: String,
    val version: Int,
    val title: String,
    val sources: List<CourseSource>,
    val units: List<CourseUnit>,
    // Ficha didáctica, opcional (S6, H14; ver CourseLanguage).
    // ---
    // Teaching sheet, optional (S6, H14; see CourseLanguage).
    val teaching: CourseTeaching? = null,
    // Contenido fijo por unidad, opcional (H15; ver ContentRepository).
    // ---
    // Fixed content per unit, optional (H15; see ContentRepository).
    val content: List<ContentEntry>? = null,
    // Juegos «Elige rápido» del curso, opcional (S7, H11; ver
    // QuickGame).
    // ---
    // "Elige rápido" games of the course, optional (S7, H11; see
    // QuickGame).
    val games: List<CourseGame>? = null,
    // Carpetas de juegos, opcional (S8, H11): los juegos con el mismo
    // group van en una sola ficha de la pantalla de Juegos.
    // ---
    // Game folders, optional (S8, H11): the games with the same group
    // go in a single tile of the Games screen.
    val gameGroups: List<CourseGameGroup>? = null,
)

/**
 * A quick-choice game of the course (S7, H11): its questions live in
 * the "games" list of each unit content file, tagged with this id.
 * pace is "quick" (default), "read" or "listen".
 * ---
 * Un juego de elección rápida del curso (S7, H11): sus preguntas viven
 * en la lista «games» de cada archivo de contenido de unidad, con este
 * id. pace es «quick» (por defecto), «read» o «listen».
 */
data class CourseGame(
    val id: String,
    val title: String,
    val icon: String,
    val description: String,
    val pace: String? = null,
    // Id de su carpeta en gameGroups, opcional (S8, H11).
    // ---
    // Id of its folder in gameGroups, optional (S8, H11).
    val group: String? = null,
)

/**
 * A folder of quick-choice games (S8, H11): one tile on the Games
 * screen that opens a grid with its games.
 * ---
 * Una carpeta de juegos de elección rápida (S8, H11): una ficha en la
 * pantalla de Juegos que abre una rejilla con sus juegos.
 */
data class CourseGameGroup(
    val id: String,
    val title: String,
    val icon: String,
)

/**
 * A unit content file of the course and its version.
 * ---
 * Un archivo de contenido de unidad del curso y su versión.
 */
data class ContentEntry(
    val unitId: String,
    val path: String,
    val version: Int,
)

data class CourseSource(
    val id: String,
    val title: String,
    val url: String? = null,
)

data class CourseUnit(
    val id: String,
    val number: Int,
    val title: String,
    val canDo: List<CanDo>,
    val concepts: List<Concept>,
)

data class CanDo(
    val text: String,
    val sourceId: String,
)

data class Concept(
    val id: String,
    val type: String,
    val title: String,
    val explanation: String,
    val examples: List<String>,
    val sourceIds: List<String>,
)
