package com.miguelaetxio.mia2f.data.access

import android.util.Base64
import com.google.gson.Gson
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

/**
 * App version (H15, Miguel Ángel, S6): TOTAL (his and Silvia's: Gemini
 * with his own key, technical settings and the QR generator), MEDIA
 * (students, Gemini paid by the school, no technical settings) and
 * BASIC (students, no Gemini, no technical settings). NONE until a QR
 * is scanned.
 * ---
 * Versión de la app (H15, Miguel Ángel, S6): TOTAL (la suya y la de
 * Silvia: Gemini con su clave, ajustes técnicos y generador de QR),
 * MEDIA (alumnos, Gemini pagado por la Escuela, sin ajustes técnicos)
 * y BÁSICA (alumnos, sin Gemini ni ajustes técnicos). NONE hasta
 * escanear un QR.
 */
enum class AccessTier(val label: String) {
    NONE("Sin activar"),
    BASIC("Básica"),
    MEDIA("Media"),
    TOTAL("Total"),

    // Profesorado (S6): como la media con la clave de la Escuela, curso
    // libre y los QR de alumnos para enseñarlos; sin clave, sin IA.
    // ---
    // Teachers (S6): like MEDIA with the school's key, free course and
    // the student QRs to show; without a key, no AI.
    TEACHER("Profesorado"),
    TEACHER_BASIC("Profesorado");

    val hasAi: Boolean
        get() = this == MEDIA || this == TOTAL || this == TEACHER

    val isTeacher: Boolean
        get() = this == TEACHER || this == TEACHER_BASIC

    val hasTechnical: Boolean
        get() = this == TOTAL
}

/**
 * Content of a student QR (signed by the TOTAL version): version,
 * expiry date (yyyy-MM-dd, last valid day) and, for MEDIA, the
 * school's Gemini key.
 * ---
 * Contenido de un QR de alumno (firmado por la versión TOTAL):
 * versión, fecha de caducidad (aaaa-MM-dd, último día válido) y, en la
 * MEDIA, la clave de Gemini de la Escuela.
 */
data class StudentPass(
    val tier: String,
    val expires: String,
    val issued: String,
    val geminiKey: String? = null,
    // Solo en el QR de profesorado: los QR de alumnos ya firmados que
    // la profesora enseña (S6).
    // ---
    // Only in the teacher QR: the already signed student QRs the
    // teacher shows (S6).
    val basicQr: String? = null,
    val mediaQr: String? = null,
)

/**
 * What a scanned QR turned out to be.
 * ---
 * Lo que resultó ser un QR escaneado.
 */
sealed class ScannedQr {
    data class Total(val privateKey: ByteArray) : ScannedQr()
    data class Student(
        val pass: StudentPass,
        val raw: String = "",
    ) : ScannedQr()
    data class Teacher(
        val pass: StudentPass,
        val raw: String = "",
    ) : ScannedQr()
    data class Invalid(val message: String) : ScannedQr()
}

/**
 * QR codes of access (H15). Student QRs carry their content and a
 * digital signature (ECDSA P-256); the app, whose code is public, only
 * holds the public key, which checks signatures but cannot make them.
 * The private key travels in the TOTAL QR (kept in Miguel Ángel's
 * Drive): whoever scans it gets the TOTAL version and can sign new
 * student QRs.
 * ---
 * Códigos QR de acceso (H15). Los QR de alumno llevan su contenido y
 * una firma digital (ECDSA P-256); la app, de código público, solo
 * lleva la clave pública, que comprueba firmas pero no puede hacerlas.
 * La clave privada viaja en el QR TOTAL (guardado en el Drive de
 * Miguel Ángel): quien lo escanea obtiene la versión TOTAL y puede
 * firmar QR de alumno nuevos.
 */
object AccessQr {

    private const val TOTAL_PREFIX = "MIA2F-TOTAL:v1:"
    private const val STUDENT_PREFIX = "MIA2F-ACCESS:v1:"
    private const val TEACHER_PREFIX = "MIA2F-TEACHER:v1:"
    private const val ALGORITHM = "SHA256withECDSA"
    private const val FLAGS = Base64.URL_SAFE or Base64.NO_WRAP or
        Base64.NO_PADDING
    private val CHALLENGE = "miA2F-total".toByteArray(Charsets.UTF_8)

    // Clave pública de firma (S6). Cambiarla invalida todos los QR.
    // ---
    // Public signing key (S6). Changing it voids every QR.
    private const val PUBLIC_KEY =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEXau0Kj3ZJ7EeAT1N7RD6OsARwbmK" +
            "wXh+LVkiokAt9T0+41Vnw1sGtGyaLj8ON8k6OMf7lfFr9e6Q8xIL+dfA3A=="

    private val gson = Gson()

