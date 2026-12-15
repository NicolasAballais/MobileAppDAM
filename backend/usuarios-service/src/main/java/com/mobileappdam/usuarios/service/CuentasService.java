package com.mobileappdam.usuarios.service;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.config.Contrasenas;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.dto.AltaUsuarioRequest;
import com.mobileappdam.usuarios.dto.EditarPerfilRequest;
import com.mobileappdam.usuarios.dto.UsuarioResponse;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CuentasService {
    private static final Set<String> CUENTAS_DEMO = Set.of("demo-cliente", "demo-administrador", "demo-tecnico");
    private final UsuarioRepository usuarios;
    private final MongoTemplate mongo;
    private final BCryptPasswordEncoder bcrypt;

    public CuentasService(UsuarioRepository usuarios, MongoTemplate mongo, BCryptPasswordEncoder bcrypt) {
        this.usuarios = usuarios;
        this.mongo = mongo;
        this.bcrypt = bcrypt;
    }

    public UsuarioResponse registrarCliente(AltaUsuarioRequest entrada) {
        return insertar(entrada, Rol.CLIENTE);
    }

    public UsuarioResponse crearTecnico(Identidad actual, AltaUsuarioRequest entrada) {
        actual.exigirRol(Rol.ADMINISTRADOR);
        return insertar(entrada, Rol.TECNICO);
    }

    public UsuarioResponse perfil(Identidad actual) {
        var usuario = usuarios.findById(actual.id()).orElseThrow(CuentasService::noEncontrado);
        return UsuarioResponse.perfil(usuario, !esDemo(usuario.id()));
    }

    public UsuarioResponse editarPerfil(Identidad actual, EditarPerfilRequest entrada) {
        if (esDemo(actual.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El perfil de esta cuenta demo es de solo lectura.");
        }
        var campos = new Update().set("nombre", entrada.nombre().strip());
        actualizarOpcional(campos, "correo", entrada.correo());
        actualizarOpcional(campos, "empresa", entrada.empresa());
        var usuario = mongo.findAndModify(Query.query(Criteria.where("_id").is(actual.id())), campos,
                FindAndModifyOptions.options().returnNew(true), Usuario.class);
        if (usuario == null) throw noEncontrado();
        return UsuarioResponse.perfil(usuario, true);
    }

    private UsuarioResponse insertar(AltaUsuarioRequest entrada, Rol rol) {
        if (esDemo(entrada.usuarioId())) throw idOcupado();
        if (!Contrasenas.admite(entrada.contrasena())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña supera el límite de 72 bytes UTF-8.");
        }
        var usuario = new Usuario(entrada.usuarioId(), entrada.nombre().strip(), rol,
                bcrypt.encode(entrada.contrasena()), entrada.correo(), opcional(entrada.empresa()));
        try {
            return UsuarioResponse.perfil(usuarios.insert(usuario), true);
        } catch (DuplicateKeyException error) {
            throw idOcupado();
        }
    }

    private static ResponseStatusException idOcupado() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Ese ID de usuario ya está en uso.");
    }

    static boolean esDemo(String id) {
        return CUENTAS_DEMO.contains(id);
    }

    private static void actualizarOpcional(Update cambios, String campo, String valor) {
        var contenido = opcional(valor);
        if (contenido == null) cambios.unset(campo);
        else cambios.set(campo, contenido);
    }

    private static String opcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }

    private static ResponseStatusException noEncontrado() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado.");
    }
}
