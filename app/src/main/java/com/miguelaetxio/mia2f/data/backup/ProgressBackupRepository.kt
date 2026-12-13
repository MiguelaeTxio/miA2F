package com.miguelaetxio.mia2f.data.backup

import android.content.Context
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.DebugLogFile
import com.miguelaetxio.mia2f.data.log.LogArea
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result of a Drive operation, with a ready-to-show message on error.
 * ---
 * Resultado de una operación con Drive, con el mensaje listo para
 * mostrar si hay error.
 */
sealed class DriveOutcome<out T> {
    data class Success<T>(val value: T) : DriveOutcome<T>()

    data class NeedsConsent(
        val request: IntentSenderRequest,
    ) : DriveOutcome<Nothing>()

    data object Offline : DriveOutcome<Nothing>()

    data class Failed(val message: String) : DriveOutcome<Nothing>()
}

/**
 * Result of a sync: when it ended and how many classes came from the
 * other device.
 * ---
 * Resultado de una sincronización: cuándo terminó y cuántas clases
 * llegaron del otro dispositivo.
 */
data class SyncResult(val syncedAt: Long, val addedSessions: Int)

/**
 * The student's single copy in their own Drive, mia2f_progreso.json:
 * created the first time and afterwards overwritten with the progress
 * of all their devices joined (S4, H12). With drive.file the app only
 * sees the files it created itself.
 * ---
 * La única copia del alumno en su propio Drive, mia2f_progreso.json:
 * se crea la primera vez y después se sobrescribe con el progreso de
 * todos sus dispositivos combinado (S4, H12). Con drive.file la app
 * solo ve los archivos que creó ella.
 */
