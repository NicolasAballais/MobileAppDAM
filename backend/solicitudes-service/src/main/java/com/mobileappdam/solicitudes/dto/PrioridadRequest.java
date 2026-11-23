package com.mobileappdam.solicitudes.dto;

import com.mobileappdam.solicitudes.document.Prioridad;
import jakarta.validation.constraints.NotNull;

public record PrioridadRequest(@NotNull(message = "es obligatoria") Prioridad prioridad) {}
