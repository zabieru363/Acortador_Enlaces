package com.proyectos.shortener.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.time.Duration;

/*
SOLO PARA DESARROLLO: No envía nada, escribe el código en el log. Fuera del perfil dev no existe este bean,
así que sin shortener.mail.enabled=true la aplicación no arranca en lugar de enviar los códigos al log
 */
@Slf4j
@Service
@Profile("dev")
@ConditionalOnProperty(name = "shortener.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEmailService implements EmailService {

    @Override
    public void sendVerificationCode(String to, String code, Duration validFor) {
        log.warn("[DEV] Email NO enviado. Código de verificación para {}: {} (válido {} min)",
                to, code, validFor.toMinutes());
    }

}
