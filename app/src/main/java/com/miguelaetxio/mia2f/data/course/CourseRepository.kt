package com.miguelaetxio.mia2f.data.course

import android.content.Context
import com.google.gson.Gson
import com.miguelaetxio.mia2f.data.content.ContentRepository
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the catalogue of miCursos and the student's active course on
 * disk, and refreshes them when the published version is newer. Works
 * offline with the cached copies. Each course is cached in its own
 * file; the active one is remembered (fr-a2 by default, S6, H14).
 * ---
 * Guarda en disco el catálogo de miCursos y el curso activo del
 * alumno, y los renueva cuando la versión publicada es más nueva.
 * Funciona sin conexión con las copias guardadas. Cada curso se guarda
 * en su propio archivo; se recuerda el activo (fr-a2 por defecto, S6,
 * H14).
 */
@Singleton
class CourseRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val courseApiService: CourseApiService,
    private val contentRepository: ContentRepository,
) {

    private val gson = Gson()
    private val cacheDir = File(context.filesDir, "courses").apply { mkdirs() }
    private val indexFile = File(cacheDir, INDEX_FILE_NAME)
    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _activeCourseId = MutableStateFlow(
        prefs.getString(KEY_ACTIVE, null) ?: DEFAULT_COURSE_ID
    )

    /**
     * Id of the course the student is following.
     * ---
     * Id del curso que sigue el alumno.
     */
    val activeCourseId: StateFlow<String> = _activeCourseId.asStateFlow()

    private val _catalog = MutableStateFlow(readIndex())

    /**
     * Courses published in miCursos (last known list; empty if it has
     * never been downloaded).
     * ---
     * Cursos publicados en miCursos (última lista conocida; vacía si
     * nunca se ha descargado).
     */
    val catalog: StateFlow<List<CourseEntry>> = _catalog.asStateFlow()

    private val _course = MutableStateFlow(readCourse(_activeCourseId.value))

    /**
     * Cached active course, or null if it has never been downloaded.
     * ---
     * Curso activo guardado, o null si nunca se ha descargado.
     */
    val course: StateFlow<Course?> = _course.asStateFlow()

    /**
     * Makes another course of the catalogue the active one and
     * downloads it if needed. Progress of each course is kept apart.
     * Never throws.
     * ---
     * Pasa a ser activo otro curso del catálogo y lo descarga si hace
     * falta. El progreso de cada curso se guarda por separado. Nunca
     * lanza.
     */
    suspend fun selectCourse(courseId: String): RefreshResult {
        if (courseId == _activeCourseId.value) return RefreshResult.UpToDate
        prefs.edit().putString(KEY_ACTIVE, courseId).apply()
        _activeCourseId.value = courseId
        _course.value = withContext(Dispatchers.IO) { readCourse(courseId) }
        AppLog.log(LogArea.APP, "Curso activo: $courseId")
        return refresh()
    }

    /**
     * Downloads the catalogue and the active course if the published
     * version is newer than the cached one, and then its unit content
     * (H15). Never throws; returns a Spanish message on failure.
     * ---
     * Descarga el catálogo y el curso activo si la versión publicada
     * es más nueva que la guardada, y después su contenido por unidad
     * (H15). Nunca lanza; devuelve un mensaje en castellano si falla.
     */
    suspend fun refresh(): RefreshResult {
        val result = refreshCourse()
        _course.value?.let { contentRepository.syncAll(it) }
        return result
    }

    private suspend fun refreshCourse(): RefreshResult =
        withContext(Dispatchers.IO) {
            val courseId = _activeCourseId.value
            try {
                val indexJson = courseApiService.getIndexFile().string()
                val index = gson.fromJson(indexJson, CourseIndex::class.java)
                writeAtomically(indexFile, indexJson)
                _catalog.value = index.courses
                val entry = index.courses.firstOrNull { it.id == courseId }
                    ?: return@withContext RefreshResult.Error(
                        "El curso $courseId no está en miCursos."
                    )
                val cached = _course.value
                if (cached != null && cached.id == entry.id &&
                    cached.version >= entry.version
                ) {
                    return@withContext RefreshResult.UpToDate
                }
                val json = courseApiService.getCourseFile(entry.path).string()
                val downloaded = gson.fromJson(json, Course::class.java)
                writeAtomically(courseFile(entry.id), json)
                // Si mientras tanto se eligió otro curso, no se pisa.
                // ---
                // If another course was chosen meanwhile, do not overwrite.
                if (_activeCourseId.value == entry.id) {
                    _course.value = downloaded
                }
                AppLog.log(
                    LogArea.APP,
                    "Temario ${entry.id} actualizado a la versión " +
                        "${downloaded.version}",
                )
                RefreshResult.Updated(downloaded.version)
            } catch (e: IOException) {
                AppLog.log(
                    LogArea.APP,
                    "Temario: sin conexión (${e::class.java.simpleName})",
                )
                // Sin red (incluye UnknownHostException): no es un error del
                // temario, se sigue con la copia guardada si la hay.
                // ---
                // No network (includes UnknownHostException): not a course
                // error, the cached copy is used if there is one.
                RefreshResult.Offline(_course.value?.version)
            } catch (e: Exception) {
                AppLog.error(LogArea.APP, "Temario: fallo al comprobarlo", e)
                RefreshResult.Error(
                    "No se pudo comprobar el temario: ${e.message}"
                )
            }
        }

    private fun courseFile(courseId: String): File =
        File(cacheDir, "$courseId.json")

    private fun writeAtomically(target: File, json: String) {
        val tmp = File(target.parentFile, target.name + ".part")
        tmp.writeText(json)
        if (!tmp.renameTo(target)) {
            target.writeText(json)
            tmp.delete()
        }
    }

    private fun readCourse(courseId: String): Course? =
        try {
            val file = courseFile(courseId)
            if (file.isFile) {
                gson.fromJson(file.readText(), Course::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }

    private fun readIndex(): List<CourseEntry> =
        try {
            if (indexFile.isFile) {
                gson.fromJson(indexFile.readText(), CourseIndex::class.java)
                    ?.courses.orEmpty()
            } else {
                emptyList()
            }
        } catch (e: Exception) {
            emptyList()
        }

    companion object {

        /**
         * Course of every student before H14; old classes belong to it.
         * ---
         * Curso de todos los alumnos antes de H14; las clases antiguas
         * son suyas.
         */
        const val DEFAULT_COURSE_ID = "fr-a2"

        private const val PREFS_NAME = "courses"
        private const val KEY_ACTIVE = "active_course_id"
        private const val INDEX_FILE_NAME = "_index.json"
    }
}

/**
 * Result of a course refresh.
 * ---
 * Resultado de renovar el curso.
 */
sealed class RefreshResult {
    object UpToDate : RefreshResult()
    data class Updated(val version: Int) : RefreshResult()

    /**
     * No network; cachedVersion is null if nothing was ever downloaded.
     * ---
     * Sin red; cachedVersion es null si nunca se descargó nada.
     */
    data class Offline(val cachedVersion: Int?) : RefreshResult()
    data class Error(val message: String) : RefreshResult()
}
