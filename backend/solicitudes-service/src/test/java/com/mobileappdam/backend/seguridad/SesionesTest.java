package com.mobileappdam.backend.seguridad;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

class SesionesTest {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final Sesiones sesiones = new Sesiones(mongo);

    @Test
    void persisteSoloHuellaYValidaLaIdentidadActual() {
        var emitida = sesiones.emitir("demo-cliente", null);
        var documento = ArgumentCaptor.forClass(Sesion.class);
        verify(mongo).insert(documento.capture());
        var guardada = documento.getValue();
        assertTrue(guardada.huella().matches("[0-9a-f]{64}"));
        assertFalse(emitida.token().equals(guardada.huella()));
        assertTrue(emitida.expiraEn().isAfter(Instant.now()));
        assertFalse(emitida.toString().contains(emitida.token()));

        when(mongo.findById(guardada.huella(), Sesion.class)).thenReturn(guardada);
        var identidad = new Identidad("demo-cliente", "Demo", Rol.CLIENTE);
        when(mongo.findOne(any(Query.class), eq(Identidad.class), eq("usuarios"))).thenReturn(identidad);
        var actual = sesiones.autenticar(emitida.token()).orElseThrow();
        assertEquals(identidad, actual.usuario());
        var consultaPerfil = ArgumentCaptor.forClass(Query.class);
        verify(mongo).findOne(consultaPerfil.capture(), eq(Identidad.class), eq("usuarios"));
        assertEquals("demo-cliente", consultaPerfil.getValue().getQueryObject().get("_id"));
        assertFalse(consultaPerfil.getValue().getFieldsObject().containsKey("passwordHash"));

        sesiones.revocar(actual);
        var filtro = ArgumentCaptor.forClass(Query.class);
        verify(mongo).updateFirst(filtro.capture(), any(UpdateDefinition.class), eq(Sesion.class));
        assertEquals(guardada.huella(), filtro.getValue().getQueryObject().get("_id"));
        when(mongo.findById(guardada.huella(), Sesion.class)).thenReturn(
                new Sesion(guardada.huella(), guardada.usuarioId(), guardada.expiraEn(), Instant.now(), null));
        assertTrue(sesiones.autenticar(emitida.token()).isEmpty());
    }

    @Test
    void rechazaTokensMalformadosDesconocidosYExpirados() {
        assertTrue(sesiones.autenticar("incorrecto").isEmpty());
        verifyNoInteractions(mongo);
        String token = "a".repeat(43);
        assertTrue(sesiones.autenticar(token).isEmpty());
        when(mongo.findById(anyString(), eq(Sesion.class)))
                .thenReturn(new Sesion("huella", "demo-cliente", Instant.now().minusSeconds(10), null, null));
        assertTrue(sesiones.autenticar(token).isEmpty());
        verify(mongo, never()).findOne(any(Query.class), eq(Identidad.class), anyString());
    }
}
