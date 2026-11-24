package com.example.evaluacion.solicitudremota

import com.example.evaluacion.ui.solicitudremota.BorradoresFotosRemotas
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BorradoresFotosRemotasTest {
    @get:Rule
    val temporal = TemporaryFolder()

    @Test
    fun recuperaElMismoBorradorSoloParaElUsuarioYSolicitudOriginales() {
        val remotas = temporal.newFolder("evidencias-remotas")
        val antigua = File(temporal.newFolder("evidencias"), "local.jpg").apply { writeText("Room") }
        val foto = BorradoresFotosRemotas(remotas, "cliente").preparar("solicitud")
        foto.archivo.writeText("borrador")

        assertEquals(foto, BorradoresFotosRemotas(remotas, "cliente").recuperar("solicitud"))
        assertNull(BorradoresFotosRemotas(remotas, "cliente").recuperar("otra-solicitud"))
        assertNull(BorradoresFotosRemotas(remotas, "tecnico").recuperar("solicitud"))
        foto.archivo.delete()
        assertEquals("Room", antigua.readText())
    }
}
