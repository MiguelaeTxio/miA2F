package com.miguelaetxio.mia2f.data.study

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One class (study session) of the student. endedAt is null while the
 * class is still open. Times are epoch milliseconds. courseId is the
 * course it belongs to (S6, H14): each course keeps its own progress.
 * ---
 * Una clase (sesión de estudio) del alumno. endedAt es null mientras
 * la clase sigue abierta. Las horas van en milisegundos desde epoch.
 * courseId es el curso al que pertenece (S6, H14): cada curso lleva su
 * propio progreso.
 */
@Entity(tableName = "study_session")
data class StudySession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "unit_id") val unitId: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    @ColumnInfo(defaultValue = KIND_LESSON) val kind: String = KIND_LESSON,
    @ColumnInfo(name = "course_id", defaultValue = DEFAULT_COURSE_ID)
    val courseId: String = DEFAULT_COURSE_ID,
) {
    companion object {
        const val KIND_LESSON = "lesson"

        // Curso de las clases anteriores a H14 (S6).
        // ---
        // Course of the classes before H14 (S6).
        const val DEFAULT_COURSE_ID = "fr-a2"
        const val KIND_TEST = "test"
        const val KIND_REVIEW = "review"
        const val KIND_PRONUNCIATION = "pronunciation"
        const val KIND_LISTENING = "listening"

        // Comprensión escrita (S4, H09).
        // ---
        // Reading comprehension (S4, H09).
        const val KIND_READING = "reading"

        // Partes del examen de unidad además de la escrita (KIND_TEST):
        // cada una se aprueba con un 80 % (Miguel Ángel, S4).
        // ---
        // Unit exam parts besides the written one (KIND_TEST): each is
        // passed with 80 % (Miguel Ángel, S4).
        const val KIND_EXAM_READING = "exam_reading"
        const val KIND_EXAM_LISTENING = "exam_listening"
        const val KIND_EXAM_SPEAKING = "exam_speaking"

        // Redacción corregida por Gemini (H15): una tarea por unidad
        // como destreza de expresión escrita, y la parte de redacción
        // del examen.
        // ---
        // Writing corrected by Gemini (H15): one task per unit as the
        // written production skill, and the writing part of the exam.
        const val KIND_WRITING = "writing"
        const val KIND_EXAM_WRITING = "exam_writing"

        // Las partes del examen, en orden, con su nombre (cinco desde
        // H15, con la redacción).
        // ---
        // The exam parts, in order, with their names (five since H15,
        // with writing).
        val EXAM_PARTS = listOf(
            KIND_TEST to "Escrita",
            KIND_EXAM_WRITING to "Redacción",
            KIND_EXAM_READING to "Comprensión escrita",
            KIND_EXAM_LISTENING to "Comprensión oral",
            KIND_EXAM_SPEAKING to "Expresión oral",
        )

        /**
         * Exam parts of a version: without AI (BASIC) neither writing
         * nor speaking can be marked (H15).
         * ---
         * Partes del examen de una versión: sin IA (BÁSICA) no se
         * pueden corregir ni la redacción ni la expresión oral (H15).
         */
        fun examParts(hasAi: Boolean): List<Pair<String, String>> =
            if (hasAi) EXAM_PARTS else EXAM_PARTS.filter {
                it.first != KIND_EXAM_WRITING &&
                    it.first != KIND_EXAM_SPEAKING
            }

        // Práctica libre por tema (S4, H10): no cuenta para el
        // progreso del curso.
        // ---
        // Free practice by topic (S4, H10): does not count towards
        // the course progress.
        const val KIND_PRACTICE = "practice"

        // Una prueba de repaso mezcla conceptos de varias unidades.
        // ---
        // A review mixes concepts from several units.
        const val REVIEW_UNIT_ID = "review"


        // Una práctica libre mezcla los conceptos que elige el alumno.
        // ---
        // A free practice mixes the concepts the student chooses.
        const val PRACTICE_UNIT_ID = "practice"
    }
}

/**
 * One written exercise of a class. Answer, correction and result stay
 * null until the student answers and Gemini corrects it.
 * ---
 * Un ejercicio escrito de una clase. Respuesta, corrección y resultado
 * quedan a null hasta que el alumno responde y Gemini corrige.
 */
@Entity(
    tableName = "exercise",
    foreignKeys = [
        ForeignKey(
            entity = StudySession::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("session_id")],
)
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    val position: Int,
    @ColumnInfo(name = "concept_id") val conceptId: String,
    val prompt: String,
    @ColumnInfo(name = "student_answer") val studentAnswer: String? = null,
    val correction: String? = null,
    @ColumnInfo(name = "is_correct") val isCorrect: Boolean? = null,
    // Id del ejercicio del banco de miCursos (H15); null si lo preparó
    // Gemini.
    // ---
    // Id of the miCursos bank exercise (H15); null if Gemini wrote it.
    @ColumnInfo(name = "bank_id") val bankId: String? = null,
)

/**
 * One error found in an exercise, tied to a course concept.
 * ---
 * Un error detectado en un ejercicio, ligado a un concepto del curso.
 */
@Entity(
    tableName = "concept_error",
    foreignKeys = [
        ForeignKey(
            entity = StudySession::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("session_id"),
        Index("exercise_id"),
        Index("concept_id"),
    ],
)
data class ConceptError(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: Long,
    @ColumnInfo(name = "concept_id") val conceptId: String,
    val description: String,
)

/**
 * A writing slip (punctuation, hyphen, capital letter...) found in an
 * answer. type is a SlipType name. isSerious is true only for slips
 * recorded before S4, when the third time of the same type counted as
 * an error of the exercise; since S4 slips never count.
 * ---
 * Un despiste de escritura (puntuación, guion, mayúscula...) en una
 * respuesta. type es el nombre de un SlipType. isSerious solo es true
 * en despistes anteriores a S4, cuando la tercera vez del mismo tipo
 * contaba como error del ejercicio; desde S4 nunca cuentan.
 */
@Entity(
    tableName = "writing_slip",
    foreignKeys = [
        ForeignKey(
            entity = StudySession::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("session_id"),
        Index("exercise_id"),
        Index("type"),
    ],
)
data class WritingSlip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    @ColumnInfo(name = "exercise_id") val exerciseId: Long,
    val type: String,
    val description: String,
    @ColumnInfo(name = "is_serious") val isSerious: Boolean,
)
