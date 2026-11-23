package com.mobileappdam.solicitudes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AsignacionRequest(
        @NotBlank(message = "es obligatorio") @Size(max = 64, message = "máximo 64 caracteres") String tecnicoId
) {}
