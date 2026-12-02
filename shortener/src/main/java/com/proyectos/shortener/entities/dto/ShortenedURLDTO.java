package com.proyectos.shortener.entities.dto;

public record ShortenedURLDTO(
        long id,
        String originalUrl,
        String shortedUrl,
        String urlCode
) {}