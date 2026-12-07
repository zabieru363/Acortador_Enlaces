package com.proyectos.shortener.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "shortened_urls")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@ToString
public class ShortenedURL {

    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private long id;

    @Column(name = "original_url", length = 2048)
    private String originalUrl;

    @Column(name = "shorted_url")
    private String shortedUrl;

    @Column(name = "original_code", unique = true)
    private String urlCode;

}