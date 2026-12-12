package com.proyectos.shortener.security;

import com.proyectos.shortener.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActiveTokenValidatorTests {

    @Mock
    private UserRepository userRepository;

    private Jwt jwt(String subject, String tokenId) {
        var builder = Jwt.withTokenValue("token").header("alg", "HS256").subject(subject);
        if (tokenId != null) builder.claim(JwtClaimNames.JTI, tokenId);
        return builder.build();
    }

    @Test
    void acceptsTheCurrentToken() {
        when(userRepository.findCurrentTokenIdById(1L)).thenReturn(Optional.of("actual"));

        assertFalse(new ActiveTokenValidator(userRepository).validate(jwt("1", "actual")).hasErrors());
    }

    @Test
    void rejectsASupersededToken() {
        when(userRepository.findCurrentTokenIdById(1L)).thenReturn(Optional.of("nuevo"));

        assertTrue(new ActiveTokenValidator(userRepository).validate(jwt("1", "viejo")).hasErrors());
    }

    @Test
    void rejectsTokenOfUnknownUserOrUserWithoutLogin() {
        when(userRepository.findCurrentTokenIdById(1L)).thenReturn(Optional.empty());

        assertTrue(new ActiveTokenValidator(userRepository).validate(jwt("1", "cualquiera")).hasErrors());
    }

    @Test
    void rejectsTokenWithoutTokenId() {
        assertTrue(new ActiveTokenValidator(userRepository).validate(jwt("1", null)).hasErrors());
    }

    @Test
    void rejectsTokenWithNonNumericSubject() {
        assertTrue(new ActiveTokenValidator(userRepository).validate(jwt("no-numerico", "x")).hasErrors());
    }
}
