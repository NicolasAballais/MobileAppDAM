package com.mobileappdam.solicitudes;

import static com.mobileappdam.solicitudes.document.EstadoSolicitud.*;
import static com.mobileappdam.solicitudes.document.Solicitud.TipoEvento.TRABAJO_INICIADO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.solicitudes.controller.EvidenciaController;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import com.mobileappdam.solicitudes.service.EvidenciaService;
import com.mobileappdam.solicitudes.service.SolicitudService;
import com.mongodb.client.gridfs.model.GridFSFile;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.Instant;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EvidenciaController.class)
@Import({EvidenciaService.class, SolicitudService.class})
class EvidenciaControllerTest {
    private static final String RUTA = "/api/v1/solicitudes/sol-1/evidencias";
    private static final String FOTO = "31da9a70-d8c5-46b5-af89-3b7a530caf12";
    private static final ObjectId CLAVE_ARCHIVO = new ObjectId();
    private static final Instant AHORA = Instant.parse("2026-11-23T12:00:00Z");

    @Autowired MockMvc mvc;
    @MockitoBean SolicitudRepository repository;
    @MockitoBean ConsultaSolicitudRepository consultas;
    @MockitoBean Sesiones sesiones;
    @MockitoBean GridFsTemplate grid;

    private Solicitud solicitud;

    @BeforeEach
    void preparar() {
        simular("cliente", Rol.CLIENTE);
        simular("otro-cliente", Rol.CLIENTE);
        simular("admin", Rol.ADMINISTRADOR);
        simular("tecnico", Rol.TECNICO);
        simular("otro-tecnico", Rol.TECNICO);
        solicitud = Solicitud.nueva("sol-1", "SOL-PRUEBA", "cliente", "soporte", "Prueba", "Descripción",
                "Soporte", AHORA);
        when(repository.findByIdAndEliminadaEnIsNull("sol-1")).thenAnswer(inv -> Optional.of(solicitud));
        when(repository.save(any(Solicitud.class))).thenAnswer(inv -> solicitud = inv.getArgument(0));
        when(grid.store(any(InputStream.class), anyString(), anyString(), any(Document.class))).thenReturn(CLAVE_ARCHIVO);
    }

