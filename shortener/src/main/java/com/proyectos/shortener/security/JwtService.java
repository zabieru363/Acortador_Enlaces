package com.proyectos.shortener.security;

import com.proyectos.shortener.entities.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtEncoder jwtEncoder;

    @Value("${shortener.jwt.expiration}")
    private Duration expiration;

    // El token lleva el currentTokenId del usuario en "jti": cuando el usuario haga login de nuevo,
    // ese id cambia y este token deja de ser válido (ver ActiveTokenValidator)
    public String generateToken(User user) {
        if (user.getCurrentTokenId() == null)
            throw new IllegalStateException("El usuario no tiene currentTokenId: asígnalo antes de generar el token");

        var now = Instant.now();

        var claims = JwtClaimsSet.builder()
                .id(user.getCurrentTokenId())
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plus(expiration))
                .build();

        var header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public static long getUserId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

}
