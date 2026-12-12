package com.proyectos.shortener.security;

import com.proyectos.shortener.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

// Rechaza los tokens firmados y no caducados que ya no son el último emitido para su usuario
@RequiredArgsConstructor
public class ActiveTokenValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error REVOKED = new OAuth2Error("invalid_token",
            "El token ha sido invalidado: el usuario ha iniciado sesión de nuevo o ya no existe", null);

    private final UserRepository userRepository;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        try {
            long userId = Long.parseLong(jwt.getSubject());
            boolean active = jwt.getId() != null && userRepository.findCurrentTokenIdById(userId)
                    .filter(jwt.getId()::equals)
                    .isPresent();

            return active ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(REVOKED);
        } catch (NumberFormatException e) {
            return OAuth2TokenValidatorResult.failure(REVOKED);
        }
    }

}
