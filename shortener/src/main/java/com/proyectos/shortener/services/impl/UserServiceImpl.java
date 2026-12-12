package com.proyectos.shortener.services.impl;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.config.VerificationProperties;
import com.proyectos.shortener.entities.PendingUser;
import com.proyectos.shortener.entities.User;
import com.proyectos.shortener.entities.dto.LoginRequestDTO;
import com.proyectos.shortener.entities.dto.NewUserDTO;
import com.proyectos.shortener.entities.dto.UserDTO;
import com.proyectos.shortener.entities.dto.VerifyUserDTO;
import com.proyectos.shortener.mail.EmailService;
import com.proyectos.shortener.repositories.PendingUserRepository;
import com.proyectos.shortener.repositories.UserRepository;
import com.proyectos.shortener.security.JwtService;
import com.proyectos.shortener.services.UserService;
import com.proyectos.shortener.services.mappers.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PendingUserRepository pendingUserRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final VerificationProperties verificationProperties;

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String generateVerificationCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    private ServiceException emailAlreadyExists() {
        return new ServiceException("Ya existe un usuario con este email", HttpStatus.CONFLICT);
    }

    @Override
    @Transactional
    public void preRegisterUser(NewUserDTO newUserData) {
        String email = normalizeEmail(newUserData.email());
        var now = Instant.now();

        // Se limpian los pre-registros ya caducados para el email enviado:
        pendingUserRepository.deleteExpired(now);

        if (userRepository.existsByEmail(email)) throw emailAlreadyExists();

        // Si ya había un pre-registro para este email se reutiliza: el nuevo código y datos sustituyen a los anteriores
        PendingUser pending = pendingUserRepository.findByEmail(email).orElseGet(PendingUser::new);

        if (pending.getLastSentAt() != null) {
            Instant nextAllowed = pending.getLastSentAt().plus(verificationProperties.resendCooldown());

            // SI se vuelve a solicitar un nuevo código antes de lo permitido:
            if (nextAllowed.isAfter(now))
                throw new ServiceException("Ya se envió un código a este email. Espera "
                        + (Duration.between(now, nextAllowed).toSeconds() + 1)
                        + " segundos antes de pedir otro", HttpStatus.TOO_MANY_REQUESTS);
        }

        // Se genera el código de verificación:
        String code = generateVerificationCode();

        pending.setEmail(email);
        pending.setUsername(newUserData.username());
        pending.setPassword(passwordEncoder.encode(newUserData.password()));
        pending.setCodeHash(passwordEncoder.encode(code));
        pending.setExpiresAt(now.plus(verificationProperties.codeExpiration()));
        pending.setLastSentAt(now);
        pending.setAttempts(0);

        pendingUserRepository.save(pending);

        emailService.sendVerificationCode(email, code, verificationProperties.codeExpiration());
    }

    // noRollbackFor: los intentos fallidos y los borrados deben guardarse aunque se lance la excepción
    @Override
    @Transactional(noRollbackFor = ServiceException.class)
    public UserDTO completeRegistration(VerifyUserDTO verifyUserData) {
        String email = normalizeEmail(verifyUserData.email());

        PendingUser pending = pendingUserRepository.findByEmail(email).orElseThrow(
                () -> new ServiceException("No hay ningún registro pendiente para este email",
                        HttpStatus.NOT_FOUND));

        if (pending.getExpiresAt().isBefore(Instant.now())) {
            pendingUserRepository.delete(pending);
            throw new ServiceException("El código ha caducado. Vuelve a registrarte para recibir uno nuevo",
                    HttpStatus.GONE);
        }

        if (!passwordEncoder.matches(verifyUserData.code(), pending.getCodeHash())) {
            pending.setAttempts(pending.getAttempts() + 1);

            if (pending.getAttempts() >= verificationProperties.maxAttempts()) {
                pendingUserRepository.delete(pending);
                throw new ServiceException("Demasiados intentos fallidos. Vuelve a registrarte para recibir un código nuevo",
                        HttpStatus.TOO_MANY_REQUESTS);
            }

            pendingUserRepository.save(pending);
            throw new ServiceException("El código es incorrecto", HttpStatus.BAD_REQUEST);
        }

        if (userRepository.existsByEmail(email)) {
            pendingUserRepository.delete(pending);
            throw emailAlreadyExists();
        }

        var user = new User();
        user.setEmail(pending.getEmail());
        user.setUsername(pending.getUsername());
        user.setPassword(pending.getPassword());

        User userCreated = userRepository.save(user);
        pendingUserRepository.delete(pending);

        return UserMapper.fromUserEntityToUserDTO(userCreated);
    }

    private ServiceException returnServiceExceptionWhenUserIsNotFound() {
        return new ServiceException("No se encontró ningún usuario con ese email o la contraseña es incorrecta",
                HttpStatus.NOT_FOUND);
    }

    @Override
    @Transactional
    public String login(LoginRequestDTO loginRequestData) {
        User user = userRepository.findByEmail(normalizeEmail(loginRequestData.email())).orElseThrow(
                this::returnServiceExceptionWhenUserIsNotFound);

        String passwordEncoded = user.getPassword();

        if(!passwordEncoder.matches(loginRequestData.password(), passwordEncoded))
            throw returnServiceExceptionWhenUserIsNotFound();

        // INvalida los tokens anteriores no caducados:
        user.setCurrentTokenId(UUID.randomUUID().toString());
        userRepository.save(user);

        return jwtService.generateToken(user);
    }
}