    @Test
    void guardaFotoConAutorDeSesionYReenvioDevuelveUnaSolaEvidencia() throws Exception {
        subir("cliente", imagen("jpeg"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.evidencias[0].id").value(FOTO))
                .andExpect(jsonPath("$.evidencias[0].autorId").value("cliente"))
                .andExpect(jsonPath("$.evidencias[0].tipo").value("image/jpeg"))
                .andExpect(jsonPath("$.evidencias[0].claveArchivo").doesNotExist())
                .andExpect(jsonPath("$.historial[1].tipo").value("EVIDENCIA_ADJUNTADA"))
                .andExpect(jsonPath("$.estado").value("RECIBIDA"));
        subir("cliente", imagen("jpeg")).andExpect(status().isOk()).andExpect(jsonPath("$.evidencias.length()").value(1));
        verify(grid, times(1)).store(any(InputStream.class), anyString(), eq("image/jpeg"), any(Document.class));
        verify(repository, times(1)).save(any(Solicitud.class));
    }

    @Test
    void soloLosPerfilesAutorizadosPuedenLeerLosBytes() throws Exception {
        byte[] jpeg = imagen("jpeg");
        subir("cliente", jpeg).andExpect(status().isOk());
        solicitud = solicitud.registrar(EN_PROCESO, solicitud.prioridad(), "tecnico", solicitud.categoria(),
                TRABAJO_INICIADO, "tecnico", "Prueba", AHORA);
        var registrado = mock(GridFSFile.class);
        when(registrado.getMetadata()).thenReturn(new Document("solicitudId", "sol-1").append("evidenciaId", FOTO));
        when(registrado.getLength()).thenReturn((long) jpeg.length);
        var recurso = mock(GridFsResource.class);
        when(recurso.getInputStream()).thenAnswer(inv -> new ByteArrayInputStream(jpeg));
        when(grid.findOne(any(Query.class))).thenReturn(registrado);
        when(grid.getResource(registrado)).thenReturn(recurso);

        mvc.perform(get(RUTA + "/" + FOTO)).andExpect(status().isUnauthorized());
        for (String actor : new String[]{"otro-cliente", "otro-tecnico"}) {
            mvc.perform(get(RUTA + "/" + FOTO).header("Authorization", "Bearer " + actor))
                    .andExpect(status().isNotFound());
        }
        verify(grid, never()).findOne(any(Query.class));
        for (String actor : new String[]{"admin", "cliente", "tecnico"}) {
            mvc.perform(get(RUTA + "/" + FOTO).header("Authorization", "Bearer " + actor))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                    .andExpect(content().contentType("image/jpeg")).andExpect(content().bytes(jpeg));
        }
    }

    @Test
    void tecnicoRequiereAsignacionYAtencionEnProceso() throws Exception {
        subir("tecnico", imagen("png")).andExpect(status().isNotFound());
        solicitud = solicitud.registrar(ASIGNADA, solicitud.prioridad(), "tecnico", solicitud.categoria(),
                TRABAJO_INICIADO, "tecnico", "Prueba", AHORA);
        subir("tecnico", imagen("png")).andExpect(status().isConflict());
        solicitud = solicitud.registrar(EN_PROCESO, solicitud.prioridad(), "tecnico", solicitud.categoria(),
                TRABAJO_INICIADO, "tecnico", "Prueba", AHORA);
        subir("tecnico", imagen("png")).andExpect(status().isOk())
                .andExpect(jsonPath("$.evidencias[0].autorId").value("tecnico"))
                .andExpect(jsonPath("$.evidencias[0].tipo").value("image/png"));
    }

    @Test
    void rechazaImagenInvalidaTamanoYOperacionesAjenasAntesDeGuardar() throws Exception {
        subir("admin", imagen("jpeg")).andExpect(status().isForbidden());
        subir("otro-cliente", imagen("jpeg")).andExpect(status().isNotFound());
        subir("cliente", new byte[]{1, 2, 3}).andExpect(status().isBadRequest());
        subir("cliente", new byte[5 * 1024 * 1024 + 1]).andExpect(status().is(413));
        verifyNoInteractions(grid);
    }

    @Test
    void conflictoConcurrenteRetiraSoloElArchivoDelIntentoPerdedor() throws Exception {
        var claveGanadora = new ObjectId();
        when(repository.save(any(Solicitud.class))).thenAnswer(inv -> {
            solicitud = solicitud.agregarEvidencia(new Solicitud.Evidencia(
                    FOTO, "cliente", "foto.jpg", "image/jpeg", claveGanadora.toHexString(), AHORA));
            throw new OptimisticLockingFailureException("Conflicto simulado de versión.");
        });
        subir("cliente", imagen("jpeg")).andExpect(status().isOk()).andExpect(jsonPath("$.evidencias.length()").value(1));
        verify(grid).delete(argThat(q -> CLAVE_ARCHIVO.equals(q.getQueryObject().getObjectId("_id"))));
        assertEquals(claveGanadora.toHexString(), solicitud.evidencias().getFirst().claveArchivo());
    }

    private void simular(String id, Rol rol) {
        when(sesiones.autenticar(id)).thenReturn(Optional.of(new Sesiones.Autenticada(new Identidad(id, id, rol), "huella")));
    }

    private org.springframework.test.web.servlet.ResultActions subir(String actor, byte[] bytes) throws Exception {
        return mvc.perform(multipart(RUTA).file(new MockMultipartFile("foto", "foto.jpg", "image/jpeg", bytes))
                .header("Authorization", "Bearer " + actor).header("Idempotency-Key", FOTO)
                .header("X-Usuario-Id", "otro-cliente"));
    }

    private static byte[] imagen(String formato) throws Exception {
        var destino = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB), formato, destino));
        return destino.toByteArray();
    }
}
