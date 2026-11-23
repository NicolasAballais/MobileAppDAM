package com.mobileappdam.usuarios.config;

import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Configuration(proxyBeanMethods = false)
public class Contrasenas {
    @Bean
    BCryptPasswordEncoder bcrypt() {
        return new BCryptPasswordEncoder(12);
    }

    public static boolean admite(String contrasena) {
        return contrasena != null && !contrasena.isBlank()
                && contrasena.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
