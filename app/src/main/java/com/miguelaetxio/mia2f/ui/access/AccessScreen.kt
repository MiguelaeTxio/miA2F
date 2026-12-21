package com.miguelaetxio.mia2f.ui.access

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.miguelaetxio.mia2f.data.access.AccessQr
import com.miguelaetxio.mia2f.data.access.AccessRepository
import com.miguelaetxio.mia2f.data.access.AccessTier
import com.miguelaetxio.mia2f.data.access.ScannedQr
import com.miguelaetxio.mia2f.data.access.StudentPass
import com.miguelaetxio.mia2f.data.course.CourseEntry
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.settings.ApiKeyStore
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.GlassPanel
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Steps of the activation (H15).
 * ---
 * Pasos de la activación (H15).
 */
sealed class AccessStep {
    data class Scan(val message: String? = null) : AccessStep()
    data class ChooseCourse(
        val pass: StudentPass,
        val catalog: List<CourseEntry>,
        val isLoading: Boolean,
    ) : AccessStep()
}

/**
 * Activation by QR (H15): the school QR (BASIC/MEDIA), then the course
 * for the school year; or the TOTAL QR.
 * ---
 * Activación por QR (H15): el QR de la Escuela (BÁSICA/MEDIA) y
 * después el curso del año lectivo; o el QR TOTAL.
 */
