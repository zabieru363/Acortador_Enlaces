package com.proyectos.shortener.entities.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record VerifyUserDTO(
        @Schema(description = "Email con el que se hizo el pre-registro", example = "ana@example.com")
        @NotBlank(message = "no puede estar vacío")
        @Email(message = "no es un email válido")
        String email,

        @Schema(description = "Código de 6 dígitos recibido por email", example = "483920")
        @NotBlank(message = "no puede estar vacío")
        @Pattern(regexp = "\\d{6}", message = "debe tener 6 dígitos")
        String code
) {}
