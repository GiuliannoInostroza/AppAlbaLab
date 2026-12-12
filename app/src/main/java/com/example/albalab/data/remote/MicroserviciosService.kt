package com.example.albalab.data.remote

import com.example.albalab.data.model.Colaboracion
import com.example.albalab.data.model.Credenciales
import com.example.albalab.data.model.NuevaClave
import com.example.albalab.data.model.NuevoPrograma
import com.example.albalab.data.model.RespuestaCodigo
import com.example.albalab.data.model.RespuestaEstado
import com.example.albalab.data.model.SolicitudCodigo
import com.example.albalab.data.model.Programa
import com.example.albalab.data.model.RespuestaLogin
import com.example.albalab.data.model.RespuestaRegistro
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

// Endpoints de nuestros microservicios. Todos pasan por el api-gateway (puerto 9090)
interface MicroserviciosService {

    // auth-service: no piden token
    @POST("auth/register")
    suspend fun registrar(@Body credenciales: Credenciales): RespuestaRegistro

    @POST("auth/login")
    suspend fun login(@Body credenciales: Credenciales): RespuestaLogin

    // Recuperar contraseña: 1) pedir el código, 2) cambiar la clave con ese código
    @POST("auth/recuperar")
    suspend fun pedirCodigo(@Body solicitud: SolicitudCodigo): RespuestaCodigo

    @POST("auth/restablecer")
    suspend fun restablecerClave(@Body nuevaClave: NuevaClave): RespuestaEstado

    // contenidos-service
    @GET("programas")
    suspend fun getProgramas(@Header("Authorization") token: String): List<Programa>

    // Solo funciona con el token de un ADMIN: con otro rol el gateway responde 403
    @POST("programas")
    suspend fun crearPrograma(
        @Header("Authorization") token: String,
        @Body programa: NuevoPrograma
    ): Programa

    // vinculacion-service: CRUD de las solicitudes de colaboración
    @GET("solicitudes/usuario/{correo}")
    suspend fun getSolicitudes(
        @Header("Authorization") token: String,
        @Path("correo") correo: String
    ): List<Colaboracion>

    @POST("solicitudes")
    suspend fun crearSolicitud(
        @Header("Authorization") token: String,
        @Body colaboracion: Colaboracion
    ): Colaboracion

    @PUT("solicitudes/{id}")
    suspend fun actualizarSolicitud(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body colaboracion: Colaboracion
    ): Colaboracion

    @DELETE("solicitudes/{id}")
    suspend fun eliminarSolicitud(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    )
}
