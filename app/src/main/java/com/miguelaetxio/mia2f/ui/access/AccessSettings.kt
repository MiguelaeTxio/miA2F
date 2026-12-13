package com.miguelaetxio.mia2f.ui.access

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.miguelaetxio.mia2f.data.access.AccessQr
import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.access.AccessTier
import com.miguelaetxio.mia2f.data.access.ScannedQr
import com.miguelaetxio.mia2f.data.access.StudentPass
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.ui.common.SecureScreen
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

/**
 * Access tab and student QR generator of Settings (H15).
 * ---
 * Pestaña de acceso y generador de QR de alumnos de Ajustes (H15).
 */
@HiltViewModel
class AccessSettingsViewModel @Inject constructor(
    private val accessRepository: AccessRepository,
    courseRepository: CourseRepository,
) : ViewModel() {

    val access = accessRepository.state
    val catalog = courseRepository.catalog

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _qr = MutableStateFlow<GeneratedQr?>(null)
    val qr: StateFlow<GeneratedQr?> = _qr.asStateFlow()

    /**
     * Only the TOTAL QR is accepted here; a student QR is used when the
     * app is first opened or the access expires.
     * ---
     * Aquí solo vale el QR TOTAL; el de alumno se usa al abrir la app
     * por primera vez o al caducar el acceso.
     */
    fun onScanned(raw: String?) {
        _message.value = when (val qr = AccessQr.read(raw)) {
            is ScannedQr.Total -> {
                accessRepository.activateTotal(qr.privateKey)
                null
            }
            is ScannedQr.Student -> "Ese es un QR de alumno: solo hace " +
                "falta al empezar el curso."
            is ScannedQr.Teacher -> "Ese es un QR de profesorado: se " +
                "escanea al instalar la app."
            is ScannedQr.Invalid -> qr.message
        }
    }

    fun onError(message: String) {
        _message.value = message
    }

    /**
     * Signs a new student QR (TOTAL version).
     * ---
     * Firma un QR de alumno nuevo (versión TOTAL).
     */
    fun generate(tier: AccessTier, expires: LocalDate, geminiKey: String) {
        val key = accessRepository.signingKey() ?: run {
            _message.value = "Falta la clave de firma: vuelve a escanear " +
                "el QR total."
            return
        }
        if (tier.isTeacher) {
            generateTeacher(key, expires, geminiKey.trim())
            return
        }
        if (tier == AccessTier.MEDIA && geminiKey.isBlank()) {
            _message.value = "La versión media necesita la clave de " +
                "Gemini de la Escuela."
            return
        }
        if (!expires.isAfter(LocalDate.now())) {
            _message.value = "La caducidad tiene que ser una fecha futura."
            return
        }
        val pass = StudentPass(
            tier = tier.name,
            expires = expires.toString(),
            issued = LocalDate.now().toString(),
            geminiKey = geminiKey.trim().takeIf {
                tier == AccessTier.MEDIA && it.isNotEmpty()
            },
        )
        _message.value = null
        _qr.value = GeneratedQr(
            tier = tier,
            expires = expires,
            content = AccessQr.signStudent(pass, key),
        )
    }

    // Profesorado (S6): lleva dentro los QR de alumnos ya firmados, el
    // de la media solo si hay clave de la Escuela.
    // ---
    // Teachers (S6): carries the student QRs already signed, the MEDIA
    // one only if there is a school key.
    private fun generateTeacher(
        key: ByteArray,
        expires: LocalDate,
        schoolKey: String,
    ) {
        if (!expires.isAfter(LocalDate.now())) {
            _message.value = "La caducidad tiene que ser una fecha futura."
            return
        }
        val today = LocalDate.now().toString()
        fun student(tier: AccessTier, gemini: String?) = AccessQr.signStudent(
            StudentPass(tier.name, expires.toString(), today, gemini), key,
        )
        val hasKey = schoolKey.isNotEmpty()
        val tier = if (hasKey) AccessTier.TEACHER else
            AccessTier.TEACHER_BASIC
        val pass = StudentPass(
            tier = tier.name,
            expires = expires.toString(),
            issued = today,
            geminiKey = schoolKey.takeIf { hasKey },
            basicQr = student(AccessTier.BASIC, null),
            mediaQr = if (hasKey) student(AccessTier.MEDIA, schoolKey) else
                null,
        )
        _message.value = null
        _qr.value = GeneratedQr(
            tier = tier,
            expires = expires,
            content = AccessQr.signTeacher(pass, key),
        )
    }

    fun clear() {
        _qr.value = null
    }

    /**
     * Student QRs the teacher version can show.
     * ---
     * QR de alumnos que puede enseñar la versión de profesorado.
     */
    fun teacherStudentQrs(): Map<AccessTier, String> =
        accessRepository.teacherStudentQrs()
}

/**
 * A signed student QR ready to show or share.
 * ---
 * Un QR de alumno firmado, listo para enseñar o compartir.
 */
data class GeneratedQr(
    val tier: AccessTier,
    val expires: LocalDate,
    val content: String,
)

