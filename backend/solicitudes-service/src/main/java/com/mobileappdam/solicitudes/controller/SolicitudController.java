package com.mobileappdam.solicitudes.controller;

import com.mobileappdam.backend.seguridad.SeguridadWeb;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Prioridad;
import com.mobileappdam.solicitudes.dto.CrearSolicitudRequest;
import com.mobileappdam.solicitudes.dto.FiltrosSolicitud;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.service.SolicitudService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/solicitudes")
public class SolicitudController {
    private final SolicitudService service;

    public SolicitudController(SolicitudService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<SolicitudResponse> crear(@RequestBody @Valid CrearSolicitudRequest entrada,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        var solicitud = service.crear(actual.usuario(), entrada);
        return ResponseEntity.created(URI.create("/api/v1/solicitudes/" + solicitud.id())).body(solicitud);
    }

    @GetMapping
    public List<SolicitudResponse> listar(@RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual,
            @RequestParam(required = false) String clienteId,
            @RequestParam(required = false) EstadoSolicitud estado,
            @RequestParam(required = false) Prioridad prioridad,
            @RequestParam(required = false) String tecnicoId) {
        return service.listar(actual.usuario(), new FiltrosSolicitud(clienteId, estado, prioridad, tecnicoId));
    }

    @GetMapping("/{id}")
    public SolicitudResponse consultar(@PathVariable String id,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        return service.consultar(actual.usuario(), id);
    }

    @GetMapping("/por-codigo/{codigo}")
    public SolicitudResponse consultarPorCodigo(@PathVariable String codigo,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        return service.consultarPorCodigo(actual.usuario(), codigo);
    }

    @PatchMapping("/{id}")
    public void editar() {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La edición no está habilitada para este flujo.");
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable String id,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada actual) {
        service.eliminar(actual.usuario(), id);
        return ResponseEntity.noContent().build();
    }
}
