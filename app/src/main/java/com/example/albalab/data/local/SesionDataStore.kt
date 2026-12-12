package com.example.albalab.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "sesion"
)

// Guarda el correo y el token JWT del usuario que inició sesión (mismo patrón que EstadoDataStore de la guía 12)
class SesionDataStore(private val context: Context) {

    companion object {
        private val CORREO_SESION = stringPreferencesKey("correo_sesion")
        private val TOKEN_SESION = stringPreferencesKey("token_sesion")
        private val ROL_SESION = stringPreferencesKey("rol_sesion")
    }

    val correoSesion: Flow<String?> =
        context.dataStore.data.map { preferencias ->
            preferencias[CORREO_SESION]
        }

    val tokenSesion: Flow<String?> =
        context.dataStore.data.map { preferencias ->
            preferencias[TOKEN_SESION]
        }

    // Rol del usuario ("ADMIN", "DONANTE", "VOLUNTARIO" o "EMPRESA")
    val rolSesion: Flow<String?> =
        context.dataStore.data.map { preferencias ->
            preferencias[ROL_SESION]
        }

    suspend fun guardarSesion(correo: String, token: String, rol: String) {
        context.dataStore.edit { preferencias ->
            preferencias[CORREO_SESION] = correo
            preferencias[TOKEN_SESION] = token
            preferencias[ROL_SESION] = rol
        }
    }

    suspend fun cerrarSesion() {
        context.dataStore.edit { preferencias ->
            preferencias.remove(CORREO_SESION)
            preferencias.remove(TOKEN_SESION)
            preferencias.remove(ROL_SESION)
        }
    }
}
