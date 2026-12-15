package com.mobileappdam.usuarios.controller;

import com.mobileappdam.backend.seguridad.LoginPublico;
import com.mobileappdam.backend.seguridad.SeguridadWeb;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.usuarios.dto.RecuperacionDtos.CodigoEmitido;
import com.mobileappdam.usuarios.dto.RecuperacionDtos.Generar;
import com.mobileappdam.usuarios.dto.RecuperacionDtos.Restablecer;
import com.mobileappdam.usuarios.service.RecuperacionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recuperaciones")
public class RecuperacionController {
    private final RecuperacionService recuperacion;

    public RecuperacionController(RecuperacionService recuperacion) {
        this.recuperacion = recuperacion;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CodigoEmitido generar(@RequestBody @Valid Generar entrada,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        return recuperacion.generar(actual.usuario(), entrada.usuarioId());
    }

    @LoginPublico
    @PostMapping("/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restablecer(@RequestBody @Valid Restablecer entrada) {
        recuperacion.restablecer(entrada);
    }
}
