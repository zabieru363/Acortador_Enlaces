package com.proyectos.shortener;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// Evita que se vuelvan a colar un perfil por defecto o un secreto con valor por defecto en application.yaml,
// que se aplicaría también en producción
class ConfigurationSafetyTests {

    private PropertySource<?> load(String file) throws IOException {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(file, new ClassPathResource(file));
        return sources.getFirst();
    }

    @Test
    void commonConfigDoesNotActivateAnyProfile() throws IOException {
        var common = load("application.yaml");

        assertNull(common.getProperty("spring.profiles.active"));
        assertNull(common.getProperty("spring.profiles.default"));
    }

    @Test
    void commonConfigRequiresSecretsFromEnvironment() throws IOException {
        var common = load("application.yaml");

        // Placeholders sin valor por defecto: si falta la variable, la aplicación no arranca
        assertEquals("${JWT_SECRET}", common.getProperty("shortener.jwt.secret"));
        assertEquals("${SQIDS_ALPHABET}", common.getProperty("shortener.sqids.alphabet"));
        assertEquals("${DATABASE_URL}", common.getProperty("spring.datasource.url"));
        assertEquals("${DATABASE_USERNAME}", common.getProperty("spring.datasource.username"));
        assertEquals("${DATABASE_PASSWORD}", common.getProperty("spring.datasource.password"));
        assertEquals("${MAIL_HOST}", common.getProperty("spring.mail.host"));
        assertEquals("${MAIL_USERNAME}", common.getProperty("spring.mail.username"));
        assertEquals("${MAIL_PASSWORD}", common.getProperty("spring.mail.password"));
        assertEquals("${MAIL_FROM}", common.getProperty("shortener.mail.from"));
    }

    @Test
    void commonConfigAlwaysSendsRealEmails() throws IOException {
        assertEquals("true", String.valueOf(load("application.yaml").getProperty("shortener.mail.enabled")));
    }

    @Test
    void devProfileDoesNotContainMailCredentials() throws IOException {
        var dev = load("application-dev.yaml");

        assertEquals("${MAIL_PASSWORD:}", dev.getProperty("spring.mail.password"));
        assertEquals("${MAIL_USERNAME:}", dev.getProperty("spring.mail.username"));
    }
}
