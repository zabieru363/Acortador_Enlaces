package com.proyectos.shortener.repositories;

import com.proyectos.shortener.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("SELECT u.currentTokenId FROM User u WHERE u.id = :id")
    Optional<String> findCurrentTokenIdById(long id);
}