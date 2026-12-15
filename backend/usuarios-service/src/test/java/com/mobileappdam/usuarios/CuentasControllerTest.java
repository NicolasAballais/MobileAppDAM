package com.mobileappdam.usuarios;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.config.Contrasenas;
import com.mobileappdam.usuarios.controller.SesionController;
import com.mobileappdam.usuarios.controller.UsuariosCatalogoController;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.repository.CatalogoRepository;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import com.mobileappdam.usuarios.service.CuentasService;
import com.mobileappdam.usuarios.service.LoginService;
import com.mobileappdam.usuarios.service.UsuariosCatalogoService;
import java.time.Instant;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.data.mongodb.core.convert.NoOpDbRefResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({UsuariosCatalogoController.class, SesionController.class})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Import({CuentasService.class, UsuariosCatalogoService.class, LoginService.class, Contrasenas.class})
class CuentasControllerTest {
    private static final String USUARIOS = "/api/v1/usuarios";
    private final String clave = UUID.randomUUID().toString();
    @Autowired MockMvc mvc;
    @Autowired BCryptPasswordEncoder bcrypt;
    @MockitoBean UsuarioRepository usuarios;
    @MockitoBean CatalogoRepository catalogo;
    @MockitoBean Sesiones sesiones;
    @MockitoBean MongoTemplate mongo;

    @BeforeEach
    void preparar() {
        sesion("admin-prueba", "demo-administrador", Rol.ADMINISTRADOR);
        sesion("cliente-prueba", "demo-cliente", Rol.CLIENTE);
        sesion("tecnico-prueba", "demo-tecnico", Rol.TECNICO);
    }

