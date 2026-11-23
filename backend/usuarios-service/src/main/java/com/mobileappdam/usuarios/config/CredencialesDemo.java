package com.mobileappdam.usuarios.config;

import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.document.Usuario;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import java.util.HashSet;
import java.util.List;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Configuration(proxyBeanMethods = false)
@Profile("credenciales-demo")
class CredencialesDemo {
    private static final List<Cuenta> CUENTAS = List.of(
            new Cuenta("demo-cliente", Rol.CLIENTE, "DEMO_CLIENTE_PASSWORD"),
            new Cuenta("demo-administrador", Rol.ADMINISTRADOR, "DEMO_ADMINISTRADOR_PASSWORD"),
            new Cuenta("demo-tecnico", Rol.TECNICO, "DEMO_TECNICO_PASSWORD"));

    @Bean
    @Order(1)
    ApplicationRunner prepararCredenciales(Environment entorno, UsuarioRepository usuarios,
                                          MongoTemplate mongo, BCryptPasswordEncoder bcrypt) {
        return args -> {
            var pendientes = CUENTAS.stream().filter(cuenta -> {
                var usuario = usuarios.findById(cuenta.id())
                        .filter(encontrado -> encontrado.rol() == cuenta.rol())
                        .orElseThrow(() -> new IllegalStateException(
                                "Falta la cuenta de demo o cambió su rol: " + cuenta.id()));
                return usuario.passwordHash() == null;
            }).toList();

            var contrasenas = new HashSet<String>();
            for (var cuenta : pendientes) {
                var contrasena = entorno.getProperty(cuenta.variable());
                if (!Contrasenas.admite(contrasena) || contrasena.length() < 12 || !contrasenas.add(contrasena)) {
                    throw new IllegalStateException(
                            "Configura una contraseña distinta de 12 caracteres como mínimo y 72 bytes como máximo en "
                                    + cuenta.variable() + ".");
                }
            }

            for (var cuenta : pendientes) {
                var filtro = Query.query(Criteria.where("id").is(cuenta.id()).and("rol").is(cuenta.rol())
                        .and("passwordHash").is(null));
                mongo.updateFirst(filtro, new Update().set("passwordHash",
                        bcrypt.encode(entorno.getRequiredProperty(cuenta.variable()))), Usuario.class);
            }
        };
    }

    private record Cuenta(String id, Rol rol, String variable) {}
}
