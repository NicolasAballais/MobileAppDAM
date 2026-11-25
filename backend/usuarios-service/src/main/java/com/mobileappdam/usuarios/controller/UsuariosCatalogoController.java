package com.mobileappdam.usuarios.controller;

import com.mobileappdam.backend.seguridad.LoginPublico;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.backend.seguridad.SeguridadWeb;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.dto.AltaUsuarioRequest;
import com.mobileappdam.usuarios.dto.EditarPerfilRequest;
import com.mobileappdam.usuarios.dto.ServicioCatalogoResponse;
import com.mobileappdam.usuarios.dto.UsuarioResponse;
import com.mobileappdam.usuarios.service.CuentasService;
import com.mobileappdam.usuarios.service.UsuariosCatalogoService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
public class UsuariosCatalogoController {
    private final UsuariosCatalogoService service;
    private final CuentasService cuentas;

    public UsuariosCatalogoController(UsuariosCatalogoService service, CuentasService cuentas) {
        this.service = service;
        this.cuentas = cuentas;
    }

    @GetMapping("/usuarios")
    public List<UsuarioResponse> listarUsuarios(@RequestParam(required = false) Rol rol,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        actual.usuario().exigirRol(Rol.ADMINISTRADOR);
        return service.listarUsuarios(rol);
    }

    @GetMapping("/usuarios/me")
    public UsuarioResponse perfil(@RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        return cuentas.perfil(actual.usuario());
    }

    @LoginPublico
    @PostMapping("/usuarios/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse registrarCliente(@Valid @RequestBody AltaUsuarioRequest entrada) {
        return cuentas.registrarCliente(entrada);
    }

    @PostMapping("/usuarios/tecnicos")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crearTecnico(@RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual,
            @Valid @RequestBody AltaUsuarioRequest entrada) {
        return cuentas.crearTecnico(actual.usuario(), entrada);
    }

    @PatchMapping("/usuarios/me")
    public UsuarioResponse editarPerfil(@RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual,
            @Valid @RequestBody EditarPerfilRequest entrada) {
        return cuentas.editarPerfil(actual.usuario(), entrada);
    }

    @GetMapping("/usuarios/{id}")
    public UsuarioResponse consultarUsuario(@PathVariable String id,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        var usuario = actual.usuario();
        if (usuario.rol() != Rol.ADMINISTRADOR && !usuario.id().equals(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado.");
        }
        return service.consultarUsuario(id);
    }

    @GetMapping("/servicios")
    public List<ServicioCatalogoResponse> listarServicios(@RequestParam(required = false) String categoria) {
        return service.listarServicios(categoria);
    }

    @GetMapping("/servicios/{id}")
    public ServicioCatalogoResponse consultarServicio(@PathVariable String id) {
        return service.consultarServicio(id);
    }
}
