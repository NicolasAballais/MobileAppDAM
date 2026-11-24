package com.mobileappdam.solicitudes.controller;

import com.mobileappdam.backend.seguridad.SeguridadWeb;
import com.mobileappdam.backend.seguridad.Sesiones;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.service.EvidenciaService;
import java.io.IOException;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/solicitudes/{id}/evidencias")
public class EvidenciaController {
    private final EvidenciaService evidencias;

    public EvidenciaController(EvidenciaService evidencias) {
        this.evidencias = evidencias;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SolicitudResponse adjuntar(@PathVariable String id, @RequestHeader("Idempotency-Key") String evidenciaId,
            @RequestPart("foto") MultipartFile foto,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) throws IOException {
        return evidencias.adjuntar(sesion.usuario(), id, evidenciaId, foto);
    }

    @GetMapping("/{evidenciaId}")
    public ResponseEntity<InputStreamResource> descargar(@PathVariable String id, @PathVariable String evidenciaId,
            @RequestAttribute(SeguridadWeb.SESION) Sesiones.Autenticada sesion) throws IOException {
        var foto = evidencias.descargar(sesion.usuario(), id, evidenciaId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(foto.tipo())).contentLength(foto.bytes())
                .header("X-Content-Type-Options", "nosniff")
                .body(new InputStreamResource(foto.recurso().getInputStream()));
    }
}
