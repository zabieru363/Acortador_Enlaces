package com.proyectos.shortener.entities.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequestDTO(
        @Schema(description = "Email del usuario", example = "ana@example.com")
        @NotBlank(message = "no puede estar vacío")
        String email,

        @Schema(description = "Contraseña del usuario", example = "MiClaveSegura123")
        @NotBlank(message = "no puede estar vacía")
        String password
) {}
