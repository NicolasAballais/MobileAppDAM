package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.remote.backend.ServicioCatalogoResponse
import com.example.evaluacion.ui.solicitudremota.BorradorRemoto
import com.example.evaluacion.ui.solicitudremota.validarTexto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionesRemotasTest {
    private val servicio = ServicioCatalogoResponse("srv", "Soporte", "Soporte", "Diagnóstico")

    @Test
    fun altaRequiereTituloDescripcionYServicioDelCatalogo() {
        val errores = BorradorRemoto(titulo = "   ").validar(null)
        assertNotNull(errores.titulo)
        assertNotNull(errores.descripcion)
        assertNotNull(errores.servicio)
        assertNotNull(BorradorRemoto(servicioId = "otro").validar(servicio).servicio)
    }

    @Test
    fun usaLimitesDelContratoYCategoriaDelCatalogo() {
        val borrador = BorradorRemoto(" ${"a".repeat(120)} ", "b".repeat(2000), servicio.id)
        assertFalse(borrador.validar(servicio).hayErrores)
        assertEquals(120, borrador.entrada(servicio).titulo.length)
        assertEquals("Soporte", borrador.entrada(servicio).categoria)
        assertTrue(borrador.copy(titulo = "a".repeat(121), descripcion = "b".repeat(2001)).validar(servicio).hayErrores)
        assertNotNull(borrador.validar(servicio.copy(categoria = "x".repeat(81))).servicio)
    }

    @Test
    fun validaTextoObligatorioYOpcional() {
        assertNotNull(validarTexto(" \n ", 2000))
        assertNull(validarTexto("", 2000, obligatorio = false))
        assertNull(validarTexto(" ${"á".repeat(2000)} ", 2000))
        assertNotNull(validarTexto("á".repeat(2001), 2000))
    }

    @Test
    fun rechazaUnIdDeCatalogoFueraDelContratoAunqueLaCategoriaSeaValida() {
        val idLargo = "s".repeat(65)
        val borrador = BorradorRemoto("Equipo sin conexión", "Diagnóstico", idLargo)

        val errores = borrador.validar(servicio.copy(id = idLargo))

        assertNull(errores.titulo)
        assertNull(errores.descripcion)
        assertEquals("El servicio seleccionado tiene datos inválidos.", errores.servicio)
        assertTrue(errores.hayErrores)
    }
}
