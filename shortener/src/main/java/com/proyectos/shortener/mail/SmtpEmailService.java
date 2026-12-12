package com.proyectos.shortener.mail;

import com.proyectos.shortener.ServiceException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import java.time.Duration;

/**
 * Esta clase hace el envío real del email del pre-registro con el código.
 * Se utiliza solo cuando el valor de shortener.mail.enabled = true
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "shortener.mail.enabled", havingValue = "true")
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailService(JavaMailSender mailSender, @Value("${shortener.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void sendVerificationCode(String to, String code, Duration validFor) {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("Tu código de verificación");
        message.setText("Tu código de verificación es: " + code + "\n\n"
                + "Es válido durante " + validFor.toMinutes() + " minutos. "
                + "Si no has intentado registrarte, ignora este mensaje.");

        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.error("No se pudo enviar el email de verificación", e);
            throw new ServiceException("No se pudo enviar el email de verificación. Inténtalo más tarde",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

}
