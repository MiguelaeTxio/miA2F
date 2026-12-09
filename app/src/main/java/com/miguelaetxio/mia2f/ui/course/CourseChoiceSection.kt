package com.miguelaetxio.mia2f.ui.course

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.miguelaetxio.mia2f.data.course.CourseEntry
import com.miguelaetxio.mia2f.data.course.CourseRepository
import com.miguelaetxio.mia2f.data.course.RefreshResult
import com.miguelaetxio.mia2f.ui.theme.GlassButtonBox
import com.miguelaetxio.mia2f.ui.theme.Mia2fColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Catalogue of miCursos and the active course, for the course tab of
 * Settings (S6, H14).
 * ---
 * Catálogo de miCursos y curso activo, para la pestaña Curso de
 * Ajustes (S6, H14).
 */
@HiltViewModel
class CourseChoiceViewModel @Inject constructor(
    private val courseRepository: CourseRepository,
) : ViewModel() {

    val catalog: StateFlow<List<CourseEntry>> = courseRepository.catalog
    val activeCourseId: StateFlow<String> = courseRepository.activeCourseId

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        if (catalog.value.isEmpty()) {
            run { courseRepository.refresh() }
        }
    }

    /**
     * Makes the course the active one.
     * ---
     * Pasa a ser activo el curso.
     */
    fun choose(courseId: String) {
        run { courseRepository.selectCourse(courseId) }
    }

    private fun run(block: suspend () -> RefreshResult) {
        _isBusy.value = true
        _message.value = null
        viewModelScope.launch {
            _message.value = when (val result = block()) {
                is RefreshResult.Error -> result.message
                is RefreshResult.Offline -> if (result.cachedVersion ==
                    null
                ) {
                    "Sin conexión: el curso se descargará en cuanto " +
                        "haya Internet."
                } else {
                    null
                }
                else -> null
            }
            _isBusy.value = false
        }
    }
}

/**
 * List of courses to choose from. Each course keeps its own progress,
 * so switching never loses anything.
 * ---
 * Lista de cursos para elegir. Cada curso guarda su propio progreso,
 * así que cambiar no pierde nada.
 */
@Composable
fun CourseChoiceSection(
    viewModel: CourseChoiceViewModel = hiltViewModel(),
) {
    val catalog by viewModel.catalog.collectAsState()
    val activeId by viewModel.activeCourseId.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val message by viewModel.message.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Cada curso guarda su propio progreso: cambiar de curso no " +
                "borra nada.",
            style = MaterialTheme.typography.bodySmall,
            color = Mia2fColors.TextSoft,
        )
        if (catalog.isEmpty() && !isBusy) {
            Text(
                "La lista de cursos aún no se ha descargado.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        catalog.forEach { entry ->
            val isActive = entry.id == activeId
            GlassButtonBox(
                onClick = { viewModel.choose(entry.id) },
                modifier = Modifier.fillMaxWidth(),
                accent = if (isActive) Mia2fColors.Mint else
                    Mia2fColors.Blue,
                enabled = !isBusy,
                contentAlignment = Alignment.CenterStart,
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        (if (isActive) "✓ " else "") + entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (isActive) "Curso actual" else
                            "Toca para pasarte a este curso",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mia2fColors.TextSoft,
                    )
                }
            }
        }
        if (isBusy) CircularProgressIndicator()
        message?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
    }
}
