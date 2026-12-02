package com.proyectos.shortener.services.impl;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.entities.ShortenedURL;
import com.proyectos.shortener.entities.dto.ShortenedURLDTO;
import com.proyectos.shortener.repositories.ShortenerRepository;
import com.proyectos.shortener.services.ShortenerService;
import com.proyectos.shortener.services.mappers.ShortenerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.util.Random;

@Service
@RequiredArgsConstructor
public class ShortenerServiceImpl implements ShortenerService {

    private final ShortenerRepository shortenerRepository;

    private String generateRandomCode() {
        var chars = "abcdefghijklmnñopqrstuvwxyzABCDEFGHIJKLMNÑOPQRSTUVWXYZ1234567890";
        var random = new Random();
        var code = new StringBuilder();

        for (var i = 0; i < 6; i++)
            // Va añadiendo un carácter al azar al StringBuilder. Esto se repite 6 veces
            code.append(chars.charAt(random.nextInt(chars.length())));

        return code.toString();
    }

    private String buildShortUrl(String urlCode) {
        return ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/{urlCode}")
                .buildAndExpand(urlCode)
                .toUri().toString();
    }

    @Override
    @Transactional
    public ShortenedURLDTO shortenURL(String url) {
        var shortenedURL = new ShortenedURL();

        String code = generateRandomCode();
        String shortenedUrl = buildShortUrl(code);

        shortenedURL.setOriginalUrl(url);
        shortenedURL.setShortedUrl(shortenedUrl);
        shortenedURL.setUrlCode(code);

        ShortenedURL saved = shortenerRepository.save(shortenedURL);

        return ShortenerMapper.fromShortenedURLtoShortenedURLDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public String redirectURL(String urlCode) {
        return shortenerRepository.findByOriginalUrlByUrlCode(urlCode).orElseThrow(
                () -> new ServiceException("El código " + urlCode + " no está asociado a ninguna URL",
                HttpStatus.NOT_FOUND));
    }
}