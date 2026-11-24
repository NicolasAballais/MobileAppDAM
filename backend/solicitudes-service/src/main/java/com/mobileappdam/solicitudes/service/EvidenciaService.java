package com.mobileappdam.solicitudes.service;

import static com.mobileappdam.solicitudes.document.EstadoSolicitud.*;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.SolicitudResponse;
import com.mobileappdam.solicitudes.repository.SolicitudRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EvidenciaService {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MAX_PIXELES = 25_000_000;
    private static final Pattern ID_EVIDENCIA =
            Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    private final SolicitudService solicitudes;
    private final SolicitudRepository repository;
    private final GridFsTemplate archivos;

    public EvidenciaService(SolicitudService solicitudes, SolicitudRepository repository, GridFsTemplate archivos) {
        this.solicitudes = solicitudes;
        this.repository = repository;
        this.archivos = archivos;
    }

    public SolicitudResponse adjuntar(Identidad usuario, String solicitudId, String evidenciaId, MultipartFile foto)
            throws IOException {
        Solicitud actual = solicitudes.buscarVisible(usuario, solicitudId);
        if (usuario.rol() == Rol.ADMINISTRADOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El administrador puede consultar las fotos.");
        }
        if (!ID_EVIDENCIA.matcher(evidenciaId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El identificador de evidencia debe ser un UUID.");
        }
        if (yaAdjuntada(actual, usuario, evidenciaId)) return SolicitudResponse.desde(actual);
        comprobarEstado(usuario.rol(), actual);

        if (foto.getSize() > MAX_BYTES) throw demasiadoGrande();
        byte[] contenido;
        try (var entrada = foto.getInputStream()) {
            contenido = entrada.readNBytes(MAX_BYTES + 1);
        }
        if (contenido.length > MAX_BYTES) throw demasiadoGrande();
        String tipo = validarImagen(contenido);
        String nombre = "foto-" + evidenciaId.substring(0, 8) + (tipo.equals("image/png") ? ".png" : ".jpg");
        var datosArchivo = new Document("solicitudId", actual.id()).append("evidenciaId", evidenciaId)
                .append("autorId", usuario.id());
        ObjectId clave = archivos.store(new ByteArrayInputStream(contenido), nombre, tipo, datosArchivo);
        var evidencia = new Solicitud.Evidencia(evidenciaId, usuario.id(), nombre, tipo, clave.toHexString(), Instant.now());
        try {
            return SolicitudResponse.desde(repository.save(actual.agregarEvidencia(evidencia)));
        } catch (OptimisticLockingFailureException conflicto) {
            // Esta escritura no se aplicó. La clave pertenece únicamente a este intento.
            archivos.delete(porClave(clave));
            Solicitud vigente = solicitudes.buscarVisible(usuario, solicitudId);
            if (yaAdjuntada(vigente, usuario, evidenciaId)) return SolicitudResponse.desde(vigente);
            throw conflicto;
        }
    }

    public Foto descargar(Identidad usuario, String solicitudId, String evidenciaId) {
        var solicitud = solicitudes.buscarVisible(usuario, solicitudId);
        var evidencia = solicitud.evidencias().stream().filter(e -> e.id().equals(evidenciaId)).findFirst()
                .orElseThrow(EvidenciaService::noEncontrada);
        if (evidencia.claveArchivo() == null || !ObjectId.isValid(evidencia.claveArchivo())) throw noEncontrada();
        var archivo = archivos.findOne(porClave(new ObjectId(evidencia.claveArchivo())));
        if (archivo == null || archivo.getMetadata() == null
                || !Objects.equals(archivo.getMetadata().get("solicitudId"), solicitud.id())
                || !Objects.equals(archivo.getMetadata().get("evidenciaId"), evidencia.id())) {
            throw noEncontrada();
        }
        return new Foto(archivos.getResource(archivo), evidencia.tipo(), archivo.getLength());
    }

    private static boolean yaAdjuntada(Solicitud solicitud, Identidad usuario, String id) {
        var existente = solicitud.evidencias().stream().filter(e -> e.id().equals(id)).findFirst();
        if (existente.isEmpty()) return false;
        if (!Objects.equals(existente.get().autorId(), usuario.id())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El identificador de evidencia ya está en uso.");
        }
        return true;
    }

    private static void comprobarEstado(Rol rol, Solicitud solicitud) {
        var estado = solicitud.estado();
        boolean permitido = rol == Rol.CLIENTE
                ? estado == RECIBIDA || estado == EN_REVISION || estado == PENDIENTE_DE_INFORMACION
                : estado == EN_PROCESO;
        if (!permitido) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El estado actual no permite adjuntar fotos.");
        }
    }

    private static String validarImagen(byte[] contenido) {
        try (var imagen = new MemoryCacheImageInputStream(new ByteArrayInputStream(contenido))) {
            var lectores = ImageIO.getImageReaders(imagen);
            if (!lectores.hasNext()) throw imagenInvalida();
            var lector = lectores.next();
            try {
                String tipo = switch (lector.getFormatName().toLowerCase(Locale.ROOT)) {
                    case "jpeg" -> "image/jpeg";
                    case "png" -> "image/png";
                    default -> throw imagenInvalida();
                };
                lector.setInput(imagen, true, true);
                if ((long) lector.getWidth(0) * lector.getHeight(0) > MAX_PIXELES) throw imagenInvalida();
                lector.read(0).flush();
                return tipo;
            } finally {
                lector.dispose();
            }
        } catch (IOException | IllegalArgumentException error) {
            throw imagenInvalida();
        }
    }

    private static Query porClave(ObjectId clave) {
        return Query.query(Criteria.where("_id").is(clave));
    }

    private static ResponseStatusException imagenInvalida() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Adjunta una imagen JPEG o PNG válida de hasta 25 megapíxeles.");
    }

    private static ResponseStatusException demasiadoGrande() {
        return new ResponseStatusException(HttpStatus.valueOf(413), "El archivo supera el límite de 5 MiB.");
    }

    private static ResponseStatusException noEncontrada() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "La foto no está disponible.");
    }

    public record Foto(GridFsResource recurso, String tipo, long bytes) {}
}
