package com.example.albalab.data.model

// Estado del formulario de login (guía 11: un data class con los campos y otro con los errores)
data class LoginUiState(
    val correo: String = "",
    val clave: String = "",
    val errores: LoginErrores = LoginErrores()
)

data class LoginErrores(
    val correo: String? = null,
    val clave: String? = null,
    val general: String? = null     // Ej: correo o contraseña incorrectos
)

// Estado del formulario de registro
data class RegistroUiState(
    val nombre: String = "",
    val correo: String = "",
    val clave: String = "",
    val confirmarClave: String = "",
    val rol: Rol = Rol.Donante,          // tipo de cuenta elegido
    val aceptaTerminos: Boolean = false,
    val errores: RegistroErrores = RegistroErrores()
)

data class RegistroErrores(
    val nombre: String? = null,
    val correo: String? = null,
    val clave: String? = null,
    val confirmarClave: String? = null,
    val aceptaTerminos: String? = null,
    val general: String? = null     // Ej: no se pudo conectar con el servidor
)

// Estado del formulario "Recuperar contraseña" (2 pasos: pedir código y cambiar la clave)
data class RecuperarUiState(
    val correo: String = "",
    val codigo: String = "",
    val clave: String = "",
    val confirmarClave: String = "",
    val codigoEnviado: Boolean = false,   // true = ya se pidió el código, se muestra el paso 2
    val errores: RecuperarErrores = RecuperarErrores()
)

data class RecuperarErrores(
    val correo: String? = null,
    val codigo: String? = null,
    val clave: String? = null,
    val confirmarClave: String? = null,
    val general: String? = null
)
