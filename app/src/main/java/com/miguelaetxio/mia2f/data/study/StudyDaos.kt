package com.miguelaetxio.mia2f.data.study

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Access to classes.
 * ---
 * Acceso a las clases.
 */
@Dao
interface StudySessionDao {

    @Insert
    suspend fun insert(session: StudySession): Long

    @Insert
    suspend fun insertAll(sessions: List<StudySession>)

    @Query("SELECT * FROM study_session ORDER BY id")
    suspend fun all(): List<StudySession>

    @Query("DELETE FROM study_session")
    suspend fun deleteAll()

    @Query("UPDATE study_session SET ended_at = :endedAt WHERE id = :id")
    suspend fun finish(id: Long, endedAt: Long)

    // Horas de fin de todas las actividades terminadas: los días de la
    // racha (S8, H16).
    // ---
    // End times of every finished activity: the streak days (S8, H16).
    @Query("SELECT ended_at FROM study_session WHERE ended_at IS NOT NULL")
    fun observeEndTimes(): Flow<List<Long>>

    @Query("SELECT ended_at FROM study_session WHERE ended_at IS NOT NULL")
    suspend fun endTimes(): List<Long>

    @Query("SELECT * FROM study_session WHERE id = :id")
    suspend fun getById(id: Long): StudySession?

    // La última clase sin terminar de un tipo, para retomarla (S4).
    // ---
    // The latest unfinished class of a kind, to resume it (S4).
    @Query(
        "SELECT * FROM study_session WHERE kind = :kind " +
            "AND course_id = :courseId " +
            "AND ended_at IS NULL ORDER BY id DESC LIMIT 1"
    )
    suspend fun latestUnfinished(kind: String, courseId: String): StudySession?

    @Query("SELECT * FROM study_session ORDER BY started_at DESC")
    fun observeAll(): Flow<List<StudySession>>

    @Query(
        "SELECT s.id, s.unit_id AS unitId, s.started_at AS startedAt, " +
            "s.ended_at AS endedAt, s.kind, " +
            "(SELECT COUNT(*) FROM exercise e WHERE e.session_id = s.id " +
            "AND e.is_correct IS NOT NULL) AS answered, " +
            "(SELECT COUNT(*) FROM exercise e WHERE e.session_id = s.id " +
            "AND e.is_correct = 1) AS correct, " +
            "(SELECT COUNT(*) FROM concept_error c " +
            "WHERE c.session_id = s.id) AS errors " +
            "FROM study_session s WHERE s.course_id = :courseId " +
            "ORDER BY s.started_at DESC"
    )
    fun observeSummaries(courseId: String): Flow<List<SessionSummary>>

    // Clases terminadas de un tipo, de la más reciente a la más
    // antigua, con sus aciertos (S4, destreza más floja).
    // ---
    // Finished classes of a kind, newest first, with their correct
    // answers (S4, weakest skill).
    @Query(
        "SELECT s.id, s.unit_id AS unitId, s.started_at AS startedAt, " +
            "s.ended_at AS endedAt, s.kind, " +
            "(SELECT COUNT(*) FROM exercise e WHERE e.session_id = s.id " +
            "AND e.is_correct IS NOT NULL) AS answered, " +
            "(SELECT COUNT(*) FROM exercise e WHERE e.session_id = s.id " +
            "AND e.is_correct = 1) AS correct, " +
            "(SELECT COUNT(*) FROM concept_error c " +
            "WHERE c.session_id = s.id) AS errors " +
            "FROM study_session s WHERE s.kind = :kind " +
            "AND s.course_id = :courseId " +
            "AND s.ended_at IS NOT NULL ORDER BY s.id DESC LIMIT :limit"
    )
    suspend fun recentFinished(
        kind: String,
        courseId: String,
        limit: Int,
    ): List<SessionSummary>

    // ¿Hay alguna sesión terminada de este tipo en esta unidad? (S4)
    // ---
    // Is there any finished session of this kind in this unit? (S4)
    @Query(
        "SELECT COUNT(*) > 0 FROM study_session WHERE kind = :kind " +
            "AND unit_id = :unitId AND ended_at IS NOT NULL"
    )
    suspend fun hasFinished(kind: String, unitId: String): Boolean

    // Por hora de fin, no por id: una clase retomada conserva su id
    // antiguo pero termina más tarde (S4).
    // ---
    // By end time, not by id: a resumed class keeps its old id but
    // ends later (S4).
    @Query(
        "SELECT * FROM study_session WHERE kind = :kind " +
            "AND course_id = :courseId " +
            "AND ended_at IS NOT NULL ORDER BY ended_at DESC LIMIT 1"
    )
    suspend fun lastFinished(kind: String, courseId: String): StudySession?

    @Query(
        "SELECT COUNT(*) FROM study_session WHERE kind = 'lesson' " +
            "AND course_id = :courseId " +
            "AND ended_at IS NOT NULL AND id > (SELECT COALESCE(MAX(id), " +
            "0) FROM study_session WHERE kind = 'review' " +
            "AND course_id = :courseId AND ended_at IS NOT NULL)"
    )
    fun observeLessonsSinceReview(courseId: String): Flow<Int>
}

