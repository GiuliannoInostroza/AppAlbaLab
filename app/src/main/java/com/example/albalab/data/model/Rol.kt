package com.example.albalab.data.model

// Todos los tipos de colaboración que existen en la app
val TIPOS_COLABORACION = listOf("Donación", "Voluntariado", "Alianza empresarial", "Compra de productos", "Capacitación")

// Los 4 roles de usuario (POO): Rol es la clase padre y cada rol es una subclase (herencia).
// Cada subclase responde a su manera a tiposPermitidos y puedeCrearProgramas (polimorfismo):
// la app pregunta "rol.tiposPermitidos" sin saber qué rol es, y cada uno devuelve lo suyo
sealed class Rol(val codigo: String, val nombre: String) {

    // Qué tipos de colaboración puede registrar este rol
    abstract val tiposPermitidos: List<String>

    // Solo el administrador puede agregar programas (el api-gateway también lo exige)
    open val puedeCrearProgramas: Boolean = false

    data object Admin : Rol("ADMIN", "Administrador") {
        override val tiposPermitidos = TIPOS_COLABORACION
        override val puedeCrearProgramas = true
    }

    data object Donante : Rol("DONANTE", "Donante") {
        override val tiposPermitidos = listOf("Donación", "Compra de productos")
    }

    data object Voluntario : Rol("VOLUNTARIO", "Voluntario") {
        override val tiposPermitidos = listOf("Voluntariado", "Capacitación")
    }

    data object Empresa : Rol("EMPRESA", "Empresa") {
        override val tiposPermitidos = listOf("Alianza empresarial", "Donación", "Compra de productos", "Capacitación")
    }

    companion object {
        // Roles que se pueden elegir al registrarse (el administrador lo crea el servidor)
        fun paraRegistro(): List<Rol> = listOf(Donante, Voluntario, Empresa)

        // Convierte el texto que manda el auth-service ("ADMIN", "DONANTE"...) en el objeto Rol
        fun desdeCodigo(codigo: String?): Rol {
            return when (codigo) {
                "ADMIN" -> Admin
                "VOLUNTARIO" -> Voluntario
                "EMPRESA" -> Empresa
                else -> Donante
            }
        }
    }
}
