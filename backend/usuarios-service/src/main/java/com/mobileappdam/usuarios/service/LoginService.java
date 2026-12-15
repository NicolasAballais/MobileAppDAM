package com.mobileappdam.usuarios.service;

import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.config.Contrasenas;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.dto.LoginRequest;
import com.mobileappdam.usuarios.dto.SesionResponse;
import com.mobileappdam.usuarios.dto.UsuarioResponse;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginService {
    private final UsuarioRepository usuarios;
    private final BCryptPasswordEncoder bcrypt;
    private final Sesiones sesiones;
    private final String hashDeRelleno;

    public LoginService(UsuarioRepository usuarios, BCryptPasswordEncoder bcrypt, Sesiones sesiones) {
        this.usuarios = usuarios;
        this.bcrypt = bcrypt;
        this.sesiones = sesiones;
        hashDeRelleno = bcrypt.encode(UUID.randomUUID().toString());
    }

    public SesionResponse iniciar(LoginRequest entrada) {
        if (!Contrasenas.admite(entrada.contrasena())) {
            throw invalida();
        }

        var usuario = usuarios.findById(entrada.usuarioId().strip());
        var hash = usuario.map(Usuario::passwordHash).orElse(null);
        if (!bcrypt.matches(entrada.contrasena(), hash == null ? hashDeRelleno : hash) || hash == null) {
            throw invalida();
        }

        var cuenta = usuario.orElseThrow();
        if (cuenta.rol() == null) {
            throw invalida();
        }
        var sesion = sesiones.emitir(cuenta.id(), cuenta.versionCredencial());
        return new SesionResponse(sesion.token(), "Bearer", sesion.expiraEn(), UsuarioResponse.desde(cuenta));
    }

    private static ResponseStatusException invalida() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas.");
    }
}
