package com.example.evaluacion

import com.example.evaluacion.data.local.AlmacenSolicitudesLocales
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AlmacenSolicitudesLocalesTest {
    @Test
    fun separaDemoCuentasOrigenesYBaseLegada() {
        val demo = AlmacenSolicitudesLocales.demo.nombreBase
        val ana = AlmacenSolicitudesLocales.cuenta("https://prueba.invalid/", "ana").nombreBase
        val otraAna = AlmacenSolicitudesLocales.cuenta("https://otro.invalid/", "ana").nombreBase
        val otroCliente = AlmacenSolicitudesLocales.cuenta("https://prueba.invalid/", "demo").nombreBase
        val idConRuta = AlmacenSolicitudesLocales.cuenta("https://prueba.invalid/", "../solicitudes_database").nombreBase
        assertEquals(6, setOf(demo, ana, otraAna, otroCliente, idConRuta, "solicitudes_database").size)
        assertEquals(ana, AlmacenSolicitudesLocales.cuenta("https://prueba.invalid/", "ana").nombreBase)
        assertFalse(idConRuta.contains('/'))
    }
}
