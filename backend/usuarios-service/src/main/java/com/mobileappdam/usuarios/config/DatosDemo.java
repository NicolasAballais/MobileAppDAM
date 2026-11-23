package com.mobileappdam.usuarios.config;

import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.document.ServicioCatalogo;
import com.mobileappdam.usuarios.document.Usuario;
import java.util.List;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

@Configuration(proxyBeanMethods = false)
@Profile("demo")
class DatosDemo {
    @Bean
    @Order(0)
    ApplicationRunner cargarDatosDemo(MongoTemplate mongo) {
        return args -> {
            var usuarios = List.of(
                    new Usuario("demo-cliente", "Cliente Demo", Rol.CLIENTE, null),
                    new Usuario("demo-administrador", "Administrador Demo", Rol.ADMINISTRADOR, null),
                    new Usuario("demo-tecnico", "Técnico Demo", Rol.TECNICO, null)
            );
            for (Usuario usuario : usuarios) {
                mongo.upsert(Query.query(Criteria.where("id").is(usuario.id())),
                        new Update().setOnInsert("nombre", usuario.nombre()).setOnInsert("rol", usuario.rol()),
                        Usuario.class);
            }

            var servicios = List.of(
                    new ServicioCatalogo("demo-soporte", "Soporte técnico", "Soporte", "Diagnóstico remoto.", true),
                    new ServicioCatalogo("demo-web", "Mantenimiento web", "Web", "Actualización de un sitio.", true)
            );
            for (ServicioCatalogo servicio : servicios) {
                mongo.upsert(Query.query(Criteria.where("id").is(servicio.id())),
                        new Update().setOnInsert("nombre", servicio.nombre())
                                .setOnInsert("categoria", servicio.categoria())
                                .setOnInsert("descripcion", servicio.descripcion())
                                .setOnInsert("activo", servicio.activo()),
                        ServicioCatalogo.class);
            }
        };
    }
}
