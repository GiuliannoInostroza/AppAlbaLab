package com.example.albalab.data.model

// Representa un programa, producto o servicio de CORPALIV / Alba Lab
data class Programa(
    val id: Int,                  // Identificador único
    val nombre: String,           // Nombre visible
    val categoria: String,        // "Programa", "Producto" o "Servicio RSE"
    val descripcion: String,      // Qué es y a quién beneficia
    val destinoAporte: String,    // En qué se usa el aporte del colaborador
    val tipoColaboracion: String  // Tipo que se marca al pulsar "Quiero colaborar"
)

// Lo que se envía al crear un programa (sin id: lo asigna la base de datos del contenidos-service)
data class NuevoPrograma(
    val nombre: String,
    val categoria: String,
    val descripcion: String,
    val destinoAporte: String,
    val tipoColaboracion: String
)
