package com.mobileappdam.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

import com.mongodb.MongoTimeoutException;
import com.mongodb.client.MongoDatabase;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

class DisponibilidadLocalTest {
    private final MongoDatabaseFactory mongo = mock(MongoDatabaseFactory.class);
    private final MongoDatabase base = mock(MongoDatabase.class);
    private final DisponibilidadLocal disponibilidad = new DisponibilidadLocal(mongo, "solicitudes-service");

    @Test
    void confirmaIdentidadYDisponibilidadConUnPingAcotado() {
        prepararBase();

        var respuesta = disponibilidad.consultar(desde("127.0.0.1"));

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertEquals("no-store", respuesta.getHeaders().getCacheControl());
        assertEquals(java.util.Map.of(
                "proyecto", "MobileAppDAM-009D",
                "servicio", "solicitudes-service",
                "base", "mobileappdam_009d",
                "estado", "LISTO"), respuesta.getBody());
        verify(base).runCommand(new Document("ping", 1));
    }

    @Test
    void comunicaElFalloDeAtlasSinExponerLaExcepcion() {
        prepararBase();
        when(base.runCommand(new Document("ping", 1))).thenThrow(new MongoTimeoutException("dato interno"));

        var respuesta = disponibilidad.consultar(desde("127.0.0.1"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, respuesta.getStatusCode());
        assertEquals("ATLAS_NO_DISPONIBLE", respuesta.getBody().get("estado"));
        assertEquals(4, respuesta.getBody().size());
    }

    @Test
    void rechazaConsultasFueraDeLoopbackSinAccederAMongo() {
        assertEquals(HttpStatus.NOT_FOUND, disponibilidad.consultar(desde("192.0.2.10")).getStatusCode());
        verifyNoInteractions(mongo);
    }

    private void prepararBase() {
        when(mongo.getMongoDatabase()).thenReturn(base);
        when(base.withTimeout(3, TimeUnit.SECONDS)).thenReturn(base);
    }

    private static MockHttpServletRequest desde(String origen) {
        var peticion = new MockHttpServletRequest();
        peticion.setRemoteAddr(origen);
        return peticion;
    }
}
