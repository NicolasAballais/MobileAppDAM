package com.mobileappdam.usuarios.service;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.config.Contrasenas;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.dto.RecuperacionDtos.CodigoEmitido;
import com.mobileappdam.usuarios.dto.RecuperacionDtos.Restablecer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RecuperacionService {
    private static final Duration VIGENCIA = Duration.ofMinutes(10);
    private static final Duration PAUSA_EMISION = Duration.ofMinutes(1);
    private static final int MAX_INTENTOS = 5;
    private static final String HUELLA = "recuperacion.huella";
    private static final String EXPIRACION = "recuperacion.expiraEn";
    private static final String INTENTOS = "recuperacion.intentos";
    private static final String EMITIDA_EN = "recuperacionEmitidaEn";

    private final MongoTemplate mongo;
    private final BCryptPasswordEncoder bcrypt;
    private final SecureRandom aleatorio = new SecureRandom();

    public RecuperacionService(MongoTemplate mongo, BCryptPasswordEncoder bcrypt) {
        this.mongo = mongo;
        this.bcrypt = bcrypt;
    }

    public CodigoEmitido generar(Identidad administrador, String usuarioId) {
        administrador.exigirRol(Rol.ADMINISTRADOR);
        String id = usuarioId.strip();
        if (CuentasService.esDemo(id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Las cuentas demo protegidas no admiten recuperación.");
        }

        Instant ahora = ahora();
        Instant expiraEn = ahora.plus(VIGENCIA);
        byte[] bytes = new byte[16];
        aleatorio.nextBytes(bytes);
        String codigo = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        var cuentaDisponible = Criteria.where("_id").is(id).orOperator(
                Criteria.where(EMITIDA_EN).exists(false), Criteria.where(EMITIDA_EN).lte(ahora.minus(PAUSA_EMISION)));
        var cambios = new Update().set(EMITIDA_EN, ahora).set(HUELLA, huella(codigo))
                .set(EXPIRACION, expiraEn).set(INTENTOS, 0);
        if (mongo.updateFirst(Query.query(cuentaDisponible), cambios, Usuario.class).getMatchedCount() == 0) {
            if (!mongo.exists(Query.query(Criteria.where("_id").is(id)), Usuario.class)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado.");
            }
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Espera un minuto entre emisiones para esta cuenta.");
        }
        return new CodigoEmitido(codigo, expiraEn);
    }

    public void restablecer(Restablecer entrada) {
        String contrasena = entrada.nuevaContrasena();
        if (!Contrasenas.admite(contrasena) || contrasena.length() < 12 || !contrasena.equals(entrada.confirmacion())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revisa la longitud y confirmación de la contraseña.");
        }
        String id = entrada.usuarioId().strip();
        if (CuentasService.esDemo(id)) throw codigoInvalido();

        String huella = huella(entrada.codigo());
        Instant ahora = ahora();
        var consulta = Query.query(vigente(id, ahora).and(HUELLA).is(huella));
        consulta.fields().include("passwordHash");
        var cuenta = mongo.findOne(consulta, Usuario.class);
        if (cuenta == null) {
            mongo.updateFirst(Query.query(vigente(id, ahora).and(HUELLA).ne(huella)),
                    new Update().inc(INTENTOS, 1), Usuario.class);
            throw codigoInvalido();
        }
        if (cuenta.passwordHash() != null && bcrypt.matches(contrasena, cuenta.passwordHash())) {
            throw new ResponseStatusException(HttpStatus.valueOf(422), "Usa una contraseña distinta de la anterior.");
        }

        // Un solo cambio consume el código y deja inválidas todas las sesiones de la versión anterior.
        var cambios = new Update().set("passwordHash", bcrypt.encode(contrasena))
                .set("versionCredencial", UUID.randomUUID().toString()).unset("recuperacion");
        if (mongo.updateFirst(Query.query(vigente(id, ahora()).and(HUELLA).is(huella)), cambios, Usuario.class)
                .getMatchedCount() == 0) {
            throw codigoInvalido();
        }
    }

    private static Criteria vigente(String id, Instant ahora) {
        return Criteria.where("_id").is(id).and(EXPIRACION).gt(ahora).and(INTENTOS).lt(MAX_INTENTOS);
    }

    private static Instant ahora() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private static String huella(String codigo) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(codigo.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 no está disponible.", error);
        }
    }

    private static ResponseStatusException codigoInvalido() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código no es válido. Pide uno nuevo al administrador.");
    }
}
