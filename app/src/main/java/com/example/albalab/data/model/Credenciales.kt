package com.example.albalab.data.model

// Cuerpo que se envía a /auth/login y /auth/register del auth-service.
// role solo se manda al registrarse (si es null, Gson no lo envía)
data class Credenciales(
    val email: String,
    val password: String,
    val role: String? = null
)

// Respuesta de /auth/login: status "ok" o "error", el token JWT y el rol del usuario
data class RespuestaLogin(
    val status: String,
    val token: String,
    val role: String? = null
)

// Respuesta de /auth/register
data class RespuestaRegistro(
    val message: String
)

// Recuperar contraseña, paso 1: se envía el correo y el servidor genera un código
data class SolicitudCodigo(
    val email: String
)

data class RespuestaCodigo(
    val status: String,
    val codigo: String
)

// Recuperar contraseña, paso 2: correo, código recibido y la nueva contraseña
data class NuevaClave(
    val email: String,
    val codigo: String,
    val password: String
)

// Respuesta simple: status "ok" o "error"
data class RespuestaEstado(
    val status: String
)
