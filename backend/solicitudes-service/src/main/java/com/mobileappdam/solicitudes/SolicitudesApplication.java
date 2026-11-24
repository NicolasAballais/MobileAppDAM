package com.mobileappdam.solicitudes;

import com.mobileappdam.backend.AtlasMongo;
import com.mobileappdam.backend.DisponibilidadLocal;
import com.mobileappdam.backend.ErroresApi;
import com.mobileappdam.backend.seguridad.SeguridadWeb;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({ErroresApi.class, SeguridadWeb.class, DisponibilidadLocal.class})
public class SolicitudesApplication {
    public static void main(String[] args) {
        AtlasMongo.iniciar(SolicitudesApplication.class, args);
    }
}
