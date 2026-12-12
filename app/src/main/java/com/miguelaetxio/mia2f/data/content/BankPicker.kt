package com.miguelaetxio.mia2f.data.content

import com.miguelaetxio.mia2f.data.study.BankUse
import kotlin.random.Random

/**
 * Random choice of bank items (exercises, questions, texts, sentences,
 * tasks) for one concept or unit (H15, Miguel Ángel: «una elección el
 * azar bien constituida»):
 *
 * 1. Never the same item twice in one class (exclude).
 * 2. What was failed last time comes back first, but not right away:
 *    only once SPACING other items of the same group have been used
 *    since then.
 * 3. Then what has never been seen, in random order: the whole bank is
 *    gone through before anything repeats.
 * 4. Then the rest, the longest unseen first (ties broken at random).
 * ---
 * Elección al azar de elementos del banco (ejercicios, preguntas,
 * textos, frases, tareas) para un concepto o unidad (H15, Miguel
 * Ángel: «una elección el azar bien constituida»):
 *
 * 1. Nunca el mismo elemento dos veces en una clase (exclude).
 * 2. Lo fallado la última vez vuelve primero, pero no enseguida: solo
 *    cuando se han usado SPACING elementos más del mismo grupo desde
 *    entonces.
 * 3. Después lo nunca visto, en orden al azar: se recorre el banco
 *    entero antes de repetir nada.
 * 4. Después el resto, lo que más tiempo lleva sin salir primero (los
 *    empates, al azar).
 */
object BankPicker {

    private const val SPACING = 3

    /**
     * Picks up to count ids from candidates. uses are all the uses of
     * the course, oldest first (ExerciseDao.bankUses).
     * ---
     * Elige hasta count ids de candidates. uses son todos los usos del
     * curso, de más antiguo a más reciente (ExerciseDao.bankUses).
     */
    fun pick(
        candidates: List<String>,
        uses: List<BankUse>,
        count: Int,
        exclude: Set<String> = emptySet(),
        random: Random = Random.Default,
    ): List<String> {
        val pool = candidates.filter { it !in exclude }.distinct()
        if (pool.isEmpty() || count <= 0) return emptyList()
        val inPool = pool.toSet()
        val groupUses = uses.filter { it.bankId in inPool }
        val lastIndex = mutableMapOf<String, Int>()
        val lastResult = mutableMapOf<String, Boolean?>()
        groupUses.forEachIndexed { index, use ->
            lastIndex[use.bankId] = index
            lastResult[use.bankId] = use.isCorrect
        }
        val total = groupUses.size
        val failed = pool
            .filter {
                lastResult[it] == false &&
                    total - 1 - lastIndex.getValue(it) >= SPACING
            }
            .sortedBy { lastIndex.getValue(it) }
        val unseen = pool.filter { it !in lastIndex }.shuffled(random)
        val rest = pool
            .filter { it in lastIndex && it !in failed }
            .map { it to random.nextDouble() }
            .sortedWith(
                compareBy<Pair<String, Double>> {
                    lastIndex.getValue(it.first)
                }.thenBy { it.second }
            )
            .map { it.first }
        return (failed + unseen + rest).take(count)
    }

    /**
     * The options in a new random order each time they are shown.
     * ---
     * Las opciones en un orden al azar nuevo cada vez que se muestran.
     */
    fun shuffleOptions(
        options: List<BankOption>,
        random: Random = Random.Default,
    ): List<BankOption> = options.shuffled(random)
}
