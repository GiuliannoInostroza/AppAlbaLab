package com.example.albalab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.albalab.data.model.NuevoPrograma
import com.example.albalab.data.model.Programa
import com.example.albalab.data.remote.RetrofitMicroservicios
import com.example.albalab.data.repository.ProgramaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Catálogo con filtro dinámico: los programas llegan del contenidos-service
// y la lista se filtra con cada letra que se escribe
// Formulario "Agregar programa" (solo administrador)
data class NuevoProgramaUiState(
    val nombre: String = "",
    val categoria: String = "Programa",
    val descripcion: String = "",
    val destinoAporte: String = "",
    val errores: NuevoProgramaErrores = NuevoProgramaErrores()
)

data class NuevoProgramaErrores(
    val nombre: String? = null,
    val descripcion: String? = null,
    val destinoAporte: String? = null,
    val general: String? = null
)

class ProgramasViewModel(
    private val repositorio: ProgramaRepository = ProgramaRepository()
) : ViewModel() {

    private var todos: List<Programa> = emptyList()

    private val _busqueda = MutableStateFlow("")
    val busqueda: StateFlow<String> = _busqueda

    private val _programasFiltrados = MutableStateFlow<List<Programa>>(emptyList())
    val programasFiltrados: StateFlow<List<Programa>> = _programasFiltrados

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // Se llama al abrir la pantalla (ya con sesión iniciada, porque el gateway pide token)
    fun cargarProgramas() {
        viewModelScope.launch {
            try {
                todos = repositorio.obtenerProgramas()
                _error.value = null
                onBusquedaChange(_busqueda.value)
            } catch (e: Exception) {
                _error.value = RetrofitMicroservicios.mensajeDeError(e)
            }
        }
    }

    // ---------- Agregar programa (solo administrador) ----------
    val categorias = listOf("Programa", "Producto", "Servicio RSE")

    private val _nuevo = MutableStateFlow(NuevoProgramaUiState())
    val nuevo: StateFlow<NuevoProgramaUiState> = _nuevo

    fun onNuevoNombreChange(valor: String) {
        _nuevo.update { it.copy(nombre = valor, errores = it.errores.copy(nombre = null, general = null)) }
    }

    fun onNuevaCategoriaChange(valor: String) {
        _nuevo.update { it.copy(categoria = valor) }
    }

    fun onNuevaDescripcionChange(valor: String) {
        _nuevo.update { it.copy(descripcion = valor, errores = it.errores.copy(descripcion = null, general = null)) }
    }

    fun onNuevoDestinoChange(valor: String) {
        _nuevo.update { it.copy(destinoAporte = valor, errores = it.errores.copy(destinoAporte = null, general = null)) }
    }

    fun validarNuevo(): Boolean {
        val datos = _nuevo.value
        val errores = NuevoProgramaErrores(
            nombre = if (datos.nombre.trim().length < 3) "El nombre debe tener al menos 3 letras" else null,
            descripcion = if (datos.descripcion.trim().length < 10) "Describe el programa (mínimo 10 caracteres)" else null,
            destinoAporte = if (datos.destinoAporte.trim().length < 5) "Indica en qué se usa el aporte" else null
        )
        _nuevo.update { it.copy(errores = errores) }
        return errores == NuevoProgramaErrores()
    }

    // El tipo de colaboración se deduce de la categoría
    fun tipoSegunCategoria(categoria: String): String {
        return when (categoria) {
            "Producto" -> "Compra de productos"
            "Servicio RSE" -> "Alianza empresarial"
            else -> "Donación"
        }
    }

    // POST /programas y luego recarga la lista. Devuelve el resultado por onExito
    fun crearPrograma(onExito: () -> Unit) {
        if (!validarNuevo()) return
        val datos = _nuevo.value
        viewModelScope.launch {
            try {
                repositorio.crear(
                    NuevoPrograma(
                        nombre = datos.nombre.trim(),
                        categoria = datos.categoria,
                        descripcion = datos.descripcion.trim(),
                        destinoAporte = datos.destinoAporte.trim(),
                        tipoColaboracion = tipoSegunCategoria(datos.categoria)
                    )
                )
                _nuevo.value = NuevoProgramaUiState()
                cargarProgramas()
                onExito()
            } catch (e: Exception) {
                _nuevo.update { it.copy(errores = it.errores.copy(general = RetrofitMicroservicios.mensajeDeError(e))) }
            }
        }
    }

    fun onBusquedaChange(texto: String) {
        _busqueda.value = texto
        _programasFiltrados.value = todos.filter { programa ->
            programa.nombre.contains(texto, ignoreCase = true) ||
                programa.categoria.contains(texto, ignoreCase = true) ||
                programa.descripcion.contains(texto, ignoreCase = true)
        }
    }
}
