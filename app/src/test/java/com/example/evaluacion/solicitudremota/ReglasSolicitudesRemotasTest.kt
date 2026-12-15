package com.example.evaluacion.solicitudremota

import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.EstadoRemoto
import com.example.evaluacion.data.remote.backend.FiltrosRemotos
import com.example.evaluacion.data.remote.backend.PrioridadRemota
import com.example.evaluacion.data.remote.backend.SolicitudResponse
import com.example.evaluacion.ui.solicitudremota.operacionesPara
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class ReglasSolicitudesRemotasTest {
    private val solicitud = SolicitudResponse(
        "sol-1", "SOL-ABCDEF0123456789ABCDEF01", "cliente", "tecnico", "srv", "Incidente", "Sin conexión",
        "Soporte", EstadoRemoto.ASIGNADA, PrioridadRemota.ALTA, "2026-11-23", "2026-11-23",
        emptyList(), emptyList(), emptyList()
    )

    @ParameterizedTest
    @CsvSource(
        "ADMINISTRADOR, admin, PENDIENTE_DE_INFORMACION, PRIORIZAR|CANCELAR",
        "ADMINISTRADOR, admin, RESUELTA, CERRAR",
        "ADMINISTRADOR, admin, CERRADA, NINGUNA",
        "ADMINISTRADOR, admin, CANCELADA, BAJA_LOGICA",
        "CLIENTE, cliente, CANCELADA, NINGUNA",
        "TECNICO, tecnico, CANCELADA, NINGUNA",
        "CLIENTE, cliente, CERRADA, REABRIR",
        "CLIENTE, cliente, PENDIENTE_DE_INFORMACION, RESPONDER_INFORMACION",
        "CLIENTE, otro-cliente, RESUELTA, NINGUNA",
        "TECNICO, otro-tecnico, EN_PROCESO, NINGUNA",
        "TECNICO, tecnico, RESUELTA, NINGUNA"
    )
    fun ofreceSoloLasOperacionesPermitidasEnCadaEstado(
        rol: RolUsuario, persona: String, estado: EstadoRemoto, operaciones: String
    ) {
        val usuario = UsuarioAutenticado(persona, "Persona ficticia", rol)
        val permitidas = if (operaciones == "NINGUNA") emptySet() else operaciones.split('|').toSet()

        assertEquals(permitidas, solicitud.copy(estado = estado).operacionesPara(usuario).map { it.name }.toSet())
    }

    @Test
    fun unListadoFiltradoRechazaCadaCriterioQueDejaDeCoincidir() {
        val filtro = FiltrosRemotos("cliente", EstadoRemoto.ASIGNADA, PrioridadRemota.ALTA, "tecnico")

        assertTrue(filtro.incluye(solicitud))
        assertFalse(filtro.incluye(solicitud.copy(clienteId = "otro-cliente")))
        assertFalse(filtro.incluye(solicitud.copy(estado = EstadoRemoto.CERRADA)))
        assertFalse(filtro.incluye(solicitud.copy(prioridad = PrioridadRemota.MEDIA)))
        assertFalse(filtro.incluye(solicitud.copy(tecnicoId = null)))
    }
}
