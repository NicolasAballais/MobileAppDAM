package com.mobileappdam.solicitudes;

import static org.junit.jupiter.api.Assertions.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.FiltrosSolicitud;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import com.mobileappdam.solicitudes.service.SolicitudService;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.gridfs.GridFSBucket;
import com.mongodb.client.gridfs.GridFSBuckets;
import com.mongodb.client.model.Filters;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.mongodb.repository.support.MongoRepositoryFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@EnabledIfEnvironmentVariable(named = "MOBILEAPPDAM_BAJA_MONGO_PORT", matches = "[1-9][0-9]{3,4}")
class BajaSolicitudMongoTest {
    private static final Identidad ADMIN = new Identidad("admin-prueba", "Admin ficticio", Rol.ADMINISTRADOR);
    private static final Instant FECHA = Instant.parse("2026-11-22T10:00:00Z");
    private final String base = "mobileappdam_baja_" + UUID.randomUUID().toString().replace("-", "");
    private MongoClient cliente;
    private MongoTemplate mongo;
    private SolicitudRepository solicitudes;
    private ConsultaSolicitudRepository consultas;
    private SolicitudService service;
    private GridFSBucket evidencias;

    @BeforeEach
    void preparar() {
        int puerto = Integer.parseInt(System.getenv("MOBILEAPPDAM_BAJA_MONGO_PORT"));
        cliente = MongoClients.create("mongodb://127.0.0.1:" + puerto + "?serverSelectionTimeoutMS=3000");
        mongo = new MongoTemplate(cliente, base);
        solicitudes = new MongoRepositoryFactory(mongo).getRepository(SolicitudRepository.class);
        consultas = new ConsultaSolicitudRepository(mongo);
        service = new SolicitudService(solicitudes, consultas);
        evidencias = GridFSBuckets.create(cliente.getDatabase(base), "evidencias");
    }

    @AfterEach
    void cerrarBaseDePrueba() {
        if (cliente != null) {
            try (var conexion = cliente) {
                conexion.getDatabase(base).drop();
            }
        }
    }

    @Test
    void conservaDocumentoComentariosHistorialYArchivoAlRetirarLaSolicitud() {
        var archivo = evidencias.uploadFromStream("prueba.jpg", new ByteArrayInputStream(new byte[]{1, 2, 3}));
        var inicial = cancelada().agregarEvidencia(new Solicitud.Evidencia("foto-1", "tecnico-prueba", "prueba.jpg",
                "image/jpeg", archivo.toHexString(), FECHA));
        var original = solicitudes.insert(inicial);
        var filtroCanceladas = new FiltrosSolicitud(null, EstadoSolicitud.CANCELADA, null, null);
        assertEquals(1, service.listar(ADMIN, filtroCanceladas).size());

        service.eliminar(ADMIN, original.id());
        service.eliminar(ADMIN, original.id());

        var baja = solicitudes.findById(original.id()).orElseThrow();
        assertEquals(original.comentarios(), baja.comentarios());
        assertEquals(original.evidencias(), baja.evidencias());
        assertNotNull(evidencias.find(Filters.eq("_id", archivo)).first());
        assertEquals(original.historial(), baja.historial().subList(0, original.historial().size()));
        assertEquals(original.historial().size() + 1, baja.historial().size());
        var evento = baja.historial().getLast();
        assertEquals(Solicitud.TipoEvento.BAJA_LOGICA, evento.tipo());
        assertEquals(ADMIN.id(), evento.actorId());
        assertEquals(baja.eliminadaEn(), evento.fecha());
        assertEquals(baja.eliminadaEn(), baja.fechaActualizacion());
        assertEquals(original.version() + 1, baja.version());
        assertTrue(service.listar(ADMIN, new FiltrosSolicitud(null, null, null, null)).isEmpty());
        assertTrue(service.listar(ADMIN, filtroCanceladas).isEmpty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
                () -> service.consultarPorCodigo(ADMIN, original.codigo())).getStatusCode());
    }

    @Test
    void bajasSimultaneasNoRegistranDosEventos() throws Exception {
        var original = solicitudes.insert(cancelada());
        var inicio = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var primero = ejecutor.submit(() -> eliminarAlComenzar(original.id(), inicio));
            var segundo = ejecutor.submit(() -> eliminarAlComenzar(original.id(), inicio));
            inicio.countDown();
            assertTrue(primero.get(10, TimeUnit.SECONDS));
            assertTrue(segundo.get(10, TimeUnit.SECONDS));
        }
        var archivada = solicitudes.findById(original.id()).orElseThrow();
        assertEquals(1L, archivada.historial().stream().filter(e -> e.tipo() == Solicitud.TipoEvento.BAJA_LOGICA).count());
    }

    @Test
    void escrituraCondicionalRechazaOtroEstadoYOtraVersion() {
        var original = solicitudes.insert(cancelada());
        var filtro = Query.query(Criteria.where("_id").is(original.id()));
        mongo.updateFirst(filtro, new Update().inc("version", 1), Solicitud.class);
        assertFalse(consultas.guardarBaja(original.darDeBaja(ADMIN.id(), FECHA)));

        var nuevaVersion = solicitudes.findById(original.id()).orElseThrow();
        mongo.updateFirst(filtro, new Update().set("version", nuevaVersion.version()).set("estado", EstadoSolicitud.RESUELTA),
                Solicitud.class);
        assertFalse(consultas.guardarBaja(nuevaVersion.darDeBaja(ADMIN.id(), FECHA)));
        assertNull(solicitudes.findById(original.id()).orElseThrow().eliminadaEn());
    }

    private boolean eliminarAlComenzar(String id, CountDownLatch inicio) throws InterruptedException {
        if (!inicio.await(5, TimeUnit.SECONDS)) return false;
        service.eliminar(ADMIN, id);
        return true;
    }

    private Solicitud cancelada() {
        var id = new ObjectId().toHexString();
        var original = Solicitud.nueva(id, "SOL-PRUEBA-" + id, "cliente-prueba", "servicio-prueba", "Prueba",
                "Dato ficticio", "Soporte", FECHA);
        var comentada = original.registrar(EstadoSolicitud.EN_PROCESO, original.prioridad(), "tecnico-prueba",
                original.categoria(), Solicitud.TipoEvento.AVANCE_REGISTRADO, "tecnico-prueba", "Avance ficticio", FECHA);
        return comentada.registrar(EstadoSolicitud.CANCELADA, comentada.prioridad(), comentada.tecnicoId(),
                comentada.categoria(), Solicitud.TipoEvento.CANCELACION, ADMIN.id(), "Motivo ficticio", FECHA);
    }
}
