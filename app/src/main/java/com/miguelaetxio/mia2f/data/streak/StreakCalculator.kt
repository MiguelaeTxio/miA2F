package com.miguelaetxio.mia2f.data.streak

import java.time.LocalDate

/**
 * Streak state on a day (S8, H16).
 * ---
 * Estado de la racha en un día (S8, H16).
 *
 * @property current consecutive days kept, counting today if done /
 *   días seguidos mantenidos, hoy incluido si ya está hecho
 * @property best longest streak ever / racha más larga que ha habido
 * @property shields shields in stock (0..MAX_SHIELDS) / comodines
 *   guardados
 * @property activeToday today already counts / hoy ya cuenta
 * @property shieldDays days saved by a shield / días salvados por un
 *   comodín
 * @property activeDays days with at least one activity / días con al
 *   menos una actividad
 * @property loaded computed from the real data (false only before the
 *   first computation) / calculado con los datos reales (false solo
 *   antes del primer cálculo)
 */
data class StreakStatus(
    val current: Int = 0,
    val best: Int = 0,
    val shields: Int = 0,
    val activeToday: Boolean = false,
    val shieldDays: Set<LocalDate> = emptySet(),
    val activeDays: Set<LocalDate> = emptySet(),
    val loaded: Boolean = false,
)

/**
 * Computes the streak by replaying the days from the first activity
 * to today, so the result only depends on the activity days and the
 * shields earned: two phones with the same history agree.
 * ---
 * Calcula la racha repasando los días desde la primera actividad hasta
 * hoy, así el resultado solo depende de los días con actividad y de los
 * comodines ganados: dos móviles con el mismo historial coinciden.
 *
 * Rules (Miguel Ángel, S8) / Reglas (Miguel Ángel, S8):
 * - A day counts with one finished activity / un día cuenta con una
 *   actividad terminada.
 * - A missed day spends one shield if there is one; otherwise the
 *   streak goes back to 0 / un día sin actividad gasta un comodín si
 *   lo hay; si no, la racha vuelve a 0.
 * - Shields are earned in games and every 7 days of streak, at most
 *   MAX_SHIELDS kept / los comodines se ganan en los juegos y cada 7
 *   días de racha, como mucho MAX_SHIELDS guardados.
 */
object StreakCalculator {

    const val MAX_SHIELDS = 3
    const val SHIELD_EVERY_DAYS = 7

    fun compute(
        activeDays: Set<LocalDate>,
        earnedOn: List<LocalDate>,
        today: LocalDate,
    ): StreakStatus {
        val first = (activeDays + earnedOn).minOrNull()
            ?: return StreakStatus()
        val earnsByDay = earnedOn.groupingBy { it }.eachCount()
        var current = 0
        var best = 0
        var shields = 0
        val shieldDays = mutableSetOf<LocalDate>()
        var day = first
        while (!day.isAfter(today)) {
            shields = (shields + (earnsByDay[day] ?: 0))
                .coerceAtMost(MAX_SHIELDS)
            when {
                day in activeDays -> {
                    current++
                    if (current % SHIELD_EVERY_DAYS == 0) {
                        shields = (shields + 1).coerceAtMost(MAX_SHIELDS)
                    }
                }
                // Hoy aún puede hacerse: no es un día perdido.
                // ---
                // Today can still be done: not a missed day.
                day == today -> Unit
                current > 0 && shields > 0 -> {
                    shields--
                    shieldDays += day
                }
                else -> current = 0
            }
            best = maxOf(best, current)
            day = day.plusDays(1)
        }
        return StreakStatus(
            current = current,
            best = best,
            shields = shields,
            activeToday = today in activeDays,
            shieldDays = shieldDays,
            activeDays = activeDays,
        )
    }
}
