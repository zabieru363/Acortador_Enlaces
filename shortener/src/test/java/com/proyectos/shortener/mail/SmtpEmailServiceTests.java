package com.proyectos.shortener.mail;

import com.proyectos.shortener.ServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SmtpEmailServiceTests {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void sendsEmailWithTheVerificationCode() {
        var service = new SmtpEmailService(mailSender, "no-reply@shortener.test");

        service.sendVerificationCode("ana@example.com", "483920", Duration.ofMinutes(15));

        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertEquals("no-reply@shortener.test", message.getValue().getFrom());
        assertArrayEquals(new String[]{"ana@example.com"}, message.getValue().getTo());
        assertNotNull(message.getValue().getSubject());
        assertTrue(message.getValue().getText().contains("483920"));
        assertTrue(message.getValue().getText().contains("15 minutos"));
    }

    @Test
    void translatesMailFailuresToServiceUnavailable() {
        var service = new SmtpEmailService(mailSender, "no-reply@shortener.test");
        doThrow(new MailSendException("SMTP caído")).when(mailSender).send(any(SimpleMailMessage.class));

        var ex = assertThrows(ServiceException.class,
                () -> service.sendVerificationCode("ana@example.com", "483920", Duration.ofMinutes(15)));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        // El mensaje que ve el cliente no filtra detalles del servidor SMTP
        assertTrue(!ex.getMessage().contains("SMTP caído"));
    }
}