@HiltViewModel
class AccessViewModel @Inject constructor(
    private val accessRepository: AccessRepository,
    private val courseRepository: CourseRepository,
    private val apiKeyStore: ApiKeyStore,
) : ViewModel() {

    private val _step = MutableStateFlow<AccessStep>(AccessStep.Scan())
    val step: StateFlow<AccessStep> = _step.asStateFlow()

    val access = accessRepository.state

    /**
     * Reads a scanned QR and moves to the next step.
     * ---
     * Lee un QR escaneado y pasa al paso siguiente.
     */
    // QR de alumno recién leído, para guardarlo al elegir curso (S8,
    // H16: prueba para las clasificaciones).
    // ---
    // Student QR just read, kept when the course is chosen (S8, H16:
    // proof for the leaderboards).
    private var scannedRaw = ""

    fun onScanned(raw: String?) {
        when (val qr = AccessQr.read(raw)) {
            is ScannedQr.Total -> {
                accessRepository.activateTotal(qr.privateKey)
                _step.value = AccessStep.Scan()
            }
            is ScannedQr.Invalid -> _step.value = AccessStep.Scan(qr.message)
            is ScannedQr.Teacher -> {
                val problem = accessRepository.checkStudentPass(qr.pass)
                if (problem != null) {
                    _step.value = AccessStep.Scan(problem)
                    return
                }
                viewModelScope.launch {
                    qr.pass.geminiKey?.takeIf { it.isNotBlank() }?.let {
                        apiKeyStore.saveKey(it)
                    }
                    accessRepository.activateTeacher(qr.pass, qr.raw)
                    _step.value = AccessStep.Scan()
                }
            }
            is ScannedQr.Student -> {
                val problem = accessRepository.checkStudentPass(qr.pass)
                if (problem != null) {
                    _step.value = AccessStep.Scan(problem)
                    return
                }
                scannedRaw = qr.raw
                val catalog = courseRepository.catalog.value
                _step.value = AccessStep.ChooseCourse(
                    qr.pass, catalog, isLoading = catalog.isEmpty(),
                )
                if (catalog.isEmpty()) {
                    viewModelScope.launch {
                        courseRepository.refresh()
                        _step.value = AccessStep.ChooseCourse(
                            qr.pass, courseRepository.catalog.value,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun onScanError(message: String) {
        _step.value = AccessStep.Scan(message)
    }

    /**
     * Activates the student version with the chosen course.
     * ---
     * Activa la versión de alumno con el curso elegido.
     */
    fun choose(pass: StudentPass, courseId: String) {
        viewModelScope.launch {
            pass.geminiKey?.takeIf { it.isNotBlank() }?.let {
                apiKeyStore.saveKey(it)
            }
            accessRepository.activateStudent(pass, courseId, scannedRaw)
            courseRepository.selectCourse(courseId)
            _step.value = AccessStep.Scan()
        }
    }

    fun cancel() {
        _step.value = AccessStep.Scan()
    }
}

/**
 * Opens the phone's QR scanner (Google Play services, no camera
 * permission) and hands over the raw text.
 * ---
 * Abre el lector de QR del móvil (Google Play services, sin permiso de
 * cámara) y entrega el texto leído.
 */
fun scanAccessQr(
    context: Context,
    onRaw: (String?) -> Unit,
    onError: (String) -> Unit,
) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    GmsBarcodeScanning.getClient(context, options)
        .startScan()
        .addOnSuccessListener { onRaw(it.rawValue) }
        .addOnFailureListener { e ->
            onError("No se pudo abrir el escáner: ${e.message}")
        }
}

/**
 * Screen shown while this phone has no access (or it has expired):
 * scan the school's QR and choose the course, with a clear warning
 * that only one course per school year can be chosen.
 * ---
 * Pantalla mientras este móvil no tiene acceso (o ha caducado):
 * escanear el QR de la Escuela y elegir el curso, con el aviso claro
 * de que solo se puede elegir un curso por año lectivo.
 */
@Composable
fun AccessScreen(viewModel: AccessViewModel = hiltViewModel()) {
    val step by viewModel.step.collectAsState()
    val access by viewModel.access.collectAsState()
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "miA2F",
            fontSize = 34.sp,
            lineHeight = 39.sp,
            fontWeight = FontWeight.Bold,
        )
        when (val current = step) {
            is AccessStep.Scan -> {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (access.isExpired) {
                                "Tu acceso caducó el " +
                                    (access.expires?.let {
                                        AccessRepository.spanishDate(it)
                                    } ?: "") +
                                    ". Pide en la Escuela el código QR " +
                                    "del curso actual."
                            } else {
                                "Para usar la app, escanea el código QR " +
                                    "que te enseñan en la Escuela."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        current.message?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                GlassButtonBox(
                    onClick = {
                        scanAccessQr(
                            context, viewModel::onScanned,
                            viewModel::onScanError,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    accent = Mia2fColors.Mint,
                ) {
                    Text(
                        "📷  Escanear código QR",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            is AccessStep.ChooseCourse -> ChooseCourse(current, viewModel)
        }
    }
}

@Composable
private fun ChooseCourse(
    step: AccessStep.ChooseCourse,
    viewModel: AccessViewModel,
) {
    val expires = LocalDate.parse(step.pass.expires)
    var pending by remember { mutableStateOf<CourseEntry?>(null) }
    Text(
        "Elige tu curso",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
    )
    GlassPanel(modifier = Modifier.fillMaxWidth(), accent = Mia2fColors.Amber) {
        Text(
            "Elige el curso en el que estás matriculado. Solo puedes " +
                "elegir uno por año lectivo y el acceso caduca el " +
                "${AccessRepository.spanishDate(expires)}.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (step.isLoading) CircularProgressIndicator()
    if (!step.isLoading && step.catalog.isEmpty()) {
        Text(
            "No se pudo descargar la lista de cursos. Comprueba la " +
                "conexión y vuelve a escanear el QR.",
            textAlign = TextAlign.Center,
        )
    }
    step.catalog.forEach { entry ->
        GlassButtonBox(
            onClick = { pending = entry },
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            accent = Mia2fColors.Blue,
        ) {
            Text(entry.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    TextButton(onClick = viewModel::cancel) { Text("Cancelar") }
    pending?.let { entry ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("¿${entry.title}?") },
            text = {
                Text(
                    "Este será tu curso hasta el " +
                        "${AccessRepository.spanishDate(expires)}. No " +
                        "podrás cambiarlo este año lectivo." +
                        if (step.pass.tier == AccessTier.MEDIA.name) {
                            " Incluye la corrección de redacción y " +
                                "pronunciación con IA."
                        } else {
                            ""
                        },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    viewModel.choose(step.pass, entry.id)
                }) { Text("Elegir este curso") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text("Volver") }
            },
        )
    }
}
