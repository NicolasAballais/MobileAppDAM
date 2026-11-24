package com.mobileappdam.usuarios;

import com.mobileappdam.backend.AtlasMongo;
import com.mobileappdam.backend.DisponibilidadLocal;
import com.mobileappdam.backend.ErroresApi;
import com.mobileappdam.backend.seguridad.SeguridadWeb;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({ErroresApi.class, SeguridadWeb.class, DisponibilidadLocal.class})
public class UsuariosApplication {
    public static void main(String[] args) {
        AtlasMongo.iniciar(UsuariosApplication.class, args);
    }
}
