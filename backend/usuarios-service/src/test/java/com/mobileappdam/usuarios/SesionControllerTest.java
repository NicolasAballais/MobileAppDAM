package com.mobileappdam.usuarios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.config.Contrasenas;
import com.mobileappdam.usuarios.controller.SesionController;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import com.mobileappdam.usuarios.service.LoginService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SesionController.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import({LoginService.class, Contrasenas.class})
class SesionControllerTest {
    private static final String RUTA = "/api/v1/sesiones";
    @Autowired MockMvc mvc;
    @Autowired BCryptPasswordEncoder bcrypt;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean Sesiones sesiones;

    @Test
    void iniciaConHashYDevuelveElPerfilSinCredenciales() throws Exception {
        String contrasena = UUID.randomUUID().toString();
        when(usuarios.findById("demo-cliente")).thenReturn(Optional.of(
                new Usuario("demo-cliente", "Demo", Rol.CLIENTE, bcrypt.encode(contrasena))));
        when(sesiones.emitir("demo-cliente", null)).thenReturn(
                new Sesiones.Emitida(UUID.randomUUID().toString(), Instant.now().plusSeconds(30)));

        mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":\"demo-cliente\",\"contrasena\":\"" + contrasena + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.usuario.passwordHash").doesNotExist())
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void credencialesErroneasYCuentaLegadaDevuelvenElMismo401() throws Exception {
        when(usuarios.findById("demo-cliente")).thenReturn(Optional.of(
                new Usuario("demo-cliente", "Demo", Rol.CLIENTE, bcrypt.encode(UUID.randomUUID().toString()))));
        when(usuarios.findById("demo-tecnico")).thenReturn(Optional.of(
                new Usuario("demo-tecnico", "Demo", Rol.TECNICO, null)));

        for (String id : new String[] {"demo-cliente", "demo-tecnico", "inexistente"}) {
            mvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"usuarioId\":\"" + id + "\",\"contrasena\":\"" + UUID.randomUUID() + "\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Credenciales inválidas."));
        }
        verifyNoInteractions(sesiones);
    }

    @Test
    void cerrarSesionExigeTokenYRevocaLaSesionAutenticada() throws Exception {
        var actual = new Sesiones.Autenticada(new Identidad("demo-cliente", "Demo", Rol.CLIENTE), "huella");
        when(sesiones.autenticar("prueba-cierre")).thenReturn(Optional.of(actual));

        mvc.perform(delete(RUTA + "/actual")).andExpect(status().isUnauthorized());
        mvc.perform(delete(RUTA + "/actual").header("Authorization", "Bearer prueba-cierre"))
                .andExpect(status().isNoContent());
        verify(sesiones).revocar(actual);
        assertEquals("demo-cliente", actual.usuario().id());
    }
}
