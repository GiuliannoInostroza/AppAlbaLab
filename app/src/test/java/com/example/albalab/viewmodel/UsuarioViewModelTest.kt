package com.example.albalab.viewmodel

import android.app.Application
import android.net.Uri
import com.example.albalab.data.Notificaciones
import com.example.albalab.data.local.SesionDataStore
import com.example.albalab.data.model.Rol
import com.example.albalab.data.model.Usuario
import com.example.albalab.data.remote.RetrofitMicroservicios
import com.example.albalab.data.repository.UsuarioRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import io.mockk.Runs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UsuarioViewModelTest : StringSpec({

    val correo = "ana@correo.cl"
    val clave = "Clave123"
    val usuario = Usuario(id = 1, nombre = "Ana", correo = correo, claveCifrada = "hash")

    lateinit var dispatcher: TestDispatcher
    lateinit var repo: UsuarioRepository
    lateinit var sesion: SesionDataStore

    // Crea el ViewModel con un repositorio y una sesión simulados (sin Room ni DataStore reales)
    fun crearViewModel(correoGuardado: String? = null, tokenGuardado: String? = null, rolGuardado: String? = null): UsuarioViewModel {
        every { sesion.correoSesion } returns flowOf(correoGuardado)
        every { sesion.tokenSesion } returns flowOf(tokenGuardado)
        every { sesion.rolSesion } returns flowOf(rolGuardado)
        val viewModel = UsuarioViewModel(mockk<Application>(relaxed = true), repo, sesion)
        dispatcher.scheduler.advanceUntilIdle()   // termina la pantalla de carga (delay de 600 ms)
        return viewModel
    }

    beforeTest {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        repo = mockk()
        sesion = mockk()
        coEvery { sesion.guardarSesion(any(), any(), any()) } just Runs
        coEvery { sesion.cerrarSesion() } just Runs
        every { repo.rolSesion } returns Rol.Donante
        RetrofitMicroservicios.token = ""
        // La notificación del código de recuperación es de Android: se simula
        mockkObject(Notificaciones)
        every { Notificaciones.mostrar(any(), any(), any(), any()) } just Runs
    }
    afterTest {
        unmockkObject(Notificaciones)
        Dispatchers.resetMain()
    }

    "sin sesión guardada no debe haber usuario y la carga termina" {
        val viewModel = crearViewModel()
        viewModel.usuarioActual.value.shouldBeNull()
        viewModel.cargando.value shouldBe false
    }

    "con sesión guardada debe recuperar el usuario y su token" {
        coEvery { repo.buscar(correo) } returns usuario
        val viewModel = crearViewModel(correoGuardado = correo, tokenGuardado = "token123")
        viewModel.usuarioActual.value shouldBe usuario
        RetrofitMicroservicios.token shouldBe "token123"
    }

    "validarLogin() debe marcar el correo inválido y la clave vacía" {
        val viewModel = crearViewModel()
        viewModel.onLoginCorreoChange("correo-malo")
        viewModel.onLoginClaveChange("")
        viewModel.validarLogin() shouldBe false
        viewModel.login.value.errores.correo.shouldNotBeNull()
        viewModel.login.value.errores.clave.shouldNotBeNull()
    }

    "iniciarSesion() correcto debe guardar la sesión con el token" {
        coEvery { repo.iniciarSesion(correo, clave) } coAnswers {
            RetrofitMicroservicios.token = "token123"
            usuario
        }
        val viewModel = crearViewModel()
        var entro = false
        viewModel.onLoginCorreoChange(correo)
        viewModel.onLoginClaveChange(clave)
        viewModel.iniciarSesion { entro = true }
        entro shouldBe true
        viewModel.usuarioActual.value shouldBe usuario
        coVerify { sesion.guardarSesion(correo, "token123", "DONANTE") }
    }

    "iniciarSesion() con clave incorrecta debe mostrar el error" {
        coEvery { repo.iniciarSesion(any(), any()) } returns null
        val viewModel = crearViewModel()
        viewModel.onLoginCorreoChange(correo)
        viewModel.onLoginClaveChange("mala")
        viewModel.iniciarSesion { }
        viewModel.login.value.errores.general shouldBe "Correo o contraseña incorrectos"
    }

    "iniciarSesion() sin servidor debe mostrar el error de conexión" {
        coEvery { repo.iniciarSesion(any(), any()) } throws IOException("apagado")
        val viewModel = crearViewModel()
        viewModel.onLoginCorreoChange(correo)
        viewModel.onLoginClaveChange(clave)
        viewModel.iniciarSesion { }
        viewModel.login.value.errores.general!! shouldContain "No se pudo conectar"
    }

    "validarRegistro() debe revisar cada campo del formulario" {
        val viewModel = crearViewModel()
        viewModel.onNombreChange("An")
        viewModel.onCorreoChange("sin-arroba")
        viewModel.onClaveChange("abc")
        viewModel.onConfirmarClaveChange("otra")
        viewModel.onAceptaTerminosChange(false)
        viewModel.validarRegistro() shouldBe false
        val errores = viewModel.registro.value.errores
        errores.nombre.shouldNotBeNull()
        errores.correo.shouldNotBeNull()
        errores.clave.shouldNotBeNull()
        errores.confirmarClave.shouldNotBeNull()
        errores.aceptaTerminos.shouldNotBeNull()
    }

    "registrar() correcto debe crear la cuenta e iniciar sesión" {
        coEvery { repo.registrar("Ana", correo, clave, Rol.Donante) } returns true
        coEvery { repo.iniciarSesion(correo, clave) } returns usuario
        val viewModel = crearViewModel()
        viewModel.onNombreChange("Ana")
        viewModel.onCorreoChange(correo)
        viewModel.onClaveChange(clave)
        viewModel.onConfirmarClaveChange(clave)
        viewModel.onAceptaTerminosChange(true)
        var listo = false
        viewModel.registrar { listo = true }
        listo shouldBe true
        viewModel.usuarioActual.value shouldBe usuario
    }

    "registrar() con un correo ya usado debe avisarlo" {
        coEvery { repo.registrar(any(), any(), any(), any()) } returns false
        val viewModel = crearViewModel()
        viewModel.onNombreChange("Ana")
        viewModel.onCorreoChange(correo)
        viewModel.onClaveChange(clave)
        viewModel.onConfirmarClaveChange(clave)
        viewModel.onAceptaTerminosChange(true)
        viewModel.registrar { }
        viewModel.registro.value.errores.correo shouldBe "Ya existe una cuenta con este correo"
    }

    "registrar() sin servidor debe mostrar el error de conexión" {
        coEvery { repo.registrar(any(), any(), any(), any()) } throws IOException("apagado")
        val viewModel = crearViewModel()
        viewModel.onNombreChange("Ana")
        viewModel.onCorreoChange(correo)
        viewModel.onClaveChange(clave)
        viewModel.onConfirmarClaveChange(clave)
        viewModel.onAceptaTerminosChange(true)
        viewModel.registrar { }
        viewModel.registro.value.errores.general!! shouldContain "No se pudo conectar"
    }

    "verificarClave() debe comparar el hash de la clave con el guardado" {
        coEvery { repo.buscar(correo) } returns usuario
        every { repo.cifrarClave(clave) } returns "hash"
        every { repo.cifrarClave("mala") } returns "otro"
        val viewModel = crearViewModel(correoGuardado = correo, tokenGuardado = "t")
        viewModel.verificarClave(clave) shouldBe true
        viewModel.verificarClave("mala") shouldBe false
    }

    "actualizarFoto() y cerrarSesion() deben actualizar el usuario y borrar el token" {
        coEvery { repo.buscar(correo) } returns usuario
        coEvery { repo.actualizarFoto(any(), any()) } just Runs
        val viewModel = crearViewModel(correoGuardado = correo, tokenGuardado = "t")
        viewModel.actualizarFoto(mockk<Uri>())
        coVerify { repo.actualizarFoto(usuario, any()) }
        var cerro = false
        viewModel.cerrarSesion { cerro = true }
        cerro shouldBe true
        viewModel.usuarioActual.value.shouldBeNull()
        RetrofitMicroservicios.token shouldBe ""
    }

    // ---------- Roles ----------
    "con sesión guardada debe recuperar también el rol" {
        coEvery { repo.buscar(correo) } returns usuario
        val viewModel = crearViewModel(correoGuardado = correo, tokenGuardado = "t", rolGuardado = "ADMIN")
        viewModel.rol.value shouldBe Rol.Admin
    }

    "iniciarSesion() debe guardar el rol que entrega el auth-service" {
        coEvery { repo.iniciarSesion(correo, clave) } returns usuario
        every { repo.rolSesion } returns Rol.Empresa
        val viewModel = crearViewModel()
        viewModel.onLoginCorreoChange(correo)
        viewModel.onLoginClaveChange(clave)
        viewModel.iniciarSesion { }
        viewModel.rol.value shouldBe Rol.Empresa
        coVerify { sesion.guardarSesion(correo, any(), "EMPRESA") }
    }

    "registrar() debe enviar el tipo de cuenta elegido" {
        coEvery { repo.registrar("Ana", correo, clave, Rol.Voluntario) } returns true
        coEvery { repo.iniciarSesion(correo, clave) } returns usuario
        every { repo.rolSesion } returns Rol.Voluntario
        val viewModel = crearViewModel()
        viewModel.onNombreChange("Ana")
        viewModel.onCorreoChange(correo)
        viewModel.onClaveChange(clave)
        viewModel.onConfirmarClaveChange(clave)
        viewModel.onRolChange(Rol.Voluntario)
        viewModel.onAceptaTerminosChange(true)
        viewModel.registrar { }
        coVerify { repo.registrar("Ana", correo, clave, Rol.Voluntario) }
        viewModel.rol.value shouldBe Rol.Voluntario
    }

    "cerrarSesion() debe volver al rol por defecto" {
        coEvery { repo.buscar(correo) } returns usuario
        val viewModel = crearViewModel(correoGuardado = correo, tokenGuardado = "t", rolGuardado = "ADMIN")
        viewModel.cerrarSesion { }
        viewModel.rol.value shouldBe Rol.Donante
    }

    // ---------- Recuperar contraseña ----------
    "nuevoRecuperar() debe copiar el correo escrito en el login" {
        val viewModel = crearViewModel()
        viewModel.onLoginCorreoChange(correo)
        viewModel.nuevoRecuperar()
        viewModel.recuperar.value.correo shouldBe correo
        viewModel.recuperar.value.codigoEnviado shouldBe false
    }

    "enviarCodigo() con un correo inválido no llama al servidor" {
        val viewModel = crearViewModel()
        viewModel.onRecuperarCorreoChange("malo")
        viewModel.enviarCodigo()
        viewModel.recuperar.value.errores.correo shouldBe "Ingresa un correo válido"
        coVerify(exactly = 0) { repo.pedirCodigo(any()) }
    }

    "enviarCodigo() con un correo que no existe debe avisarlo" {
        coEvery { repo.pedirCodigo(correo) } returns null
        val viewModel = crearViewModel()
        viewModel.onRecuperarCorreoChange(correo)
        viewModel.enviarCodigo()
        viewModel.recuperar.value.errores.correo shouldBe "No hay una cuenta con este correo"
        viewModel.recuperar.value.codigoEnviado shouldBe false
    }

    "enviarCodigo() correcto debe notificar el código y pasar al paso 2" {
        coEvery { repo.pedirCodigo(correo) } returns "123456"
        val viewModel = crearViewModel()
        viewModel.onRecuperarCorreoChange(correo)
        viewModel.enviarCodigo()
        viewModel.recuperar.value.codigoEnviado shouldBe true
        verify { Notificaciones.mostrar(any(), any(), match { it.contains("123456") }, 3) }
    }

    "enviarCodigo() sin servidor debe mostrar el error de conexión" {
        coEvery { repo.pedirCodigo(any()) } throws IOException("apagado")
        val viewModel = crearViewModel()
        viewModel.onRecuperarCorreoChange(correo)
        viewModel.enviarCodigo()
        viewModel.recuperar.value.errores.general!! shouldContain "No se pudo conectar"
    }

    "el código solo acepta 6 números y validarNuevaClave() revisa cada campo" {
        val viewModel = crearViewModel()
        viewModel.onRecuperarCodigoChange("12a")          // con letra: se ignora
        viewModel.recuperar.value.codigo shouldBe ""
        viewModel.onRecuperarCodigoChange("1234567")      // más de 6: se ignora
        viewModel.recuperar.value.codigo shouldBe ""
        viewModel.onRecuperarCodigoChange("123")
        viewModel.onRecuperarClaveChange("abc")
        viewModel.onRecuperarConfirmarChange("otra")
        viewModel.validarNuevaClave() shouldBe false
        val errores = viewModel.recuperar.value.errores
        errores.codigo.shouldNotBeNull()
        errores.clave.shouldNotBeNull()
        errores.confirmarClave.shouldNotBeNull()
    }

    "restablecerClave() con código incorrecto debe avisarlo" {
        coEvery { repo.restablecerClave(correo, "123456", "Nueva123") } returns false
        val viewModel = crearViewModel()
        viewModel.onRecuperarCorreoChange(correo)
        viewModel.onRecuperarCodigoChange("123456")
        viewModel.onRecuperarClaveChange("Nueva123")
        viewModel.onRecuperarConfirmarChange("Nueva123")
        var listo = false
        viewModel.restablecerClave { listo = true }
        listo shouldBe false
        viewModel.recuperar.value.errores.codigo shouldBe "Código incorrecto o vencido"
    }

    "restablecerClave() correcto debe limpiar el formulario y avisar" {
        coEvery { repo.restablecerClave(correo, "123456", "Nueva123") } returns true
        val viewModel = crearViewModel()
        viewModel.onRecuperarCorreoChange(correo)
        viewModel.onRecuperarCodigoChange("123456")
        viewModel.onRecuperarClaveChange("Nueva123")
        viewModel.onRecuperarConfirmarChange("Nueva123")
        var listo = false
        viewModel.restablecerClave { listo = true }
        listo shouldBe true
        viewModel.recuperar.value.correo shouldBe ""
    }

    "restablecerClave() sin servidor debe mostrar el error de conexión" {
        coEvery { repo.restablecerClave(any(), any(), any()) } throws IOException("apagado")
        val viewModel = crearViewModel()
        viewModel.onRecuperarCorreoChange(correo)
        viewModel.onRecuperarCodigoChange("123456")
        viewModel.onRecuperarClaveChange("Nueva123")
        viewModel.onRecuperarConfirmarChange("Nueva123")
        viewModel.restablecerClave { }
        viewModel.recuperar.value.errores.general!! shouldContain "No se pudo conectar"
    }

    // ---------- Editar perfil ----------
    "guardarNombre() con menos de 3 letras debe mostrar el error y no guardar" {
        coEvery { repo.buscar(correo) } returns usuario
        val viewModel = crearViewModel(correoGuardado = correo, tokenGuardado = "t")
        viewModel.guardarNombre("  A ") shouldBe false
        viewModel.errorNombre.value shouldBe "El nombre debe tener al menos 3 letras"
        coVerify(exactly = 0) { repo.actualizarNombre(any(), any()) }
        viewModel.limpiarErrorNombre()
        viewModel.errorNombre.value.shouldBeNull()
    }

    "guardarNombre() válido debe actualizar Room y el usuario en pantalla" {
        coEvery { repo.buscar(correo) } returns usuario
        coEvery { repo.actualizarNombre(any(), any()) } just Runs
        val viewModel = crearViewModel(correoGuardado = correo, tokenGuardado = "t")
        viewModel.guardarNombre(" Ana María ") shouldBe true
        coVerify { repo.actualizarNombre(usuario, "Ana María") }
        viewModel.usuarioActual.value!!.nombre shouldBe "Ana María"
    }

    "guardarNombre() sin usuario no hace nada" {
        val viewModel = crearViewModel()
        viewModel.guardarNombre("Ana") shouldBe false
    }
})
