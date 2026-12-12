package com.proyectos.shortener.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.time.Duration;

@ConfigurationProperties(prefix = "shortener.verification")
public record VerificationProperties(
        // Tiempo que el código es válido
        @DefaultValue("15m") Duration codeExpiration,
        // Intentos fallidos permitidos antes de descartar el pre-registro
        @DefaultValue("5") int maxAttempts,
        // Tiempo mínimo entre dos envíos de código al mismo email (evita usar la API para spamear a alguien)
        @DefaultValue("1m") Duration resendCooldown
) {}
