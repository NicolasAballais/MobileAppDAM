package com.mobileappdam.solicitudes.repository;

import com.mobileappdam.solicitudes.document.Solicitud;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SolicitudRepository extends MongoRepository<Solicitud, String> {
    List<Solicitud> findByEliminadaEnIsNullOrderByFechaCreacionDesc();
    Optional<Solicitud> findByIdAndEliminadaEnIsNull(String id);
    Optional<Solicitud> findByCodigoAndEliminadaEnIsNull(String codigo);
}
