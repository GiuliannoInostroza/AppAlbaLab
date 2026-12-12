package com.example.albalab.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.albalab.data.Notificaciones
import com.example.albalab.data.local.AppDatabase
import com.example.albalab.data.local.SesionDataStore
import com.example.albalab.data.model.LoginErrores
import com.example.albalab.data.model.LoginUiState
import com.example.albalab.data.model.RecuperarErrores
import com.example.albalab.data.model.RecuperarUiState
import com.example.albalab.data.model.RegistroErrores
import com.example.albalab.data.model.RegistroUiState
import com.example.albalab.data.model.Rol
import com.example.albalab.data.model.Usuario
import com.example.albalab.data.remote.RetrofitMicroservicios
import com.example.albalab.data.repository.UsuarioRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Lógica de login, registro, roles, recuperar contraseña, sesión y perfil.
// El repositorio y la sesión se reciben por el constructor: la app usa los reales
// y las pruebas unitarias pasan unos simulados (MockK)
class UsuarioViewModel @JvmOverloads constructor(
    application: Application,
    private val repositorio: UsuarioRepository = UsuarioRepository(
        AppDatabase.obtenerBaseDeDatos(application).usuarioDao()
    ),
    private val sesion: SesionDataStore = SesionDataStore(application)
) : AndroidViewModel(application) {

    private val _login = MutableStateFlow(LoginUiState())
    val login: StateFlow<LoginUiState> = _login

    private val _registro = MutableStateFlow(RegistroUiState())
    val registro: StateFlow<RegistroUiState> = _registro

    private val _usuarioActual = MutableStateFlow<Usuario?>(null)
    val usuarioActual: StateFlow<Usuario?> = _usuarioActual

    // Rol del usuario con sesión iniciada: decide qué puede hacer en la app
    private val _rol = MutableStateFlow<Rol>(Rol.Donante)
    val rol: StateFlow<Rol> = _rol

    private val _recuperar = MutableStateFlow(RecuperarUiState())
    val recuperar: StateFlow<RecuperarUiState> = _recuperar

    // Error del campo "nombre" al editar el perfil (null = sin error)
    private val _errorNombre = MutableStateFlow<String?>(null)
    val errorNombre: StateFlow<String?> = _errorNombre

    private val _cargando = MutableStateFlow(true)
    val cargando: StateFlow<Boolean> = _cargando

    init {
        cargarSesion()
    }

    // Al abrir la app revisa si había una sesión guardada en DataStore (correo y token)
    private fun cargarSesion() {
        viewModelScope.launch {
            delay(600)
            val correo = sesion.correoSesion.first()
            if (correo != null) {
                RetrofitMicroservicios.token = sesion.tokenSesion.first() ?: ""
                _rol.value = Rol.desdeCodigo(sesion.rolSesion.first())
                _usuarioActual.value = repositorio.buscar(correo)
            }
            _cargando.value = false
        }
    }

    // ---------- Login ----------
    fun onLoginCorreoChange(valor: String) {
        _login.update { it.copy(correo = valor, errores = it.errores.copy(correo = null, general = null)) }
    }

    fun onLoginClaveChange(valor: String) {
        _login.update { it.copy(clave = valor, errores = it.errores.copy(clave = null, general = null)) }
    }

    fun validarLogin(): Boolean {
        val estado = _login.value
        val errores = LoginErrores(
            correo = if (!correoValido(estado.correo)) "Ingresa un correo válido" else null,
            clave = if (estado.clave.isBlank()) "Ingresa tu contraseña" else null
        )
        _login.update { it.copy(errores = errores) }
        return errores.correo == null && errores.clave == null
    }

    fun iniciarSesion(onExito: () -> Unit) {
        if (!validarLogin()) return
        viewModelScope.launch {
            try {
                // El auth-service revisa la clave y entrega el token JWT
                val usuario = repositorio.iniciarSesion(_login.value.correo.trim(), _login.value.clave)
                if (usuario == null) {
                    _login.update { it.copy(errores = it.errores.copy(general = "Correo o contraseña incorrectos")) }
                } else {
                    sesion.guardarSesion(usuario.correo, RetrofitMicroservicios.token, repositorio.rolSesion.codigo)
                    _rol.value = repositorio.rolSesion
                    _usuarioActual.value = usuario
                    _login.value = LoginUiState()
                    onExito()
                }
            } catch (e: Exception) {
                _login.update { it.copy(errores = it.errores.copy(general = RetrofitMicroservicios.mensajeDeError(e))) }
            }
        }
    }

    // ---------- Registro ----------
    fun onNombreChange(valor: String) {
        _registro.update { it.copy(nombre = valor, errores = it.errores.copy(nombre = null)) }
    }

    fun onCorreoChange(valor: String) {
        _registro.update { it.copy(correo = valor, errores = it.errores.copy(correo = null)) }
    }

    fun onClaveChange(valor: String) {
        _registro.update { it.copy(clave = valor, errores = it.errores.copy(clave = null)) }
    }

    fun onConfirmarClaveChange(valor: String) {
        _registro.update { it.copy(confirmarClave = valor, errores = it.errores.copy(confirmarClave = null)) }
    }

    fun onRolChange(valor: Rol) {
        _registro.update { it.copy(rol = valor) }
    }

    fun onAceptaTerminosChange(valor: Boolean) {
        _registro.update { it.copy(aceptaTerminos = valor, errores = it.errores.copy(aceptaTerminos = null)) }
    }

    // Validación de cada campo: si hay error se guarda el mensaje, si no queda en null
    fun validarRegistro(): Boolean {
        val estado = _registro.value
        val errores = RegistroErrores(
            nombre = if (estado.nombre.trim().length < 3) "El nombre debe tener al menos 3 letras" else null,
            correo = if (!correoValido(estado.correo)) "Ingresa un correo válido" else null,
            clave = if (estado.clave.length < 6 || !estado.clave.any { it.isDigit() }) "Mínimo 6 caracteres y al menos un número" else null,
            confirmarClave = if (estado.confirmarClave != estado.clave) "Las contraseñas no coinciden" else null,
            aceptaTerminos = if (!estado.aceptaTerminos) "Debes aceptar los términos" else null
        )
        _registro.update { it.copy(errores = errores) }
        return errores == RegistroErrores()
    }

    fun registrar(onExito: () -> Unit) {
        if (!validarRegistro()) return
        val estado = _registro.value
        viewModelScope.launch {
            try {
                val creado = repositorio.registrar(estado.nombre.trim(), estado.correo.trim(), estado.clave, estado.rol)
                if (!creado) {
                    _registro.update { it.copy(errores = it.errores.copy(correo = "Ya existe una cuenta con este correo")) }
                } else {
                    // Recién creada la cuenta, se inicia sesión para obtener el token
                    val usuario = repositorio.iniciarSesion(estado.correo.trim(), estado.clave)
                    sesion.guardarSesion(estado.correo.trim(), RetrofitMicroservicios.token, repositorio.rolSesion.codigo)
                    _rol.value = repositorio.rolSesion
                    _usuarioActual.value = usuario
                    _registro.value = RegistroUiState()
                    onExito()
                }
            } catch (e: Exception) {
                _registro.update { it.copy(errores = it.errores.copy(general = RetrofitMicroservicios.mensajeDeError(e))) }
            }
        }
    }

    // ---------- Recuperar contraseña ----------
    // Abre el formulario limpio, con el correo que ya estaba escrito en el login
    fun nuevoRecuperar() {
        _recuperar.value = RecuperarUiState(correo = _login.value.correo)
    }

    fun onRecuperarCorreoChange(valor: String) {
        _recuperar.update { it.copy(correo = valor, errores = it.errores.copy(correo = null, general = null)) }
    }

    fun onRecuperarCodigoChange(valor: String) {
        // Solo números y como máximo 6
        if (valor.all { it.isDigit() } && valor.length <= 6) {
            _recuperar.update { it.copy(codigo = valor, errores = it.errores.copy(codigo = null, general = null)) }
        }
    }

    fun onRecuperarClaveChange(valor: String) {
        _recuperar.update { it.copy(clave = valor, errores = it.errores.copy(clave = null)) }
    }

    fun onRecuperarConfirmarChange(valor: String) {
        _recuperar.update { it.copy(confirmarClave = valor, errores = it.errores.copy(confirmarClave = null)) }
    }

    // Paso 1: valida el correo y pide el código al auth-service.
    // Como no hay servidor de correo, el código llega como notificación (simula el correo)
    fun enviarCodigo() {
        val correo = _recuperar.value.correo.trim()
        if (!correoValido(correo)) {
            _recuperar.update { it.copy(errores = it.errores.copy(correo = "Ingresa un correo válido")) }
            return
        }
        viewModelScope.launch {
            try {
                val codigo = repositorio.pedirCodigo(correo)
                if (codigo == null) {
                    _recuperar.update { it.copy(errores = it.errores.copy(correo = "No hay una cuenta con este correo")) }
                } else {
                    Notificaciones.mostrar(
                        getApplication(),
                        "Código para recuperar tu contraseña",
                        "Tu código es $codigo. Vence en 15 minutos.",
                        id = 3
                    )
                    _recuperar.update { it.copy(codigoEnviado = true) }
                }
            } catch (e: Exception) {
                _recuperar.update { it.copy(errores = it.errores.copy(general = RetrofitMicroservicios.mensajeDeError(e))) }
            }
        }
    }

    // Paso 2, validación: código de 6 dígitos y la misma regla de clave que el registro
    fun validarNuevaClave(): Boolean {
        val estado = _recuperar.value
        val errores = RecuperarErrores(
            codigo = if (estado.codigo.length != 6) "El código tiene 6 números" else null,
            clave = if (estado.clave.length < 6 || !estado.clave.any { it.isDigit() }) "Mínimo 6 caracteres y al menos un número" else null,
            confirmarClave = if (estado.confirmarClave != estado.clave) "Las contraseñas no coinciden" else null
        )
        _recuperar.update { it.copy(errores = errores) }
        return errores == RecuperarErrores()
    }

    // Paso 2: cambia la contraseña en el auth-service y en la copia local
    fun restablecerClave(onExito: () -> Unit) {
        if (!validarNuevaClave()) return
        val estado = _recuperar.value
        viewModelScope.launch {
            try {
                val cambiada = repositorio.restablecerClave(estado.correo.trim(), estado.codigo, estado.clave)
                if (!cambiada) {
                    _recuperar.update { it.copy(errores = it.errores.copy(codigo = "Código incorrecto o vencido")) }
                } else {
                    _recuperar.value = RecuperarUiState()
                    onExito()
                }
            } catch (e: Exception) {
                _recuperar.update { it.copy(errores = it.errores.copy(general = RetrofitMicroservicios.mensajeDeError(e))) }
            }
        }
    }

    // ---------- Verificación con contraseña ----------
    fun verificarClave(clave: String): Boolean {
        val usuario = _usuarioActual.value ?: return false
        return repositorio.cifrarClave(clave) == usuario.claveCifrada
    }

    // ---------- Perfil ----------
    fun actualizarFoto(uri: Uri) {
        val usuario = _usuarioActual.value ?: return
        viewModelScope.launch {
            repositorio.actualizarFoto(usuario, uri.toString())
            _usuarioActual.value = usuario.copy(fotoUri = uri.toString())
        }
    }

    // Editar perfil: valida el nombre y lo guarda en Room. Devuelve true si se guardó
    fun guardarNombre(nombre: String): Boolean {
        val usuario = _usuarioActual.value ?: return false
        val limpio = nombre.trim()
        if (limpio.length < 3) {
            _errorNombre.value = "El nombre debe tener al menos 3 letras"
            return false
        }
        _errorNombre.value = null
        viewModelScope.launch {
            repositorio.actualizarNombre(usuario, limpio)
            _usuarioActual.value = usuario.copy(nombre = limpio)
        }
        return true
    }

    fun limpiarErrorNombre() {
        _errorNombre.value = null
    }

    fun cerrarSesion(onListo: () -> Unit) {
        viewModelScope.launch {
            sesion.cerrarSesion()
            RetrofitMicroservicios.token = ""
            _rol.value = Rol.Donante
            _usuarioActual.value = null
            onListo()
        }
    }

    private fun correoValido(correo: String): Boolean {
        val texto = correo.trim()
        return texto.contains("@") && texto.substringAfter("@").contains(".")
    }
}
