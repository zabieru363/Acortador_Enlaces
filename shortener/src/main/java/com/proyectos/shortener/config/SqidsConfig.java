package com.proyectos.shortener.config;

import org.sqids.Sqids;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SqidsConfig {

    @Bean
    public Sqids sqids(
            @Value("${shortener.sqids.alphabet}") String alphabet,
            @Value("${shortener.sqids.min-length}") int minLength) {
        return Sqids.builder()
                .alphabet(alphabet)
                .minLength(minLength)
                .build();
    }

}
