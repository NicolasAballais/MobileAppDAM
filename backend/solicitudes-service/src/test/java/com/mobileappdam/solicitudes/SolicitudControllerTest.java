package com.mobileappdam.solicitudes;

import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.solicitudes.controller.SolicitudController;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import com.mobileappdam.solicitudes.service.SolicitudService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SolicitudController.class)
@Import(SolicitudService.class)
class SolicitudControllerTest {
    private static final String RUTA = "/api/v1/solicitudes";
    private static final String ENTRADA = """
            {"clienteId":"demo-cliente","servicioId":"demo-soporte",
             "titulo":"Pantalla negra","descripcion":"Al iniciar","categoria":"Soporte"}
            """;

    @Autowired MockMvc mvc;
    @MockitoBean SolicitudRepository repository;

    @Test
    void creaCon201YContratoJson() throws Exception {
        when(repository.insert(any(Solicitud.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(ENTRADA))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(RUTA + "/[0-9a-f]{24}")))
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.estado").value("RECIBIDA"))
                .andExpect(jsonPath("$.prioridad").value("MEDIA"))
                .andExpect(jsonPath("$.fechaCreacion").isString())
                .andExpect(jsonPath("$.historial[0].tipo").value("CREADA"))
                .andExpect(jsonPath("$.comentarios").isEmpty())
                .andExpect(jsonPath("$.evidencias").isEmpty());
    }

    @Test
    void rechazaAusenciasTextoEnBlancoYCamposNoEditables() throws Exception {
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.clienteId").value("es obligatorio"))
                .andExpect(jsonPath("$.campos.titulo").value("es obligatorio"));
        mvc.perform(patch(RUTA + "/123").contentType(MediaType.APPLICATION_JSON).content("{\"titulo\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.titulo").value("no puede estar en blanco"));
        mvc.perform(patch(RUTA + "/123").contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"CERRADA\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El cuerpo JSON es inválido o contiene campos no admitidos."));
        mvc.perform(patch(RUTA + "/123").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Indica al menos un campo editable."));
        verifyNoInteractions(repository);
    }

    @Test
    void consultasYBajaUsanLosCodigosHttpAcordados() throws Exception {
        var solicitud = Solicitud.nueva("123", "SOL-PRUEBA", "demo-cliente", "demo-soporte",
                "Prueba", "Diagnóstico", "Soporte", Instant.parse("2026-11-22T10:00:00Z"));
        when(repository.findByIdAndEliminadaEnIsNull("123")).thenReturn(Optional.of(solicitud));
        when(repository.findByCodigoAndEliminadaEnIsNull("SOL-PRUEBA")).thenReturn(Optional.of(solicitud));

        mvc.perform(get(RUTA)).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get(RUTA + "/por-codigo/sol-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("123"));
        mvc.perform(get(RUTA + "/ausente")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Solicitud no encontrada."));
        mvc.perform(delete(RUTA + "/123")).andExpect(status().isNoContent());
    }
}
