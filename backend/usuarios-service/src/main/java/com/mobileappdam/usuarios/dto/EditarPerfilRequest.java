package com.mobileappdam.usuarios.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EditarPerfilRequest(
        @NotBlank @Size(max = 120) String nombre,
        @Email @Size(max = 254) String correo,
        @Size(max = 120) String empresa) {}