/**
 * Access tab (BASIC and MEDIA): version, course of the year, expiry,
 * and the way to the TOTAL version.
 * ---
 * Pestaña de acceso (BÁSICA y MEDIA): versión, curso del año,
 * caducidad y el paso a la versión TOTAL.
 */
@Composable
fun AccessSection(viewModel: AccessSettingsViewModel = hiltViewModel()) {
    val access by viewModel.access.collectAsState()
    val catalog by viewModel.catalog.collectAsState()
    val message by viewModel.message.collectAsState()
    val context = LocalContext.current
    val courseTitle = catalog.firstOrNull { it.id == access.courseId }?.title
        ?: access.courseId.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Versión: ${access.tier.label}")
        if (courseTitle.isNotEmpty()) Text("Curso de este año: $courseTitle")
        access.expires?.let {
            Text("Caduca el ${AccessRepository.spanishDate(it)}")
        }
        Text(
            if (access.tier.hasAi) {
                "Incluye la corrección de redacción y pronunciación con IA."
            } else {
                "Sin corrección con IA: la redacción no aparece y la " +
                    "pronunciación es para compararte con el modelo."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
        )
        GlassButtonBox(
            onClick = {
                scanAccessQr(context, viewModel::onScanned, viewModel::onError)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            accent = Mia2fColors.Violet,
        ) {
            Text("Acceder a la versión total", fontWeight = FontWeight.SemiBold)
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

/**
 * Student QR generator (TOTAL): version, expiry date (end of the school
 * year by default) and, for MEDIA, the school's Gemini key. The QR is
 * only shown to be scanned: no sharing nor screenshots (S6).
 * ---
 * Generador de QR de alumnos (TOTAL): versión, fecha de caducidad
 * (final del año lectivo por defecto) y, en la MEDIA, la clave de
 * Gemini de la Escuela. El QR solo se muestra para escanearlo: sin
 * compartir ni capturas (S6).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentQrSection(viewModel: AccessSettingsViewModel = hiltViewModel()) {
    val qr by viewModel.qr.collectAsState()
    val message by viewModel.message.collectAsState()
    val context = LocalContext.current
    var tier by remember { mutableStateOf(AccessTier.BASIC) }
    var expires by remember { mutableStateOf(defaultExpiry()) }
    var schoolKey by remember { mutableStateOf("") }
    var pickDate by remember { mutableStateOf(false) }
    var showInstall by remember { mutableStateOf(false) }
    if (showInstall) {
        InstallQr(onBack = { showInstall = false })
        return
    }
    val current = qr
    if (current != null) {
        // Sin compartir ni capturas (Miguel Ángel, S6): el QR de acceso
        // solo se enseña en pantalla.
        // ---
        // No sharing nor screenshots (Miguel Ángel, S6): the access QR
        // is only shown on screen.
        SecureScreen()
        val bitmap = remember(current.content) { qrBitmap(current.content) }
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Versión ${current.tier.label.lowercase()} · caduca el " +
                    AccessRepository.spanishDate(current.expires),
                fontWeight = FontWeight.SemiBold,
            )
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "QR para los alumnos",
                modifier = Modifier.size(260.dp),
            )
            Text(
                if (current.tier.isTeacher) {
                    "Para que la profesora lo escanee al instalar la app. " +
                        "No se puede compartir ni hacer captura."
                } else {
                    "Para que el alumno lo escanee desde su móvil. No se " +
                        "puede compartir ni hacer captura."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
            TextButton(onClick = viewModel::clear) { Text("Otro QR") }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Un QR por año lectivo. Cada alumno lo escanea una vez y elige " +
                "su curso hasta la fecha de caducidad.",
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(AccessTier.BASIC, AccessTier.MEDIA, AccessTier.TEACHER)
                .forEach { option ->
                    GlassButtonBox(
                        onClick = { tier = option },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        accent = if (tier == option) Mia2fColors.Mint else
                            Mia2fColors.Blue,
                    ) {
                        Text(
                            (if (tier == option) "✓ " else "") +
                                if (option.isTeacher) "Profes." else
                                    option.label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
        }
        Text(
            when {
                tier == AccessTier.MEDIA ->
                    "Media: con corrección de redacción y pronunciación, " +
                        "pagada con la clave de Gemini de la Escuela."
                tier.isTeacher ->
                    "Profesorado: la app como la media (con la clave de la " +
                        "Escuela, si la pones), cualquier curso y los QR " +
                        "de alumnos de este año para enseñarlos. No puede " +
                        "crear QR."
                else -> "Básica: todo el contenido fijo, sin IA."
            },
            style = MaterialTheme.typography.bodySmall,
        )
        if (tier == AccessTier.MEDIA || tier.isTeacher) {
            OutlinedTextField(
                value = schoolKey,
                onValueChange = { schoolKey = it },
                label = {
                    Text(
                        if (tier.isTeacher) {
                            "Clave de Gemini de la Escuela (si la hay)"
                        } else {
                            "Clave de Gemini de la Escuela"
                        },
                    )
                },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        TextButton(onClick = { pickDate = true }) {
            Text("Caduca el ${AccessRepository.spanishDate(expires)} (cambiar)")
        }
        GlassButtonBox(
            onClick = { viewModel.generate(tier, expires, schoolKey) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            accent = Mia2fColors.Mint,
        ) {
            Text("Generar QR", fontWeight = FontWeight.SemiBold)
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = { showInstall = true }) {
            Text("📥 QR para instalar la app")
        }
    }
    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = expires.atStartOfDay()
                .toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        expires = Instant.ofEpochMilli(it)
                            .atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickDate = false
                }) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { pickDate = false }) { Text("Cancelar") }
            },
        ) { DatePicker(state = state) }
    }
}

// Por defecto, el 30 de junio que cierra el año lectivo en curso.
// ---
// By default, the 30 June that closes the current school year.
private fun defaultExpiry(): LocalDate {
    val today = LocalDate.now()
    val june = LocalDate.of(today.year, END_MONTH, END_DAY)
    return if (today.isAfter(june)) june.plusYears(1) else june
}

/**
 * Install QR (Miguel Ángel, S6): the link to the latest APK, to scan
 * with the phone camera before installing; the app then asks for the
 * access QR.
 * ---
 * QR de instalación (Miguel Ángel, S6): el enlace al último APK, para
 * escanearlo con la cámara del móvil antes de instalar; después la app
 * pide el QR de acceso.
 */
@Composable
private fun InstallQr(onBack: () -> Unit) {
    val context = LocalContext.current
    val bitmap = remember { qrBitmap(INSTALL_URL) }
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Instalar miA2F", fontWeight = FontWeight.SemiBold)
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "QR para instalar la app",
            modifier = Modifier.size(260.dp),
        )
        Text(
            "Se escanea con la cámara del móvil: descarga la última " +
                "versión. Android pedirá permiso para instalar apps de " +
                "esta fuente. Al abrirla, la app pide el QR de acceso.",
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = {
                share(context, bitmap, "miA2F QR instalar.png")
            }) { Text("Compartir") }
            TextButton(onClick = onBack) { Text("Volver") }
        }
    }
}

private fun share(context: Context, bitmap: Bitmap, fileName: String) {
    val dir = File(context.cacheDir, "student_qr").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val file = File(dir, fileName)
    file.outputStream().use {
        bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
    }
    val uri = FileProvider.getUriForFile(
        context, "${context.packageName}.fileprovider", file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir el QR"))
}

private fun qrBitmap(content: String, sizePx: Int = 720): Bitmap {
    val matrix = QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        sizePx,
        sizePx,
        mapOf(EncodeHintType.MARGIN to 2),
    )
    val pixels = IntArray(sizePx * sizePx) { index ->
        if (matrix[index % sizePx, index / sizePx]) Color.BLACK else Color.WHITE
    }
    return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
}

private const val END_MONTH = 6
private const val END_DAY = 30
private const val PNG_QUALITY = 100

// Siempre la última versión publicada (el APK se llama igual en cada
// Release de miA2FReleases).
// ---
// Always the latest published version (the APK has the same name in
// every miA2FReleases Release).
private const val INSTALL_URL =
    "https://github.com/MiguelaeTxio/miA2FReleases/releases/latest/" +
        "download/miA2F.apk"

/**
 * Teacher version (S6): shows the student QRs of the year that came in
 * the teacher QR, one at a time, with no sharing nor screenshots. It
 * cannot make new ones.
 * ---
 * Versión de profesorado (S6): enseña los QR de alumnos del año que
 * venían en el QR de profesorado, uno cada vez, sin compartir ni
 * capturas. No puede crear otros.
 */
@Composable
fun TeacherQrSection(viewModel: AccessSettingsViewModel = hiltViewModel()) {
    val access by viewModel.access.collectAsState()
    val qrs = remember(access) { viewModel.teacherStudentQrs() }
    var shown by remember { mutableStateOf(qrs.keys.firstOrNull()) }
    SecureScreen()
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (qrs.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                qrs.keys.forEach { option ->
                    GlassButtonBox(
                        onClick = { shown = option },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        accent = if (shown == option) Mia2fColors.Mint else
                            Mia2fColors.Blue,
                    ) {
                        Text(
                            (if (shown == option) "✓ " else "") + option.label,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        val content = shown?.let { qrs[it] }
        if (content == null) {
            Text("No hay QR de alumnos en este móvil.")
        } else {
            val bitmap = remember(content) { qrBitmap(content) }
            Text(
                "Versión ${shown?.label?.lowercase()} · caduca el " +
                    (access.expires?.let { AccessRepository.spanishDate(it) }
                        ?: ""),
                fontWeight = FontWeight.SemiBold,
            )
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "QR para los alumnos",
                modifier = Modifier.size(260.dp),
            )
            Text(
                "Cada alumno lo escanea al abrir la app y elige su curso. " +
                    "No se puede compartir ni hacer captura.",
                style = MaterialTheme.typography.bodySmall,
                color = Mia2fColors.TextSoft,
            )
        }
    }
}

