package com.mobileappdam.solicitudes.controller;

import com.mobileappdam.backend.seguridad.SeguridadWeb;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.solicitudes.dto.AsignacionRequest;
import com.mobileappdam.solicitudes.dto.ComentarioRequest;
import com.mobileappdam.solicitudes.dto.PrioridadRequest;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.dto.TransicionRequest;
import com.mobileappdam.solicitudes.service.GestionSolicitudService;
import com.mobileappdam.solicitudes.service.SolicitudService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/solicitudes/{id}")
public class GestionSolicitudController {
    private final GestionSolicitudService gestion;
    private final SolicitudService solicitudes;

    public GestionSolicitudController(GestionSolicitudService gestion, SolicitudService solicitudes) {
        this.gestion = gestion;
        this.solicitudes = solicitudes;
    }

    @PutMapping("/asignacion")
    public SolicitudResponse asignar(@PathVariable String id, @RequestBody @Valid AsignacionRequest entrada,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) {
        return gestion.asignar(sesion.usuario(), id, entrada.tecnicoId());
    }

    @PutMapping("/prioridad")
    public SolicitudResponse priorizar(@PathVariable String id, @RequestBody @Valid PrioridadRequest entrada,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) {
        return gestion.priorizar(sesion.usuario(), id, entrada.prioridad());
    }

    @PostMapping("/transiciones")
    public SolicitudResponse transicionar(@PathVariable String id, @RequestBody @Valid TransicionRequest entrada,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) {
        return gestion.transicionar(sesion.usuario(), id, entrada);
    }

    @PostMapping("/comentarios")
    public SolicitudResponse comentar(@PathVariable String id, @RequestBody @Valid ComentarioRequest entrada,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) {
        return gestion.comentarAvance(sesion.usuario(), id, entrada.texto());
    }

    @GetMapping("/historial")
    public List<SolicitudResponse.EventoResponse> historial(@PathVariable String id,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) {
        return solicitudes.consultar(sesion.usuario(), id).historial();
    }

    @GetMapping("/comentarios")
    public List<SolicitudResponse.ComentarioResponse> comentarios(@PathVariable String id,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) {
        return solicitudes.consultar(sesion.usuario(), id).comentarios();
    }
}
