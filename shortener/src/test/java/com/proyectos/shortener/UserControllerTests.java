package com.proyectos.shortener;

import com.proyectos.shortener.entities.PendingUser;
import com.proyectos.shortener.mail.EmailService;
import com.proyectos.shortener.repositories.PendingUserRepository;
import com.proyectos.shortener.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class UserControllerTests {

    private static final String PASSWORD = "MiClaveSegura123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PendingUserRepository pendingUserRepository;

    // No se envía ningún email real: se captura el código que se habría enviado
    @MockitoBean
    private EmailService emailService;

    private String email;

    @BeforeEach
    void newEmail() {
        email = "ana-" + UUID.randomUUID() + "@example.com";
    }

    // ---------- helpers ----------

    private ResultActions preRegister(String mail, String username, String password) throws Exception {
        return mockMvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"username\":\"%s\",\"password\":\"%s\"}".formatted(mail, username, password)));
    }

    private ResultActions verifyCode(String mail, String code) throws Exception {
        return mockMvc.perform(post("/users/register/verify").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"code\":\"%s\"}".formatted(mail, code)));
    }

    private ResultActions login(String mail, String password) throws Exception {
        return mockMvc.perform(post("/users/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(mail, password)));
    }

    private String lastSentCode() {
        var code = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationCode(eq(email), code.capture(), any());
        clearInvocations(emailService);
        return code.getValue();
    }

    private void registerAndVerify() throws Exception {
        preRegister(email, "ana", PASSWORD).andExpect(status().isAccepted());
        verifyCode(email, lastSentCode()).andExpect(status().isCreated());
    }

    private String loginToken() throws Exception {
        return login(email, PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions createShortUrlWith(String token) throws Exception {
        return mockMvc.perform(post("/shortener").param("url", "https://example.com")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    // ---------- registro en dos pasos ----------

    @Test
    void registrationRequiresEmailVerification() throws Exception {
        preRegister(email, "ana", PASSWORD)
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));

        // Tras el pre-registro todavía no existe el usuario: no puede iniciar sesión
        assertFalse(userRepository.existsByEmail(email));
        assertTrue(pendingUserRepository.findByEmail(email).isPresent());
        login(email, PASSWORD).andExpect(status().isNotFound());

        verifyCode(email, lastSentCode())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.id").isNumber());

        assertTrue(userRepository.existsByEmail(email));
        assertTrue(pendingUserRepository.findByEmail(email).isEmpty());
        // Y ya puede usar la API con su token
        createShortUrlWith(loginToken()).andExpect(status().isCreated());
    }

    @Test
    void emailIsNormalizedSoLoginIgnoresCase() throws Exception {
        registerAndVerify();

        login(email.toUpperCase(), PASSWORD).andExpect(status().isOk());
    }

    @Test
    void storesPasswordHashedAfterVerification() throws Exception {
        registerAndVerify();

        var stored = userRepository.findByEmail(email).orElseThrow().getPassword();
        assertTrue(stored.startsWith("$2"), "debe ser un hash BCrypt");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"email\":\"no-es-un-email\",\"username\":\"ana\",\"password\":\"MiClaveSegura123\"}",
            "{\"email\":\"ana@example.com\",\"username\":\"\",\"password\":\"MiClaveSegura123\"}",
            "{\"email\":\"ana@example.com\",\"username\":\"ana\",\"password\":\"corta\"}",
            "{\"email\":\"ana@example.com\",\"username\":\"ana\"}"
    })
    void preRegisterRejectsInvalidData(String body) throws Exception {
        mockMvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.httpStatus").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());

        verify(emailService, org.mockito.Mockito.never()).sendVerificationCode(anyString(), anyString(), any());
    }

    @Test
    void preRegisterRejectsEmailOfAVerifiedUser() throws Exception {
        registerAndVerify();

        preRegister(email, "otra", PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.httpStatus").value(409));
    }

    @Test
    void preRegisterCannotBeRepeatedBeforeCooldown() throws Exception {
        preRegister(email, "ana", PASSWORD).andExpect(status().isAccepted());

        preRegister(email, "ana", PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.httpStatus").value(429));
    }

    @Test
    void newPreRegisterAfterCooldownInvalidatesThePreviousCode() throws Exception {
        preRegister(email, "ana", PASSWORD).andExpect(status().isAccepted());
        String oldCode = lastSentCode();
        // Simula que ya pasó el tiempo de espera
        var pending = pendingUserRepository.findByEmail(email).orElseThrow();
        pending.setLastSentAt(Instant.now().minusSeconds(120));
        pendingUserRepository.save(pending);

        preRegister(email, "ana2", PASSWORD).andExpect(status().isAccepted());
        String newCode = lastSentCode();

        if (!oldCode.equals(newCode)) // 1 entre un millón que coincidan
            verifyCode(email, oldCode).andExpect(status().isBadRequest());
        verifyCode(email, newCode).andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("ana2"));
    }

    @Test
    void verifyRejectsWrongCodeButAcceptsTheRightOneAfterwards() throws Exception {
        preRegister(email, "ana", PASSWORD).andExpect(status().isAccepted());
        String code = lastSentCode();
        String wrong = code.equals("000000") ? "000001" : "000000";

        verifyCode(email, wrong)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El código es incorrecto"));
        assertEquals(1, pendingUserRepository.findByEmail(email).orElseThrow().getAttempts());
        assertFalse(userRepository.existsByEmail(email));

        verifyCode(email, code).andExpect(status().isCreated());
    }

    @Test
    void pendingRegistrationIsDiscardedAfterTooManyWrongCodes() throws Exception {
        preRegister(email, "ana", PASSWORD).andExpect(status().isAccepted());
        String code = lastSentCode();
        String wrong = code.equals("000000") ? "000001" : "000000";

        for (var i = 0; i < 4; i++)
            verifyCode(email, wrong).andExpect(status().isBadRequest());
        verifyCode(email, wrong).andExpect(status().isTooManyRequests());

        // Ni siquiera el código correcto sirve ya: hay que volver a registrarse
        verifyCode(email, code).andExpect(status().isNotFound());
        assertFalse(userRepository.existsByEmail(email));
    }

    @Test
    void verifyRejectsExpiredCode() throws Exception {
        preRegister(email, "ana", PASSWORD).andExpect(status().isAccepted());
        String code = lastSentCode();
        var pending = pendingUserRepository.findByEmail(email).orElseThrow();
        pending.setExpiresAt(Instant.now().minusSeconds(1));
        pendingUserRepository.save(pending);

        verifyCode(email, code).andExpect(status().isGone());

        assertFalse(userRepository.existsByEmail(email));
        assertTrue(pendingUserRepository.findByEmail(email).isEmpty());
    }

    @Test
    void verifyFailsWithoutPreRegister() throws Exception {
        verifyCode(email, "123456").andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "1234567", "abcdef", ""})
    void verifyRejectsCodesWithWrongFormat(String code) throws Exception {
        verifyCode(email, code)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.httpStatus").value(400));
    }

    @Test
    void expiredPendingRegistrationsAreCleanedOnNextPreRegister() throws Exception {
        var expired = new PendingUser();
        expired.setEmail("caducado-" + UUID.randomUUID() + "@example.com");
        expired.setUsername("viejo");
        expired.setPassword("x");
        expired.setCodeHash("x");
        expired.setExpiresAt(Instant.now().minusSeconds(60));
        expired.setLastSentAt(Instant.now().minusSeconds(3600));
        pendingUserRepository.save(expired);

        preRegister(email, "ana", PASSWORD).andExpect(status().isAccepted());

        assertTrue(pendingUserRepository.findByEmail(expired.getEmail()).isEmpty());
    }

    @Test
    void nothingIsStoredIfTheEmailCannotBeSent() throws Exception {
        doThrow(new ServiceException("No se pudo enviar", HttpStatus.SERVICE_UNAVAILABLE))
                .when(emailService).sendVerificationCode(anyString(), anyString(), any());

        preRegister(email, "ana", PASSWORD).andExpect(status().isServiceUnavailable());

        // La transacción se revierte: se puede reintentar sin esperar al tiempo de espera
        assertTrue(pendingUserRepository.findByEmail(email).isEmpty());
    }

    // ---------- login ----------

    @Test
    void loginReturnsUsableToken() throws Exception {
        registerAndVerify();

        createShortUrlWith(loginToken()).andExpect(status().isCreated());
    }

    @Test
    void loginRejectsWrongPasswordAndUnknownEmail() throws Exception {
        registerAndVerify();

        login(email, "incorrecta123")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpStatus").value(404));
        login("nadie-" + email, PASSWORD).andExpect(status().isNotFound());
    }

    @Test
    void loginRejectsMissingFields() throws Exception {
        mockMvc.perform(post("/users/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.httpStatus").value(400));
    }

    @Test
    void newLoginInvalidatesPreviousTokens() throws Exception {
        registerAndVerify();
        String first = loginToken();
        createShortUrlWith(first).andExpect(status().isCreated());

        String second = loginToken();

        createShortUrlWith(first).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/shortener/abcdef").header(HttpHeaders.AUTHORIZATION, "Bearer " + first))
                .andExpect(status().isUnauthorized());
        createShortUrlWith(second).andExpect(status().isCreated());
    }

    @Test
    void failedLoginDoesNotInvalidateTheCurrentToken() throws Exception {
        registerAndVerify();
        String token = loginToken();

        login(email, "incorrecta123").andExpect(status().isNotFound());

        createShortUrlWith(token).andExpect(status().isCreated());
    }

    @Test
    void tokensOfOtherUsersAreNotAffectedByMyLogin() throws Exception {
        registerAndVerify();
        String mine = loginToken();
        var otherEmail = email;
        email = "otro-" + UUID.randomUUID() + "@example.com";
        registerAndVerify();
        String other = loginToken();

        loginToken(); // el segundo usuario vuelve a hacer login

        createShortUrlWith(mine).andExpect(status().isCreated());
        createShortUrlWith(other).andExpect(status().isUnauthorized());
        assertFalse(otherEmail.equals(email));
    }
}