    @Test
    void registroPublicoInsertaClienteConBcryptYPermiteLogin() throws Exception {
        when(usuarios.insert(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(post(USUARIOS + "/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(alta("cliente-nuevo", clave)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.correo").value("persona@example.invalid"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.contrasena").doesNotExist());

        var nuevo = altaInsertada();
        assertEquals(Rol.CLIENTE, nuevo.rol());
        assertEquals("Pyme Ficticia", nuevo.empresa());
        verificarLogin(nuevo);
    }

    @Test
    void tecnicoNuevoApareceEnElMismoDirectorioYPuedeIniciarSesion() throws Exception {
        when(usuarios.insert(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(post(USUARIOS + "/tecnicos").header("Authorization", "Bearer admin-prueba")
                        .contentType(MediaType.APPLICATION_JSON).content(alta("tecnico-nuevo", clave)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.rol").value("TECNICO"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        var nuevo = altaInsertada();
        when(usuarios.findByRolOrderByNombreAsc(Rol.TECNICO)).thenReturn(List.of(nuevo));
        mvc.perform(get(USUARIOS).param("rol", "TECNICO").header("Authorization", "Bearer admin-prueba"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("tecnico-nuevo"))
                .andExpect(jsonPath("$[0].correo").doesNotExist())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        verificarLogin(nuevo);
    }

    @Test
    void elAltaPublicaRechazaRolesInyectadosYCamposInvalidos() throws Exception {
        var valida = alta("cliente-nuevo", clave);
        for (String cuerpo : List.of(
                valida.replace("{", "{\"rol\":\"ADMINISTRADOR\","),
                valida.replace("{", "{\"rol\":\"TECNICO\","),
                valida.replace("persona@example.invalid", "sin-arroba"),
                valida.replace("Persona Ficticia", " "),
                alta("../../otro", clave), alta("cliente-nuevo", "corta"), alta("cliente-nuevo", "á".repeat(37)))) {
            mvc.perform(post(USUARIOS + "/registro").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(usuarios, mongo);
    }

    @Test
    void altaTecnicaExigeAdministradorYRechazaElRolEnElCuerpo() throws Exception {
        var entrada = alta("tecnico-nuevo", clave);
        mvc.perform(post(USUARIOS + "/tecnicos").contentType(MediaType.APPLICATION_JSON).content(entrada))
                .andExpect(status().isUnauthorized());
        for (String token : List.of("cliente-prueba", "tecnico-prueba")) {
            mvc.perform(post(USUARIOS + "/tecnicos").header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(entrada))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post(USUARIOS + "/tecnicos").header("Authorization", "Bearer admin-prueba")
                        .contentType(MediaType.APPLICATION_JSON).content(entrada.replace("{", "{\"rol\":\"ADMINISTRADOR\",")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(usuarios, mongo);
    }

    @Test
    void idExistenteOReservadoDevuelveConflictoSinSobrescribir() throws Exception {
        when(usuarios.insert(any(Usuario.class))).thenThrow(new DuplicateKeyException("ID repetido"));
        mvc.perform(post(USUARIOS + "/registro").contentType(MediaType.APPLICATION_JSON).content(alta("ya-existe", clave)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value("Ese ID de usuario ya está en uso."));
        for (String id : List.of("demo-cliente", "demo-administrador", "demo-tecnico")) {
            mvc.perform(post(USUARIOS + "/registro").contentType(MediaType.APPLICATION_JSON).content(alta(id, clave)))
                    .andExpect(status().isConflict());
        }
        verify(usuarios, times(1)).insert(any(Usuario.class));
        verifyNoMoreInteractions(usuarios);
        verifyNoInteractions(mongo);
    }

    @Test
    void losTresPerfilesDemoLegadosSeLeenYNoSePuedenEditar() throws Exception {
        var roles = List.of(Rol.CLIENTE, Rol.ADMINISTRADOR, Rol.TECNICO);
        var sufijos = List.of("cliente", "administrador", "tecnico");
        var tokens = List.of("cliente-prueba", "admin-prueba", "tecnico-prueba");
        var contexto = new MongoMappingContext();
        contexto.afterPropertiesSet();
        var conversor = new MappingMongoConverter(NoOpDbRefResolver.INSTANCE, contexto);
        conversor.afterPropertiesSet();
        String hashLegado = bcrypt.encode(clave);
        for (int i = 0; i < roles.size(); i++) {
            String id = "demo-" + sufijos.get(i);
            var legado = conversor.read(Usuario.class, new Document("_id", id).append("nombre", "Demo")
                    .append("rol", roles.get(i).name()).append("passwordHash", hashLegado));
            when(usuarios.findById(id)).thenReturn(Optional.of(legado));
            var bearer = "Bearer " + tokens.get(i);
            mvc.perform(get(USUARIOS + "/me").header("Authorization", bearer))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                    .andExpect(jsonPath("$.rol").value(roles.get(i).name())).andExpect(jsonPath("$.editable").value(false))
                    .andExpect(jsonPath("$.correo").doesNotExist()).andExpect(jsonPath("$.empresa").doesNotExist());
            mvc.perform(patch(USUARIOS + "/me").header("Authorization", bearer)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Cambiar Demo\"}"))
                    .andExpect(status().isForbidden());
            verificarLogin(legado);
        }
        verifyNoInteractions(mongo);
    }

    @Test
    void editarPerfilActualizaSoloCamposPersonalesDeLaSesion() throws Exception {
        sesion("nueva-sesion", "cliente-nuevo", Rol.CLIENTE);
        var actualizada = new Usuario("cliente-nuevo", "Nombre nuevo", Rol.CLIENTE, "hash-ficticio",
                "otro@example.invalid", null);
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Usuario.class)))
                .thenReturn(actualizada);
        var entrada = "{\"nombre\":\" Nombre nuevo \",\"correo\":\"otro@example.invalid\"}";
        mvc.perform(patch(USUARIOS + "/me").contentType(MediaType.APPLICATION_JSON).content(entrada))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(USUARIOS + "/me").header("Authorization", "Bearer nueva-sesion")
                        .contentType(MediaType.APPLICATION_JSON).content(entrada.replace("{", "{\"rol\":\"ADMINISTRADOR\",")))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(USUARIOS + "/me").header("Authorization", "Bearer nueva-sesion")
                        .header("X-Usuario-Id", "demo-administrador").contentType(MediaType.APPLICATION_JSON).content(entrada))
                .andExpect(status().isOk()).andExpect(jsonPath("$.correo").value("otro@example.invalid"))
                .andExpect(jsonPath("$.rol").value("CLIENTE")).andExpect(jsonPath("$.passwordHash").doesNotExist());

        var filtro = ArgumentCaptor.forClass(Query.class);
        var campos = ArgumentCaptor.forClass(Update.class);
        verify(mongo).findAndModify(filtro.capture(), campos.capture(), any(FindAndModifyOptions.class), eq(Usuario.class));
        assertEquals(new Document("_id", "cliente-nuevo"), filtro.getValue().getQueryObject());
        assertEquals(new Document("$set", new Document("nombre", "Nombre nuevo").append("correo", "otro@example.invalid"))
                .append("$unset", new Document("empresa", 1)), campos.getValue().getUpdateObject());
        verifyNoInteractions(usuarios);
    }

    private Usuario altaInsertada() {
        var insercion = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).insert(insercion.capture());
        var usuario = insercion.getValue();
        assertNotEquals(clave, usuario.passwordHash());
        assertTrue(bcrypt.matches(clave, usuario.passwordHash()));
        return usuario;
    }

    private void verificarLogin(Usuario usuario) throws Exception {
        when(usuarios.findById(usuario.id())).thenReturn(Optional.of(usuario));
        when(sesiones.emitir(usuario.id(), usuario.versionCredencial())).thenReturn(new Sesiones.Emitida("token-ficticio", Instant.now().plusSeconds(60)));
        mvc.perform(post("/api/v1/sesiones").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":\"" + usuario.id() + "\",\"contrasena\":\"" + clave + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.usuario.rol").value(usuario.rol().name()))
                .andExpect(jsonPath("$.usuario.passwordHash").doesNotExist());
    }

    private void sesion(String token, String id, Rol rol) {
        when(sesiones.autenticar(token)).thenReturn(Optional.of(new Sesiones.Autenticada(new Identidad(id, "Persona", rol), "huella")));
    }

    private static String alta(String id, String clave) {
        return """
            {"usuarioId":"%s","nombre":"Persona Ficticia","correo":"persona@example.invalid",
             "contrasena":"%s","empresa":" Pyme Ficticia "}
            """.formatted(id, clave);
    }
}
