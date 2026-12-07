package com.proyectos.shortener.services;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.entities.ShortenedURL;
import com.proyectos.shortener.repositories.ShortenerRepository;
import com.proyectos.shortener.services.impl.ShortenerServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShortenerServiceImplTests {

    @Mock
    private ShortenerRepository shortenerRepository;

    @InjectMocks
    private ShortenerServiceImpl shortenerService;

    @Test
    void deleteUrlRemovesEntityAndReturnsItsData() {
        var entity = new ShortenedURL(7L, "https://example.com",
                "http://localhost/shortener/abc123", "abc123");
        when(shortenerRepository.findByUrlCode("abc123")).thenReturn(Optional.of(entity));

        var result = shortenerService.deleteUrl("abc123");

        verify(shortenerRepository).delete(entity);
        assertEquals(7L, result.id());
        assertEquals("https://example.com", result.originalUrl());
        assertEquals("http://localhost/shortener/abc123", result.shortedUrl());
        assertEquals("abc123", result.urlCode());
    }

    @Test
    void deleteUrlThrowsNotFoundForUnknownCode() {
        when(shortenerRepository.findByUrlCode("zzzzzz")).thenReturn(Optional.empty());

        var ex = assertThrows(ServiceException.class, () -> shortenerService.deleteUrl("zzzzzz"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("El código zzzzzz no está asociado a ninguna URL", ex.getMessage());
        verify(shortenerRepository, never()).delete(any());
    }
}
