package com.proyectos.shortener.mail;

import java.time.Duration;

public interface EmailService {

    void sendVerificationCode(String to, String code, Duration validFor);

}
