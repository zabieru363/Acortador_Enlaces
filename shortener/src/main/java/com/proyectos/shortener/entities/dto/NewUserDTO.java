package com.proyectos.shortener.entities.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NewUserDTO(
        @Schema(description = "Email del usuario. A él se enviará el código de verificación", example = "ana@example.com")
        @NotBlank(message = "no puede estar vacío")
        @Email(message = "no es un email válido")
        @Size(max = 255, message = "no puede superar los 255 caracteres")
        String email,

        @Schema(description = "Nombre de usuario", example = "ana")
        @NotBlank(message = "no puede estar vacío")
        @Size(min = 3, max = 50, message = "debe tener entre 3 y 50 caracteres")
        String username,

        @Schema(description = "Contraseña (entre 8 y 72 caracteres)", example = "MiClaveSegura123")
        @NotBlank(message = "no puede estar vacía")
        @Size(min = 8, max = 72, message = "debe tener entre 8 y 72 caracteres")
        String password
) {}
