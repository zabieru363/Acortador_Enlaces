package com.proyectos.shortener.security;

import com.proyectos.shortener.entities.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTests {

    private final SecretKeySpec key = new SecretKeySpec(new byte[32], "HmacSHA256");
    private final JwtService jwtService = new JwtService(
            NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build());

    private User user() {
        var user = new User();
        user.setId(7L);
        user.setUsername("ana");
        user.setCurrentTokenId("id-del-token");
        return user;
    }

    @Test
    void tokenCarriesUserIdAndTokenId() {
        ReflectionTestUtils.setField(jwtService, "expiration", Duration.ofHours(1));

        var token = jwtService.generateToken(user());
        var jwt = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build().decode(token);

        assertEquals("7", jwt.getSubject());
        assertEquals(7L, JwtService.getUserId(jwt));
        assertEquals("id-del-token", jwt.getId());
        assertEquals("ana", jwt.getClaimAsString("username"));
        assertTrue(jwt.getExpiresAt().isAfter(Instant.now().plus(Duration.ofMinutes(59))));
    }

    @Test
    void refusesToIssueATokenWithoutTokenId() {
        ReflectionTestUtils.setField(jwtService, "expiration", Duration.ofHours(1));
        var user = user();
        user.setCurrentTokenId(null);

        assertThrows(IllegalStateException.class, () -> jwtService.generateToken(user));
    }
}
