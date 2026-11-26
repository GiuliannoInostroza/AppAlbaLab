package com.example.albalab.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

// Cliente Retrofit de la API externa (guía 14). No usa token: es pública
object RetrofitInstance {

    // Si la API no termina de responder en 4 segundos se corta la llamada
    // y el ViewModel pasa a la fuente de respaldo: en total la pantalla carga en unos 5 s
    private val cliente = OkHttpClient.Builder()
        .callTimeout(4, TimeUnit.SECONDS)
        .build()

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://mindicador.cl")
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    // Respaldo: open.er-api.com (dólar y euro, sin UF ni UTM)
    val apiRespaldo: ApiRespaldoService by lazy {
        Retrofit.Builder()
            .baseUrl("https://open.er-api.com")
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiRespaldoService::class.java)
    }
}
