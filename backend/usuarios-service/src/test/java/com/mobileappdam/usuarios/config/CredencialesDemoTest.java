package com.mobileappdam.usuarios.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class CredencialesDemoTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(4);

    @Test
    void soloAgregaElHashFaltanteYUsaUnFiltroQueProtegeLaCuenta() throws Exception {
        cuenta("demo-cliente", Rol.CLIENTE, null);
        cuenta("demo-administrador", Rol.ADMINISTRADOR, bcrypt.encode(UUID.randomUUID().toString()));
        cuenta("demo-tecnico", Rol.TECNICO, bcrypt.encode(UUID.randomUUID().toString()));
        String contrasena = UUID.randomUUID().toString();

        var preparacion = new CredencialesDemo().prepararCredenciales(
                new MockEnvironment().withProperty("DEMO_CLIENTE_PASSWORD", contrasena), usuarios, mongo, bcrypt);
        preparacion.run(new DefaultApplicationArguments());

        var consulta = ArgumentCaptor.forClass(Query.class);
        var actualizacion = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongo).updateFirst(consulta.capture(), actualizacion.capture(), eq(Usuario.class));
        var filtro = consulta.getValue().getQueryObject();
        assertEquals("demo-cliente", filtro.getString("id"));
        assertEquals(Rol.CLIENTE, filtro.get("rol"));
        assertTrue(filtro.containsKey("passwordHash"));
        assertNull(filtro.get("passwordHash"));

        var campos = actualizacion.getValue().getUpdateObject().get("$set", Document.class);
        assertEquals(1, campos.size());
        assertTrue(bcrypt.matches(contrasena, campos.getString("passwordHash")));
        verifyNoMoreInteractions(mongo);
    }

    @Test
    void validaTodasLasClavesPendientesAntesDeActualizar() {
        cuenta("demo-cliente", Rol.CLIENTE, null);
        cuenta("demo-administrador", Rol.ADMINISTRADOR, null);
        cuenta("demo-tecnico", Rol.TECNICO, null);
        var entorno = new MockEnvironment().withProperty("DEMO_CLIENTE_PASSWORD", UUID.randomUUID().toString());
        var preparacion = new CredencialesDemo().prepararCredenciales(entorno, usuarios, mongo, bcrypt);

        assertThrows(IllegalStateException.class, () -> preparacion.run(new DefaultApplicationArguments()));
        verifyNoInteractions(mongo);
    }

    private void cuenta(String id, Rol rol, String hash) {
        when(usuarios.findById(id)).thenReturn(Optional.of(new Usuario(id, "Demo", rol, hash)));
    }
}
