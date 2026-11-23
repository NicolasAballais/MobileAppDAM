package com.mobileappdam.solicitudes;

import static com.mobileappdam.solicitudes.document.EstadoSolicitud.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.solicitudes.controller.GestionSolicitudController;
import com.mobileappdam.solicitudes.controller.SolicitudController;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Prioridad;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.FiltrosSolicitud;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import com.mobileappdam.solicitudes.service.GestionSolicitudService;
import com.mobileappdam.solicitudes.service.SolicitudService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest({GestionSolicitudController.class, SolicitudController.class})
@Import({GestionSolicitudService.class, SolicitudService.class})
class GestionSolicitudControllerTest {
    private static final String LISTADO = "/api/v1/solicitudes";
    private static final String RUTA = LISTADO + "/prueba";
    private static final String ADMIN = "Bearer admin";
    private static final String CLIENTE = "Bearer cliente";
    private static final String TECNICO = "Bearer tecnico";

    @Autowired MockMvc mvc;
    @MockitoBean Sesiones sesiones;
    @MockitoBean SolicitudRepository repository;
    @MockitoBean ConsultaSolicitudRepository consultas;

    private Solicitud actual;
    private Solicitud.Evento eventoOriginal;

    @BeforeEach
    void preparar() {
        simularSesion("admin", "demo-administrador", Rol.ADMINISTRADOR);
        simularSesion("cliente", "demo-cliente", Rol.CLIENTE);
        simularSesion("tecnico", "demo-tecnico", Rol.TECNICO);
        simularSesion("otro-tecnico", "otro-tecnico", Rol.TECNICO);
        simularSesion("otro-cliente", "otro-cliente", Rol.CLIENTE);
        prepararSolicitud(RECIBIDA, null);
        when(repository.findByIdAndEliminadaEnIsNull("prueba")).thenAnswer(invocacion -> Optional.of(actual));
        when(repository.save(any(Solicitud.class))).thenAnswer(invocacion -> {
            actual = invocacion.getArgument(0);
            return actual;
        });
        when(consultas.existeTecnico("demo-tecnico")).thenReturn(true);
        when(consultas.existeTecnico("segundo-tecnico")).thenReturn(true);
    }

