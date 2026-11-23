package com.mobileappdam.usuarios;

import com.mobileappdam.backend.AtlasMongo;
import com.mobileappdam.backend.ErroresApi;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(ErroresApi.class)
public class UsuariosApplication {
    public static void main(String[] args) {
        AtlasMongo.iniciar(UsuariosApplication.class, args);
    }
}
