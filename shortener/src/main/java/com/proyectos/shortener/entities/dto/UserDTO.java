package com.proyectos.shortener.entities.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record UserDTO(
        @Schema(description = "Id del usuario", example = "1")
        long id,
        @Schema(description = "Email del usuario", example = "ana@example.com")
        String email,
        @Schema(description = "Nombre de usuario", example = "ana")
        String username
) {}