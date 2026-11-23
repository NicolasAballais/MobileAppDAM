package com.mobileappdam.solicitudes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Prioridad;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.FiltrosSolicitud;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

class ConsultaSolicitudRepositoryTest {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final ConsultaSolicitudRepository consultas = new ConsultaSolicitudRepository(mongo);

    @Test
    void validaTecnicoPorIdYRolEnLaColeccionDeUsuarios() {
        when(mongo.exists(any(Query.class), eq(Identidad.class), eq("usuarios"))).thenReturn(true);
        assertTrue(consultas.existeTecnico("demo-tecnico"));
        var query = ArgumentCaptor.forClass(Query.class);
        verify(mongo).exists(query.capture(), eq(Identidad.class), eq("usuarios"));
        assertEquals("demo-tecnico", query.getValue().getQueryObject().get("_id"));
        assertEquals("TECNICO", query.getValue().getQueryObject().get("rol"));
    }

    @Test
    void combinaFiltrosConBajaLogicaYOrdenPorFecha() {
        consultas.filtrarVigentes(new FiltrosSolicitud(" cliente ", EstadoSolicitud.EN_PROCESO,
                Prioridad.ALTA, "tecnico"));
        var query = ArgumentCaptor.forClass(Query.class);
        verify(mongo).find(query.capture(), eq(Solicitud.class));
        var filtro = query.getValue().getQueryObject();
        assertTrue(filtro.containsKey("eliminadaEn"));
        assertNull(filtro.get("eliminadaEn"));
        assertEquals("cliente", filtro.get("clienteId"));
        assertEquals(EstadoSolicitud.EN_PROCESO, filtro.get("estado"));
        assertEquals(Prioridad.ALTA, filtro.get("prioridad"));
        assertEquals("tecnico", filtro.get("tecnicoId"));
        assertEquals(-1, query.getValue().getSortObject().get("fechaCreacion"));
    }
}
