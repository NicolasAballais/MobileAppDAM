package com.mobileappdam.usuarios.controller;

import com.mobileappdam.backend.seguridad.LoginPublico;
import com.mobileappdam.backend.seguridad.SeguridadWeb;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.dto.LoginRequest;
import com.mobileappdam.usuarios.dto.SesionResponse;
import com.mobileappdam.usuarios.service.LoginService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sesiones")
public class SesionController {
    private final LoginService login;
    private final Sesiones sesiones;

    public SesionController(LoginService login, Sesiones sesiones) {
        this.login = login;
        this.sesiones = sesiones;
    }

    @LoginPublico
    @PostMapping
    public SesionResponse iniciar(@RequestBody @Valid LoginRequest entrada) {
        return login.iniciar(entrada);
    }

    @DeleteMapping("/actual")
    public ResponseEntity<Void> cerrar(@RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        sesiones.revocar(actual);
        return ResponseEntity.noContent().build();
    }
}
