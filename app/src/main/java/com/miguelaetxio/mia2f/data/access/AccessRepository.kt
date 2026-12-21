package com.miguelaetxio.mia2f.data.access

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.miguelaetxio.mia2f.data.log.AppLog
import com.miguelaetxio.mia2f.data.log.LogArea
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Access of this phone (H15): version, the course chosen for the
 * school year and the day the access ends. The phone never keeps a
 * student QR, only what it unlocked, so it cannot be shown to anyone
 * else. The TOTAL signing key is kept encrypted with the Android
 * Keystore.
 * ---
 * Acceso de este móvil (H15): versión, curso elegido para el año
 * lectivo y día en que acaba el acceso. El móvil nunca guarda un QR de
 * alumno, solo lo que desbloqueó, así que no puede enseñárselo a nadie.
 * La clave de firma de la TOTAL se guarda cifrada con el Android
 * Keystore.
 *
 * @property tier Version; NONE also when the access has expired.
 * @property courseId Course chosen for the year (BASIC/MEDIA).
 * @property expires Last valid day (BASIC/MEDIA).
 * @property isExpired Had access, but the date has passed.
 */
data class AccessState(
    val tier: AccessTier,
    val courseId: String?,
    val expires: LocalDate?,
    val isExpired: Boolean,
)

