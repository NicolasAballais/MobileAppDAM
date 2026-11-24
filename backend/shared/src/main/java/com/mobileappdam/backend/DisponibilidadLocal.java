package com.mobileappdam.backend;

import com.mongodb.MongoException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@ConditionalOnProperty(name = "mobileappdam.disponibilidad-local", havingValue = "true")
public class DisponibilidadLocal {
    private final MongoDatabaseFactory mongo;
    private final String servicio;

    public DisponibilidadLocal(MongoDatabaseFactory mongo, @Value("${spring.application.name}") String servicio) {
        this.mongo = mongo;
        this.servicio = servicio;
    }

    @GetMapping(value = "/_local/mobileappdam/listo", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> consultar(HttpServletRequest peticion) {
        if (!Set.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1").contains(peticion.getRemoteAddr())) {
            return ResponseEntity.notFound().build();
        }
        try {
            mongo.getMongoDatabase().withTimeout(3, TimeUnit.SECONDS).runCommand(new Document("ping", 1));
            return respuesta(HttpStatus.OK, "LISTO");
        } catch (MongoException | DataAccessException error) {
            return respuesta(HttpStatus.SERVICE_UNAVAILABLE, "ATLAS_NO_DISPONIBLE");
        }
    }

    private ResponseEntity<Map<String, String>> respuesta(HttpStatus estado, String resultado) {
        return ResponseEntity.status(estado).cacheControl(CacheControl.noStore()).body(Map.of(
                "proyecto", "MobileAppDAM-009D",
                "servicio", servicio,
                "base", "mobileappdam_009d",
                "estado", resultado
        ));
    }
}