@Singleton
class ProgressBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authorizationHelper: DriveAuthorizationHelper,
    private val driveApiService: DriveApiService,
    private val driveUploadApiService: DriveUploadApiService,
    private val serializer: ProgressBackupSerializer,
) {

    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _lastBackupAt = MutableStateFlow(
        prefs.getLong(KEY_LAST_BACKUP_AT, 0L).takeIf { it > 0L }
    )

    /**
     * Time of the last successful copy, or null if there is none.
     * ---
     * Hora de la última copia buena, o null si no hay ninguna.
     */
    val lastBackupAt: StateFlow<Long?> = _lastBackupAt.asStateFlow()

    private val _isPending =
        MutableStateFlow(prefs.getBoolean(KEY_PENDING, false))

    /**
     * True while there is progress not yet copied to Drive.
     * ---
     * True mientras haya progreso sin copiar en Drive.
     */
    val isPending: StateFlow<Boolean> = _isPending.asStateFlow()

    private val _isLinked =
        MutableStateFlow(prefs.getBoolean(KEY_LINKED, false))

    // Subidas en segundo plano tras cada cambio, una sincronización
    // cada vez.
    // ---
    // Background uploads after each change, one sync at a time.
    private val backgroundScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    /**
     * True once this device has synced with Drive at least once (so it
     * may sync on its own without asking anything).
     * ---
     * True cuando este dispositivo ya ha sincronizado con Drive alguna
     * vez (así puede sincronizar solo sin preguntar nada).
     */
    val isLinked: StateFlow<Boolean> = _isLinked.asStateFlow()

    private val _isLocalOnly =
        MutableStateFlow(prefs.getBoolean(KEY_LOCAL_ONLY, false))

    /**
     * True when the student keeps the progress only on this phone (S6):
     * no Drive at all, copies to a file when they want.
     * ---
     * True cuando el alumno guarda el progreso solo en este móvil (S6):
     * nada de Drive, copias en un archivo cuando quiera.
     */
    val isLocalOnly: StateFlow<Boolean> = _isLocalOnly.asStateFlow()

    /**
     * Chooses Drive or only this phone. Only this phone clears the
     * pending mark, so nothing asks for Google again.
     * ---
     * Elige Drive o solo este móvil. Solo este móvil borra la marca de
     * pendiente, para que nada vuelva a pedir Google.
     */
    fun setLocalOnly(on: Boolean) {
        val edit = prefs.edit().putBoolean(KEY_LOCAL_ONLY, on)
        if (on) edit.putBoolean(KEY_PENDING, false)
        edit.apply()
        _isLocalOnly.value = on
        if (on) _isPending.value = false
    }

    /**
     * Writes the whole progress to a file the student picked (S6).
     * Returns how many classes it holds.
     * ---
     * Escribe todo el progreso en un archivo que eligió el alumno
     * (S6). Devuelve cuántas clases contiene.
     */
    suspend fun exportToFile(uri: Uri): Int = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val backup = serializer.snapshot()
            val json = serializer.toJson(backup)
            context.contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(json.toByteArray(Charsets.UTF_8))
            } ?: throw IOException("No se pudo escribir el archivo.")
            AppLog.log(
                LogArea.DRIVE,
                "Copia en archivo: ${backup.sessions.size} clases, " +
                    "${json.length} car.",
            )
            backup.sessions.size
        }
    }

    /**
     * Joins the progress in a file with the local one (ProgressMerger,
     * nothing is lost). Call it only while no class is open. Returns
     * how many classes arrived.
     * ---
     * Junta el progreso de un archivo con el local (ProgressMerger, no
     * se pierde nada). Solo sin ninguna clase abierta. Devuelve
     * cuántas clases han llegado.
     */
    suspend fun importFromFile(uri: Uri): Int = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val json = context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: throw IOException("No se pudo leer el archivo.")
            val fromFile = when (val read = serializer.read(json)) {
                is BackupReadResult.Valid -> read.backup
                is BackupReadResult.Invalid ->
                    throw IOException(read.message)
            }
            val local = serializer.snapshot()
            val merged = ProgressMerger.merge(local, fromFile)
            val added = merged.sessions.size - local.sessions.size
            if (added > 0 || merged.copy(exportedAt = 0L) !=
                ProgressMerger.merge(local, null).copy(exportedAt = 0L)
            ) {
                serializer.restore(merged)
            }
            prefs.edit().putBoolean(KEY_OFFER_DISMISSED, true).apply()
            _isRestoreOfferDismissed.value = true
            AppLog.log(
                LogArea.DRIVE,
                "Recuperado de archivo: local ${local.sessions.size}, " +
                    "archivo ${fromFile.sessions.size}, combinado " +
                    "${merged.sessions.size}",
            )
            added
        }
    }

    private val _isRestoreOfferDismissed = MutableStateFlow(
        prefs.getBoolean(KEY_LINKED, false) ||
            prefs.getBoolean(KEY_OFFER_DISMISSED, false)
    )

    /**
     * True once the "already used miA2F on another phone?" offer is no
     * longer needed: answered, or this phone already linked to Drive.
     * ---
     * True cuando ya no hace falta la oferta «¿ya usabas miA2F en otro
     * móvil?»: contestada, o este móvil ya enlazado con Drive.
     */
    val isRestoreOfferDismissed: StateFlow<Boolean> =
        _isRestoreOfferDismissed.asStateFlow()

    /**
     * The student says this phone starts from scratch.
     * ---
     * El alumno dice que este móvil empieza de cero.
     */
    fun dismissRestoreOffer() {
        prefs.edit().putBoolean(KEY_OFFER_DISMISSED, true).apply()
        _isRestoreOfferDismissed.value = true
    }

    /**
     * Records that the progress changed and, on a device that already
     * synced, uploads it right away in the background (S4): the other
     * devices see it without waiting for this one to show the home
     * screen again. The upload never touches the local progress, so it
     * is safe while a class is open.
     * ---
     * Anota que el progreso ha cambiado y, en un dispositivo que ya
     * sincronizó, lo sube enseguida en segundo plano (S4): los demás
     * dispositivos lo ven sin esperar a que este vuelva a mostrar el
     * inicio. La subida no toca el progreso local, así que es segura
     * con una clase abierta.
     */
    fun markPending() {
        if (_isLocalOnly.value) return
        prefs.edit().putBoolean(KEY_PENDING, true).apply()
        _isPending.value = true
        if (_isLinked.value) {
            backgroundScope.launch { sync(updateLocal = false) }
        }
    }

    /**
     * Syncs with the Drive copy (S4, H12): downloads it, joins it with
     * the local progress (ProgressMerger), replaces the local progress
     * with the joined one if it brought anything, and uploads the
     * joined one. Nothing from either device is lost. With
     * updateLocal it may renumber the local ids, so call it only while
     * no class is open; without it, it only uploads (the local
     * progress gets the other devices' classes on the next full sync).
     * One sync at a time.
     * ---
     * Sincroniza con la copia de Drive (S4, H12): la descarga, la junta
     * con el progreso local (ProgressMerger), sustituye el local por el
     * combinado si trajo algo, y sube el combinado. No se pierde nada
     * de ningún dispositivo. Con updateLocal puede renumerar los id
     * locales, así que solo sin ninguna clase abierta; sin él, solo
     * sube (el progreso local recibe las clases de los demás
     * dispositivos en la siguiente sincronización completa). Una
     * sincronización cada vez.
     */
    suspend fun sync(
        updateLocal: Boolean = true,
    ): DriveOutcome<SyncResult> =
        syncMutex.withLock { syncLocked(updateLocal) }

    private suspend fun syncLocked(
        updateLocal: Boolean,
    ): DriveOutcome<SyncResult> = withToken { bearer ->
        val existing = findCopy(bearer)
        val remote = existing?.let {
            val json = driveApiService.download(bearer, it.id).string()
            when (val read = serializer.read(json)) {
                is BackupReadResult.Valid -> read.backup
                is BackupReadResult.Invalid ->
                    return@withToken DriveOutcome.Failed(read.message)
            }
        }
        val local = serializer.snapshot()
        val merged = ProgressMerger.merge(local, remote)
        // Comparación sin la hora de exportación, que siempre cambia.
        // ---
        // Compared without the export time, which always changes.
        val isLocalChanged = merged.copy(exportedAt = 0L) !=
            ProgressMerger.merge(local, null).copy(exportedAt = 0L)
        if (isLocalChanged && updateLocal) {
            serializer.restore(merged)
        }
        val json = serializer.toJson(merged)
        val fileId = existing?.id ?: driveApiService.createFile(
            bearer, DriveFileCreate(name = FILE_NAME, mimeType = JSON),
        ).id
        driveUploadApiService.uploadContent(
            bearer, fileId, json.toRequestBody(JSON.toMediaType()),
        )
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_LAST_BACKUP_AT, now)
            .putBoolean(KEY_PENDING, false)
            .putBoolean(KEY_LINKED, true)
            .apply()
        _lastBackupAt.value = now
        _isPending.value = false
        _isLinked.value = true
        _isRestoreOfferDismissed.value = true
        val added = if (updateLocal) {
            merged.sessions.size - local.sessions.size
        } else {
            0
        }
        AppLog.log(
            LogArea.DRIVE,
            (if (updateLocal) "Sincronizado" else "Subido") +
                " con $fileId: local ${local.sessions.size} " +
                "clases, Drive ${remote?.sessions?.size ?: 0}, " +
                "combinado ${merged.sessions.size} (+$added aquí), " +
                "${json.length} car., local cambiado=$isLocalChanged",
        )
        DriveOutcome.Success(SyncResult(now, added))
    }

    /**
     * Uploads the diagnostic logs to the "miA2F - Intercambio Claude"
     * folder, overwriting each file in place (the folder always holds
     * just the last upload). Files go in the given order: the manifest
     * last. Returns how many files were uploaded.
     * ---
     * Sube los logs de diagnóstico a la carpeta «miA2F - Intercambio
     * Claude», sobrescribiendo cada archivo en su sitio (la carpeta
     * guarda siempre solo la última subida). Los archivos van en el
     * orden dado: el manifiesto el último. Devuelve cuántos subió.
     */
    suspend fun uploadDebugLogs(
        files: List<DebugLogFile>,
    ): DriveOutcome<Int> = withToken { bearer ->
        val folderId = exchangeFolder(bearer)
        files.forEach { file ->
            val fileId = driveApiService.listFiles(
                bearer,
                "name = '${file.name}' and '$folderId' in parents " +
                    "and trashed = false",
            ).files?.firstOrNull()?.id ?: driveApiService.createFile(
                bearer,
                DriveFileCreate(
                    name = file.name,
                    mimeType = TEXT,
                    parents = listOf(folderId),
                ),
            ).id
            driveUploadApiService.uploadContent(
                bearer, fileId, file.content.toRequestBody(TEXT.toMediaType()),
            )
        }
        AppLog.log(
            LogArea.DRIVE,
            "Logs subidos a $EXCHANGE_FOLDER: ${files.size} archivos",
        )
        DriveOutcome.Success(files.size)
    }

    private suspend fun exchangeFolder(bearer: String): String =
        driveApiService.listFiles(
            bearer,
            "mimeType = '$FOLDER' and name = '$EXCHANGE_FOLDER' " +
                "and trashed = false",
        ).files?.firstOrNull()?.id ?: driveApiService.createFile(
            bearer, DriveFileCreate(name = EXCHANGE_FOLDER, mimeType = FOLDER),
        ).id

    private suspend fun findCopy(bearer: String): DriveFile? =
        driveApiService.listFiles(
            bearer, "name = '$FILE_NAME' and trashed = false",
        ).files?.firstOrNull()

    private suspend fun <T> withToken(
        block: suspend (String) -> DriveOutcome<T>,
    ): DriveOutcome<T> =
        when (val auth = authorizationHelper.authorize()) {
            is DriveAuthorization.NeedsUserConsent ->
                DriveOutcome.NeedsConsent(auth.request)
            is DriveAuthorization.Failed -> DriveOutcome.Failed(auth.message)
            is DriveAuthorization.Authorized -> try {
                block("Bearer ${auth.accessToken}")
            } catch (e: IOException) {
                AppLog.log(
                    LogArea.DRIVE,
                    "Sin conexión con Drive — " +
                        "${e::class.java.simpleName}: ${e.message}",
                )
                DriveOutcome.Offline
            } catch (e: HttpException) {
                val body = runCatching {
                    e.response()?.errorBody()?.string()
                }.getOrNull()
                AppLog.log(
                    LogArea.DRIVE,
                    "Drive HTTP ${e.code()} — ${body?.take(1000)}",
                )
                DriveOutcome.Failed(
                    "Drive ha respondido con error ${e.code()}."
                )
            }
        }

    private companion object {
        const val FILE_NAME = "mia2f_progreso.json"
        const val JSON = "application/json"
        const val TEXT = "text/plain"
        const val FOLDER = "application/vnd.google-apps.folder"

        // Misma convención que MiMoo (com-actions-relay §7).
        // ---
        // Same convention as MiMoo (com-actions-relay §7).
        const val EXCHANGE_FOLDER = "miA2F - Intercambio Claude"
        const val PREFS_NAME = "drive_backup"
        const val KEY_LAST_BACKUP_AT = "last_backup_at"
        const val KEY_PENDING = "pending"

        // Este móvil ya escribió o restauró la copia de Drive.
        // ---
        // This phone already wrote or restored the Drive copy.
        const val KEY_LINKED = "linked"
        const val KEY_OFFER_DISMISSED = "restore_offer_dismissed"
        const val KEY_LOCAL_ONLY = "local_only"
    }
}
