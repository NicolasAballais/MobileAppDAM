package com.mobileappdam.backend.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class SeguridadWeb {
    public static final String SESION = "sesionAutenticada";

    @Bean
    Sesiones sesiones(MongoTemplate mongo) {
        return new Sesiones(mongo);
    }

    @Bean
    WebMvcConfigurer protegerApi(Sesiones sesiones) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                                             Object handler) {
                        if (!(handler instanceof HandlerMethod metodo)
                                || !AnnotatedElementUtils.hasAnnotation(metodo.getBeanType(), RestController.class)) {
                            return true;
                        }
                        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
                        if (metodo.hasMethodAnnotation(LoginPublico.class)) {
                            return true;
                        }

                        String encabezado = request.getHeader(HttpHeaders.AUTHORIZATION);
                        if (encabezado == null || !encabezado.regionMatches(true, 0, "Bearer ", 0, 7)) {
                            throw noAutenticada(response);
                        }
                        Sesiones.Autenticada actual = sesiones.autenticar(encabezado.substring(7))
                                .orElseThrow(() -> noAutenticada(response));
                        request.setAttribute(SESION, actual);
                        return true;
                    }
                });
            }
        };
    }

    private static ResponseStatusException noAutenticada(HttpServletResponse response) {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La sesión es inválida o expiró.");
    }
}
