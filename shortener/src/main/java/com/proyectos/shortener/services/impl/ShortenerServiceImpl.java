package com.proyectos.shortener.services.impl;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.entities.ShortenedURL;
import com.proyectos.shortener.entities.User;
import com.proyectos.shortener.entities.dto.ShortenedURLDTO;
import com.proyectos.shortener.repositories.ShortenerRepository;
import com.proyectos.shortener.repositories.UserRepository;
import com.proyectos.shortener.services.ShortenerService;
import lombok.RequiredArgsConstructor;
import org.sqids.Sqids;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import static com.proyectos.shortener.services.mappers.ShortenerMapper.fromShortenedURLtoShortenedURLDTO;

@Service
@RequiredArgsConstructor
public class ShortenerServiceImpl implements ShortenerService {

    private final ShortenerRepository shortenerRepository;
    private final UserRepository userRepository;

    private static final int MAX_URL_LENGTH = 2048;

    private final Sqids sqids;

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
    public ShortenedURLDTO shortenURL(String url, long userId) {
        validateUrl(url);

        User user = userRepository.findById(userId).orElseThrow(
                () -> new ServiceException("El usuario del token no existe",
                        HttpStatus.UNAUTHORIZED));

        var shortenedURL = new ShortenedURL();

        shortenedURL.setOriginalUrl(url);
        shortenedURL.setUser(user);

        shortenedURL = shortenerRepository.save(shortenedURL);

        String code = sqids.encode(List.of(shortenedURL.getId()));
        String shortenedUrl = buildShortUrl(code);

        shortenedURL.setShortUrl(shortenedUrl);
        shortenedURL.setUrlCode(code);

        shortenedURL = shortenerRepository.save(shortenedURL);

        return fromShortenedURLtoShortenedURLDTO(shortenedURL);
    }

    @Override
    @Transactional(readOnly = true)
    public String redirectURL(String urlCode) {
        return shortenerRepository.findOriginalUrlByUrlCode(urlCode).orElseThrow(
                () -> new ServiceException("El código " + urlCode + " no está asociado a ninguna URL",
                HttpStatus.NOT_FOUND));
    }

    @Override
    @Transactional
    public ShortenedURLDTO deleteUrl(String urlCode, long userId) {
        ShortenedURL shortenedURL = shortenerRepository.findByUrlCodeAndUserId(urlCode, userId).orElseThrow(
                () -> new ServiceException("El código " + urlCode + " no está asociado a ninguna URL",
                HttpStatus.NOT_FOUND));

        shortenerRepository.delete(shortenedURL);

        return fromShortenedURLtoShortenedURLDTO(shortenedURL);
    }
}