package com.mobileappdam.solicitudes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ComentarioRequest(
        @NotBlank(message = "es obligatorio") @Size(max = 2000, message = "máximo 2000 caracteres") String texto
) {}
