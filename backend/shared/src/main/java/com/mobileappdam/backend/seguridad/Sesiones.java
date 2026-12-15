package com.mobileappdam.backend.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

public class Sesiones {
    private static final Duration VIGENCIA = Duration.ofMinutes(30);
    private static final Pattern FORMATO = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final MongoTemplate mongo;
    private final SecureRandom aleatorio = new SecureRandom();

    public Sesiones(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Emitida emitir(String usuarioId, String versionCredencial) {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiraEn = ahora().plus(VIGENCIA);
        mongo.insert(new Sesion(huella(token), usuarioId, expiraEn, null, versionCredencial));
        return new Emitida(token, expiraEn);
    }

    public Optional<Autenticada> autenticar(String token) {
        if (token == null || !FORMATO.matcher(token).matches()) {
            return Optional.empty();
        }

        String huella = huella(token);
        Sesion sesion = mongo.findById(huella, Sesion.class);
        if (sesion == null || sesion.revocadaEn() != null || !sesion.expiraEn().isAfter(ahora())) {
            return Optional.empty();
        }

        var perfil = Query.query(Criteria.where("_id").is(sesion.usuarioId()));
        perfil.fields().include("_id", "nombre", "rol", "versionCredencial");
        Identidad usuario = mongo.findOne(perfil, Identidad.class, "usuarios");
        return Optional.ofNullable(usuario)
                .filter(identidad -> identidad.rol() != null)
                .filter(identidad -> Objects.equals(identidad.versionCredencial(), sesion.versionCredencial()))
                .map(identidad -> new Autenticada(identidad, huella));
    }

    public void revocar(Autenticada actual) {
        mongo.updateFirst(vigente(actual.huella()), new Update().set("revocadaEn", ahora()), Sesion.class);
    }

    private static Query vigente(String huella) {
        return Query.query(Criteria.where("_id").is(huella)
                .and("revocadaEn").is(null)
                .and("expiraEn").gt(ahora()));
    }

    private static Instant ahora() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }

    private static String huella(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 no está disponible.", error);
        }
    }

    public record Emitida(String token, Instant expiraEn) {
        @Override
        public String toString() {
            return "Sesión emitida con vencimiento " + expiraEn;
        }
    }

    public record Autenticada(Identidad usuario, String huella) {}
}
