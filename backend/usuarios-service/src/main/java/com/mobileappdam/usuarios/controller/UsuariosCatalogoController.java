package com.mobileappdam.usuarios.controller;

import com.mobileappdam.usuarios.document.Rol;
import com.mobileappdam.usuarios.dto.ServicioCatalogoResponse;
import com.mobileappdam.usuarios.dto.UsuarioResponse;
import com.mobileappdam.usuarios.service.UsuariosCatalogoService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class UsuariosCatalogoController {
    private final UsuariosCatalogoService service;

    public UsuariosCatalogoController(UsuariosCatalogoService service) {
        this.service = service;
    }

    @GetMapping("/usuarios")
    public List<UsuarioResponse> listarUsuarios(@RequestParam(required = false) Rol rol) {
        return service.listarUsuarios(rol);
    }

    @GetMapping("/usuarios/{id}")
    public UsuarioResponse consultarUsuario(@PathVariable String id) {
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
