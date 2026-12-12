package com.proyectos.shortener.repositories;

import com.proyectos.shortener.entities.ShortenedURL;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface ShortenerRepository extends JpaRepository<ShortenedURL, Long> {
    @Query("SELECT s.originalUrl FROM ShortenedURL s WHERE s.urlCode = :urlCode")
    Optional<String> findOriginalUrlByUrlCode(String urlCode);

    Optional<ShortenedURL> findByUrlCode(String urlCode);

    Optional<ShortenedURL> findByUrlCodeAndUserId(String urlCode, long userId);
}