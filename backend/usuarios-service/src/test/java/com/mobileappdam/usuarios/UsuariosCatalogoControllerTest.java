package com.mobileappdam.usuarios;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.usuarios.controller.UsuariosCatalogoController;
import com.mobileappdam.usuarios.config.Contrasenas;
import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.document.ServicioCatalogo;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.repository.CatalogoRepository;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import com.mobileappdam.usuarios.service.UsuariosCatalogoService;
import com.mobileappdam.usuarios.service.CuentasService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UsuariosCatalogoController.class)
@Import({UsuariosCatalogoService.class, CuentasService.class, Contrasenas.class})
class UsuariosCatalogoControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean CatalogoRepository catalogo;
    @MockitoBean Sesiones sesiones;
    @MockitoBean MongoTemplate mongo;

    @BeforeEach
    void simularSesiones() {
        when(sesiones.autenticar("admin-prueba")).thenReturn(Optional.of(
                new Sesiones.Autenticada(new Identidad("demo-administrador", "Demo Admin", Rol.ADMINISTRADOR), "huella")));
        when(sesiones.autenticar("cliente-prueba")).thenReturn(Optional.of(
                new Sesiones.Autenticada(new Identidad("demo-cliente", "Demo Cliente", Rol.CLIENTE), "huella")));
    }

    @Test
    void listaYFiltraUsuariosSinCamposDeCredenciales() throws Exception {
        var tecnico = new Usuario("demo-tecnico", "Técnico Demo", Rol.TECNICO, null);
        when(usuarios.findAllByOrderByNombreAsc()).thenReturn(List.of(tecnico));
        when(usuarios.findByRolOrderByNombreAsc(Rol.TECNICO)).thenReturn(List.of(tecnico));
        when(usuarios.findById("demo-tecnico")).thenReturn(Optional.of(tecnico));

        mvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer admin-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("demo-tecnico"));
        mvc.perform(get("/api/v1/usuarios").param("rol", "TECNICO").header("Authorization", "Bearer admin-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].rol").value("TECNICO"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        mvc.perform(get("/api/v1/usuarios/demo-tecnico").header("Authorization", "Bearer admin-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Técnico Demo"));
    }

    @Test
    void consultaServiciosActivosYValidaParametros() throws Exception {
        var servicio = new ServicioCatalogo("demo-soporte", "Soporte técnico", "Soporte", "Diagnóstico.", true);
        when(catalogo.findByActivoTrueAndCategoriaIgnoreCaseOrderByNombreAsc("soporte")).thenReturn(List.of(servicio));
        when(catalogo.findByIdAndActivoTrue("demo-soporte")).thenReturn(Optional.of(servicio));

        mvc.perform(get("/api/v1/servicios").param("categoria", " soporte ").header("Authorization", "Bearer cliente-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("demo-soporte"));
        mvc.perform(get("/api/v1/servicios/demo-soporte").header("Authorization", "Bearer cliente-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoria").value("Soporte"));
        mvc.perform(get("/api/v1/servicios/ausente").header("Authorization", "Bearer cliente-prueba"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/usuarios").param("rol", "OTRO").header("Authorization", "Bearer admin-prueba"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").isString());
    }

    @Test
    void perfilProvieneDeLaSesionYProtegeElDirectorio() throws Exception {
        when(usuarios.findById("demo-cliente")).thenReturn(Optional.of(
                new Usuario("demo-cliente", "Demo Cliente", Rol.CLIENTE, null)));
        mvc.perform(get("/api/v1/usuarios/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/servicios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/usuarios/me").header("Authorization", "Bearer cliente-prueba")
                        .param("rol", "ADMINISTRADOR").header("X-Usuario-Id", "demo-administrador"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("demo-cliente"))
                .andExpect(jsonPath("$.rol").value("CLIENTE"));
        mvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer cliente-prueba"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/usuarios/demo-administrador").header("Authorization", "Bearer cliente-prueba"))
                .andExpect(status().isNotFound());
        verify(usuarios).findById("demo-cliente");
        verifyNoMoreInteractions(usuarios);
    }
}
