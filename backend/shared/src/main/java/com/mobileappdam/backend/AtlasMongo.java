package com.mobileappdam.backend;

import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.boot.SpringApplication;

public final class AtlasMongo {
    private static final String BASE = "mobileappdam_009d";

    private AtlasMongo() {}

    public static void iniciar(Class<?> aplicacion, String[] args) {
        var spring = new SpringApplication(aplicacion);
        spring.addInitializers(context -> {
            var environment = context.getEnvironment();
            validar(environment.getProperty("spring.mongodb.uri"),
                    environment.getProperty("spring.mongodb.database"));
        });
        spring.run(args);
    }

    static void validar(String uri, String base) {
        if (!BASE.equals(base)) {
            throw new IllegalStateException("La base MongoDB de esta aplicación debe ser " + BASE + ".");
        }
        if (uri == null || uri.isBlank()) {
            throw new IllegalStateException("Define MONGODB_URI en el entorno antes de iniciar el servicio.");
        }

        URI conexion;
        try {
            conexion = new URI(uri);
        } catch (URISyntaxException ex) {
            throw new IllegalStateException("MONGODB_URI tiene un formato inválido.");
        }
        if ((!"mongodb+srv".equals(conexion.getScheme()) && !"mongodb".equals(conexion.getScheme()))
                || conexion.getRawAuthority() == null || conexion.getFragment() != null) {
            throw new IllegalStateException("MONGODB_URI debe ser una URI de MongoDB válida.");
        }
        String ruta = conexion.getPath();
        if (!ruta.isEmpty() && !"/".equals(ruta) && !("/" + BASE).equals(ruta)) {
            throw new IllegalStateException("La URI solo puede seleccionar la base " + BASE + ".");
        }
    }
}
