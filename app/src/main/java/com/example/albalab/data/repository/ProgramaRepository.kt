package com.example.albalab.data.repository

import com.example.albalab.data.model.NuevoPrograma
import com.example.albalab.data.model.Programa
import com.example.albalab.data.remote.MicroserviciosService
import com.example.albalab.data.remote.RetrofitMicroservicios

// Obtiene los programas desde el contenidos-service
open class ProgramaRepository(
    private val api: MicroserviciosService = RetrofitMicroservicios.api
) {

    open suspend fun obtenerProgramas(): List<Programa> {
        return api.getProgramas(RetrofitMicroservicios.bearer())
    }

    // POST /programas: solo el administrador (el gateway revisa el rol dentro del token)
    open suspend fun crear(programa: NuevoPrograma): Programa {
        return api.crearPrograma(RetrofitMicroservicios.bearer(), programa)
    }
}