    @Test
    void circuitoRegistraAvancesResuelveYCierraSinPerderHistorial() throws Exception {
        transicion(ADMIN, """
                {"accion":"REVISAR","categoria":"Soporte especializado"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_REVISION"))
                .andExpect(jsonPath("$.categoria").value("Soporte especializado"));
        asignar(ADMIN, "demo-tecnico").andExpect(status().isOk())
                .andExpect(jsonPath("$.tecnicoId").value("demo-tecnico"))
                .andExpect(jsonPath("$.estado").value("ASIGNADA"));

        mvc.perform(get(RUTA).header("Authorization", TECNICO)).andExpect(status().isOk());
        transicion(TECNICO, """
                {"accion":"INICIAR"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_PROCESO"));
        comentar(TECNICO, "Diagnóstico completado").andExpect(status().isOk())
                .andExpect(jsonPath("$.comentarios[0].autorId").value("demo-tecnico"));
        transicion(TECNICO, """
                {"accion":"RESOLVER","comentario":"Equipo restaurado"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("RESUELTA"));
        transicion(CLIENTE, """
                {"accion":"CONFIRMAR"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CERRADA"));

        assertEquals(eventoOriginal, actual.historial().getFirst());
        assertEquals(7, actual.historial().size());
        assertEquals("demo-cliente", actual.historial().getLast().actorId());
        mvc.perform(get(RUTA + "/historial").header("Authorization", ADMIN)).andExpect(status().isOk())
                .andExpect(jsonPath("$[1].actorId").value("demo-administrador"))
                .andExpect(jsonPath("$[5].comentario").value("Equipo restaurado"))
                .andExpect(jsonPath("$[6].estadoAnterior").value("RESUELTA"))
                .andExpect(jsonPath("$[6].estadoNuevo").value("CERRADA"))
                .andExpect(jsonPath("$[6].fecha").isString());
        mvc.perform(get(RUTA + "/comentarios").header("Authorization", CLIENTE)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].texto").value("Diagnóstico completado"));
    }

    @Test
    void asignacionRechazaUsuariosInexistentesYSinRolDeTecnico() throws Exception {
        prepararSolicitud(EN_REVISION, null);
        asignar(ADMIN, "inexistente").andExpect(status().isBadRequest());
        asignar(ADMIN, "demo-cliente").andExpect(status().isBadRequest());
        mvc.perform(put(RUTA + "/asignacion").header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        verify(repository, never()).save(any(Solicitud.class));
        assertNull(actual.tecnicoId());
    }

    @Test
    void administradorCambiaPrioridadYGuardaValoresEnHistorial() throws Exception {
        priorizar(ADMIN).andExpect(status().isOk()).andExpect(jsonPath("$.prioridad").value("ALTA"))
                .andExpect(jsonPath("$.estado").value("RECIBIDA"));
        assertEquals(Solicitud.TipoEvento.PRIORIDAD_CAMBIADA, actual.historial().getLast().tipo());
        assertTrue(actual.historial().getLast().comentario().contains("MEDIA"));
        assertTrue(actual.historial().getLast().comentario().contains("ALTA"));
        priorizar(ADMIN).andExpect(status().isOk());
        verify(repository, times(1)).save(any(Solicitud.class));
    }

    @Test
    void reasignarDevuelveAAsignadaYRetiraElAccesoAlTecnicoAnterior() throws Exception {
        prepararSolicitud(EN_PROCESO, "demo-tecnico");
        asignar(ADMIN, "segundo-tecnico").andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ASIGNADA"));
        assertEquals("segundo-tecnico", actual.tecnicoId());
        assertEquals(Solicitud.TipoEvento.REASIGNACION, actual.historial().getLast().tipo());
        assertTrue(actual.historial().getLast().comentario().contains("demo-tecnico"));
        comentar(TECNICO, "Avance tardío").andExpect(status().isNotFound());
        verify(repository, times(1)).save(any(Solicitud.class));
    }

    @Test
    void tecnicoAjenoNoPuedeLeerNiEscribirYClienteAjenoNoPuedeConfirmar() throws Exception {
        prepararSolicitud(EN_PROCESO, "otro-tecnico");
        mvc.perform(get(RUTA + "/historial").header("Authorization", TECNICO)).andExpect(status().isNotFound());
        mvc.perform(get(RUTA + "/comentarios").header("Authorization", TECNICO)).andExpect(status().isNotFound());
        comentar(TECNICO, "No debe quedar almacenado").andExpect(status().isNotFound());
        transicion(TECNICO, """
                {"accion":"RESOLVER","comentario":"Ajena"}
                """).andExpect(status().isNotFound());
        prepararSolicitud(RESUELTA, "otro-tecnico");
        transicion("Bearer otro-cliente", """
                {"accion":"CONFIRMAR"}
                """).andExpect(status().isNotFound());
        verify(repository, never()).save(any(Solicitud.class));
    }

    @Test
    void protegeRutasYRestringeCadaOperacionPorRol() throws Exception {
        mvc.perform(get(RUTA + "/historial")).andExpect(status().isUnauthorized());
        mvc.perform(post(RUTA + "/transiciones").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accion\":\"REVISAR\"}")).andExpect(status().isUnauthorized());
        asignar(CLIENTE, "demo-tecnico").andExpect(status().isForbidden());
        asignar(TECNICO, "demo-tecnico").andExpect(status().isForbidden());
        priorizar(CLIENTE).andExpect(status().isForbidden());
        comentar(CLIENTE, "Sin permiso").andExpect(status().isForbidden());
        transicion(CLIENTE, "{\"accion\":\"REVISAR\"}").andExpect(status().isForbidden());
        transicion(ADMIN, "{\"accion\":\"CONFIRMAR\"}").andExpect(status().isForbidden());
        verifyNoInteractions(repository, consultas);
    }

    @Test
    void rechazaSaltosYComentariosRequeridosSinEscribir() throws Exception {
        asignar(ADMIN, "demo-tecnico").andExpect(status().isConflict());
        transicion(CLIENTE, "{\"accion\":\"CONFIRMAR\"}").andExpect(status().isConflict());
        prepararSolicitud(EN_PROCESO, "demo-tecnico");
        transicion(TECNICO, "{\"accion\":\"RESOLVER\"}").andExpect(status().isBadRequest());
        transicion(TECNICO, "{\"accion\":\"RESOLVER\",\"actorId\":\"demo-administrador\"}")
                .andExpect(status().isBadRequest());
        transicion(TECNICO, "{\"accion\":0}").andExpect(status().isBadRequest());
        verify(repository, never()).save(any(Solicitud.class));
    }

    @Test
    void reabreDesdeResueltaOCerradaConservandoResolucionPrevia() throws Exception {
        for (EstadoSolicitud estado : List.of(RESUELTA, CERRADA)) {
            prepararSolicitud(estado, "demo-tecnico");
            var previos = actual.historial();
            transicion(CLIENTE, """
                    {"accion":"REABRIR","comentario":"El problema reapareció"}
                    """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_REVISION"));
            assertNull(actual.tecnicoId());
            assertEquals(previos, actual.historial().subList(0, previos.size()));
            assertTrue(previos.stream().anyMatch(evento -> evento.tipo() == Solicitud.TipoEvento.RESOLUCION_PROPUESTA));
            assertEquals(estado, actual.historial().getLast().estadoAnterior());
            assertEquals(Solicitud.TipoEvento.REABIERTA, actual.historial().getLast().tipo());
        }
    }

    @Test
    void informacionPausaYRestableceElEstadoConComentarioDelCliente() throws Exception {
        prepararSolicitud(EN_PROCESO, "demo-tecnico");
        transicion(ADMIN, """
                {"accion":"SOLICITAR_INFORMACION","comentario":"Indica el error que aparece"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("PENDIENTE_DE_INFORMACION"));
        comentar(TECNICO, "Todavía no").andExpect(status().isConflict());
        transicion(CLIENTE, """
                {"accion":"RESPONDER_INFORMACION","comentario":"El error aparece al iniciar"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_PROCESO"))
                .andExpect(jsonPath("$.comentarios[0].autorId").value("demo-cliente"));
        assertEquals("demo-tecnico", actual.tecnicoId());
    }

    @Test
    void administradorCierraResueltasYCancelaVigentesSinEliminarlas() throws Exception {
        prepararSolicitud(RESUELTA, "demo-tecnico");
        transicion(ADMIN, "{\"accion\":\"CERRAR\"}").andExpect(status().isOk());
        assertEquals(CERRADA, actual.estado());
        transicion(ADMIN, """
                {"accion":"CANCELAR","comentario":"Duplicada"}
                """).andExpect(status().isConflict());
        prepararSolicitud(EN_REVISION, null);
        transicion(ADMIN, """
                {"accion":"CANCELAR","comentario":"Duplicada"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CANCELADA"));
        assertNull(actual.eliminadaEn());
        assertEquals(Solicitud.TipoEvento.CANCELACION, actual.historial().getLast().tipo());
    }

    @Test
    void filtrosCombinadosSoloDisponiblesParaAdministrador() throws Exception {
        var filtro = new FiltrosSolicitud("demo-cliente", EN_REVISION, Prioridad.ALTA, "demo-tecnico");
        when(consultas.filtrarVigentes(filtro)).thenReturn(List.of(actual));
        mvc.perform(get(LISTADO).header("Authorization", ADMIN)
                        .param("clienteId", "demo-cliente").param("estado", "EN_REVISION")
                        .param("prioridad", "ALTA").param("tecnicoId", "demo-tecnico"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("prueba"));
        mvc.perform(get(LISTADO).header("Authorization", TECNICO).param("estado", "EN_REVISION"))
                .andExpect(status().isForbidden());
        verify(consultas).filtrarVigentes(filtro);
        verifyNoMoreInteractions(consultas);
    }

    @Test
    void conflictoConcurrenteDevuelve409YConservaLaVersion() throws Exception {
        prepararSolicitud(EN_PROCESO, "demo-tecnico");
        var anterior = actual;
        doThrow(new OptimisticLockingFailureException("versión anterior"))
                .when(repository).save(any(Solicitud.class));
        comentar(TECNICO, "Actualización concurrente").andExpect(status().isConflict());
        assertSame(anterior, actual);
    }

    private void prepararSolicitud(EstadoSolicitud estado, String tecnico) {
        Instant fecha = Instant.parse("2026-11-22T10:00:00Z");
        var creada = Solicitud.nueva("prueba", "SOL-PRUEBA", "demo-cliente", "demo-soporte",
                "Prueba", "Diagnóstico", "Soporte", fecha);
        eventoOriginal = creada.historial().getFirst();
        var historial = estado == RESUELTA || estado == CERRADA
                ? List.of(eventoOriginal, new Solicitud.Evento("resolucion-previa", "demo-tecnico",
                        Solicitud.TipoEvento.RESOLUCION_PROPUESTA, EN_PROCESO, RESUELTA, "Solución previa", fecha))
                : creada.historial();
        actual = new Solicitud(creada.id(), creada.codigo(), creada.clienteId(), tecnico, creada.servicioId(),
                creada.titulo(), creada.descripcion(), creada.categoria(), estado, creada.prioridad(),
                fecha, fecha, null, historial, creada.comentarios(), creada.evidencias(), 7L);
    }

    private void simularSesion(String token, String id, Rol rol) {
        var perfil = new Identidad(id, "Demo", rol);
        when(sesiones.autenticar(token)).thenReturn(Optional.of(new Sesiones.Autenticada(perfil, "huella")));
    }

    private ResultActions transicion(String cabecera, String cuerpo) throws Exception {
        return mvc.perform(post(RUTA + "/transiciones").header("Authorization", cabecera)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions asignar(String cabecera, String tecnico) throws Exception {
        return mvc.perform(put(RUTA + "/asignacion").header("Authorization", cabecera)
                .contentType(MediaType.APPLICATION_JSON).content("{\"tecnicoId\":\"" + tecnico + "\"}"));
    }

    private ResultActions priorizar(String cabecera) throws Exception {
        return mvc.perform(put(RUTA + "/prioridad").header("Authorization", cabecera)
                .contentType(MediaType.APPLICATION_JSON).content("{\"prioridad\":\"ALTA\"}"));
    }

    private ResultActions comentar(String cabecera, String comentario) throws Exception {
        return mvc.perform(post(RUTA + "/comentarios").header("Authorization", cabecera)
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"" + comentario + "\"}"));
    }
}
