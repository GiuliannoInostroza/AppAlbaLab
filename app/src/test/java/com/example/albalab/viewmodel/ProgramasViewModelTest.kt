package com.example.albalab.viewmodel

import io.kotest.matchers.nulls.shouldNotBeNull
import io.mockk.coVerify
import com.example.albalab.data.model.NuevoPrograma
import com.example.albalab.data.model.Programa
import com.example.albalab.data.repository.ProgramaRepository
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ProgramasViewModelTest : StringSpec({

    val taller = Programa(1, "Preparación para el empleo", "Programa", "Talleres de trabajo", "Materiales", "Donación")
    val regalos = Programa(2, "Regalos corporativos", "Producto", "Packs para empresas", "Insumos", "Compra de productos")

    beforeTest { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterTest { Dispatchers.resetMain() }

    "cargarProgramas() debe mostrar todos los programas del microservicio" {
        val mockRepo = mockk<ProgramaRepository>()
        coEvery { mockRepo.obtenerProgramas() } returns listOf(taller, regalos)
        val viewModel = ProgramasViewModel(mockRepo)
        viewModel.cargarProgramas()
        viewModel.programasFiltrados.value shouldContainExactly listOf(taller, regalos)
        viewModel.error.value.shouldBeNull()
    }

    "onBusquedaChange() debe filtrar por nombre, categoría o descripción" {
        val mockRepo = mockk<ProgramaRepository>()
        coEvery { mockRepo.obtenerProgramas() } returns listOf(taller, regalos)
        val viewModel = ProgramasViewModel(mockRepo)
        viewModel.cargarProgramas()

        viewModel.onBusquedaChange("producto")
        viewModel.programasFiltrados.value shouldContainExactly listOf(regalos)
        viewModel.busqueda.value shouldBe "producto"

        viewModel.onBusquedaChange("talleres")
        viewModel.programasFiltrados.value shouldContainExactly listOf(taller)

        viewModel.onBusquedaChange("xyz")
        viewModel.programasFiltrados.value shouldBe emptyList()
    }

    "si el servidor no responde debe mostrar el error de conexión" {
        val mockRepo = mockk<ProgramaRepository>()
        coEvery { mockRepo.obtenerProgramas() } throws IOException("apagado")
        val viewModel = ProgramasViewModel(mockRepo)
        viewModel.cargarProgramas()
        viewModel.error.value!! shouldContain "No se pudo conectar"
    }

    "si el token venció (401) debe pedir volver a iniciar sesión" {
        val mockRepo = mockk<ProgramaRepository>()
        coEvery { mockRepo.obtenerProgramas() } throws HttpException(Response.error<Any>(401, "".toResponseBody(null)))
        val viewModel = ProgramasViewModel(mockRepo)
        viewModel.cargarProgramas()
        viewModel.error.value!! shouldContain "Tu sesión expiró"
    }

    // ---------- Agregar programa (administrador) ----------
    "validarNuevo() debe revisar nombre, descripción y destino" {
        val viewModel = ProgramasViewModel(mockk())
        viewModel.onNuevoNombreChange("Ta")
        viewModel.onNuevaDescripcionChange("corta")
        viewModel.onNuevoDestinoChange("x")
        viewModel.validarNuevo() shouldBe false
        val errores = viewModel.nuevo.value.errores
        errores.nombre.shouldNotBeNull()
        errores.descripcion.shouldNotBeNull()
        errores.destinoAporte.shouldNotBeNull()
    }

    "tipoSegunCategoria() debe elegir el tipo de colaboración" {
        val viewModel = ProgramasViewModel(mockk())
        viewModel.tipoSegunCategoria("Producto") shouldBe "Compra de productos"
        viewModel.tipoSegunCategoria("Servicio RSE") shouldBe "Alianza empresarial"
        viewModel.tipoSegunCategoria("Programa") shouldBe "Donación"
    }

    "crearPrograma() válido debe enviarlo, limpiar el formulario y recargar la lista" {
        val mockRepo = mockk<ProgramaRepository>()
        coEvery { mockRepo.crear(any()) } returns regalos
        coEvery { mockRepo.obtenerProgramas() } returns listOf(taller, regalos)
        val viewModel = ProgramasViewModel(mockRepo)
        viewModel.onNuevoNombreChange("Regalos corporativos")
        viewModel.onNuevaCategoriaChange("Producto")
        viewModel.onNuevaDescripcionChange("Packs para empresas")
        viewModel.onNuevoDestinoChange("Insumos")
        var listo = false
        viewModel.crearPrograma { listo = true }
        listo shouldBe true
        coVerify { mockRepo.crear(NuevoPrograma("Regalos corporativos", "Producto", "Packs para empresas", "Insumos", "Compra de productos")) }
        viewModel.nuevo.value.nombre shouldBe ""
        viewModel.programasFiltrados.value shouldContainExactly listOf(taller, regalos)
    }

    "crearPrograma() inválido no llama al microservicio" {
        val mockRepo = mockk<ProgramaRepository>()
        val viewModel = ProgramasViewModel(mockRepo)
        viewModel.crearPrograma { }
        coVerify(exactly = 0) { mockRepo.crear(any()) }
    }

    "crearPrograma() sin ser ADMIN (403) debe mostrar que no tiene permiso" {
        val mockRepo = mockk<ProgramaRepository>()
        coEvery { mockRepo.crear(any()) } throws HttpException(Response.error<Any>(403, "".toResponseBody(null)))
        val viewModel = ProgramasViewModel(mockRepo)
        viewModel.onNuevoNombreChange("Taller nuevo")
        viewModel.onNuevaDescripcionChange("Descripción larga del taller")
        viewModel.onNuevoDestinoChange("Materiales")
        viewModel.crearPrograma { }
        viewModel.nuevo.value.errores.general!! shouldContain "no tiene permiso"
    }
})
