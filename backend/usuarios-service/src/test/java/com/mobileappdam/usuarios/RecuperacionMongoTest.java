package com.mobileappdam.usuarios;

import static org.junit.jupiter.api.Assertions.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.dto.LoginRequest;
import com.mobileappdam.usuarios.dto.RecuperacionDtos.Restablecer;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import com.mobileappdam.usuarios.service.LoginService;
import com.mobileappdam.usuarios.service.RecuperacionService;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@EnabledIfEnvironmentVariable(named = "MOBILEAPPDAM_RECUPERACION_MONGO_PORT", matches = "[1-9][0-9]{3,4}")
class RecuperacionMongoTest {
    private static final String CUENTA = "cliente-prueba";
    private static final Identidad ADMIN = new Identidad("admin-prueba", "Admin ficticio", Rol.ADMINISTRADOR);
    private final String base = "mobileappdam_recuperacion_" + UUID.randomUUID().toString().replace("-", "");
    private final String anterior = UUID.randomUUID().toString();
    private final String nueva = UUID.randomUUID().toString();
    private MongoClient cliente;
    private MongoTemplate mongo;
    private RecuperacionService recuperacion;
    private Sesiones sesiones;
    private LoginService login;

    @BeforeEach
    void crearBaseAislada() {
        int puerto = Integer.parseInt(System.getenv("MOBILEAPPDAM_RECUPERACION_MONGO_PORT"));
        // Solo loopback y una base aleatoria, sin usar MONGODB_URI ni perfiles de aprovisionamiento.
        cliente = MongoClients.create("mongodb://127.0.0.1:" + puerto + "?serverSelectionTimeoutMS=3000");
        mongo = new MongoTemplate(cliente, base);
        var usuarios = new MongoRepositoryFactory(mongo).getRepository(UsuarioRepository.class);
        var bcrypt = new BCryptPasswordEncoder(4);
        sesiones = new Sesiones(mongo);
        login = new LoginService(usuarios, bcrypt, sesiones);
        recuperacion = new RecuperacionService(mongo, bcrypt);
        usuarios.insert(new Usuario(CUENTA, "Cliente ficticio", Rol.CLIENTE, bcrypt.encode(anterior)));
    }

    @AfterEach
    void cerrarBaseAislada() {
        if (cliente != null) {
            try (var conexion = cliente) {
                conexion.getDatabase(base).drop();
            }
        }
    }

    @Test
    void canjeUnicoCambiaBcryptYRevocaSesionesAnteriores() {
        var sesion1 = login.iniciar(new LoginRequest(CUENTA, anterior));
        var sesion2 = login.iniciar(new LoginRequest(CUENTA, anterior));
        assertTrue(sesiones.autenticar(sesion1.token()).isPresent());
        String codigo = recuperacion.generar(ADMIN, CUENTA).codigo();
        var guardado = mongo.getCollection("usuarios").find(new Document("_id", CUENTA)).first();
        assertNotNull(guardado);
        assertTrue(guardado.get("recuperacion", Document.class).getString("huella").matches("[a-f0-9]{64}"));
        assertFalse(guardado.get("recuperacion", Document.class).containsValue(codigo));

        var conservaClave = new Restablecer(CUENTA, codigo, anterior, anterior);
        assertEquals(422, assertThrows(ResponseStatusException.class,
                () -> recuperacion.restablecer(conservaClave)).getStatusCode().value());

        var canje = entrada(codigo);
        recuperacion.restablecer(canje);
        assertInvalido(canje);
        assertTrue(sesiones.autenticar(sesion1.token()).isEmpty());
        assertTrue(sesiones.autenticar(sesion2.token()).isEmpty());
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class, () -> login.iniciar(new LoginRequest(CUENTA, anterior))).getStatusCode());
        var nuevaSesion = login.iniciar(new LoginRequest(CUENTA, nueva));
        assertTrue(sesiones.autenticar(nuevaSesion.token()).isPresent());
        // Incluso una emisión tardía que conserve la versión antigua queda inválida.
        assertTrue(sesiones.autenticar(sesiones.emitir(CUENTA, null).token()).isEmpty());
    }

    @Test
    void rechazaVencidosYReemiteSoloDespuesDeLaPausa() {
        String vencido = recuperacion.generar(ADMIN, CUENTA).codigo();
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> recuperacion.generar(ADMIN, CUENTA)).getStatusCode());
        cambiarCampo("recuperacion.expiraEn", Instant.now().minusSeconds(1));
        assertInvalido(entrada(vencido));
        cambiarCampo("recuperacionEmitidaEn", Instant.now().minusSeconds(61));
        String actualizado = recuperacion.generar(ADMIN, CUENTA).codigo();
        assertInvalido(entrada(vencido));
        recuperacion.restablecer(entrada(actualizado));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS,
                assertThrows(ResponseStatusException.class, () -> recuperacion.generar(ADMIN, CUENTA)).getStatusCode());
    }

    @Test
    void cincoIntentosInvalidosBloqueanElCodigoSinCambiarLaClave() {
        String valido = recuperacion.generar(ADMIN, CUENTA).codigo();
        String incorrecto = (valido.startsWith("b") ? "a" : "b") + valido.substring(1);
        for (int intento = 0; intento < 6; intento++) assertInvalido(entrada(incorrecto));
        assertInvalido(entrada(valido));
        var guardado = mongo.getCollection("usuarios").find(new Document("_id", CUENTA)).first();
        assertNotNull(guardado);
        assertEquals(5, guardado.get("recuperacion", Document.class).getInteger("intentos"));
        assertTrue(sesiones.autenticar(login.iniciar(new LoginRequest(CUENTA, anterior)).token()).isPresent());
    }

    @Test
    void dosCanjesConcurrentesSoloProducenUnCambio() throws Exception {
        String codigo = recuperacion.generar(ADMIN, CUENTA).codigo();
        var lista = new CountDownLatch(2);
        var iniciar = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var uno = ejecutor.submit(() -> canjearEnParalelo(codigo, lista, iniciar));
            var dos = ejecutor.submit(() -> canjearEnParalelo(codigo, lista, iniciar));
            boolean ambosListos = lista.await(5, TimeUnit.SECONDS);
            iniciar.countDown();
            assertTrue(ambosListos);
            assertNotEquals(uno.get(10, TimeUnit.SECONDS), dos.get(10, TimeUnit.SECONDS));
        }
    }

    private boolean canjearEnParalelo(String codigo, CountDownLatch lista, CountDownLatch iniciar) throws InterruptedException {
        lista.countDown();
        assertTrue(iniciar.await(5, TimeUnit.SECONDS));
        try {
            recuperacion.restablecer(entrada(codigo));
            return true;
        } catch (ResponseStatusException error) {
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
            return false;
        }
    }

    private void cambiarCampo(String campo, Instant valor) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(CUENTA)), new Update().set(campo, valor), Usuario.class);
    }

    private static final String RESPUESTA_INVALIDA = "El código no es válido. Pide uno nuevo al administrador.";

    private void assertInvalido(Restablecer entrada) {
        var error = assertThrows(ResponseStatusException.class, () -> recuperacion.restablecer(entrada));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(RESPUESTA_INVALIDA, error.getReason());
    }

    private Restablecer entrada(String codigo) {
        return new Restablecer(CUENTA, codigo, nueva, nueva);
    }
}
