package com.mobileappdam.solicitudes.repository;

import com.mobileappdam.backend.seguridad.Identidad;
import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.solicitudes.document.Solicitud;
import com.mobileappdam.solicitudes.dto.FiltrosSolicitud;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
public class ConsultaSolicitudRepository {
    private final MongoTemplate mongo;

    public ConsultaSolicitudRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<Solicitud> filtrarVigentes(FiltrosSolicitud filtros) {
        var criterio = Criteria.where("eliminadaEn").is(null);
        if (filtros.clienteId() != null) criterio.and("clienteId").is(filtros.clienteId().strip());
        if (filtros.estado() != null) criterio.and("estado").is(filtros.estado());
        if (filtros.prioridad() != null) criterio.and("prioridad").is(filtros.prioridad());
        if (filtros.tecnicoId() != null) criterio.and("tecnicoId").is(filtros.tecnicoId().strip());
        var consulta = Query.query(criterio).with(Sort.by(Sort.Direction.DESC, "fechaCreacion"));
        return mongo.find(consulta, Solicitud.class);
    }

    public boolean existeTecnico(String tecnicoId) {
        var consulta = Query.query(Criteria.where("_id").is(tecnicoId).and("rol").is(Rol.TECNICO.name()));
        return mongo.exists(consulta, Identidad.class, "usuarios");
    }
}
