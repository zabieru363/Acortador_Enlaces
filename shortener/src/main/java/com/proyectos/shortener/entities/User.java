package com.proyectos.shortener.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@ToString
public class User {

    @Id @GeneratedValue(strategy = GenerationType.SEQUENCE)
    private long id;

    @Column(unique = true)
    private String email;
    private String username;

    @ToString.Exclude
    private String password;

    @ToString.Exclude
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ShortenedURL> urls = new HashSet<>();

    // Id (claim "jti") del único token JWT válido del usuario. Cada login lo renueva e invalida los anteriores
    @ToString.Exclude
    @Column(name = "current_token_id")
    private String currentTokenId;
}