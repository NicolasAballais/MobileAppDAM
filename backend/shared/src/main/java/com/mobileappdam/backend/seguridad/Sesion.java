package com.mobileappdam.backend.seguridad;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("sesiones")
record Sesion(@Id String huella, String usuarioId, Instant expiraEn, Instant revocadaEn, String versionCredencial) {}
