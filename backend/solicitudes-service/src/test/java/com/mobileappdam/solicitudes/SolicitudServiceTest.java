package com.mobileappdam.solicitudes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.CrearSolicitudRequest;
import com.mobileappdam.solicitudes.dto.EditarSolicitudRequest;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import com.mobileappdam.solicitudes.service.SolicitudService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SolicitudServiceTest {
    private final SolicitudRepository repository = mock(SolicitudRepository.class);
    private final SolicitudService service = new SolicitudService(repository, mock(ConsultaSolicitudRepository.class));
    private final Identidad cliente = new Identidad("demo-cliente", "Demo", Rol.CLIENTE);
    private final Solicitud original = Solicitud.nueva(
            "0123456789abcdef01234567", "SOL-0123456789ABCDEF01234567", "demo-cliente", "demo-soporte",
            "Título original", "Diagnóstico", "Soporte", Instant.parse("2026-11-22T10:00:00Z"));

    @Test
    void asignaCodigoPropioYEstadoInicial() {
        when(repository.insert(any(Solicitud.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var entrada = new CrearSolicitudRequest("demo-soporte", " Pantalla negra ",
                "Al iniciar", "Soporte");
        var primera = service.crear(cliente, entrada);
        var segunda = service.crear(cliente, entrada);

        assertTrue(primera.id().matches("[0-9a-f]{24}"));
        assertTrue(primera.codigo().matches("SOL-[0-9A-F]{24}"));
        assertNotEquals(primera.codigo(), segunda.codigo());
        assertEquals("demo-cliente", primera.clienteId());
        assertEquals("Pantalla negra", primera.titulo());
        assertEquals("RECIBIDA", primera.estado().name());
        assertEquals("MEDIA", primera.prioridad().name());
        assertNull(primera.tecnicoId());
        assertEquals("CREADA", primera.historial().getFirst().tipo());
        assertEquals(cliente.id(), primera.historial().getFirst().actorId());
    }

    @Test
    void edicionParcialConservaCodigoPropietarioYEstado() {
        when(repository.findByIdAndEliminadaEnIsNull(original.id())).thenReturn(Optional.of(original));
        when(repository.save(any(Solicitud.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var editada = service.editar(original.id(), new EditarSolicitudRequest(null, " Nuevo título ", null, null));
        assertEquals("Nuevo título", editada.titulo());
        assertEquals(original.descripcion(), editada.descripcion());
        assertEquals(original.codigo(), editada.codigo());
        assertEquals(original.clienteId(), editada.clienteId());
        assertEquals(original.estado(), editada.estado());
        assertEquals(original.fechaCreacion(), editada.fechaCreacion());
        assertEquals("EDITADA", editada.historial().getLast().tipo());
    }

    @Test
    void bajaLogicaConservaElDocumentoYAnotaHistorial() {
        when(repository.findByIdAndEliminadaEnIsNull(original.id())).thenReturn(Optional.of(original));

        service.eliminar(original.id());

        var guardada = ArgumentCaptor.forClass(Solicitud.class);
        verify(repository).save(guardada.capture());
        verify(repository, never()).deleteById(any());
        assertNotNull(guardada.getValue().eliminadaEn());
        assertEquals(original.codigo(), guardada.getValue().codigo());
        assertEquals(original.historial().getFirst(), guardada.getValue().historial().getFirst());
        assertEquals(original.historial().size() + 1, guardada.getValue().historial().size());
        assertEquals(Solicitud.TipoEvento.BAJA_LOGICA, guardada.getValue().historial().getLast().tipo());
    }

    @Test
    void consultaNormalizaCodigoYResponde404AnteUnIdInexistente() {
        when(repository.findByCodigoAndEliminadaEnIsNull(original.codigo())).thenReturn(Optional.of(original));

        assertEquals(original.id(), service.consultarPorCodigo(cliente, " sol-0123456789abcdef01234567 ").id());
        var error = assertThrows(ResponseStatusException.class, () -> service.consultar(cliente, "ausente"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }
}
