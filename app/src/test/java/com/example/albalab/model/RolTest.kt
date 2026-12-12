package com.example.albalab.model

import com.example.albalab.data.model.Rol
import com.example.albalab.data.model.TIPOS_COLABORACION
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

// Prueba la herencia y el polimorfismo de Rol: misma pregunta, respuesta distinta según el rol
class RolTest : StringSpec({

    "desdeCodigo() convierte el texto del servidor en el rol correcto" {
        Rol.desdeCodigo("ADMIN") shouldBe Rol.Admin
        Rol.desdeCodigo("VOLUNTARIO") shouldBe Rol.Voluntario
        Rol.desdeCodigo("EMPRESA") shouldBe Rol.Empresa
        Rol.desdeCodigo("DONANTE") shouldBe Rol.Donante
        Rol.desdeCodigo(null) shouldBe Rol.Donante
    }

    "solo el administrador puede crear programas" {
        Rol.Admin.puedeCrearProgramas shouldBe true
        Rol.paraRegistro().forEach { rol -> rol.puedeCrearProgramas shouldBe false }
    }

    "cada rol permite sus propios tipos de colaboración" {
        Rol.Admin.tiposPermitidos shouldBe TIPOS_COLABORACION
        Rol.Donante.tiposPermitidos shouldBe listOf("Donación", "Compra de productos")
        Rol.Voluntario.tiposPermitidos shouldBe listOf("Voluntariado", "Capacitación")
        Rol.Empresa.tiposPermitidos.size shouldBe 4
    }

    "al registrarse no se puede elegir administrador" {
        Rol.paraRegistro() shouldBe listOf(Rol.Donante, Rol.Voluntario, Rol.Empresa)
    }
})
