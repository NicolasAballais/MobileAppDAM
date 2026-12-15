package com.mobileappdam.solicitudes;

import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.solicitudes.controller.SolicitudController;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import com.mobileappdam.solicitudes.service.SolicitudService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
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
            {"servicioId":"demo-soporte","titulo":"Pantalla negra",
             "descripcion":"Al iniciar","categoria":"Soporte"}
            """;

    @Autowired MockMvc mvc;
    @MockitoBean SolicitudRepository repository;
    @MockitoBean ConsultaSolicitudRepository consultas;
    @MockitoBean Sesiones sesiones;

    private final Solicitud propia = Solicitud.nueva("123", "SOL-PRUEBA", "demo-cliente", "demo-soporte",
            "Prueba", "Diagnóstico", "Soporte", Instant.parse("2026-11-22T10:00:00Z"));
    private final Solicitud otra = Solicitud.nueva("456", "SOL-AJENA", "otro-cliente", "demo-soporte",
            "Prueba ajena", "Diagnóstico", "Soporte", Instant.parse("2026-11-22T10:00:00Z"));

    @BeforeEach
    void prepararSesiones() {
        simular("cliente", "demo-cliente", Rol.CLIENTE);
        simular("tecnico", "demo-tecnico", Rol.TECNICO);
        simular("admin", "demo-administrador", Rol.ADMINISTRADOR);
    }

    private void simular(String token, String id, Rol rol) {
        when(sesiones.autenticar(token))
                .thenReturn(Optional.of(new Sesiones.Autenticada(new Identidad(id, "Demo", rol), "huella")));
    }

    @Test
    void creaParaElClienteAutenticadoEIgnoraEncabezadosDeIdentidad() throws Exception {
        when(repository.insert(any(Solicitud.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mvc.perform(post(RUTA).header("Authorization", "Bearer cliente").header("X-Cliente-Id", "otro")
                        .contentType(MediaType.APPLICATION_JSON).content(ENTRADA))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(RUTA + "/[0-9a-f]{24}")))
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.clienteId").value("demo-cliente"))
                .andExpect(jsonPath("$.estado").value("RECIBIDA"))
                .andExpect(jsonPath("$.prioridad").value("MEDIA"))
                .andExpect(jsonPath("$.fechaCreacion").isString())
                .andExpect(jsonPath("$.historial[0].actorId").value("demo-cliente"))
                .andExpect(jsonPath("$.comentarios").isEmpty())
                .andExpect(jsonPath("$.evidencias").isEmpty());
    }

    @Test
    void rechazaAusenciasYCamposPrivilegiadosEnElAlta() throws Exception {
        mvc.perform(post(RUTA).header("Authorization", "Bearer cliente")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.titulo").value("es obligatorio"));
        for (String campo : List.of("clienteId", "tecnicoId", "rol", "estado")) {
            String entrada = ENTRADA.strip().replaceFirst("\\{", "{\"" + campo + "\":\"ajeno\",");
            mvc.perform(post(RUTA).header("Authorization", "Bearer cliente")
                            .contentType(MediaType.APPLICATION_JSON).content(entrada))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(repository);
    }

    @Test
    void exigeSesionParaTodosLosMetodos() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate", "Bearer"));
        mvc.perform(get(RUTA + "/123").header("Authorization", "Bearer invalido"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(ENTRADA))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(RUTA + "/123")).andExpect(status().isUnauthorized());
        mvc.perform(delete(RUTA + "/123")).andExpect(status().isUnauthorized());
        verifyNoInteractions(repository);
    }

    @Test
    void clientePuedeConsultarLoPropioYUnaSolicitudAjenaPareceInexistente() throws Exception {
        when(repository.findByIdAndEliminadaEnIsNull("123")).thenReturn(Optional.of(propia));
        when(repository.findByIdAndEliminadaEnIsNull("456")).thenReturn(Optional.of(otra));
        when(repository.findByCodigoAndEliminadaEnIsNull("SOL-AJENA")).thenReturn(Optional.of(otra));
        when(repository.findByCodigoAndEliminadaEnIsNull("SOL-PRUEBA")).thenReturn(Optional.of(propia));
        when(repository.findByClienteIdAndEliminadaEnIsNullOrderByFechaCreacionDesc("demo-cliente"))
                .thenReturn(List.of(propia));

        mvc.perform(get(RUTA).header("Authorization", "Bearer cliente"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(RUTA + "/123").header("Authorization", "Bearer cliente"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("123"));
        mvc.perform(get(RUTA + "/por-codigo/sol-prueba").header("Authorization", "Bearer cliente"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("123"));
        mvc.perform(get(RUTA + "/456").header("Authorization", "Bearer cliente"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value("Solicitud no encontrada."));
        mvc.perform(get(RUTA + "/por-codigo/sol-ajena").header("Authorization", "Bearer cliente"))
                .andExpect(status().isNotFound());
    }

    @Test
    void tecnicoVeSoloLasAsignadasYAdministradorVeTodas() throws Exception {
        var asignada = new Solicitud(propia.id(), propia.codigo(), propia.clienteId(), "demo-tecnico",
                propia.servicioId(), propia.titulo(), propia.descripcion(), propia.categoria(), propia.estado(),
                propia.prioridad(), propia.fechaCreacion(), propia.fechaActualizacion(), null,
                propia.historial(), propia.comentarios(), propia.evidencias(), 0L);
        when(repository.findByTecnicoIdAndEliminadaEnIsNullOrderByFechaCreacionDesc("demo-tecnico"))
                .thenReturn(List.of(asignada));
        when(repository.findByEliminadaEnIsNullOrderByFechaCreacionDesc()).thenReturn(List.of(asignada, otra));
        when(repository.findByIdAndEliminadaEnIsNull("123")).thenReturn(Optional.of(asignada));
        when(repository.findByIdAndEliminadaEnIsNull("456")).thenReturn(Optional.of(otra));
        when(repository.findByCodigoAndEliminadaEnIsNull("SOL-AJENA")).thenReturn(Optional.of(otra));

        mvc.perform(get(RUTA).header("Authorization", "Bearer tecnico"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].tecnicoId").value("demo-tecnico"))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get(RUTA + "/123").header("Authorization", "Bearer tecnico")).andExpect(status().isOk());
        mvc.perform(get(RUTA + "/456").header("Authorization", "Bearer tecnico")).andExpect(status().isNotFound());
        mvc.perform(get(RUTA + "/por-codigo/SOL-AJENA").header("Authorization", "Bearer tecnico"))
                .andExpect(status().isNotFound());
        mvc.perform(get(RUTA).header("Authorization", "Bearer admin"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get(RUTA + "/por-codigo/SOL-AJENA").header("Authorization", "Bearer admin"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("456"));
    }

    @Test
    void impideMutacionesReservadasYAltasDeOtrosPerfiles() throws Exception {
        for (String token : List.of("cliente", "tecnico", "admin")) {
            mvc.perform(patch(RUTA + "/123").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"tecnicoId\":\"ajeno\"}"))
                    .andExpect(status().isForbidden());
        }
        for (String token : List.of("cliente", "tecnico")) {
            mvc.perform(delete(RUTA + "/123").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
        for (String token : List.of("tecnico", "admin")) {
            mvc.perform(post(RUTA).header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(ENTRADA))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(repository);
    }

    @Test
    void administradorPuedeDarDeBajaSoloUnaSolicitudCancelada() throws Exception {
        when(repository.findById(propia.id())).thenReturn(Optional.of(propia));
        mvc.perform(delete(RUTA + "/123").header("Authorization", "Bearer admin"))
                .andExpect(status().isConflict());
        verifyNoInteractions(consultas);

        var cancelada = propia.registrar(EstadoSolicitud.CANCELADA, propia.prioridad(), null, propia.categoria(),
                Solicitud.TipoEvento.CANCELACION, "admin", "Prueba", Instant.now());
        when(repository.findById(propia.id())).thenReturn(Optional.of(cancelada));
        when(consultas.guardarBaja(any())).thenReturn(true);
        mvc.perform(delete(RUTA + "/123").header("Authorization", "Bearer admin"))
                .andExpect(status().isNoContent());
        verify(consultas).guardarBaja(argThat(baja -> baja.eliminadaEn() != null &&
                "demo-administrador".equals(baja.historial().getLast().actorId())));
        verify(repository, never()).deleteById(any());
    }
}
