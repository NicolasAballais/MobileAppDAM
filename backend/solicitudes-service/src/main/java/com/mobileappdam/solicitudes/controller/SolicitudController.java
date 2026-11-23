package com.mobileappdam.solicitudes.controller;

import com.mobileappdam.solicitudes.dto.CrearSolicitudRequest;
import com.mobileappdam.solicitudes.dto.EditarSolicitudRequest;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.service.SolicitudService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/solicitudes")
public class SolicitudController {
    private final SolicitudService service;

    public SolicitudController(SolicitudService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<SolicitudResponse> crear(@RequestBody @Valid CrearSolicitudRequest entrada) {
        var solicitud = service.crear(entrada);
        return ResponseEntity.created(URI.create("/api/v1/solicitudes/" + solicitud.id())).body(solicitud);
    }

    @GetMapping
    public List<SolicitudResponse> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public SolicitudResponse consultar(@PathVariable String id) {
        return service.consultar(id);
    }

    @GetMapping("/por-codigo/{codigo}")
    public SolicitudResponse consultarPorCodigo(@PathVariable String codigo) {
        return service.consultarPorCodigo(codigo);
    }

    @PatchMapping("/{id}")
    public SolicitudResponse editar(@PathVariable String id, @RequestBody @Valid EditarSolicitudRequest entrada) {
        return service.editar(id, entrada);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable String id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
