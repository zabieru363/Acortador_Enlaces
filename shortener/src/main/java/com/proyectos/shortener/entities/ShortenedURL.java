package com.proyectos.shortener.entities;

import jakarta.persistence.*;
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

    @Column(name = "short_url")
    private String shortUrl;

    @Column(name = "url_code", unique = true)
    private String urlCode;

    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

}