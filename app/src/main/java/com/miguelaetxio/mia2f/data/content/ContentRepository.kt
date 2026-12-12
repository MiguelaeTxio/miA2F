package com.miguelaetxio.mia2f.data.content

import android.content.Context
import com.google.gson.Gson
import com.miguelaetxio.mia2f.data.course.Course
import com.miguelaetxio.mia2f.data.course.CourseApiService
import com.miguelaetxio.mia2f.data.course.ContentEntry
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fixed unit content of each course (H15): downloads every unit file
 * the course lists when its version is newer than the cached one and
 * keeps it on disk, so the app works offline once it has it. One
 * folder per course.
 * ---
 * Contenido fijo de las unidades de cada curso (H15): descarga cada
 * archivo de unidad que lista el curso cuando su versión es más nueva
 * que la guardada y lo deja en disco, así la app funciona sin conexión
 * una vez lo tiene. Una carpeta por curso.
 */
@Singleton
class ContentRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val courseApiService: CourseApiService,
) {

    private val gson = Gson()
    private val rootDir = File(context.filesDir, "content")
    private val memory = mutableMapOf<String, UnitContent>()
    private val mutex = Mutex()

    /**
     * Content of a unit of the course: the cached copy if it is
     * current, otherwise downloaded now; the stale copy if there is no
     * network. Null if the course has no content for that unit or it
     * was never downloaded. Never throws.
     * ---
     * Contenido de una unidad del curso: la copia guardada si está al
     * día, si no se descarga ahora; la copia antigua si no hay red.
     * Null si el curso no tiene contenido para esa unidad o nunca se
     * descargó. Nunca lanza.
     */
    suspend fun unit(course: Course, unitId: String): UnitContent? {
        val entry = course.content.orEmpty().firstOrNull {
            it.unitId == unitId
        } ?: return null
        return mutex.withLock { load(course.id, entry) }
    }

    /**
     * Content of several units (those that have it).
     * ---
     * Contenido de varias unidades (las que lo tienen).
     */
    suspend fun units(course: Course, unitIds: Collection<String>) =
        unitIds.mapNotNull { unit(course, it) }

    /**
     * Downloads every unit file that is missing or outdated, so the
     * whole course is ready offline. Never throws.
     * ---
     * Descarga cada archivo de unidad que falte o esté desfasado, para
     * tener todo el curso listo sin conexión. Nunca lanza.
     */
    suspend fun syncAll(course: Course) {
        course.content.orEmpty().forEach { entry ->
            mutex.withLock { load(course.id, entry) }
        }
    }

    private suspend fun load(courseId: String, entry: ContentEntry):
        UnitContent? = withContext(Dispatchers.IO) {
        val key = "$courseId/${entry.unitId}"
        memory[key]?.takeIf { it.version >= entry.version }?.let {
            return@withContext it
        }
        val file = File(File(rootDir, courseId), "${entry.unitId}.json")
        val cached = read(file)
        if (cached != null && cached.version >= entry.version) {
            memory[key] = cached
            return@withContext cached
        }
        try {
            val json = courseApiService.getCourseFile(entry.path).string()
            val downloaded = gson.fromJson(json, UnitContent::class.java)
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".part")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) {
                file.writeText(json)
                tmp.delete()
            }
            memory[key] = downloaded
            AppLog.log(
                LogArea.APP,
                "Contenido ${entry.unitId} descargado (versión " +
                    "${downloaded.version}, " +
                    "${downloaded.exercises.orEmpty().size} ejercicios)",
            )
            downloaded
        } catch (e: IOException) {
            AppLog.log(
                LogArea.APP,
                "Contenido ${entry.unitId}: sin conexión, " +
                    (if (cached == null) "sin copia" else "copia antigua"),
            )
            cached?.also { memory[key] = it }
        } catch (e: Exception) {
            AppLog.error(LogArea.APP, "Contenido ${entry.unitId}", e)
            cached?.also { memory[key] = it }
        }
    }

    private fun read(file: File): UnitContent? =
        try {
            if (file.isFile) {
                gson.fromJson(file.readText(), UnitContent::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
}