@Singleton
class AccessRepository @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val prefs =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())

    /**
     * Current access; refresh() re-checks the date.
     * ---
     * Acceso actual; refresh() vuelve a mirar la fecha.
     */
    val state: StateFlow<AccessState> = _state.asStateFlow()

    /**
     * Effective version (NONE if not activated or expired).
     * ---
     * Versión en vigor (NONE si no está activada o ha caducado).
     */
    val tier: AccessTier
        get() = _state.value.tier

    /**
     * Re-reads the state, so an access that expired today locks the
     * app.
     * ---
     * Vuelve a leer el estado, para que un acceso que caduca hoy
     * bloquee la app.
     */
    fun refresh() {
        _state.value = read()
    }

    /**
     * Activates the TOTAL version and keeps its signing key.
     * ---
     * Activa la versión TOTAL y guarda su clave de firma.
     */
    fun activateTotal(privateKey: ByteArray) {
        val (iv, cipherText) = encrypt(privateKey)
        prefs.edit()
            .remove(KEY_OWN_QR_IV)
            .remove(KEY_OWN_QR)
            .putString(KEY_TIER, AccessTier.TOTAL.name)
            .remove(KEY_EXPIRES)
            .putString(KEY_SIGNING_IV, iv)
            .putString(KEY_SIGNING_KEY, cipherText)
            .apply()
        AppLog.log(LogArea.APP, "Acceso: versión TOTAL activada")
        refresh()
    }

    /**
     * Whether this student QR may be used now: not expired, and if a
     * course was already chosen with a QR of the same school year,
     * that one stays (one course per year). Returns the reason if not.
     * ---
     * Si este QR de alumno se puede usar ahora: sin caducar, y si ya
     * se eligió curso con un QR del mismo año lectivo, se mantiene ese
     * (un curso por año). Devuelve el motivo si no.
     */
    fun checkStudentPass(pass: StudentPass): String? {
        val expires = runCatching { LocalDate.parse(pass.expires) }
            .getOrNull() ?: return "Ese QR no es válido."
        if (LocalDate.now().isAfter(expires)) {
            return "Ese QR caducó el ${spanishDate(expires)}. Pide el del " +
                "curso actual."
        }
        if (tier == AccessTier.TOTAL) {
            return "Este móvil ya tiene la versión total."
        }
        if (pass.tier.startsWith("TEACHER")) return null
        val current = _state.value
        if (current.courseId != null && current.expires == expires &&
            !current.isExpired
        ) {
            return "Este año ya elegiste curso. Solo se puede elegir uno " +
                "por año lectivo."
        }
        return null
    }

    /**
     * Activates a student QR with the chosen course, until its expiry
     * date.
     * ---
     * Activa un QR de alumno con el curso elegido, hasta su fecha de
     * caducidad.
     */
    fun activateStudent(pass: StudentPass, courseId: String, raw: String) {
        val (qrIv, qrText) = encrypt(raw.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_OWN_QR_IV, qrIv)
            .putString(KEY_OWN_QR, qrText)
            .putString(KEY_TIER, pass.tier)
            .putString(KEY_EXPIRES, pass.expires)
            .putString(KEY_COURSE, courseId)
            .remove(KEY_STUDENT_BASIC)
            .remove(KEY_STUDENT_MEDIA)
            .remove(KEY_SIGNING_IV)
            .remove(KEY_SIGNING_KEY)
            .apply()
        AppLog.log(
            LogArea.APP,
            "Acceso: versión ${pass.tier}, curso $courseId hasta " +
                pass.expires,
        )
        refresh()
    }

    /**
     * Activates the teacher version (S6): no fixed course, and keeps
     * the student QRs it carries, to show them.
     * ---
     * Activa la versión de profesorado (S6): sin curso fijo, y guarda
     * los QR de alumnos que lleva, para enseñarlos.
     */
    fun activateTeacher(pass: StudentPass, raw: String) {
        val (qrIv, qrText) = encrypt(raw.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_OWN_QR_IV, qrIv)
            .putString(KEY_OWN_QR, qrText)
            .putString(KEY_TIER, pass.tier)
            .putString(KEY_EXPIRES, pass.expires)
            .remove(KEY_COURSE)
            .putString(KEY_STUDENT_BASIC, pass.basicQr)
            .putString(KEY_STUDENT_MEDIA, pass.mediaQr)
            .remove(KEY_SIGNING_IV)
            .remove(KEY_SIGNING_KEY)
            .apply()
        AppLog.log(
            LogArea.APP,
            "Acceso: profesorado (${pass.tier}) hasta ${pass.expires}",
        )
        refresh()
    }

    /**
     * Student QRs a teacher can show, by version; empty otherwise.
     * ---
     * QR de alumnos que puede enseñar el profesorado, por versión;
     * vacío en las demás versiones.
     */
    fun teacherStudentQrs(): Map<AccessTier, String> {
        if (!tier.isTeacher) return emptyMap()
        return buildMap {
            prefs.getString(KEY_STUDENT_BASIC, null)
                ?.let { put(AccessTier.BASIC, it) }
            prefs.getString(KEY_STUDENT_MEDIA, null)
                ?.let { put(AccessTier.MEDIA, it) }
        }
    }

    /**
     * TOTAL signing key, to make student QRs; null in other versions.
     * ---
     * Clave de firma de la TOTAL, para hacer QR de alumno; null en las
     * demás versiones.
     */
    fun signingKey(): ByteArray? {
        if (tier != AccessTier.TOTAL) return null
        val iv = prefs.getString(KEY_SIGNING_IV, null) ?: return null
        val text = prefs.getString(KEY_SIGNING_KEY, null) ?: return null
        return runCatching { decrypt(iv, text) }.getOrNull()
    }

    /**
     * Proof for the leaderboards (S8, H16): the TOTAL signs; students
     * and teachers send the QR they activated with (kept encrypted).
     * A teacher activated before S8 uses one of the student QRs it
     * carries (same school year). Null if there is none.
     * ---
     * Prueba para las clasificaciones (S8, H16): la TOTAL firma;
     * alumnado y profesorado mandan el QR con el que activaron
     * (guardado cifrado). Un profesor activado antes de S8 usa uno de
     * los QR de alumno que lleva (mismo año lectivo). Null si no hay.
     */
    fun rankingProof(playerId: String): RankingProof? {
        signingKey()?.let {
            return RankingProof(signature = AccessQr.signRanking(playerId, it))
        }
        val iv = prefs.getString(KEY_OWN_QR_IV, null)
        val text = prefs.getString(KEY_OWN_QR, null)
        val own = if (iv != null && text != null) {
            runCatching { String(decrypt(iv, text), Charsets.UTF_8) }
                .getOrNull()
        } else {
            null
        }
        val qr = own ?: teacherStudentQrs().let {
            it[AccessTier.BASIC] ?: it[AccessTier.MEDIA]
        }
        return qr?.let { RankingProof(qr = it) }
    }

    private fun read(): AccessState {
        val stored = prefs.getString(KEY_TIER, null)
            ?.let { runCatching { AccessTier.valueOf(it) }.getOrNull() }
            ?: AccessTier.NONE
        val expires = prefs.getString(KEY_EXPIRES, null)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val isExpired = stored != AccessTier.TOTAL && expires != null &&
            LocalDate.now().isAfter(expires)
        return AccessState(
            tier = if (isExpired) AccessTier.NONE else stored,
            courseId = prefs.getString(KEY_COURSE, null),
            expires = expires,
            isExpired = isExpired,
        )
    }

    private fun encrypt(data: ByteArray): Pair<String, String> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return encode(cipher.iv) to encode(cipher.doFinal(data))
    }

    private fun decrypt(iv: String, text: String): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(GCM_TAG_BITS, decode(iv)),
        )
        return cipher.doFinal(decode(text))
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
            load(null)
        }
        (keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)
            ?.let { return it.secretKey }
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_BITS)
            .build()
        return KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE,
        ).apply { init(spec) }.generateKey()
    }

    private fun encode(bytes: ByteArray) =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    companion object {

        /**
         * "30/06/2027", for the screens.
         * ---
         * «30/06/2027», para las pantallas.
         */
        fun spanishDate(date: LocalDate): String =
            "%02d/%02d/%d".format(date.dayOfMonth, date.monthValue, date.year)

        private const val PREFS_NAME = "access"
        private const val KEY_TIER = "tier"
        private const val KEY_EXPIRES = "expires"
        private const val KEY_COURSE = "course_id"
        private const val KEY_STUDENT_BASIC = "student_qr_basic"
        private const val KEY_STUDENT_MEDIA = "student_qr_media"
        private const val KEY_SIGNING_IV = "signing_iv"
        private const val KEY_SIGNING_KEY = "signing_key"
        private const val KEY_OWN_QR_IV = "own_qr_iv"
        private const val KEY_OWN_QR = "own_qr"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "mia2f_access"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val AES_KEY_BITS = 256
    }
}

/**
 * What the leaderboard server checks (S8, H16): one of the two.
 * ---
 * Lo que comprueba el servidor de clasificaciones (S8, H16): uno de
 * los dos.
 */
data class RankingProof(
    val signature: String? = null,
    val qr: String? = null,
)
