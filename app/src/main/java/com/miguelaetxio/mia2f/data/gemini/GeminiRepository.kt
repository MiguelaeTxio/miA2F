package com.miguelaetxio.mia2f.data.gemini

import com.google.gson.Gson
import com.miguelaetxio.mia2f.data.course.Concept
import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.course.CourseLanguage
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.course.CourseUnit
import com.miguelaetxio.mia2f.data.games.GameKind
import com.miguelaetxio.mia2f.data.games.GamePair
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import com.miguelaetxio.mia2f.data.settings.ApiKeyStore
import com.miguelaetxio.mia2f.data.speech.DialogueLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single entry point to Gemini. The model ID lives only here.
 * `gemini-3.5-flash` is stable and has no announced shutdown date
 * (checked 2026-11-26, see ANNEX_H03).
 * ---
 * Punto único de acceso a Gemini. El identificador del modelo vive
 * solo aquí. `gemini-3.5-flash` es estable y no tiene fecha de
 * retirada anunciada (comprobado el 2026-11-26, ver ANNEX_H03).
 *
 * Language and level come from the active course, never fixed
 * (S6, H14, MASTER_DOCUMENT §4.9).
 * ---
 * El idioma y el nivel salen del curso activo, nunca fijos (S6, H14,
 * MASTER_DOCUMENT §4.9).
 */
