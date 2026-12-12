package com.example.albalab.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.albalab.data.Notificaciones
import com.example.albalab.data.model.Colaboracion
import com.example.albalab.data.model.ColaboracionErrores
import com.example.albalab.data.model.ColaboracionUiState
import com.example.albalab.data.model.Rol
import com.example.albalab.data.model.TIPOS_COLABORACION
import com.example.albalab.data.remote.RetrofitMicroservicios
import com.example.albalab.data.repository.ColaboracionRepository
import com.example.albalab.ui.utils.formatearFecha
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Formulario "Quiero colaborar" y CRUD de colaboraciones contra el vinculacion-service.
// El repositorio se recibe por el constructor para poder simularlo en las pruebas
class ColaboracionViewModel @JvmOverloads constructor(
    application: Application,
    private val repositorio: ColaboracionRepository = ColaboracionRepository()
) : AndroidViewModel(application) {

    // Tipos que aparecen en la lista desplegable: dependen del rol del usuario
    private val _tipos = MutableStateFlow(TIPOS_COLABORACION)
    val tipos: StateFlow<List<String>> = _tipos

    // Se llama al abrir el formulario con el rol del usuario (privilegios por rol)
    fun configurarRol(rol: Rol) {
        _tipos.value = rol.tiposPermitidos
    }

    private val _formulario = MutableStateFlow(ColaboracionUiState())
    val formulario: StateFlow<ColaboracionUiState> = _formulario

    private val _colaboraciones = MutableStateFlow<List<Colaboracion>>(emptyList())
    val colaboraciones: StateFlow<List<Colaboracion>> = _colaboraciones

    private val _guardadoCorrectamente = MutableStateFlow(false)
    val guardadoCorrectamente: StateFlow<Boolean> = _guardadoCorrectamente

    // Mensaje cuando falla la conexión con el microservicio (null = sin error)
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // Pide al microservicio las colaboraciones del usuario (GET)
    fun cargarColaboraciones(correo: String) {
        viewModelScope.launch {
            try {
                _colaboraciones.value = repositorio.obtenerPorUsuario(correo)
                _error.value = null
            } catch (e: Exception) {
                _error.value = RetrofitMicroservicios.mensajeDeError(e)
            }
        }
    }

    // Deja el formulario limpio; tipo y nombre pueden venir ya marcados
    fun nuevoFormulario(tipo: String = "", nombre: String = "") {
        _formulario.value = ColaboracionUiState(tipo = tipo, nombre = nombre)
        _guardadoCorrectamente.value = false
    }

    // Carga una colaboración existente en el formulario para editarla
    fun editar(colaboracion: Colaboracion) {
        _formulario.value = ColaboracionUiState(
            id = colaboracion.id,
            nombre = colaboracion.nombre,
            tipo = colaboracion.tipo,
            cantidad = colaboracion.cantidad.toString(),
            fecha = colaboracion.fecha,
            mensaje = colaboracion.mensaje,
            recurrente = colaboracion.recurrente,
            aceptaContacto = colaboracion.aceptaContacto
        )
        _guardadoCorrectamente.value = false
    }

    fun onNombreChange(valor: String) {
        _formulario.update { it.copy(nombre = valor, errores = it.errores.copy(nombre = null)) }
    }

    // Al cambiar el tipo se borra la cantidad, porque cada tipo pide un dato distinto
    fun onTipoChange(valor: String) {
        _formulario.update {
            it.copy(tipo = valor, cantidad = "", errores = it.errores.copy(tipo = null, cantidad = null))
        }
    }

    // Solo acepta dígitos, igual que el formulario del profe
    fun onCantidadChange(valor: String) {
        if (valor.all { it.isDigit() }) {
            _formulario.update { it.copy(cantidad = valor, errores = it.errores.copy(cantidad = null)) }
        }
    }

    // El campo numérico cambia según el tipo de colaboración
    fun etiquetaCantidad(tipo: String): String {
        return when (tipo) {
            "Donación" -> "Monto a donar (CLP)"
            "Compra de productos" -> "Cantidad de productos"
            else -> "Personas que participan"
        }
    }

    // El texto del switch también se adapta al tipo
    fun etiquetaRecurrente(tipo: String): String {
        return when (tipo) {
            "Donación" -> "Donación mensual"
            "Compra de productos" -> "Pedido mensual"
            "" -> "Colaboración mensual"
            else -> "Participar todos los meses"
        }
    }

    // Texto que se muestra en "Mis registros", por ejemplo "$20000 CLP" o "3 persona(s)"
    fun describirCantidad(tipo: String, cantidad: Int): String {
        return when (tipo) {
            "Donación" -> "\$$cantidad CLP"
            "Compra de productos" -> "$cantidad producto(s)"
            else -> "$cantidad persona(s)"
        }
    }

    fun onFechaChange(valor: Long?) {
        _formulario.update { it.copy(fecha = valor, errores = it.errores.copy(fecha = null)) }
    }

    fun onMensajeChange(valor: String) {
        _formulario.update { it.copy(mensaje = valor, errores = it.errores.copy(mensaje = null)) }
    }

    fun onRecurrenteChange(valor: Boolean) {
        _formulario.update { it.copy(recurrente = valor) }
    }

    fun onAceptaContactoChange(valor: Boolean) {
        _formulario.update { it.copy(aceptaContacto = valor, errores = it.errores.copy(aceptaContacto = null)) }
    }

    // Reglas del formulario. La pantalla no valida nada: solo muestra estos errores
    fun validarFormulario(): Boolean {
        val datos = _formulario.value
        val cantidad = datos.cantidad.toIntOrNull()
        val unDia = 24 * 60 * 60 * 1000L

        // La regla del número depende del tipo elegido
        var errorCantidad: String? = null
        if (datos.tipo == "Donación") {
            if (cantidad == null || cantidad < 1000 || cantidad > 10000000) {
                errorCantidad = "Ingresa un monto entre 1.000 y 10.000.000 CLP"
            }
        } else if (datos.tipo.isNotBlank()) {
            if (cantidad == null || cantidad < 1 || cantidad > 500) {
                errorCantidad = "Ingresa un número entre 1 y 500"
            }
        }

        var errorFecha: String? = null
        if (datos.fecha == null) {
            errorFecha = "Selecciona una fecha"
        } else if (datos.fecha < System.currentTimeMillis() - unDia) {
            errorFecha = "La fecha no puede ser anterior a hoy"
        }

        val errores = ColaboracionErrores(
            nombre = if (datos.nombre.trim().length < 3) "Escribe al menos 3 letras" else null,
            tipo = when {
                datos.tipo.isBlank() -> "Elige cómo quieres colaborar"
                datos.tipo !in _tipos.value -> "Tu tipo de cuenta no permite esta colaboración"
                else -> null
            },
            cantidad = errorCantidad,
            fecha = errorFecha,
            mensaje = if (datos.mensaje.trim().length < 10) "Cuéntanos un poco más (mínimo 10 caracteres)" else null,
            aceptaContacto = if (!datos.aceptaContacto) "Debes aceptar que te contactemos" else null
        )
        _formulario.update { it.copy(errores = errores) }
        return errores == ColaboracionErrores()
    }

    fun guardar(correoUsuario: String) {
        if (!validarFormulario()) return
        val datos = _formulario.value
        val esNueva = datos.id == 0
        viewModelScope.launch {
            try {
                // POST si es nueva, PUT si se está editando
                repositorio.guardar(
                    Colaboracion(
                        id = datos.id,
                        usuarioCorreo = correoUsuario,
                        nombre = datos.nombre.trim(),
                        tipo = datos.tipo,
                        cantidad = datos.cantidad.toInt(),
                        fecha = datos.fecha ?: System.currentTimeMillis(),
                        mensaje = datos.mensaje.trim(),
                        recurrente = datos.recurrente,
                        aceptaContacto = datos.aceptaContacto
                    )
                )
                if (esNueva) {
                    // Notificación local al instante (bonus track)
                    Notificaciones.mostrar(
                        getApplication(),
                        "Colaboración registrada",
                        "Gracias. El equipo de Alba Lab te contactará pronto."
                    )
                    programarRecordatorio(datos.tipo, datos.fecha ?: System.currentTimeMillis())
                }
                _formulario.value = ColaboracionUiState(nombre = datos.nombre)
                _guardadoCorrectamente.value = true
                _error.value = null
                cargarColaboraciones(correoUsuario)
            } catch (e: Exception) {
                _error.value = RetrofitMicroservicios.mensajeDeError(e)
            }
        }
    }

    // Recordatorio del día de contacto. La fecha del DatePicker es la medianoche (UTC) del día elegido:
    // si ya pasó, la fecha es hoy y el recordatorio llega en 20 segundos;
    // si no, llega justo a esa hora (la noche anterior en Chile) avisando que es mañana
    private fun programarRecordatorio(tipo: String, fecha: Long) {
        val retraso = fecha - System.currentTimeMillis()
        val esHoy = retraso <= 0
        Notificaciones.programarRecordatorio(
            getApplication(),
            titulo = "Recordatorio: $tipo",
            texto = if (esHoy) {
                "Hoy el equipo de Alba Lab te contactará por tu colaboración. Revisa tu correo y tu teléfono."
            } else {
                "Mañana (${formatearFecha(fecha)}) el equipo de Alba Lab te contactará por tu colaboración."
            },
            retrasoMillis = if (esHoy) 20_000L else retraso
        )
    }

    fun ocultarMensaje() {
        _guardadoCorrectamente.value = false
    }

    // DELETE en el microservicio y luego se vuelve a pedir la lista
    fun eliminar(colaboracion: Colaboracion) {
        viewModelScope.launch {
            try {
                repositorio.eliminar(colaboracion)
                cargarColaboraciones(colaboracion.usuarioCorreo)
            } catch (e: Exception) {
                _error.value = RetrofitMicroservicios.mensajeDeError(e)
            }
        }
    }
}
