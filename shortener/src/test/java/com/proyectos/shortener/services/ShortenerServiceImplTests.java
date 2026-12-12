package com.proyectos.shortener.services;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.entities.ShortenedURL;
import com.proyectos.shortener.entities.User;
import com.proyectos.shortener.repositories.ShortenerRepository;
import com.proyectos.shortener.repositories.UserRepository;
import com.proyectos.shortener.services.impl.ShortenerServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.sqids.Sqids;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShortenerServiceImplTests {

    private static final String ALPHABET = "Ah8DYLix45lu7W0VkeEgnIHMjZt9osbTymfc2FaRPKGwUSvN3X6CQ1qzprOJBd";
    private static final int MIN_LENGTH = 6;
    private static final long USER_ID = 10L;

    @Mock
    private ShortenerRepository shortenerRepository;

    @Mock
    private UserRepository userRepository;

    private final Sqids sqids = Sqids.builder().alphabet(ALPHABET).minLength(MIN_LENGTH).build();
    private final User user = new User();

    private ShortenerServiceImpl shortenerService;

    @BeforeEach
    void setUp() {
        user.setId(USER_ID);
        user.setUsername("ana");
        shortenerService = new ShortenerServiceImpl(shortenerRepository, userRepository, sqids);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        // buildShortUrl necesita una petición HTTP en curso para obtener el host
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void mockSaveAssigningId(long id) {
        doAnswer(invocation -> {
            ShortenedURL entity = invocation.getArgument(0);
            entity.setId(id);
            return entity;
        }).when(shortenerRepository).save(any());
    }

    // ---------- shortenURL ----------

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 62, 3844, 1_000_000, 844_596_300})
    void shortenUrlBuildsSixCharacterSqidFromId(long id) {
        mockSaveAssigningId(id);

        var result = shortenerService.shortenURL("https://example.com", USER_ID);

        assertEquals(id, result.id());
        assertTrue(result.urlCode().matches("[a-zA-Z0-9]{6}"), result.urlCode());
        assertEquals("http://localhost/shortener/" + result.urlCode(), result.shortedUrl());
        // El código es reversible con el mismo alfabeto
        assertEquals(List.of(id), sqids.decode(result.urlCode()));
    }

    @Test
    void shortenUrlAssignsAuthenticatedUser() {
        mockSaveAssigningId(1L);

        shortenerService.shortenURL("https://example.com", USER_ID);

        var captor = ArgumentCaptor.forClass(ShortenedURL.class);
        verify(shortenerRepository, atLeastOnce()).save(captor.capture());
        assertSame(user, captor.getValue().getUser());
    }

    @Test
    void shortenUrlRejectsUnknownUser() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        var ex = assertThrows(ServiceException.class,
                () -> shortenerService.shortenURL("https://example.com", 99L));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(shortenerRepository, never()).save(any());
    }

    @Test
    void shortenUrlValidatesUrlBeforeAnything() {
        var ex = assertThrows(ServiceException.class, () -> shortenerService.shortenURL("hola", USER_ID));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(shortenerRepository, never()).save(any());
    }

    @Test
    void consecutiveIdsDoNotProduceSimilarCodes() {
        mockSaveAssigningId(1L);
        String first = shortenerService.shortenURL("https://example.com/1", USER_ID).urlCode();
        mockSaveAssigningId(2L);
        String second = shortenerService.shortenURL("https://example.com/2", USER_ID).urlCode();

        assertNotEquals(first, second);
        assertNotEquals(first.substring(0, 5), second.substring(0, 5));
    }

    @Test
    void codeCannotBeDecodedWithDefaultAlphabet() {
        mockSaveAssigningId(1L);
        String code = shortenerService.shortenURL("https://example.com", USER_ID).urlCode();

        var defaultSqids = Sqids.builder().minLength(MIN_LENGTH).build();
        assertNotEquals(defaultSqids.encode(List.of(1L)), code);
        assertNotEquals(List.of(1L), defaultSqids.decode(code));
    }

    // ---------- deleteUrl ----------

    @Test
    void deleteUrlRemovesEntityAndReturnsItsData() {
        var entity = new ShortenedURL(7L, "https://example.com",
                "http://localhost/shortener/abc123", "abc123", user);
        when(shortenerRepository.findByUrlCodeAndUserId("abc123", USER_ID)).thenReturn(Optional.of(entity));

        var result = shortenerService.deleteUrl("abc123", USER_ID);

        verify(shortenerRepository).delete(entity);
        assertEquals(7L, result.id());
        assertEquals("https://example.com", result.originalUrl());
        assertEquals("http://localhost/shortener/abc123", result.shortedUrl());
        assertEquals("abc123", result.urlCode());
    }

    @Test
    void deleteUrlThrowsNotFoundForUnknownCodeOrForeignUrl() {
        when(shortenerRepository.findByUrlCodeAndUserId("zzzzzz", USER_ID)).thenReturn(Optional.empty());

        var ex = assertThrows(ServiceException.class, () -> shortenerService.deleteUrl("zzzzzz", USER_ID));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("El código zzzzzz no está asociado a ninguna URL", ex.getMessage());
        verify(shortenerRepository, never()).delete(any());
    }
}
