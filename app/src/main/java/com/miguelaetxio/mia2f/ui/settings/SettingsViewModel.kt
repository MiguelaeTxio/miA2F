package com.miguelaetxio.mia2f.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.access.AccessTier
import com.miguelaetxio.mia2f.data.course.CourseLanguage
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.gemini.GeminiRepository
import com.miguelaetxio.mia2f.data.gemini.GeminiResult
import com.miguelaetxio.mia2f.data.settings.ApiKeyStore
import com.miguelaetxio.mia2f.data.sound.SoundSettings
import com.miguelaetxio.mia2f.data.streak.StreakStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State of the connection test.
 * ---
 * Estado de la prueba de conexión.
 */
sealed class ConnectionTestState {
    object Idle : ConnectionTestState()
    object Running : ConnectionTestState()
    data class Done(val result: GeminiResult) : ConnectionTestState()
}

/**
 * Settings: saving, identifying and deleting the Gemini API key, and
 * testing the connection with a real call.
 * ---
 * Ajustes: guardar, identificar y borrar la clave de la API de Gemini,
 * y probar la conexión con una llamada real.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val apiKeyStore: ApiKeyStore,
    private val geminiRepository: GeminiRepository,
    private val courseRepository: CourseRepository,
    private val accessRepository: AccessRepository,
    private val soundSettings: SoundSettings,
    private val streakStore: StreakStore,
) : ViewModel() {

    /**
     * Soundtracks and game sounds on or off (S6).
     * ---
     * Bandas sonoras y sonidos de los juegos activados o no (S6).
     */
    val music: StateFlow<Boolean> = soundSettings.music
    val effects: StateFlow<Boolean> = soundSettings.effects

    fun setMusic(on: Boolean) = soundSettings.setMusic(on)

    fun setEffects(on: Boolean) = soundSettings.setEffects(on)

    // Aviso de la racha a las 20 h (S8, H16).
    // ---
    // Streak reminder at 8 pm (S8, H16).
    val streakReminder: StateFlow<Boolean> = streakStore.reminderOn

    fun setStreakReminder(on: Boolean) = streakStore.setReminder(on)

    /**
     * Whether this is the TOTAL version (technical settings, H15).
     * ---
     * Si es la versión TOTAL (ajustes técnicos, H15).
     */
    val isTotal: Boolean
        get() = accessRepository.tier == AccessTier.TOTAL

    /**
     * Teacher version (S6): free course and the student QRs to show.
     * ---
     * Versión de profesorado (S6): curso libre y los QR de alumnos para
     * enseñarlos.
     */
    val isTeacher: Boolean
        get() = accessRepository.tier.isTeacher

    private val language: CourseLanguage
        get() = CourseLanguage.of(courseRepository.course.value)

    /**
     * Course language in Spanish ("francés"), for the test field.
     * ---
     * Idioma del curso en castellano («francés»), para el campo de
     * prueba.
     */
    val languageName: String
        get() = language.name

    /**
     * Sentence with typical mistakes for the connection test, only for
     * French courses; empty otherwise (S6, H14).
     * ---
     * Frase con errores típicos para la prueba de conexión, solo en
     * cursos de francés; vacía en los demás (S6, H14).
     */
    val defaultTestSentence: String
        get() = if (language.code == FRENCH) FRENCH_TEST_SENTENCE else ""

    private companion object {
        const val FRENCH = "fr"

        // Frase con errores típicos de passé composé para la prueba.
        // ---
        // Sentence with typical passé composé errors for the test.
        const val FRENCH_TEST_SENTENCE =
            "Hier, nous sommes allé au cinéma et nous sommes mangé une " +
                "pizza."
    }

    private val _testState =
        MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val testState: StateFlow<ConnectionTestState> = _testState.asStateFlow()

    /**
     * Sends a sentence to Gemini for correction.
     * ---
     * Envía una frase a Gemini para que la corrija.
     */
    fun testConnection(sentence: String) {
        _testState.value = ConnectionTestState.Running
        viewModelScope.launch {
            _testState.value = ConnectionTestState.Done(
                geminiRepository.correctSentence(sentence)
            )
        }
    }

    private val _keySuffix = MutableStateFlow(apiKeyStore.keySuffix())

    /**
     * Last characters of the saved key, or null if there is none.
     * ---
     * Últimos caracteres de la clave guardada, o null si no hay.
     */
    val keySuffix: StateFlow<String?> = _keySuffix.asStateFlow()

    /**
     * Saves a new key, replacing any previous one.
     * ---
     * Guarda una clave nueva, sustituyendo la anterior si la hay.
     */
    fun saveKey(apiKey: String) {
        apiKeyStore.saveKey(apiKey)
        _keySuffix.value = apiKeyStore.keySuffix()
    }

    /**
     * Decrypted key, only to draw the transfer QR on demand.
     * ---
     * Clave descifrada, solo para dibujar el QR de traspaso a petición.
     */
    fun keyForTransfer(): String? = apiKeyStore.readKey()

    /**
     * Deletes the saved key.
     * ---
     * Borra la clave guardada.
     */
    fun deleteKey() {
        apiKeyStore.deleteKey()
        _keySuffix.value = null
    }
}