@Singleton
class GeminiRepository @Inject constructor(
    private val geminiApiService: GeminiApiService,
    private val apiKeyStore: ApiKeyStore,
    private val courseRepository: CourseRepository,
    private val accessRepository: AccessRepository,
) {

    private val gson = Gson()

    private val lang: CourseLanguage
        get() = CourseLanguage.of(courseRepository.course.value)

    // Ejemplo solo cuando el curso es del idioma del ejemplo.
    // ---
    // Example only when the course is in the example's language.
    private fun exampleFor(code: String, example: String): String =
        if (lang.code == code) " (p. ej. $example)" else ""

    /**
     * Sends a sentence in the course language and returns Gemini's
     * correction in Spanish, following the FrancaisA2 method. Never
     * throws.
     * ---
     * Envía una frase en el idioma del curso y devuelve la corrección
     * de Gemini en castellano, con el método de FrancaisA2. Nunca lanza
     * excepciones.
     */
    suspend fun correctSentence(sentence: String): GeminiResult =
        when (
            val result = call(
                correctionInstruction(), sentence, null,
                "prueba de conexión",
            )
        ) {
            is TeacherResult.Success -> GeminiResult.Success(result.value)
            is TeacherResult.Error -> GeminiResult.Error(result.message)
            TeacherResult.Offline -> GeminiResult.Error(OFFLINE_MESSAGE)
        }

    /**
     * Asks Gemini for the written exercises of a class on the given
     * unit, taking the progress summary into account. Exercises whose
     * concept is not in the unit are dropped. Never throws.
     * ---
     * Pide a Gemini los ejercicios escritos de una clase sobre la
     * unidad, teniendo en cuenta el resumen de progreso. Se descartan
     * los ejercicios cuyo concepto no es de la unidad. Nunca lanza.
     */
    suspend fun generateExercises(
        unit: CourseUnit,
        progressSummary: String,
    ): TeacherResult<List<GeneratedExercise>> {
        val conceptIds = unit.concepts.map { it.id }
        val prompt = "Unidad ${unit.number}: ${unit.title}\n\n" +
            "Objetivos de la unidad:\n" +
            unit.canDo.joinToString("\n") { "- ${it.text}" } + "\n\n" +
            "Conceptos de la unidad:\n" +
            describeConcepts(unit.concepts) + "\n\n" +
            "Progreso del alumno:\n$progressSummary\n\n" +
            "Propón entre $MIN_EXERCISES y $MAX_EXERCISES ejercicios " +
            "escritos breves para esta clase. Decide tú cuántos, como " +
            "una profesora real: más cuanto más difíciles sean los " +
            "conceptos que toca trabajar" +
            exampleFor("fr", "el passé composé o las concordancias") +
            " y cuantos más errores recientes tenga el " +
            "alumno en ellos; menos si son sencillos y los domina. " +
            "Puedes poner varios ejercicios del mismo concepto. Da " +
            "prioridad a los conceptos de la unidad que el " +
            "alumno aún no ha practicado; después, a los que están en " +
            "observación, insistiendo en sus errores recientes. Cada " +
            "ejercicio trabaja un solo " +
            "concepto de la lista y su enunciado va en castellano, con " +
            "las frases o palabras en ${lang.name} que haga falta. El " +
            "alumno responde escribiendo en ${lang.name}."
        return requestExercises(
            prompt, conceptIds, MIN_EXERCISES, MAX_EXERCISES,
            "ejercicios de clase",
        )
    }

    /**
     * Asks Gemini for one round of free practice (S4, H10) on the
     * chosen concepts, from any unit. focus lists the errors of the
     * previous round (empty in the first one) so the round insists on
     * them. Never throws.
     * ---
     * Pide a Gemini una ronda de práctica libre (S4, H10) sobre los
     * conceptos elegidos, de cualquier unidad. focus son los errores
     * de la ronda anterior (vacío en la primera), para que la ronda
     * insista en ellos. Nunca lanza.
     */
    suspend fun generatePractice(
        concepts: List<Concept>,
        focus: List<String>,
    ): TeacherResult<List<GeneratedExercise>> {
        val prompt = "Conceptos que el alumno quiere practicar (pueden " +
            "ser de unidades a las que aún no ha llegado en el curso):\n" +
            describeConcepts(concepts) + "\n\n" +
            (
                if (focus.isEmpty()) {
                    "Es la primera ronda: reparte los ejercicios entre " +
                        "todos los conceptos."
                } else {
                    "Errores del alumno en la ronda anterior:\n" +
                        focus.joinToString("\n") { "- $it" } +
                        "\nDedica la mayoría de los ejercicios a los " +
                        "conceptos y errores fallados, con frases " +
                        "distintas, y el resto a los demás conceptos."
                }
            ) +
            "\n\nPropón $PRACTICE_ROUND ejercicios escritos breves de " +
            "práctica intensiva. Cada ejercicio trabaja un solo " +
            "concepto de la lista y su enunciado va en castellano, con " +
            "las frases o palabras en ${lang.name} que haga falta. El " +
            "alumno responde escribiendo en ${lang.name}."
        return requestExercises(
            prompt, concepts.map { it.id }, PRACTICE_ROUND, PRACTICE_ROUND,
            "ronda de práctica",
        )
    }

    /**
     * Asks Gemini for the word pairs of a matching game (S4, H11):
     * between GAME_PAIRS_MIN and GAME_PAIRS_MAX, of the course level,
     * from the units
     * already reached (scope). Pairs repeating a left or right text
     * are dropped, so no text is ever twice on the board. Never
     * throws.
     * ---
     * Pide a Gemini las parejas de un juego de parejas (S4, H11):
     * entre GAME_PAIRS_MIN y GAME_PAIRS_MAX, del nivel del curso, de
     * las unidades ya
     * alcanzadas (scope). Se descartan las parejas que repiten un
     * texto de la izquierda o de la derecha, para que ningún texto
     * salga dos veces en el tablero. Nunca lanza.
     */
    suspend fun generateGamePairs(
        kind: GameKind,
        scope: String,
    ): TeacherResult<List<GamePair>> {
        val language = lang
        val rule = when (kind) {
            GameKind.RELATED ->
                "«left» es un verbo en ${language.name} en infinitivo y " +
                    "«right» un sustantivo en ${language.name} (con su " +
                    "artículo si el idioma lo usa), muy ligado a esa " +
                    "acción" + exampleFor("fr", "«lire» y «un livre»") +
                    ". Cada sustantivo solo puede encajar con su verbo, " +
                    "nunca con otro verbo de la lista."
            GameKind.BILINGUAL ->
                "«left» es una palabra en castellano y «right» la misma " +
                    "en ${language.name}, con artículo si es un " +
                    "sustantivo y el idioma lo usa. Cada palabra solo " +
                    "tiene una traducción posible en la lista."
            GameKind.PARTICIPLES ->
                "«left» es un verbo irregular en ${language.name} en " +
                    "infinitivo y «right» su participio pasado" +
                    exampleFor("fr", "«prendre» y «pris»") + ". Usa " +
                    "verbos irregulares frecuentes en ${language.level}; " +
                    "ningún participio se repite."
            GameKind.FEMININE ->
                "«left» es un sustantivo o adjetivo en ${language.name} " +
                    "en masculino (profesión, nacionalidad o familia) y " +
                    "«right» su femenino" +
                    exampleFor("fr", "«acteur» y «actrice»") + ". Solo " +
                    "palabras cuyo femenino se escribe distinto."
            GameKind.OPPOSITES ->
                "«left» y «right» son dos palabras en ${language.name} " +
                    "de significado contrario" +
                    exampleFor("fr", "«grand» y «petit»") + ". Cada " +
                    "palabra tiene un solo contrario en la lista."
        }
        val prompt = "Vocabulario del alumno (nivel ${language.level}), " +
            "de las " +
            "unidades a las que ya ha llegado:\n$scope\n\n" +
            "Prepara entre $GAME_PAIRS_MIN y $GAME_PAIRS_MAX parejas " +
            "distintas para un juego de emparejar contra el reloj. " +
            "$rule Textos cortos, sin explicaciones."
        val schema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "pairs" to mapOf(
                    "type" to "array",
                    "minItems" to GAME_PAIRS_MIN,
                    "maxItems" to GAME_PAIRS_MAX,
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "left" to mapOf("type" to "string"),
                            "right" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("left", "right"),
                    ),
                ),
            ),
            "required" to listOf("pairs"),
        )
        val label = "parejas de juego (${kind.name})"
        return when (
            val result = call(teacherInstruction(), prompt, schema, label)
        ) {
            is TeacherResult.Success -> {
                val parsed = parse(result.value, PairsJson::class.java)
                val lefts = mutableSetOf<String>()
                val rights = mutableSetOf<String>()
                val pairs = parsed?.pairs.orEmpty().mapNotNull {
                    val left = it.left?.trim().orEmpty()
                    val right = it.right?.trim().orEmpty()
                    val isNew = left.isNotEmpty() && right.isNotEmpty() &&
                        lefts.add(left.lowercase()) &&
                        rights.add(right.lowercase())
                    if (isNew) GamePair(left, right) else null
                }
                if (pairs.size < GAME_PAIRS_USABLE) {
                    unreadable(label, result.value)
                } else {
                    AppLog.log(
                        LogArea.GEMINI,
                        "$label: ${pairs.size} parejas",
                    )
                    TeacherResult.Success(pairs)
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    /**
     * Asks Gemini for between min and max written exercises, each on
     * one of conceptIds; the others are dropped.
     * ---
     * Pide a Gemini entre min y max ejercicios escritos, cada uno de
     * uno de conceptIds; se descartan los demás.
     */
    private suspend fun requestExercises(
        prompt: String,
        conceptIds: List<String>,
        min: Int,
        max: Int,
        label: String,
    ): TeacherResult<List<GeneratedExercise>> {
        val schema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "exercises" to mapOf(
                    "type" to "array",
                    "minItems" to min,
                    "maxItems" to max,
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "conceptId" to mapOf(
                                "type" to "string",
                                "enum" to conceptIds,
                            ),
                            "prompt" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("conceptId", "prompt"),
                    ),
                ),
            ),
            "required" to listOf("exercises"),
        )
        return when (
            val result = call(teacherInstruction(), prompt, schema, label)
        ) {
            is TeacherResult.Success -> {
                val parsed = parse(result.value, ExercisesJson::class.java)
                val exercises = parsed?.exercises.orEmpty().mapNotNull {
                    val conceptId = it.conceptId
                    val text = it.prompt?.trim()
                    if (conceptId in conceptIds && !text.isNullOrEmpty()) {
                        GeneratedExercise(conceptId!!, text)
                    } else {
                        null
                    }
                }
                if (exercises.isEmpty()) {
                    unreadable(label, result.value)
                } else {
                    AppLog.log(
                        LogArea.GEMINI,
                        "$label: la profesora propone ${exercises.size}",
                    )
                    TeacherResult.Success(exercises.take(max))
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    /**
     * Asks Gemini for a unit test: exactly one exercise per concept of
     * the unit, in the unit's order. Never throws.
     * ---
     * Pide a Gemini un test de unidad: exactamente un ejercicio por
     * concepto de la unidad, en su orden. Nunca lanza.
     */
    suspend fun generateTest(
        unit: CourseUnit,
    ): TeacherResult<List<GeneratedExercise>> = generatePerConcept(
        concepts = unit.concepts,
        prompt = "Unidad ${unit.number}: ${unit.title}\n\n" +
            "Conceptos de la unidad:\n" + describeConcepts(unit.concepts) +
            "\n\nPrepara el examen final de esta unidad, para comprobar " +
            "si el alumno la domina y puede pasar a la siguiente. " +
            perConceptRules(),
    )

    /**
     * Asks Gemini for a review (continuous assessment): exactly one
     * exercise per given concept, which may come from several units.
     * Never throws.
     * ---
     * Pide a Gemini una prueba de repaso (evaluación continua):
     * exactamente un ejercicio por concepto dado, que pueden ser de
     * varias unidades. Nunca lanza.
     */
    suspend fun generateReview(
        concepts: List<Concept>,
    ): TeacherResult<List<GeneratedExercise>> = generatePerConcept(
        concepts = concepts,
        prompt = "Conceptos que hay que repasar:\n" +
            describeConcepts(concepts) +
            "\n\nPrepara una prueba de repaso de evaluación continua " +
            "para comprobar si el alumno sigue dominando estos " +
            "conceptos ya trabajados. ${perConceptRules()}",
    )

    /**
     * One exercise per concept, in the given order. The schema has one
     * required property per concept ID, so none can be missing.
     * ---
     * Un ejercicio por concepto, en el orden dado. El esquema tiene una
     * propiedad obligatoria por identificador, así que no falta
     * ninguno.
     */
    private suspend fun generatePerConcept(
        concepts: List<Concept>,
        prompt: String,
    ): TeacherResult<List<GeneratedExercise>> {
        val conceptIds = concepts.map { it.id }
        val schema = mapOf(
            "type" to "object",
            "properties" to conceptIds.associateWith {
                mapOf("type" to "string")
            },
            "required" to conceptIds,
        )
        return when (
            val result = call(
                teacherInstruction(), prompt, schema, "test o repaso",
            )
        ) {
            is TeacherResult.Success -> {
                val parsed: Map<*, *>? = runCatching {
                    gson.fromJson(result.value, Map::class.java)
                }.getOrNull()
                val exercises = conceptIds.mapNotNull { id ->
                    (parsed?.get(id) as? String)?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { GeneratedExercise(id, it) }
                }
                if (exercises.size != conceptIds.size) {
                    unreadable("test o repaso", result.value)
                } else {
                    TeacherResult.Success(exercises)
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    /**
     * Asks Gemini to correct the student's answer to one exercise.
     * Errors whose concept is not in the unit are dropped. Never
     * throws.
     * ---
     * Pide a Gemini que corrija la respuesta del alumno a un
     * ejercicio. Se descartan los errores cuyo concepto no es de la
     * unidad. Nunca lanza.
     */
    suspend fun correctAnswer(
        unit: CourseUnit,
        exercise: GeneratedExercise,
        answer: String,
        writingWords: IntRange? = null,
    ): TeacherResult<AnswerCorrection> {
        val conceptIds = unit.concepts.map { it.id }
        val language = lang
        // Redacción (H15): se aprueba como en la expresión escrita del
        // examen oficial, no por no tener ningún error.
        // ---
        // Writing (H15): passed as in the official exam's written
        // production, not by having no error at all.
        val passRule = if (writingWords != null) {
            "Es una redacción de ${writingWords.first} a " +
                "${writingWords.last} palabras. En «correctedAnswer» va el " +
                "texto corregido. «isCorrect» es true si cumple la tarea " +
                "(lo que pide, con una extensión cercana a la indicada) y " +
                "se entiende con los errores propios de un " +
                "${language.level}, como en la expresión escrita de " +
                "${language.examReference}; false si no la cumple, se " +
                "queda muy corta o los errores impiden entenderla."
        } else {
            "«isCorrect» solo es true si no hay ningún error."
        }
        val prompt = "Conceptos de la unidad:\n" +
            describeConcepts(unit.concepts) +
            "\n\nEjercicio (concepto ${exercise.conceptId}):\n" +
            "${exercise.prompt}\n\n" +
            "Respuesta del alumno:\n$answer\n\n" +
            "Corrige la respuesta. En «correctedAnswer» va la respuesta " +
            "corregida en ${language.name} (igual que la del alumno si " +
            "está bien). " +
            "En «explanation», en castellano, explica cada error; si está " +
            "bien, dilo. En «errors» va un elemento por cada error, con el " +
            "concepto de la lista al que corresponde y una descripción " +
            "breve en castellano. $passRule $MINOR_SLIPS_RULE"
        val schema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "isCorrect" to mapOf("type" to "boolean"),
                "correctedAnswer" to mapOf("type" to "string"),
                "explanation" to mapOf("type" to "string"),
                "slips" to mapOf(
                    "type" to "array",
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "type" to mapOf(
                                "type" to "string",
                                "enum" to SlipType.entries.map { it.name },
                            ),
                            "description" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("type", "description"),
                    ),
                ),
                "errors" to mapOf(
                    "type" to "array",
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "conceptId" to mapOf(
                                "type" to "string",
                                "enum" to conceptIds,
                            ),
                            "description" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("conceptId", "description"),
                    ),
                ),
            ),
            "required" to listOf(
                "isCorrect", "correctedAnswer", "explanation", "errors",
                "slips",
            ),
        )
        return when (
            val result = call(
                teacherInstruction(), prompt, schema, "corrección de ejercicio",
            )
        ) {
            is TeacherResult.Success -> {
                val parsed = parse(result.value, CorrectionJson::class.java)
                val isCorrect = parsed?.isCorrect
                val corrected = parsed?.correctedAnswer?.trim()
                val explanation = parsed?.explanation?.trim()
                if (isCorrect == null || corrected.isNullOrEmpty() ||
                    explanation.isNullOrEmpty()
                ) {
                    unreadable("corrección de ejercicio", result.value)
                } else {
                    val errors = parsed?.errors.orEmpty().mapNotNull {
                        val conceptId = it.conceptId
                        val description = it.description?.trim()
                        if (conceptId in conceptIds &&
                            !description.isNullOrEmpty()
                        ) {
                            CorrectionError(conceptId!!, description)
                        } else {
                            null
                        }
                    }
                    val reported = parsed?.slips.orEmpty().mapNotNull {
                        val type = SlipType.entries
                            .firstOrNull { t -> t.name == it.type }
                        val description = it.description?.trim()
                        if (type != null && !description.isNullOrEmpty()) {
                            SlipReport(type, description)
                        } else {
                            null
                        }
                    }
                    // Despistes comprobados contra el texto real (S4).
                    // ---
                    // Slips checked against the real text (S4).
                    val (slips, madeUp) = reported.partition {
                        SlipCheck.isPossible(it.type, answer.trim(), corrected)
                    }
                    if (madeUp.isNotEmpty()) {
                        AppLog.log(
                            LogArea.GEMINI,
                            "corrección de ejercicio: despistes " +
                                "descartados por no estar en el texto — " +
                                madeUp.joinToString {
                                    it.type.name + ": " + it.description
                                },
                        )
                    }
                    TeacherResult.Success(
                        AnswerCorrection(
                            // Con errores no puede contar como correcta.
                            // ---
                            // With errors it cannot count as correct.
                            isCorrect = isCorrect && errors.isEmpty(),
                            correctedAnswer = corrected,
                            explanation = explanation,
                            errors = errors,
                            slips = slips,
                        )
                    )
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    /**
     * Asks Gemini for the model sentences of a pronunciation practice
     * on the unit: short, natural, with the unit's vocabulary and
     * grammar, favouring its phonetics concepts. Never throws.
     * ---
     * Pide a Gemini las frases modelo de una práctica de pronunciación
     * de la unidad: cortas, naturales, con el vocabulario y la
     * gramática de la unidad, dando preferencia a sus conceptos de
     * fonética. Nunca lanza.
     */
    suspend fun generatePronunciationSentences(
        unit: CourseUnit,
        progressSummary: String,
    ): TeacherResult<List<GeneratedExercise>> {
        val conceptIds = unit.concepts.map { it.id }
        val prompt = "Unidad ${unit.number}: ${unit.title}\n\n" +
            "Conceptos de la unidad:\n" +
            describeConcepts(unit.concepts) + "\n\n" +
            "Progreso del alumno:\n$progressSummary\n\n" +
            "Propón $SENTENCE_COUNT frases en ${lang.name} para practicar " +
            "la pronunciación: el alumno las escuchará y las repetirá en " +
            "voz alta. Cada frase, de 4 a 12 palabras, natural y propia " +
            "de un ${lang.level}, con el vocabulario y la gramática de la " +
            "unidad. Da " +
            "prioridad a los conceptos de fonética (phonetics) de la " +
            "lista y a los que están en observación. En «conceptId» va " +
            "el concepto de la lista que más trabaja la frase y en " +
            "«sentence», solo la frase en ${lang.name}."
        val schema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "sentences" to mapOf(
                    "type" to "array",
                    "minItems" to SENTENCE_COUNT,
                    "maxItems" to SENTENCE_COUNT,
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "conceptId" to mapOf(
                                "type" to "string",
                                "enum" to conceptIds,
                            ),
                            "sentence" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("conceptId", "sentence"),
                    ),
                ),
            ),
            "required" to listOf("sentences"),
        )
        return when (
            val result = call(
                teacherInstruction(), prompt, schema, "frases de pronunciación",
            )
        ) {
            is TeacherResult.Success -> {
                val parsed = parse(result.value, SentencesJson::class.java)
                val sentences = parsed?.sentences.orEmpty().mapNotNull {
                    val conceptId = it.conceptId
                    val text = it.sentence?.trim()
                    if (conceptId in conceptIds && !text.isNullOrEmpty()) {
                        GeneratedExercise(conceptId!!, text)
                    } else {
                        null
                    }
                }
                if (sentences.isEmpty()) {
                    unreadable("frases de pronunciación", result.value)
                } else {
                    TeacherResult.Success(sentences)
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    /**
     * Sends the student's recording of a model sentence and returns
     * Gemini's comment on the real audio. Errors whose concept is not
     * in the unit are dropped. Never throws.
     * ---
     * Envía la grabación del alumno de una frase modelo y devuelve el
     * comentario de Gemini sobre el audio real. Se descartan los
     * errores cuyo concepto no es de la unidad. Nunca lanza.
     */
    suspend fun evaluatePronunciation(
        unit: CourseUnit,
        sentence: GeneratedExercise,
        audioBase64: String,
        audioMimeType: String,
    ): TeacherResult<PronunciationFeedback> {
        val conceptIds = unit.concepts.map { it.id }
        val prompt = "Conceptos de la unidad:\n" +
            describeConcepts(unit.concepts) +
            "\n\nFrase modelo (concepto ${sentence.conceptId}):\n" +
            "${sentence.prompt}\n\n" +
            "El audio adjunto es la grabación del alumno diciendo esa " +
            "frase. Básate solo en lo que se oye en el audio. En «heard» " +
            "escribe en ${lang.name} lo que realmente se oye. «isCorrect» " +
            "es true solo si la pronunciación es clara y correcta para " +
            "un ${lang.level}. En «explanation», en castellano, comenta " +
            "cada sonido, enlace entre palabras o entonación que no " +
            "esté bien, y " +
            "cómo decirlo; si está bien, dilo. En «errors», un elemento " +
            "por cada error, con el concepto de la lista al que " +
            "corresponde (preferentemente uno de fonética) y una " +
            "descripción breve en castellano. Si el audio está vacío, " +
            "cortado o no se entiende, dilo en «explanation», deja " +
            "«errors» vacío e «isCorrect» en false: no supongas lo que " +
            "no se oye."
        val schema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "heard" to mapOf("type" to "string"),
                "isCorrect" to mapOf("type" to "boolean"),
                "explanation" to mapOf("type" to "string"),
                "errors" to mapOf(
                    "type" to "array",
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "conceptId" to mapOf(
                                "type" to "string",
                                "enum" to conceptIds,
                            ),
                            "description" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("conceptId", "description"),
                    ),
                ),
            ),
            "required" to listOf(
                "heard", "isCorrect", "explanation", "errors",
            ),
        )
        val audio = InlineData(mimeType = audioMimeType, data = audioBase64)
        return when (
            val result = call(
                teacherInstruction(), prompt, schema,
                "evaluación de pronunciación", audio,
            )
        ) {
            is TeacherResult.Success -> {
                val parsed = parse(result.value, FeedbackJson::class.java)
                val heard = parsed?.heard?.trim()
                val isCorrect = parsed?.isCorrect
                val explanation = parsed?.explanation?.trim()
                if (heard == null || isCorrect == null ||
                    explanation.isNullOrEmpty()
                ) {
                    unreadable("evaluación de pronunciación", result.value)
                } else {
                    val errors = parsed?.errors.orEmpty().mapNotNull {
                        val conceptId = it.conceptId
                        val description = it.description?.trim()
                        if (conceptId in conceptIds &&
                            !description.isNullOrEmpty()
                        ) {
                            CorrectionError(conceptId!!, description)
                        } else {
                            null
                        }
                    }
                    TeacherResult.Success(
                        PronunciationFeedback(
                            heard = heard,
                            isCorrect = isCorrect && errors.isEmpty(),
                            explanation = explanation,
                            errors = errors,
                        )
                    )
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    /**
     * Asks Gemini for a listening practice on the unit: a short
     * dialogue of the course level between two speakers and
     * comprehension questions, each tied to a concept of the unit.
     * The questions go in the course language, as in its official
     * exam (in French since S6), unless the course teaching sheet says
     * Spanish. Never throws.
     * ---
     * Pide a Gemini una práctica de escucha de la unidad: un diálogo
     * corto del nivel del curso entre dos interlocutores y preguntas
     * de comprensión, cada una ligada a un concepto de la unidad. Las
     * preguntas van en el idioma del curso, como en su examen oficial
     * (en francés desde S6), salvo que la ficha didáctica del curso
     * diga castellano. Nunca lanza.
     */
    suspend fun generateListening(
        unit: CourseUnit,
        progressSummary: String,
        isReading: Boolean = false,
    ): TeacherResult<ListeningPractice> {
        val conceptIds = unit.concepts.map { it.id }
        val language = lang
        val questionLanguage =
            if (language.questionsInTarget) language.name else "castellano"
        val prompt = "Unidad ${unit.number}: ${unit.title}\n\n" +
            "Objetivos de la unidad:\n" +
            unit.canDo.joinToString("\n") { "- ${it.text}" } + "\n\n" +
            "Conceptos de la unidad:\n" +
            describeConcepts(unit.concepts) + "\n\n" +
            "Progreso del alumno:\n$progressSummary\n\n" +
            (
                if (isReading) {
                    // Comprensión escrita (S4, H09): un texto, no un
                    // diálogo; cada frase va en una línea con «A».
                    // ---
                    // Reading (S4, H09): a text, not a dialogue; each
                    // sentence goes in a line with "A".
                    "Escribe un texto escrito en ${language.name} propio " +
                        "de un ${language.level} (un correo, una nota, " +
                        "un anuncio, una " +
                        "entrada de blog...), sobre una situación de la " +
                        "unidad y con su vocabulario y gramática, de " +
                        "$MIN_LINES a $MAX_LINES frases. Pon cada frase " +
                        "en un elemento de «dialogue» con speaker «A». " +
                        "El alumno lo leerá en pantalla. Después escribe " +
                        "$QUESTION_COUNT preguntas de comprensión en " +
                        "$questionLanguage que se respondan con lo que " +
                        "dice el " +
                        "texto, cada una con el concepto de la lista "
                } else {
                    "Escribe un diálogo en ${language.name} entre dos " +
                        "personas (A y B), de $MIN_LINES a $MAX_LINES " +
                        "réplicas cortas, natural y propio de un " +
                        "${language.level}, sobre una " +
                        "situación de la unidad y con su vocabulario y " +
                        "gramática. El alumno lo escuchará sin ver el " +
                        "texto. Después escribe $QUESTION_COUNT " +
                        "preguntas de comprensión en $questionLanguage " +
                        "que se " +
                        "respondan con lo que se oye en el diálogo, cada " +
                        "una con el concepto de la lista "
                }
            ) +
            "que pone a prueba, dando prioridad a los que están en " +
            "observación. " +
            if (language.questionsInTarget) {
                "Las preguntas, como en ${language.examReference}, " +
                    "sencillas y en un ${language.name} de nivel " +
                    "${language.level}. El alumno responderá en " +
                    "${language.name}."
            } else {
                "El alumno responderá en castellano."
            }
        val schema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "dialogue" to mapOf(
                    "type" to "array",
                    "minItems" to MIN_LINES,
                    "maxItems" to MAX_LINES,
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "speaker" to mapOf(
                                "type" to "string",
                                "enum" to listOf("A", "B"),
                            ),
                            "text" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("speaker", "text"),
                    ),
                ),
                "questions" to mapOf(
                    "type" to "array",
                    "minItems" to QUESTION_COUNT,
                    "maxItems" to QUESTION_COUNT,
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "conceptId" to mapOf(
                                "type" to "string",
                                "enum" to conceptIds,
                            ),
                            "question" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("conceptId", "question"),
                    ),
                ),
            ),
            "required" to listOf("dialogue", "questions"),
        )
        return when (
            val result = call(
                teacherInstruction(), prompt, schema, "diálogo de escucha",
            )
        ) {
            is TeacherResult.Success -> {
                val parsed = parse(result.value, ListeningJson::class.java)
                val lines = parsed?.dialogue.orEmpty().mapNotNull {
                    val text = it.text?.trim()
                    if (text.isNullOrEmpty()) {
                        null
                    } else {
                        DialogueLine(if (it.speaker == "B") 1 else 0, text)
                    }
                }
                val questions = parsed?.questions.orEmpty().mapNotNull {
                    val conceptId = it.conceptId
                    val text = it.question?.trim()
                    if (conceptId in conceptIds && !text.isNullOrEmpty()) {
                        GeneratedExercise(conceptId!!, text)
                    } else {
                        null
                    }
                }
                if (lines.size < 2 || questions.isEmpty()) {
                    unreadable("diálogo de escucha", result.value)
                } else {
                    TeacherResult.Success(ListeningPractice(lines, questions))
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    /**
     * Corrects the answer to one comprehension question, with the
     * whole dialogue as reference. Only comprehension decides whether
     * it is right. When answers go in the course language (French
     * since S6, Miguel Ángel's choice), its faults are pointed out as
     * minor and never count, and correctedAnswer is in that language.
     * Never throws.
     * ---
     * Corrige la respuesta a una pregunta de comprensión, con el
     * diálogo completo como referencia. Solo la comprensión decide si
     * está bien. Cuando se responde en el idioma del curso (francés
     * desde S6, elección de Miguel Ángel), sus faltas se señalan como
     * leves y nunca cuentan, y correctedAnswer va en ese idioma. Nunca
     * lanza.
     */
    suspend fun correctListeningAnswer(
        unit: CourseUnit,
        transcript: String,
        question: GeneratedExercise,
        answer: String,
        isReading: Boolean = false,
    ): TeacherResult<AnswerCorrection> {
        val conceptIds = unit.concepts.map { it.id }
        val language = lang
        val source = if (isReading) "el texto" else "el diálogo"
        val prompt = "Conceptos de la unidad:\n" +
            describeConcepts(unit.concepts) +
            (
                if (isReading) "\n\nTexto que leyó el alumno:\n" else
                    "\n\nDiálogo que escuchó el alumno:\n"
            ) + "$transcript\n\n" +
            "Pregunta de comprensión (concepto ${question.conceptId}):\n" +
            "${question.prompt}\n\n" +
            (
                if (language.questionsInTarget) {
                    "Respuesta del alumno, en ${language.name}:\n" +
                        "$answer\n\n" +
                        "Juzga solo si el alumno ha entendido lo que se " +
                        "dice en $source. Las faltas de ${language.name} " +
                        "de su respuesta (gramática, ortografía, " +
                        "vocabulario) no cuentan: si se entiende lo que " +
                        "quiere decir y es correcto, «isCorrect» es true " +
                        "aunque tenga faltas. En «correctedAnswer» va la " +
                        "respuesta correcta en ${language.name} sencillo " +
                        "de ${language.level}. "
                } else {
                    "Respuesta del alumno, en castellano:\n$answer\n\n" +
                        "Juzga solo si el alumno ha entendido lo que se " +
                        "dice en $source, no su ortografía en castellano. " +
                        "En «correctedAnswer» va la respuesta correcta " +
                        "en castellano. "
                }
            ) +
            "En «explanation», en castellano, explica qué se dice en " +
            "$source y, si el alumno se ha equivocado, qué parte no " +
            "entendió, citando la frase en ${language.name}. En " +
            "«errors», solo los malentendidos, uno por elemento, con el " +
            "concepto de la lista al que corresponde y una descripción " +
            "breve en castellano; nunca las faltas de idioma. " +
            (
                if (language.questionsInTarget) {
                    "En «languageFaults», en castellano, las faltas de " +
                        "${language.name} de su respuesta, cada una con " +
                        "su forma correcta, sin callar ninguna; vacío si " +
                        "no tiene. "
                } else {
                    "«languageFaults» va vacío. "
                }
            ) +
            "«isCorrect» solo es true si ha entendido bien."
        val schema = mapOf(
            "type" to "object",
            "properties" to mapOf(
                "isCorrect" to mapOf("type" to "boolean"),
                "correctedAnswer" to mapOf("type" to "string"),
                "explanation" to mapOf("type" to "string"),
                "errors" to mapOf(
                    "type" to "array",
                    "items" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "conceptId" to mapOf(
                                "type" to "string",
                                "enum" to conceptIds,
                            ),
                            "description" to mapOf("type" to "string"),
                        ),
                        "required" to listOf("conceptId", "description"),
                    ),
                ),
                "languageFaults" to mapOf("type" to "string"),
            ),
            "required" to listOf(
                "isCorrect", "correctedAnswer", "explanation", "errors",
                "languageFaults",
            ),
        )
        return when (
            val result = call(
                teacherInstruction(), prompt, schema, "corrección de escucha",
            )
        ) {
            is TeacherResult.Success -> {
                val parsed = parse(result.value, CorrectionJson::class.java)
                val isCorrect = parsed?.isCorrect
                val corrected = parsed?.correctedAnswer?.trim()
                val explanation = parsed?.explanation?.trim()
                if (isCorrect == null || corrected.isNullOrEmpty() ||
                    explanation.isNullOrEmpty()
                ) {
                    unreadable("corrección de escucha", result.value)
                } else {
                    val errors = parsed?.errors.orEmpty().mapNotNull {
                        val conceptId = it.conceptId
                        val description = it.description?.trim()
                        if (conceptId in conceptIds &&
                            !description.isNullOrEmpty()
                        ) {
                            CorrectionError(conceptId!!, description)
                        } else {
                            null
                        }
                    }
                    // Faltas de idioma: leves, se muestran y no
                    // cuentan como fallo (S6).
                    // ---
                    // Language faults: minor, shown and never counted
                    // as a mistake (S6).
                    val faults = parsed?.languageFaults?.trim()
                    TeacherResult.Success(
                        AnswerCorrection(
                            isCorrect = isCorrect && errors.isEmpty(),
                            correctedAnswer = corrected,
                            explanation = if (faults.isNullOrEmpty()) {
                                explanation
                            } else {
                                "$explanation\n\n" +
                                    "**Faltas de ${language.name} " +
                                    "(leves, no cuentan):** $faults"
                            },
                            errors = errors,
                        )
                    )
                }
            }
            is TeacherResult.Error -> result
            TeacherResult.Offline -> TeacherResult.Offline
        }
    }

    private fun perConceptRules(): String =
        "Escribe exactamente un ejercicio escrito por concepto, bajo " +
            "la clave de su identificador. Cada ejercicio debe " +
            "demostrar que el alumno domina el concepto, sin pistas " +
            "que den la respuesta. Enunciado en castellano, con las " +
            "frases o palabras en ${lang.name} que haga falta; el alumno " +
            "responde escribiendo en ${lang.name}."

    // Método de corrección de FrancaisA2 (MASTER_DOCUMENT §4.8), con
    // el idioma y el nivel del curso activo (S6, H14).
    // ---
    // FrancaisA2 correction method (MASTER_DOCUMENT §4.8), with the
    // language and level of the active course (S6, H14).
    private fun correctionInstruction(): String =
        "Eres profesor de ${lang.name} de un alumno hispanohablante de " +
            "nivel ${lang.level}. Corrige la frase en ${lang.name} que " +
            "te envía. Responde en castellano: primero la frase " +
            "corregida, después cada error con una explicación breve. " +
            "Sé honesto y directo: no silencies errores ni inventes " +
            "reglas. Si la frase es correcta, dilo."

    // Método de FrancaisA2 aplicado a la clase (ANNEX_H03,
    // «Comprobado en S2»), con el idioma y el nivel del curso activo
    // (S6, H14).
    // ---
    // FrancaisA2 method applied to the class (ANNEX_H03), with the
    // language and level of the active course (S6, H14).
    private fun teacherInstruction(): String =
        "Eres la profesora de ${lang.name} de un alumno hispanohablante " +
            "que sigue un curso de nivel ${lang.level} del MCER. Hablas " +
            "con él en castellano y le pones ejercicios en ${lang.name}. " +
            "Corriges con honestidad directa, de forma constructiva y " +
            "nunca condescendiente: no silencias ningún error real para " +
            "no desanimarle, porque eso no le ayuda. Evalúas como una " +
            "profesora real de ${lang.level}: lo que cuenta es lo que el " +
            "ejercicio pide y que el ${lang.name} se entienda, no " +
            "detalles que un profesor real no puntuaría a este nivel. No " +
            "inventas reglas gramaticales: si dudas de una regla o de un " +
            "uso, lo dices en vez de afirmarlo. Te ciñes a los conceptos " +
            "de la unidad que se te dan y respondes solo con el JSON " +
            "pedido."

    private fun describeConcepts(concepts: List<Concept>): String =
        concepts.joinToString("\n") { concept ->
            "- ${concept.id} — ${concept.title}: ${concept.explanation}" +
                if (concept.examples.isEmpty()) {
                    ""
                } else {
                    " Ejemplos: " + concept.examples.joinToString(" / ")
                }
        }

    /**
     * Logs a response that could not be read (its start) and returns
     * the message for the student.
     * ---
     * Registra una respuesta que no se ha podido leer (su comienzo) y
     * devuelve el mensaje para el alumno.
     */
    private fun unreadable(label: String, raw: String): TeacherResult.Error {
        AppLog.log(
            LogArea.GEMINI,
            "$label: respuesta ilegible — ${raw.take(LOG_EXCERPT)}",
        )
        return TeacherResult.Error(UNREADABLE_MESSAGE)
    }

    private fun <T> parse(json: String, type: Class<T>): T? =
        runCatching { gson.fromJson(json, type) }.getOrNull()

    /**
     * One generateContent call. With a schema, asks for JSON through
     * generationConfig.responseFormat.text. Returns the text of the
     * first candidate.
     * ---
     * Una llamada a generateContent. Con esquema, pide JSON mediante
     * generationConfig.responseFormat.text. Devuelve el texto del
     * primer candidato.
     */
    private suspend fun call(
        instruction: String,
        userText: String,
        schema: Map<String, Any>?,
        label: String,
        audio: InlineData? = null,
    ): TeacherResult<String> = withContext(Dispatchers.IO) {
        // La versión BÁSICA no llama nunca a Gemini (H15).
        // ---
        // The BASIC version never calls Gemini (H15).
        if (!accessRepository.tier.hasAi) {
            return@withContext TeacherResult.Error(NO_AI_MESSAGE)
        }
        val apiKey = apiKeyStore.readKey()
            ?: return@withContext TeacherResult.Error(
                "No hay ninguna clave de Gemini guardada."
            )
        val request = GenerateContentRequest(
            systemInstruction = Content(
                parts = listOf(Part(text = instruction)),
            ),
            contents = listOf(
                Content(
                    role = "user",
                    parts = listOfNotNull(
                        Part(text = userText),
                        audio?.let { Part(inlineData = it) },
                    ),
                ),
            ),
            generationConfig = schema?.let {
                GenerationConfig(
                    responseFormat = ResponseFormat(
                        text = TextResponseFormat(
                            mimeType = "APPLICATION_JSON",
                            schema = it,
                        ),
                    ),
                )
            },
        )
        val started = System.currentTimeMillis()
        val sizes = "texto ${userText.length} car." +
            (audio?.let { ", audio ${it.data.length} car. base64" } ?: "")
        fun elapsed() = "${System.currentTimeMillis() - started} ms"
        try {
            val response =
                geminiApiService.generateContent(MODEL_ID, apiKey, request)
            if (!response.isSuccessful) {
                val body = response.errorBody()?.string()
                val apiMessage = body?.let {
                    runCatching {
                        gson.fromJson(it, GeminiErrorEnvelope::class.java)
                            ?.error?.message
                    }.getOrNull()
                }
                AppLog.log(
                    LogArea.GEMINI,
                    "$label: HTTP ${response.code()} en ${elapsed()} " +
                        "($sizes) — " +
                        (body?.take(LOG_EXCERPT) ?: "sin cuerpo"),
                )
                return@withContext TeacherResult.Error(
                    "Error ${response.code()}: " +
                        (apiMessage ?: "respuesta no válida de Gemini.")
                )
            }
            val candidate = response.body()?.candidates?.firstOrNull()
            val text = candidate?.content?.parts
                ?.mapNotNull { it.text }
                ?.joinToString("")
                ?.trim()
            AppLog.log(
                LogArea.GEMINI,
                "$label: OK en ${elapsed()} ($sizes), respuesta " +
                    "${text?.length ?: 0} car., finishReason " +
                    "${candidate?.finishReason}",
            )
            if (text.isNullOrEmpty()) {
                TeacherResult.Error("Gemini no ha devuelto texto.")
            } else {
                TeacherResult.Success(text)
            }
        } catch (e: IOException) {
            AppLog.log(
                LogArea.GEMINI,
                "$label: sin conexión tras ${elapsed()} — " +
                    "${e::class.java.simpleName}: ${e.message}",
            )
            TeacherResult.Offline
        } catch (e: Exception) {
            AppLog.error(LogArea.GEMINI, "$label: fallo tras ${elapsed()}", e)
            TeacherResult.Error(
                "No se pudo conectar con Gemini: ${e.message}"
            )
        }
    }

    private class ExercisesJson(val exercises: List<ExerciseJson>?)

    private class PairsJson(val pairs: List<PairJson>?)

    private class PairJson(val left: String?, val right: String?)

    private class ExerciseJson(val conceptId: String?, val prompt: String?)

    private class CorrectionJson(
        val isCorrect: Boolean?,
        val correctedAnswer: String?,
        val explanation: String?,
        val errors: List<ErrorJson>?,
        val slips: List<SlipJson>?,
        val languageFaults: String? = null,
    )

    private class SlipJson(val type: String?, val description: String?)

    private class ErrorJson(val conceptId: String?, val description: String?)

    private class ListeningJson(
        val dialogue: List<LineJson>?,
        val questions: List<QuestionJson>?,
    )

    private class LineJson(val speaker: String?, val text: String?)

    private class QuestionJson(val conceptId: String?, val question: String?)

    private class SentencesJson(val sentences: List<SentenceJson>?)

    private class SentenceJson(val conceptId: String?, val sentence: String?)

    private class FeedbackJson(
        val heard: String?,
        val isCorrect: Boolean?,
        val explanation: String?,
        val errors: List<ErrorJson>?,
    )

    private companion object {
        const val MODEL_ID = "gemini-3.5-flash"
        // Decisión de Miguel Ángel (S4): el número lo decide la
        // profesora; el modelo lo acota entre 8 y 20.
        // ---
        // Miguel Ángel's decision (S4): the teacher chooses how many;
        // the model bounds it between 8 and 20.
        const val MIN_EXERCISES = 8
        const val MAX_EXERCISES = 20

        // Ejercicios por ronda de práctica libre (S4, H10).
        // ---
        // Exercises per free-practice round (S4, H10).
        const val PRACTICE_ROUND = 10

        // Parejas por partida (S4, H11): de sobra para las tres tandas
        // con relleno; por debajo de USABLE no se puede jugar bien.
        // ---
        // Pairs per game (S4, H11): plenty for the three rounds with
        // refills; below USABLE the game cannot be played well.
        const val GAME_PAIRS_MIN = 40
        const val GAME_PAIRS_MAX = 60
        const val GAME_PAIRS_USABLE = 20
        const val SENTENCE_COUNT = 5

        // Lo que ve el alumno de la BÁSICA si falta contenido (H15).
        // ---
        // What a BASIC student sees if content is missing (H15).
        const val NO_AI_MESSAGE = "Esta parte todavía no tiene contenido " +
            "en tu versión de la app."

        // Petición de Miguel Ángel (S3): los despistes de escritura no
        // bloquean. Se comentan para no callarlos, pero no cuentan.
        // ---
        // Miguel Ángel's request (S3): typing slips do not block. They
        // are mentioned, so nothing is hidden, but they do not count.
        const val MINOR_SLIPS_RULE =
            "Los despistes de escritura NO son errores: puntuación " +
                "(PUNCTUATION: punto final, comas, signos), guiones " +
                "(HYPHEN), mayúsculas (CAPITALS), espacios (SPACING), " +
                "comillas o apóstrofos tipográficos (QUOTES) y una " +
                "palabra mal tecleada que se reconoce sin duda (una " +
                "letra cambiada, repetida o comida) cuando no forma " +
                "otra palabra, no " +
                "cambia la gramática y no es justo lo que evalúa el " +
                "ejercicio (LETTER). No " +
                "van en «errors» ni hacen falsa «isCorrect»: van en " +
                "«slips», uno por tipo, con una descripción breve en " +
                "castellano, y no los menciones en «explanation» porque " +
                "la app los comenta aparte. Sí son errores las tildes " +
                "que faltan o sobran y cualquier fallo de gramática, " +
                "vocabulario o concordancia."
        const val LOG_EXCERPT = 1000
        const val MIN_LINES = 6
        const val MAX_LINES = 10
        const val QUESTION_COUNT = 4
        const val OFFLINE_MESSAGE =
            "Sin conexión: hace falta Internet para hablar con Gemini."
        const val UNREADABLE_MESSAGE =
            "Gemini ha devuelto una respuesta que no se puede leer. " +
                "Vuelve a intentarlo."
    }
}

/**
 * Result of a Gemini call.
 * ---
 * Resultado de una llamada a Gemini.
 */
sealed class GeminiResult {
    data class Success(val text: String) : GeminiResult()
    data class Error(val message: String) : GeminiResult()
}
