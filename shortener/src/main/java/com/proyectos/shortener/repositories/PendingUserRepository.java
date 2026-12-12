package com.proyectos.shortener.repositories;

import com.proyectos.shortener.entities.PendingUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.Optional;

@Repository
public interface PendingUserRepository extends JpaRepository<PendingUser, Long> {

    Optional<PendingUser> findByEmail(String email);

    // Borrado masivo: se ejecuta al momento, sin esperar al flush (que haría los inserts antes que los deletes)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PendingUser p WHERE p.expiresAt < :now")
    int deleteExpired(Instant now);
}
