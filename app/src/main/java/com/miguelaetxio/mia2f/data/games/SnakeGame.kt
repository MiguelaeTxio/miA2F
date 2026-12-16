package com.miguelaetxio.mia2f.data.games

import kotlin.math.abs
import kotlin.random.Random

/**
 * One square of the snake board; (0, 0) is the top-left corner.
 * ---
 * Una casilla del tablero de la serpiente; (0, 0) es la esquina de
 * arriba a la izquierda.
 */
data class Cell(val x: Int, val y: Int)

/**
 * Where the snake is heading.
 * ---
 * Hacia dónde va la serpiente.
 */
enum class Heading(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun isOpposite(other: Heading): Boolean =
        dx == -other.dx && dy == -other.dy
}

/**
 * A piece of food: an option of the question, shown as its number.
 * ---
 * Una pieza de comida: una opción de la pregunta, que se ve como su
 * número.
 */
data class Food(val cell: Cell, val number: Int, val option: String)

/**
 * What happened in one step of the snake.
 * ---
 * Qué pasó en un paso de la serpiente.
 */
sealed class SnakeStep {
    data class Moved(val body: List<Cell>) : SnakeStep()

    /**
     * Ate a food; the body has already grown one square.
     * ---
     * Se comió una comida; el cuerpo ya ha crecido una casilla.
     */
    data class Ate(val body: List<Cell>, val food: Food) : SnakeStep()

    /**
     * Hit the edge or itself; the body stays as it was.
     * ---
     * Chocó contra el borde o contra sí misma; el cuerpo queda como
     * estaba.
     */
    data object Crashed : SnakeStep()
}

/**
 * The snake game (S7, H11; Miguel Ángel: «el ya mítico juego de la
 * serpiente, mod Nokia»): the classic board, but the food is the
 * numbered options of a question of the course. Common to every
 * course: the questions are the bank's choice exercises, so nothing
 * here depends on the language (§4.9). The body is a list with the
 * head first.
 * ---
 * El juego de la serpiente (S7, H11; Miguel Ángel: «el ya mítico juego
 * de la serpiente, mod Nokia»): el tablero de siempre, pero la comida
 * son las opciones numeradas de una pregunta del curso. Común a todos
 * los cursos: las preguntas son los ejercicios de opciones del banco,
 * así que nada depende del idioma (§4.9). El cuerpo es una lista con la
 * cabeza delante.
 */
object SnakeGame {

    const val ID = "snake"
    const val COLUMNS = 16
    const val ROWS = 14
    const val LIVES = 3
    const val START_LENGTH = 4
    const val RIGHT_PER_LEVEL = 5

    // Una pregunta con textos más largos no cabe con el tablero.
    // ---
    // A question with longer texts does not fit with the board.
    private const val MAX_OPTION_CHARS = 34
    private const val MAX_PROMPT_CHARS = 110
    private const val MAX_OPTIONS = 4

    // La comida nunca aparece pegada a la cabeza.
    // ---
    // Food never appears right next to the head.
    private const val MIN_FOOD_DISTANCE = 3

    private const val FIRST_TICK_MILLIS = 260L
    private const val TICK_STEP_MILLIS = 22L
    private const val FASTEST_TICK_MILLIS = 90L

    /**
     * The snake at the start or after a crash: lying in the middle,
     * heading right.
     * ---
     * La serpiente al empezar o tras un choque: tumbada en el centro,
     * mirando a la derecha.
     */
    fun startBody(): List<Cell> {
        val y = ROWS / 2
        val head = COLUMNS / 2
        return List(START_LENGTH) { Cell(head - it, y) }
    }

    /**
     * Milliseconds between steps at a level: faster as it goes up.
     * ---
     * Milisegundos entre pasos en un nivel: más rápido según sube.
     */
    fun tickMillis(level: Int): Long =
        (FIRST_TICK_MILLIS - (level - 1) * TICK_STEP_MILLIS)
            .coerceAtLeast(FASTEST_TICK_MILLIS)

    fun levelOf(right: Int): Int = 1 + right / RIGHT_PER_LEVEL

    /**
     * Whether a question fits on screen next to the board.
     * ---
     * Si una pregunta cabe en pantalla junto al tablero.
     */
    fun fits(question: QuickQuestion): Boolean =
        question.options.size in 2..MAX_OPTIONS &&
            question.prompt.length <= MAX_PROMPT_CHARS &&
            question.options.all { it.length <= MAX_OPTION_CHARS }

    /**
     * Moves the snake one square. It grows when it eats; the tail
     * square that leaves in the same step does not count as a crash.
     * ---
     * Mueve la serpiente una casilla. Crece al comer; la casilla de la
     * cola que se va en el mismo paso no cuenta como choque.
     */
    fun step(body: List<Cell>, heading: Heading, foods: List<Food>): SnakeStep {
        val head = body.first()
        val next = Cell(head.x + heading.dx, head.y + heading.dy)
        if (next.x !in 0 until COLUMNS || next.y !in 0 until ROWS) {
            return SnakeStep.Crashed
        }
        val food = foods.firstOrNull { it.cell == next }
        val keeps = if (food != null) body else body.dropLast(1)
        if (next in keeps) return SnakeStep.Crashed
        val moved = listOf(next) + keeps
        return if (food != null) {
            SnakeStep.Ate(moved, food)
        } else {
            SnakeStep.Moved(moved)
        }
    }

    /**
     * Puts the options of a question on free squares, numbered from 1,
     * away from the head and from each other.
     * ---
     * Pone las opciones de una pregunta en casillas libres, numeradas
     * desde 1, lejos de la cabeza y entre sí.
     */
    fun placeFoods(
        body: List<Cell>,
        options: List<String>,
        random: Random = Random.Default,
    ): List<Food> {
        val head = body.first()
        val empty = (0 until COLUMNS).flatMap { x ->
            (0 until ROWS).map { y -> Cell(x, y) }
        }.filter { it !in body }.shuffled(random)
        val chosen = mutableListOf<Cell>()
        for (cell in empty) {
            if (chosen.size == options.size) break
            if (distance(cell, head) >= MIN_FOOD_DISTANCE &&
                chosen.all { distance(it, cell) >= 2 }
            ) {
                chosen += cell
            }
        }
        // Si no hay sitio separado (serpiente muy larga), cualquier
        // casilla libre.
        // ---
        // If there is no room apart (very long snake), any free square.
        for (cell in empty) {
            if (chosen.size == options.size) break
            if (cell !in chosen) chosen += cell
        }
        return options.zip(chosen).mapIndexed { index, (option, cell) ->
            Food(cell = cell, number = index + 1, option = option)
        }
    }

    private fun distance(a: Cell, b: Cell): Int =
        maxOf(abs(a.x - b.x), abs(a.y - b.y))
}
