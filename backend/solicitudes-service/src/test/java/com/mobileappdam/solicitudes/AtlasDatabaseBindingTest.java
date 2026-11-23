package com.mobileappdam.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mobileappdam.solicitudes.document.Solicitud;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import java.time.Instant;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.mongodb.uri=mongodb://cluster.example.invalid/",
        "spring.data.mongodb.auto-index-creation=false"
})
class AtlasDatabaseBindingTest {
    @Autowired MongoDatabaseFactory factory;
    @Autowired MappingMongoConverter converter;
    @MockitoBean MongoClient cliente;

    @Test
    void springUsaLaBaseDelCasoAunqueLaUriNoIncluyaUnaBase() {
        var base = mock(MongoDatabase.class);
        when(cliente.getDatabase("mobileappdam_009d")).thenReturn(base);

        assertSame(base, factory.getMongoDatabase());
        verify(cliente).getDatabase("mobileappdam_009d");
    }

    @Test
    void springDataGuardaObjectIdYRecuperaElIdDelDtoComoCadena() {
        String id = "0123456789abcdef01234567";
        var solicitud = Solicitud.nueva(id, "SOL-PRUEBA", "demo-cliente", "demo-soporte",
                "Prueba", "Diagnóstico", "Soporte", Instant.parse("2026-11-22T10:00:00Z"));
        var bson = new Document();

        converter.write(solicitud, bson);

        assertEquals(new ObjectId(id), bson.get("_id"));
        assertEquals(solicitud, converter.read(Solicitud.class, bson));
    }
}