    /**
     * Reads a scanned QR: TOTAL (its private key matches the app's
     * public key), a student QR with a valid signature, or invalid.
     * ---
     * Lee un QR escaneado: TOTAL (su clave privada corresponde a la
     * pública de la app), un QR de alumno con firma válida, o no
     * válido.
     */
    fun read(raw: String?): ScannedQr {
        val text = raw?.trim().orEmpty()
        return when {
            text.startsWith(TOTAL_PREFIX) -> readTotal(
                text.removePrefix(TOTAL_PREFIX),
            )
            text.startsWith(STUDENT_PREFIX) -> readStudent(
                text.removePrefix(STUDENT_PREFIX),
            )
            text.startsWith(TEACHER_PREFIX) -> readTeacher(
                text.removePrefix(TEACHER_PREFIX),
            )
            else -> ScannedQr.Invalid("Ese código QR no es de miA2F.")
        }
    }

    /**
     * Builds a signed student QR (TOTAL version only).
     * ---
     * Prepara un QR de alumno firmado (solo la versión TOTAL).
     */
    fun signStudent(pass: StudentPass, privateKey: ByteArray): String =
        STUDENT_PREFIX + signed(pass, privateKey)

    /**
     * Builds a signed teacher QR (TOTAL version only, S6).
     * ---
     * Prepara un QR de profesorado firmado (solo la versión TOTAL, S6).
     */
    fun signTeacher(pass: StudentPass, privateKey: ByteArray): String =
        TEACHER_PREFIX + signed(pass, privateKey)

    private fun signed(pass: StudentPass, privateKey: ByteArray): String {
        val body = Base64.encodeToString(
            gson.toJson(pass).toByteArray(Charsets.UTF_8), FLAGS,
        )
        val signature = Signature.getInstance(ALGORITHM).run {
            initSign(privateKey(privateKey))
            update(body.toByteArray(Charsets.UTF_8))
            sign()
        }
        return body + "." + Base64.encodeToString(signature, FLAGS)
    }

    /**
     * TOTAL proof for the leaderboards (S8, H16): signs
     * "miA2F-ranking:<playerId>" with the private key; the server checks
     * it with the public key.
     * ---
     * Prueba de la TOTAL para las clasificaciones (S8, H16): firma
     * "miA2F-ranking:<playerId>" con la clave privada; el servidor la
     * comprueba con la pública.
     */
    fun signRanking(playerId: String, privateKey: ByteArray): String {
        val signature = Signature.getInstance(ALGORITHM).run {
            initSign(privateKey(privateKey))
            update("miA2F-ranking:$playerId".toByteArray(Charsets.UTF_8))
            sign()
        }
        return Base64.encodeToString(signature, FLAGS)
    }

    private fun readTotal(encoded: String): ScannedQr = try {
        val bytes = Base64.decode(encoded, FLAGS)
        val signature = Signature.getInstance(ALGORITHM).run {
            initSign(privateKey(bytes))
            update(CHALLENGE)
            sign()
        }
        val isOurs = Signature.getInstance(ALGORITHM).run {
            initVerify(publicKey())
            update(CHALLENGE)
            verify(signature)
        }
        if (isOurs) ScannedQr.Total(bytes) else
            ScannedQr.Invalid("Ese QR total no es de esta app.")
    } catch (e: Exception) {
        ScannedQr.Invalid("El QR total está dañado.")
    }

    private fun readStudent(encoded: String): ScannedQr {
        val pass = verified(encoded)
        val isStudent = pass?.tier == AccessTier.BASIC.name ||
            pass?.tier == AccessTier.MEDIA.name
        return if (pass != null && isStudent) {
            ScannedQr.Student(pass, STUDENT_PREFIX + encoded)
        } else {
            ScannedQr.Invalid("Ese QR no es válido.")
        }
    }

    private fun readTeacher(encoded: String): ScannedQr {
        val pass = verified(encoded)
        val isTeacher = pass?.tier == AccessTier.TEACHER.name ||
            pass?.tier == AccessTier.TEACHER_BASIC.name
        return if (pass != null && isTeacher) {
            ScannedQr.Teacher(pass, TEACHER_PREFIX + encoded)
        } else {
            ScannedQr.Invalid("Ese QR no es válido.")
        }
    }

    // Contenido si la firma es buena; null si no.
    // ---
    // Content if the signature is good; null otherwise.
    private fun verified(encoded: String): StudentPass? = try {
        val body = encoded.substringBefore('.')
        val signature = Base64.decode(encoded.substringAfter('.'), FLAGS)
        val isValid = Signature.getInstance(ALGORITHM).run {
            initVerify(publicKey())
            update(body.toByteArray(Charsets.UTF_8))
            verify(signature)
        }
        if (!isValid) {
            null
        } else {
            gson.fromJson(
                String(Base64.decode(body, FLAGS), Charsets.UTF_8),
                StudentPass::class.java,
            )
        }
    } catch (e: Exception) {
        null
    }

    private fun publicKey(): PublicKey = KeyFactory.getInstance("EC")
        .generatePublic(
            X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)),
        )

    private fun privateKey(bytes: ByteArray): PrivateKey =
        KeyFactory.getInstance("EC")
            .generatePrivate(PKCS8EncodedKeySpec(bytes))
}
