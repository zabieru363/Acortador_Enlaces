package com.proyectos.shortener.services.mappers;

import com.proyectos.shortener.entities.ShortenedURL;
import com.proyectos.shortener.entities.dto.ShortenedURLDTO;

public class ShortenerMapper {

    private ShortenerMapper() {}

    public static ShortenedURLDTO fromShortenedURLtoShortenedURLDTO(ShortenedURL shortenedURL) {
        return new ShortenedURLDTO(
                shortenedURL.getId(),
                shortenedURL.getOriginalUrl(),
                shortenedURL.getShortedUrl(),
                shortenedURL.getUrlCode()
        );
    }

}