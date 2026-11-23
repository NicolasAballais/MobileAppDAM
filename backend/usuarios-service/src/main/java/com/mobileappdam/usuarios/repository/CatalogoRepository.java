package com.mobileappdam.usuarios.repository;

import com.mobileappdam.usuarios.document.ServicioCatalogo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CatalogoRepository extends MongoRepository<ServicioCatalogo, String> {
    List<ServicioCatalogo> findByActivoTrueOrderByNombreAsc();
    List<ServicioCatalogo> findByActivoTrueAndCategoriaIgnoreCaseOrderByNombreAsc(String categoria);
    Optional<ServicioCatalogo> findByIdAndActivoTrue(String id);
}
