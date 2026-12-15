package com.mobileappdam.solicitudes.service;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.solicitudes.document.EstadoSolicitud;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.CrearSolicitudRequest;
import com.mobileappdam.solicitudes.dto.EditarSolicitudRequest;
import com.mobileappdam.solicitudes.dto.FiltrosSolicitud;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.repository.ConsultaSolicitudRepository;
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
    private final ConsultaSolicitudRepository consultas;

    public SolicitudService(SolicitudRepository repository, ConsultaSolicitudRepository consultas) {
        this.repository = repository;
        this.consultas = consultas;
    }

    public SolicitudResponse crear(Identidad usuario, CrearSolicitudRequest entrada) {
        usuario.exigirRol(Rol.CLIENTE);
        String id = new ObjectId().toHexString();
        String codigo = "SOL-" + id.toUpperCase(Locale.ROOT);
        var solicitud = Solicitud.nueva(id, codigo, usuario.id(), entrada.servicioId().strip(),
                entrada.titulo().strip(), entrada.descripcion().strip(), entrada.categoria().strip(), ahora());
        return SolicitudResponse.desde(repository.insert(solicitud));
    }

    public List<SolicitudResponse> listar(Identidad usuario, FiltrosSolicitud filtros) {
        if (filtros.tieneFiltros()) {
            usuario.exigirRol(Rol.ADMINISTRADOR);
            return consultas.filtrarVigentes(filtros).stream().map(SolicitudResponse::desde).toList();
        }
        var solicitudes = switch (usuario.rol()) {
            case ADMINISTRADOR -> repository.findByEliminadaEnIsNullOrderByFechaCreacionDesc();
            case CLIENTE -> repository.findByClienteIdAndEliminadaEnIsNullOrderByFechaCreacionDesc(usuario.id());
            case TECNICO -> repository.findByTecnicoIdAndEliminadaEnIsNullOrderByFechaCreacionDesc(usuario.id());
        };
        return solicitudes.stream().map(SolicitudResponse::desde).toList();
    }

    public SolicitudResponse consultar(Identidad usuario, String id) {
        return SolicitudResponse.desde(buscarVisible(usuario, id));
    }

    Solicitud buscarVisible(Identidad usuario, String id) {
        return repository.findByIdAndEliminadaEnIsNull(id).filter(solicitud -> visiblePara(usuario, solicitud))
                .orElseThrow(SolicitudService::noEncontrada);
    }

    public SolicitudResponse consultarPorCodigo(Identidad usuario, String codigo) {
        return repository.findByCodigoAndEliminadaEnIsNull(codigo.strip().toUpperCase(Locale.ROOT))
                .filter(solicitud -> visiblePara(usuario, solicitud))
                .map(SolicitudResponse::desde).orElseThrow(SolicitudService::noEncontrada);
    }

    private static boolean visiblePara(Identidad usuario, Solicitud solicitud) {
        return switch (usuario.rol()) {
            case ADMINISTRADOR -> true;
            case CLIENTE -> usuario.id().equals(solicitud.clienteId());
            case TECNICO -> usuario.id().equals(solicitud.tecnicoId());
        };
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

    public void eliminar(Identidad usuario, String id) {
        usuario.exigirRol(Rol.ADMINISTRADOR);
        var actual = repository.findById(id).orElseThrow(SolicitudService::noEncontrada);
        if (actual.eliminadaEn() != null) return;
        if (actual.estado() != EstadoSolicitud.CANCELADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se pueden dar de baja las solicitudes canceladas.");
        }

        if (consultas.guardarBaja(actual.darDeBaja(usuario.id(), ahora()))) return;

        var vigente = repository.findById(id).orElseThrow(SolicitudService::noEncontrada);
        if (vigente.eliminadaEn() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud cambió. Comprueba su estado antes de volver a intentar.");
        }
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
