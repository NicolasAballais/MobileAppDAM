package com.mobileappdam.usuarios;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.usuarios.controller.UsuariosCatalogoController;
import com.mobileappdam.usuarios.document.Rol;
import com.mobileappdam.usuarios.document.ServicioCatalogo;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.repository.CatalogoRepository;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import com.mobileappdam.usuarios.service.UsuariosCatalogoService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UsuariosCatalogoController.class)
@Import(UsuariosCatalogoService.class)
class UsuariosCatalogoControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean CatalogoRepository catalogo;

    @Test
    void listaYFiltraUsuariosSinCamposDeCredenciales() throws Exception {
        var tecnico = new Usuario("demo-tecnico", "Técnico Demo", Rol.TECNICO);
        when(usuarios.findAllByOrderByNombreAsc()).thenReturn(List.of(tecnico));
        when(usuarios.findByRolOrderByNombreAsc(Rol.TECNICO)).thenReturn(List.of(tecnico));
        when(usuarios.findById("demo-tecnico")).thenReturn(Optional.of(tecnico));

        mvc.perform(get("/api/v1/usuarios")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("demo-tecnico"));
        mvc.perform(get("/api/v1/usuarios").param("rol", "TECNICO"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].rol").value("TECNICO"))
                .andExpect(jsonPath("$[0].password").doesNotExist());
        mvc.perform(get("/api/v1/usuarios/demo-tecnico"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Técnico Demo"));
    }

    @Test
    void consultaServiciosActivosYValidaParametros() throws Exception {
        var servicio = new ServicioCatalogo("demo-soporte", "Soporte técnico", "Soporte", "Diagnóstico.", true);
        when(catalogo.findByActivoTrueAndCategoriaIgnoreCaseOrderByNombreAsc("soporte")).thenReturn(List.of(servicio));
        when(catalogo.findByIdAndActivoTrue("demo-soporte")).thenReturn(Optional.of(servicio));

        mvc.perform(get("/api/v1/servicios").param("categoria", " soporte "))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("demo-soporte"));
        mvc.perform(get("/api/v1/servicios/demo-soporte"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoria").value("Soporte"));
        mvc.perform(get("/api/v1/servicios/ausente")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/usuarios").param("rol", "OTRO"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").isString());
    }
}
