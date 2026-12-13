package com.miguelaetxio.mia2f.ui.backup

import android.content.Intent
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.backup.DriveAuthorization
import com.miguelaetxio.mia2f.data.backup.DriveAuthorizationHelper
import com.miguelaetxio.mia2f.data.backup.DriveOutcome
import com.miguelaetxio.mia2f.data.backup.ProgressBackupRepository
import com.miguelaetxio.mia2f.data.study.StudySessionDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Sync with Drive from the UI (S4, H12): automatic every time the home
 * screen shows up (at most once a minute) if this device already
 * synced or has something pending, "Sync now", and the Google
 * permission screen when needed. Syncing joins the progress of all
 * devices; it never replaces one with another.
 * ---
 * Sincronización con Drive desde la interfaz (S4, H12): automática
 * cada vez que se muestra el inicio (como mucho una vez por minuto) si
 * este dispositivo ya sincronizó o tiene algo pendiente, «Sincronizar
 * ahora», y la pantalla de permiso de Google cuando hace falta.
 * Sincronizar junta el progreso de todos los dispositivos; nunca
 * sustituye uno por otro.
 */
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val repository: ProgressBackupRepository,
    private val authorizationHelper: DriveAuthorizationHelper,
    studySessionDao: StudySessionDao,
) : ViewModel() {

    val lastBackupAt: StateFlow<Long?> = repository.lastBackupAt
    val isPending: StateFlow<Boolean> = repository.isPending
    val isLocalOnly: StateFlow<Boolean> = repository.isLocalOnly

    /**
     * Drive or only this phone (S6).
     * ---
     * Drive o solo este móvil (S6).
     */
    fun setLocalOnly(on: Boolean) {
        _message.value = null
        repository.setLocalOnly(on)
    }

    /**
     * Saves the progress to the file the student picked.
     * ---
     * Guarda el progreso en el archivo que eligió el alumno.
     */
    fun exportTo(uri: Uri) = runFileJob {
        val classes = repository.exportToFile(uri)
        "Copia guardada: $classes ${if (classes == 1) "clase" else "clases"}."
    }

    /**
     * Brings the progress of a copy file and joins it with this one.
     * ---
     * Trae el progreso de un archivo de copia y lo junta con este.
     */
    fun importFrom(uri: Uri) = runFileJob {
        when (val added = repository.importFromFile(uri)) {
            0 -> "Copia recuperada: no había clases nuevas."
            1 -> "Copia recuperada: ha llegado 1 clase."
            else -> "Copia recuperada: han llegado $added clases."
        }
    }

    private fun runFileJob(job: suspend () -> String) {
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            _message.value = runCatching { job() }.getOrElse {
                "No se pudo: ${it.message}"
            }
            _isBusy.value = false
        }
    }

    private val _isBusy = MutableStateFlow(false)

    /**
     * True while syncing: classes must not start (ids are renumbered).
     * ---
     * True mientras sincroniza: no deben empezar clases (los id se
     * renumeran).
     */
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _consentRequest = MutableStateFlow<IntentSenderRequest?>(null)

    /**
     * Google permission screen to launch, or null.
     * ---
     * Pantalla de permiso de Google que hay que lanzar, o null.
     */
    val consentRequest: StateFlow<IntentSenderRequest?> =
        _consentRequest.asStateFlow()

    /**
     * True on a device with no classes yet that has not answered the
     * "already used miA2F on another device?" offer.
     * ---
     * True en un dispositivo sin clases todavía que no ha contestado
     * la oferta «¿ya usabas miA2F en otro dispositivo?».
     */
    val showRestoreOffer: StateFlow<Boolean> = combine(
        studySessionDao.observeAll(),
        repository.isRestoreOfferDismissed,
    ) { sessions, dismissed -> sessions.isEmpty() && !dismissed }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    // Tras rechazar el permiso no se vuelve a lanzar solo.
    // ---
    // After the permission is declined it is not launched again alone.
    private var consentDeclined = false
    private var lastAutoSyncAt = 0L

    /**
     * Called when the home screen shows up: syncs if something is
     * pending, or if this device already synced (then at most once a
     * minute). Never asks again for a permission already declined.
     * ---
     * Se llama al mostrarse el inicio: sincroniza si hay algo
     * pendiente, o si este dispositivo ya sincronizó (entonces como
     * mucho una vez por minuto). Nunca vuelve a pedir un permiso ya
     * rechazado.
     */
    fun syncOnHome() {
        val now = System.currentTimeMillis()
        if (repository.isLocalOnly.value) return
        val wanted = repository.isPending.value || repository.isLinked.value
        if (!wanted || consentDeclined) return
        // Lo pendiente se sube siempre; solo traer cambios va limitado.
        // ---
        // Pending changes always go up; only pulling is rate-limited.
        val isRecent = now - lastAutoSyncAt < AUTO_SYNC_GAP
        if (!repository.isPending.value && isRecent) return
        lastAutoSyncAt = now
        sync()
    }

    /**
     * "Sync now" (also "Recover my progress" on a new device).
     * ---
     * «Sincronizar ahora» (también «Recuperar mi progreso» en un
     * dispositivo nuevo).
     */
    fun syncNow() {
        consentDeclined = false
        sync()
    }

    /**
     * The permission screen has been launched.
     * ---
     * Se ha lanzado la pantalla de permiso.
     */
    fun onConsentLaunched() {
        _consentRequest.value = null
    }

    /**
     * Result of the permission screen; continues syncing if granted.
     * ---
     * Resultado de la pantalla de permiso; sigue sincronizando si se
     * concedió.
     */
    fun onConsentResult(data: Intent?) {
        when (val auth = authorizationHelper.fromConsentResult(data)) {
            is DriveAuthorization.Authorized -> sync()
            is DriveAuthorization.NeedsUserConsent,
            is DriveAuthorization.Failed -> {
                consentDeclined = true
                _message.value = (auth as? DriveAuthorization.Failed)
                    ?.message ?: "Sin el permiso de Google no se puede " +
                    "sincronizar el progreso con Drive."
            }
        }
    }

    /**
     * The student says this device starts from scratch.
     * ---
     * El alumno dice que este dispositivo empieza de cero.
     */
    fun dismissRestoreOffer() {
        repository.dismissRestoreOffer()
    }

    private fun sync() {
        if (_isBusy.value) return
        _isBusy.value = true
        viewModelScope.launch {
            _message.value = when (val result = repository.sync()) {
                is DriveOutcome.Success -> when (
                    val added = result.value.addedSessions
                ) {
                    0 -> "Sincronizado con Drive."
                    1 -> "Sincronizado: ha llegado 1 clase de tu otro " +
                        "dispositivo."
                    else -> "Sincronizado: han llegado $added clases de " +
                        "tu otro dispositivo."
                }
                is DriveOutcome.NeedsConsent -> {
                    _consentRequest.value = result.request
                    null
                }
                DriveOutcome.Offline ->
                    "Sin conexión: se sincronizará cuando vuelva Internet."
                is DriveOutcome.Failed -> result.message
            }
            _isBusy.value = false
        }
    }

    private companion object {
        const val AUTO_SYNC_GAP = 60_000L
    }
}
