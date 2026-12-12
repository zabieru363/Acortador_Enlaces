package com.proyectos.shortener.services;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.config.VerificationProperties;
import com.proyectos.shortener.entities.PendingUser;
import com.proyectos.shortener.entities.User;
import com.proyectos.shortener.entities.dto.LoginRequestDTO;
import com.proyectos.shortener.entities.dto.NewUserDTO;
import com.proyectos.shortener.entities.dto.VerifyUserDTO;
import com.proyectos.shortener.mail.EmailService;
import com.proyectos.shortener.repositories.PendingUserRepository;
import com.proyectos.shortener.repositories.UserRepository;
import com.proyectos.shortener.security.JwtService;
import com.proyectos.shortener.services.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserServiceImplTests {

    private static final Duration EXPIRATION = Duration.ofMinutes(15);
    private static final Duration COOLDOWN = Duration.ofMinutes(1);
    private static final int MAX_ATTEMPTS = 3;
    private static final String CODE = "123456";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PendingUserRepository pendingUserRepository;
    @Mock
    private JwtService jwtService;
    @Mock
    private EmailService emailService;

    // Cifrador real (coste mínimo) para comprobar de verdad los hashes
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(userRepository, pendingUserRepository, jwtService, passwordEncoder,
                emailService, new VerificationProperties(EXPIRATION, MAX_ATTEMPTS, COOLDOWN));
    }

    private PendingUser pendingUser() {
        var pending = new PendingUser();
        pending.setId(5L);
        pending.setEmail("ana@example.com");
        pending.setUsername("ana");
        pending.setPassword("password-ya-cifrada");
        pending.setCodeHash(passwordEncoder.encode(CODE));
        pending.setExpiresAt(Instant.now().plus(EXPIRATION));
        pending.setLastSentAt(Instant.now());
        return pending;
    }

    // ---------- preRegisterUser ----------

    @Test
    void preRegisterStoresPendingUserAndSendsCode() {
        userService.preRegisterUser(new NewUserDTO("  Ana@Example.COM ", "ana", "MiClaveSegura123"));

        var pending = ArgumentCaptor.forClass(PendingUser.class);
        var code = ArgumentCaptor.forClass(String.class);
        verify(pendingUserRepository).save(pending.capture());
        verify(emailService).sendVerificationCode(eq("ana@example.com"), code.capture(), eq(EXPIRATION));

        var saved = pending.getValue();
        assertEquals("ana@example.com", saved.getEmail());
        assertEquals("ana", saved.getUsername());
        assertEquals(0, saved.getAttempts());
        assertTrue(saved.getExpiresAt().isAfter(Instant.now().plus(EXPIRATION).minusSeconds(5)));
        // La contraseña y el código no se guardan en claro
        assertNotEquals("MiClaveSegura123", saved.getPassword());
        assertTrue(passwordEncoder.matches("MiClaveSegura123", saved.getPassword()));
        assertTrue(code.getValue().matches("\\d{6}"), code.getValue());
        assertNotEquals(code.getValue(), saved.getCodeHash());
        assertTrue(passwordEncoder.matches(code.getValue(), saved.getCodeHash()));
    }

    @Test
    void preRegisterDoesNotCreateARealUserNorLetThemLogin() {
        userService.preRegisterUser(new NewUserDTO("ana@example.com", "ana", "MiClaveSegura123"));

        verify(userRepository, never()).save(any());
    }

    @Test
    void preRegisterCleansExpiredPendingUsers() {
        userService.preRegisterUser(new NewUserDTO("ana@example.com", "ana", "MiClaveSegura123"));

        verify(pendingUserRepository).deleteExpired(any(Instant.class));
    }

    @Test
    void preRegisterRejectsEmailOfExistingUser() {
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(true);

        var ex = assertThrows(ServiceException.class,
                () -> userService.preRegisterUser(new NewUserDTO("ANA@example.com", "ana", "MiClaveSegura123")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(pendingUserRepository, never()).save(any());
        verify(emailService, never()).sendVerificationCode(anyString(), anyString(), any());
    }

    @Test
    void preRegisterReplacesExistingPendingUserAfterCooldown() {
        var existing = pendingUser();
        existing.setLastSentAt(Instant.now().minus(COOLDOWN).minusSeconds(1));
        existing.setAttempts(2);
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(existing));

        userService.preRegisterUser(new NewUserDTO("ana@example.com", "ana_nueva", "OtraClaveSegura456"));

        verify(pendingUserRepository).save(existing);
        assertEquals("ana_nueva", existing.getUsername());
        assertEquals(0, existing.getAttempts());
        assertTrue(passwordEncoder.matches("OtraClaveSegura456", existing.getPassword()));
        verify(emailService).sendVerificationCode(eq("ana@example.com"), anyString(), eq(EXPIRATION));
    }

    @Test
    void preRegisterRejectsResendWithinCooldown() {
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(pendingUser()));

        var ex = assertThrows(ServiceException.class,
                () -> userService.preRegisterUser(new NewUserDTO("ana@example.com", "ana", "MiClaveSegura123")));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatus());
        verify(pendingUserRepository, never()).save(any());
        verify(emailService, never()).sendVerificationCode(anyString(), anyString(), any());
    }

    @Test
    void preRegisterPropagatesEmailFailure() {
        doThrow(new ServiceException("No se pudo enviar", HttpStatus.SERVICE_UNAVAILABLE))
                .when(emailService).sendVerificationCode(anyString(), anyString(), any());

        var ex = assertThrows(ServiceException.class,
                () -> userService.preRegisterUser(new NewUserDTO("ana@example.com", "ana", "MiClaveSegura123")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    // ---------- completeRegistration ----------

    @Test
    void completeRegistrationCreatesUserAndRemovesPending() {
        var pending = pendingUser();
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(pending));
        when(userRepository.save(any())).thenAnswer(invocation -> {
            User toSave = invocation.getArgument(0);
            toSave.setId(42L);
            return toSave;
        });

        var result = userService.completeRegistration(new VerifyUserDTO(" ANA@example.com", CODE));

        var created = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(created.capture());
        assertEquals("ana@example.com", created.getValue().getEmail());
        assertEquals("ana", created.getValue().getUsername());
        // Se copia la contraseña ya cifrada, sin volver a cifrarla
        assertEquals("password-ya-cifrada", created.getValue().getPassword());
        verify(pendingUserRepository).delete(pending);
        assertEquals(42L, result.id());
        assertEquals("ana@example.com", result.email());
        assertEquals("ana", result.username());
    }

    @Test
    void completeRegistrationFailsWithoutPendingUser() {
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.empty());

        var ex = assertThrows(ServiceException.class,
                () -> userService.completeRegistration(new VerifyUserDTO("ana@example.com", CODE)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeRegistrationFailsWhenCodeExpired() {
        var pending = pendingUser();
        pending.setExpiresAt(Instant.now().minusSeconds(1));
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(pending));

        var ex = assertThrows(ServiceException.class,
                () -> userService.completeRegistration(new VerifyUserDTO("ana@example.com", CODE)));

        assertEquals(HttpStatus.GONE, ex.getStatus());
        verify(pendingUserRepository).delete(pending);
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeRegistrationCountsFailedAttempts() {
        var pending = pendingUser();
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(pending));

        var ex = assertThrows(ServiceException.class,
                () -> userService.completeRegistration(new VerifyUserDTO("ana@example.com", "000000")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals(1, pending.getAttempts());
        verify(pendingUserRepository).save(pending);
        verify(pendingUserRepository, never()).delete(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeRegistrationDiscardsPendingAfterTooManyAttempts() {
        var pending = pendingUser();
        pending.setAttempts(MAX_ATTEMPTS - 1);
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(pending));

        var ex = assertThrows(ServiceException.class,
                () -> userService.completeRegistration(new VerifyUserDTO("ana@example.com", "000000")));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatus());
        verify(pendingUserRepository).delete(pending);
        verify(userRepository, never()).save(any());
    }

    @Test
    void completeRegistrationFailsIfEmailWasTakenMeanwhile() {
        var pending = pendingUser();
        when(pendingUserRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(pending));
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(true);

        var ex = assertThrows(ServiceException.class,
                () -> userService.completeRegistration(new VerifyUserDTO("ana@example.com", CODE)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(pendingUserRepository).delete(pending);
        verify(userRepository, never()).save(any());
    }

    // ---------- login ----------

    private User registeredUser() {
        var user = new User();
        user.setId(1L);
        user.setEmail("ana@example.com");
        user.setUsername("ana");
        user.setPassword(passwordEncoder.encode("MiClaveSegura123"));
        return user;
    }

    @Test
    void loginRenewsTokenIdAndReturnsToken() {
        var user = registeredUser();
        user.setCurrentTokenId("token-anterior");
        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("jwt-nuevo");

        String token = userService.login(new LoginRequestDTO(" ANA@example.com ", "MiClaveSegura123"));

        assertEquals("jwt-nuevo", token);
        // El id anterior deja de ser válido y el nuevo se guarda antes de emitir el token
        assertNotEquals("token-anterior", user.getCurrentTokenId());
        assertNotNull(UUID.fromString(user.getCurrentTokenId()));
        verify(userRepository).save(user);
    }

    @Test
    void everyLoginGeneratesADifferentTokenId() {
        var user = registeredUser();
        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(user));
        var login = new LoginRequestDTO("ana@example.com", "MiClaveSegura123");

        userService.login(login);
        String first = user.getCurrentTokenId();
        userService.login(login);

        assertNotEquals(first, user.getCurrentTokenId());
    }

    @Test
    void loginFailsForUnknownEmail() {
        when(userRepository.findByEmail("nadie@example.com")).thenReturn(Optional.empty());

        var ex = assertThrows(ServiceException.class,
                () -> userService.login(new LoginRequestDTO("nadie@example.com", "MiClaveSegura123")));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        verify(jwtService, never()).generateToken(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginFailsForWrongPasswordWithoutTouchingCurrentToken() {
        var user = registeredUser();
        user.setCurrentTokenId("token-vigente");
        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(user));

        var ex = assertThrows(ServiceException.class,
                () -> userService.login(new LoginRequestDTO("ana@example.com", "incorrecta")));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        // Un intento fallido no puede cerrar la sesión del usuario real
        assertEquals("token-vigente", user.getCurrentTokenId());
        verify(userRepository, never()).save(any());
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void loginUsesSameMessageForUnknownEmailAndWrongPassword() {
        when(userRepository.findByEmail("nadie@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(registeredUser()));

        var unknown = assertThrows(ServiceException.class,
                () -> userService.login(new LoginRequestDTO("nadie@example.com", "x12345678")));
        var wrong = assertThrows(ServiceException.class,
                () -> userService.login(new LoginRequestDTO("ana@example.com", "x12345678")));

        assertEquals(unknown.getMessage(), wrong.getMessage());
        assertSame(unknown.getStatus(), wrong.getStatus());
    }
}
