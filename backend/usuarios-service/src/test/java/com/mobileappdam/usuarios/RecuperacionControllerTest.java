package com.mobileappdam.usuarios;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.config.Contrasenas;
import com.mobileappdam.usuarios.controller.RecuperacionController;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.service.RecuperacionService;
import com.mongodb.client.result.UpdateResult;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RecuperacionController.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import({RecuperacionService.class, Contrasenas.class})
class RecuperacionControllerTest {
    private static final String RUTA = "/api/v1/recuperaciones";
    private static final String CUENTA = "cliente-prueba";
    private static final String CODIGO_FICTICIO = "h".repeat(22);
    @Autowired MockMvc mvc;
    @MockitoBean Sesiones sesiones;
    @MockitoBean MongoTemplate mongo;

    @BeforeEach
    void preparar() {
        sesion("admin-prueba", Rol.ADMINISTRADOR);
        sesion("cliente-prueba", Rol.CLIENTE);
        sesion("tecnico-prueba", Rol.TECNICO);
    }

    @Test
    void emitirRequiereSesionRolYVerificacionDeIdentidad() throws Exception {
        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(generacion(CUENTA, true)))
                .andExpect(status().isUnauthorized());
        for (String rol : List.of("cliente", "tecnico")) {
            mvc.perform(post(RUTA).header("Authorization", "Bearer " + rol + "-prueba")
                            .contentType(MediaType.APPLICATION_JSON).content(generacion(CUENTA, true)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post(RUTA).header("Authorization", "Bearer admin-prueba")
                        .contentType(MediaType.APPLICATION_JSON).content(generacion(CUENTA, false)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.identidadVerificada").exists());
        verifyNoInteractions(mongo);
    }

    @Test
    void emiteCodigoYGuardaSoloHuellaConVencimientoYLimites() throws Exception {
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Usuario.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
        var respuesta = mvc.perform(post(RUTA).header("Authorization", "Bearer admin-prueba")
                        .contentType(MediaType.APPLICATION_JSON).content(generacion(CUENTA, true)))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.expiraEn").exists()).andReturn();
        String codigo = Document.parse(respuesta.getResponse().getContentAsString()).getString("codigo");
        var cambios = ArgumentCaptor.forClass(Update.class);
        var filtro = ArgumentCaptor.forClass(Query.class);
        verify(mongo).updateFirst(filtro.capture(), cambios.capture(), eq(Usuario.class));
        var valores = cambios.getValue().getUpdateObject().get("$set", Document.class);

        assertTrue(codigo.matches("[A-Za-z0-9_-]{22}"));
        assertTrue(valores.getString("recuperacion.huella").matches("[0-9a-f]{64}"));
        assertFalse(valores.containsValue(codigo));
        assertEquals(0, valores.getInteger("recuperacion.intentos"));
        assertNotNull(valores.get("recuperacion.expiraEn"));
        assertTrue(filtro.getValue().getQueryObject().containsKey("$or"));
    }

    @Test
    void canjeValidaCamposObligatoriosYCodigoAntesDeConsultarMongo() throws Exception {
        mvc.perform(post(RUTA + "/restablecer").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.usuarioId").exists())
                .andExpect(jsonPath("$.campos.codigo").exists()).andExpect(jsonPath("$.campos.nuevaContrasena").exists())
                .andExpect(jsonPath("$.campos.confirmacion").exists());
        String clave = UUID.randomUUID().toString();
        mvc.perform(post(RUTA + "/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(restablecimiento(CUENTA, "invalido", clave, clave)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.codigo").exists());
        mvc.perform(post(RUTA + "/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(restablecimiento(CUENTA, CODIGO_FICTICIO, clave, UUID.randomUUID().toString())))
                .andExpect(status().isBadRequest());
        String excedeBytes = "á".repeat(37);
        mvc.perform(post(RUTA + "/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(restablecimiento(CUENTA, CODIGO_FICTICIO, excedeBytes, excedeBytes)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(mongo);
    }

    @Test
    void protegeLasTresCuentasDemoYElCanjePublicoEsGenerico() throws Exception {
        String clave = UUID.randomUUID().toString();
        for (String protegida : List.of("demo-cliente", "demo-administrador", "demo-tecnico")) {
            mvc.perform(post(RUTA).header("Authorization", "Bearer admin-prueba")
                            .contentType(MediaType.APPLICATION_JSON).content(generacion(protegida, true)))
                    .andExpect(status().isForbidden());
            mvc.perform(post(RUTA + "/restablecer").contentType(MediaType.APPLICATION_JSON)
                            .content(restablecimiento(protegida, CODIGO_FICTICIO, clave, clave)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("El código no es válido. Pide uno nuevo al administrador."));
        }
        verifyNoInteractions(mongo);
        mvc.perform(post(RUTA + "/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(restablecimiento("cuenta-desconocida", CODIGO_FICTICIO, clave, clave)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El código no es válido. Pide uno nuevo al administrador."));
    }

    @Test
    void canjeExitosoEsPublicoYRespondeSinSecretos() throws Exception {
        when(mongo.findOne(any(Query.class), eq(Usuario.class)))
                .thenReturn(new Usuario(CUENTA, null, null, null));
        when(mongo.updateFirst(any(Query.class), any(Update.class), eq(Usuario.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));
        String clave = UUID.randomUUID().toString();
        mvc.perform(post(RUTA + "/restablecer").contentType(MediaType.APPLICATION_JSON)
                        .content(restablecimiento(CUENTA, CODIGO_FICTICIO, clave, clave)))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verifyNoInteractions(sesiones);
    }

    private void sesion(String token, Rol rol) {
        when(sesiones.autenticar(token)).thenReturn(Optional.of(
                new Sesiones.Autenticada(new Identidad(token, "Cuenta ficticia", rol), "huella")));
    }

    private static String generacion(String usuario, boolean verificada) {
        return new Document("usuarioId", usuario).append("identidadVerificada", verificada).toJson();
    }

    private static String restablecimiento(String usuario, String codigo, String clave, String confirmacion) {
        return new Document("usuarioId", usuario).append("codigo", codigo).append("nuevaContrasena", clave)
                .append("confirmacion", confirmacion).toJson();
    }
}
