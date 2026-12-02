package com.proyectos.shortener.entities.dto;

import java.time.LocalDateTime;

public record ServiceError(
        String message,
        int httpStatus,
        LocalDateTime dateTime
) {
}