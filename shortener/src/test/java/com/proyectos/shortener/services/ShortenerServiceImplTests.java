package com.proyectos.shortener.services;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.entities.ShortenedURL;
import com.proyectos.shortener.repositories.ShortenerRepository;
import com.proyectos.shortener.services.impl.ShortenerServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sqids.Sqids;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShortenerServiceImplTests {

    @Mock
    private ShortenerRepository shortenerRepository;

    private static final String ALPHABET = "Ah8DYLix45lu7W0VkeEgnIHMjZt9osbTymfc2FaRPKGwUSvN3X6CQ1qzprOJBd";
    private static final int MIN_LENGTH = 6;

    private final Sqids sqids = Sqids.builder().alphabet(ALPHABET).minLength(MIN_LENGTH).build();

    private ShortenerServiceImpl shortenerService;

    @BeforeEach
    void setUp() {
        shortenerService = new ShortenerServiceImpl(shortenerRepository, sqids);
        // buildShortUrl necesita una petición HTTP en curso para obtener el host
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 62, 3844, 1_000_000, 844_596_300})
    void shortenUrlBuildsSixCharacterSqidFromId(long id) {
        mockSaveAssigningId(id);

        var result = shortenerService.shortenURL("https://example.com");

        assertEquals(id, result.id());
        assertTrue(result.urlCode().matches("[a-zA-Z0-9]{6}"), result.urlCode());
        assertEquals("http://localhost/shortener/" + result.urlCode(), result.shortedUrl());
        // El código es reversible con el mismo alfabeto
        assertEquals(List.of(id), sqids.decode(result.urlCode()));
    }

    @Test
    void consecutiveIdsDoNotProduceSimilarCodes() {
        mockSaveAssigningId(1L);
        String first = shortenerService.shortenURL("https://example.com/1").urlCode();
        mockSaveAssigningId(2L);
        String second = shortenerService.shortenURL("https://example.com/2").urlCode();

        assertNotEquals(first, second);
        assertNotEquals(first.substring(0, 5), second.substring(0, 5));
    }

    @Test
    void codeCannotBeDecodedWithDefaultAlphabet() {
        mockSaveAssigningId(1L);
        String code = shortenerService.shortenURL("https://example.com").urlCode();

        var defaultSqids = Sqids.builder().minLength(MIN_LENGTH).build();
        assertNotEquals(defaultSqids.encode(List.of(1L)), code);
        assertNotEquals(List.of(1L), defaultSqids.decode(code));
    }

    private void mockSaveAssigningId(long id) {
        doAnswer(invocation -> {
            ShortenedURL entity = invocation.getArgument(0);
            entity.setId(id);
            return entity;
        }).when(shortenerRepository).save(any());
    }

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
