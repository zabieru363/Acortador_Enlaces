package com.proyectos.shortener.services;

import com.proyectos.shortener.entities.dto.ShortenedURLDTO;
import org.springframework.stereotype.Service;

@Service
public interface ShortenerService {

    ShortenedURLDTO shortenURL(String url, long userId);
    String redirectURL(String urlCode);
    ShortenedURLDTO deleteUrl(String urlCode, long userId);

}