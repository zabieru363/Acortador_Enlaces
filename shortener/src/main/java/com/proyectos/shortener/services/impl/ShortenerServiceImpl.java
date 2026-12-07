package com.proyectos.shortener.services.impl;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.entities.ShortenedURL;
import com.proyectos.shortener.entities.dto.ShortenedURLDTO;
import com.proyectos.shortener.repositories.ShortenerRepository;
import com.proyectos.shortener.services.ShortenerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import static com.proyectos.shortener.services.mappers.ShortenerMapper.fromShortenedURLtoShortenedURLDTO;

@Service
@RequiredArgsConstructor
public class ShortenerServiceImpl implements ShortenerService {

    private final ShortenerRepository shortenerRepository;

    private static final String CODE_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int CODE_LENGTH = 6;
    private static final int MAX_URL_LENGTH = 2048;

    private final SecureRandom random = new SecureRandom();

    private String generateRandomCode() {
        var code = new StringBuilder();

        for (var i = 0; i < CODE_LENGTH; i++)
            code.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));

        return code.toString();
    }

    private String generateUniqueCode() {
        String code;

        do {
            code = generateRandomCode();
        } while (shortenerRepository.existsByUrlCode(code));

        return code;
    }

    private void validateUrl(String url) {
        if (url.length() > MAX_URL_LENGTH)
            throw invalidUrl("La URL supera los " + MAX_URL_LENGTH + " caracteres");

        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            throw invalidUrl("La URL está mal formada");
        }

        if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))
            throw invalidUrl("La URL debe empezar por http:// o https://");

        if (uri.getHost() == null || uri.getPort() > 65535)
            throw invalidUrl("La URL no tiene un dominio o puerto válido");
    }

    private ServiceException invalidUrl(String message) {
        return new ServiceException(message, HttpStatus.BAD_REQUEST);
    }

    private String buildShortUrl(String urlCode) {
        return ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/shortener/{urlCode}")
                .buildAndExpand(urlCode)
                .toUri().toString();
    }

    @Override
    @Transactional
    public ShortenedURLDTO shortenURL(String url) {
        validateUrl(url);

        var shortenedURL = new ShortenedURL();

        String code = generateUniqueCode();
        String shortenedUrl = buildShortUrl(code);

        shortenedURL.setOriginalUrl(url);
        shortenedURL.setShortedUrl(shortenedUrl);
        shortenedURL.setUrlCode(code);

        ShortenedURL saved = shortenerRepository.save(shortenedURL);

        return fromShortenedURLtoShortenedURLDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public String redirectURL(String urlCode) {
        return shortenerRepository.findOriginalUrlByUrlCode(urlCode).orElseThrow(
                () -> new ServiceException("El código " + urlCode + " no está asociado a ninguna URL",
                HttpStatus.NOT_FOUND));
    }

    @Override
    public ShortenedURLDTO deleteUrl(String urlCode) {
        ShortenedURL shortenedURL = shortenerRepository.findByUrlCode(urlCode).orElseThrow(
                () -> new ServiceException("El código " + urlCode + " no está asociado a ninguna URL",
                HttpStatus.NOT_FOUND));

        shortenerRepository.delete(shortenedURL);

        return fromShortenedURLtoShortenedURLDTO(shortenedURL);
    }
}