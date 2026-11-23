package com.mobileappdam.solicitudes.service;

import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.CrearSolicitudRequest;
import com.mobileappdam.solicitudes.dto.EditarSolicitudRequest;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SolicitudService {
    private final SolicitudRepository repository;

    public SolicitudService(SolicitudRepository repository) {
        this.repository = repository;
    }

    public SolicitudResponse crear(CrearSolicitudRequest entrada) {
        String id = new ObjectId().toHexString();
        String codigo = "SOL-" + id.toUpperCase(Locale.ROOT);
        var solicitud = Solicitud.nueva(id, codigo, entrada.clienteId().strip(), entrada.servicioId().strip(),
                entrada.titulo().strip(), entrada.descripcion().strip(), entrada.categoria().strip(), ahora());
        return SolicitudResponse.desde(repository.insert(solicitud));
    }

    public List<SolicitudResponse> listar() {
        return repository.findByEliminadaEnIsNullOrderByFechaCreacionDesc()
                .stream().map(SolicitudResponse::desde).toList();
    }

    public SolicitudResponse consultar(String id) {
        return SolicitudResponse.desde(buscar(id));
    }

    public SolicitudResponse consultarPorCodigo(String codigo) {
        return repository.findByCodigoAndEliminadaEnIsNull(codigo.strip().toUpperCase(Locale.ROOT))
                .map(SolicitudResponse::desde).orElseThrow(SolicitudService::noEncontrada);
    }

    public SolicitudResponse editar(String id, EditarSolicitudRequest entrada) {
        if (!entrada.tieneCambios()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica al menos un campo editable.");
        }
        var actual = buscar(id);
        var editada = actual.editar(
                valor(entrada.servicioId(), actual.servicioId()),
                valor(entrada.titulo(), actual.titulo()),
                valor(entrada.descripcion(), actual.descripcion()),
                valor(entrada.categoria(), actual.categoria()),
                ahora());
        return SolicitudResponse.desde(repository.save(editada));
    }

    public void eliminar(String id) {
        repository.save(buscar(id).darDeBaja(ahora()));
    }

    private Solicitud buscar(String id) {
        return repository.findByIdAndEliminadaEnIsNull(id).orElseThrow(SolicitudService::noEncontrada);
    }

    private static ResponseStatusException noEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud no encontrada.");
    }

    private static String valor(String nuevo, String existente) {
        return nuevo == null ? existente : nuevo.strip();
    }

    private static Instant ahora() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