/**
 * One row of the class history: answered and correct exercises, and
 * errors.
 * ---
 * Una fila del historial de clases: ejercicios respondidos y bien, y
 * errores.
 */
data class SessionSummary(
    val id: Long,
    val unitId: String,
    val startedAt: Long,
    val endedAt: Long?,
    val kind: String,
    val answered: Int,
    val correct: Int,
    val errors: Int,
)

/**
 * Access to exercises.
 * ---
 * Acceso a los ejercicios.
 */
@Dao
interface ExerciseDao {

    @Insert
    suspend fun insertAll(exercises: List<Exercise>): List<Long>

    @Update
    suspend fun update(exercise: Exercise)

    @Query("SELECT * FROM exercise ORDER BY id")
    suspend fun all(): List<Exercise>

    @Query("DELETE FROM exercise")
    suspend fun deleteAll()

    @Query(
        "SELECT * FROM exercise WHERE session_id = :sessionId " +
            "ORDER BY position"
    )
    fun observeBySession(sessionId: Long): Flow<List<Exercise>>

    @Query(
        "SELECT * FROM exercise WHERE session_id = :sessionId " +
            "ORDER BY position"
    )
    suspend fun bySession(sessionId: Long): List<Exercise>

    // Sin la práctica libre, que no cuenta para el progreso (S4).
    // ---
    // Without free practice, which does not count (S4).
    @Query(
        "SELECT e.concept_id AS conceptId, e.session_id AS sessionId, " +
            "s.unit_id AS unitId, s.kind, e.is_correct AS isCorrect, " +
            "s.ended_at AS endedAt " +
            "FROM exercise e JOIN study_session s ON s.id = e.session_id " +
            "WHERE s.kind != 'practice' AND s.course_id = :courseId"
    )
    suspend fun outcomes(courseId: String): List<ExerciseOutcome>

    /**
     * Every use of a bank exercise or question in the course, oldest
     * first, for the random choice (H15).
     * ---
     * Cada uso de un ejercicio o pregunta del banco en el curso, de más
     * antiguo a más reciente, para la elección al azar (H15).
     */
    @Query(
        "SELECT e.bank_id AS bankId, e.is_correct AS isCorrect " +
            "FROM exercise e JOIN study_session s ON s.id = e.session_id " +
            "WHERE s.course_id = :courseId AND e.bank_id IS NOT NULL " +
            "ORDER BY e.id"
    )
    suspend fun bankUses(courseId: String): List<BankUse>
}

/**
 * One use of a bank item and its result (null if unanswered).
 * ---
 * Un uso de un elemento del banco y su resultado (null si sin
 * responder).
 */
data class BankUse(
    val bankId: String,
    val isCorrect: Boolean?,
)

/**
 * One exercise with the class it belongs to, for the concept states.
 * endedAt is when the class ended (null if unfinished): a resumed
 * class keeps its old id but ends later (S4).
 * ---
 * Un ejercicio con la clase a la que pertenece, para los estados de
 * los conceptos. endedAt es cuándo terminó la clase (null si no ha
 * terminado): una clase retomada conserva su id antiguo pero termina
 * más tarde (S4).
 */
data class ExerciseOutcome(
    val conceptId: String,
    val sessionId: Long,
    val unitId: String,
    val kind: String,
    val isCorrect: Boolean?,
    val endedAt: Long?,
)

/**
 * Access to errors by concept.
 * ---
 * Acceso a los errores por concepto.
 */
@Dao
interface ConceptErrorDao {

    @Insert
    suspend fun insertAll(errors: List<ConceptError>)

    @Query("SELECT * FROM concept_error WHERE session_id = :sessionId")
    fun observeBySession(sessionId: Long): Flow<List<ConceptError>>

    @Query(
        "SELECT * FROM concept_error WHERE session_id = :sessionId " +
            "ORDER BY id"
    )
    suspend fun bySession(sessionId: Long): List<ConceptError>

    // Las dos siguientes, sin la práctica libre (S4) y solo del curso
    // pedido (S6, H14).
    // ---
    // The next two, without free practice (S4) and only of the given
    // course (S6, H14).
    @Query(
        "SELECT c.* FROM concept_error c JOIN study_session s " +
            "ON s.id = c.session_id WHERE s.kind != 'practice' " +
            "AND s.course_id = :courseId " +
            "ORDER BY c.id DESC LIMIT :limit"
    )
    suspend fun recent(courseId: String, limit: Int): List<ConceptError>

    @Query(
        "SELECT c.* FROM concept_error c JOIN study_session s " +
            "ON s.id = c.session_id WHERE s.kind != 'practice' " +
            "AND s.course_id = :courseId ORDER BY c.id"
    )
    suspend fun allForProgress(courseId: String): List<ConceptError>

    @Query("SELECT * FROM concept_error ORDER BY id")
    suspend fun all(): List<ConceptError>

    @Query("DELETE FROM concept_error")
    suspend fun deleteAll()
}

@Dao
interface WritingSlipDao {

    @Insert
    suspend fun insertAll(slips: List<WritingSlip>)

    @Query("SELECT * FROM writing_slip ORDER BY id")
    suspend fun all(): List<WritingSlip>

    @Query("DELETE FROM writing_slip")
    suspend fun deleteAll()
}
