package com.proyectos.shortener;

import com.jayway.jsonpath.JsonPath;
import com.proyectos.shortener.entities.User;
import com.proyectos.shortener.repositories.ShortenerRepository;
import com.proyectos.shortener.repositories.UserRepository;
import com.proyectos.shortener.security.JwtService;
import com.proyectos.shortener.security.RestAuthenticationEntryPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class ShortenerControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ShortenerRepository shortenerRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtEncoder jwtEncoder;

    private User user;
    private RequestPostProcessor auth;

    @BeforeEach
    void createAuthenticatedUser() {
        user = createUser("usuario");
        auth = bearer(tokenFor(user));
    }

    private User createUser(String name) {
        var newUser = new User();
        newUser.setEmail(name + "-" + UUID.randomUUID() + "@test.com");
        newUser.setUsername(name);
        newUser.setPassword("hash");
        return userRepository.save(newUser);
    }

    // Igual que el login: renueva el id del token activo del usuario y emite un JWT con él
    private String tokenFor(User someUser) {
        someUser.setCurrentTokenId(UUID.randomUUID().toString());
        userRepository.save(someUser);
        return jwtService.generateToken(someUser);
    }

    private static RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
    }

    private String createShortUrl(String url, RequestPostProcessor who) throws Exception {
        var body = mockMvc.perform(post("/shortener").param("url", url).with(who))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.urlCode");
    }

    // ---------- autenticación ----------

    @Test
    void createAndDeleteRequireToken() throws Exception {
        mockMvc.perform(post("/shortener").param("url", "https://example.com"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/shortener/abcdef")).andExpect(status().isUnauthorized());
    }

    @Test
    void unauthorizedResponsesUseTheProjectErrorFormat() throws Exception {
        mockMvc.perform(post("/shortener").param("url", "https://example.com"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
                .andExpect(jsonPath("$.message").value(RestAuthenticationEntryPoint.MESSAGE))
                .andExpect(jsonPath("$.httpStatus").value(401))
                .andExpect(jsonPath("$.dateTime").isNotEmpty());
    }

    @Test
    void invalidTokensAlsoUseTheProjectErrorFormat() throws Exception {
        for (var token : new String[]{"no-soy-un-jwt", tokenFor(user) + "x"})
            mockMvc.perform(delete("/shortener/abcdef").with(bearer(token)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value(RestAuthenticationEntryPoint.MESSAGE))
                    .andExpect(jsonPath("$.httpStatus").value(401));
    }

    @Test
    void supersededAndExpiredTokensUseTheProjectErrorFormat() throws Exception {
        var oldToken = bearer(tokenFor(user));
        tokenFor(user); // un nuevo login invalida el anterior

        mockMvc.perform(post("/shortener").param("url", "https://example.com").with(oldToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(RestAuthenticationEntryPoint.MESSAGE));
    }

    @Test
    void redirectIsPublic() throws Exception {
        String code = createShortUrl("https://example.com/publica", auth);

        mockMvc.perform(get("/shortener/" + code))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("https://example.com/publica"));
        mockMvc.perform(get("/shortener/zzzzzz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpStatus").value(404));
    }

    @Test
    void rejectsMalformedToken() throws Exception {
        mockMvc.perform(delete("/shortener/abcdef").with(bearer("no-soy-un-jwt")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() throws Exception {
        var otherKey = new SecretKeySpec(new byte[32], "HmacSHA256");
        var otherEncoder = NimbusJwtEncoder.withSecretKey(otherKey).algorithm(MacAlgorithm.HS256).build();
        var claims = JwtClaimsSet.builder()
                .id(user.getCurrentTokenId())
                .subject(String.valueOf(user.getId()))
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        var token = otherEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mockMvc.perform(post("/shortener").param("url", "https://example.com").with(bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsTokenWithoutTokenId() throws Exception {
        var claims = JwtClaimsSet.builder()
                .subject(String.valueOf(user.getId()))
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        var token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mockMvc.perform(post("/shortener").param("url", "https://example.com").with(bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsSupersededToken() throws Exception {
        var oldToken = bearer(tokenFor(user));
        var newToken = bearer(tokenFor(user));

        mockMvc.perform(post("/shortener").param("url", "https://example.com").with(oldToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/shortener").param("url", "https://example.com").with(newToken))
                .andExpect(status().isCreated());
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        var claims = JwtClaimsSet.builder()
                .id(user.getCurrentTokenId())
                .subject(String.valueOf(user.getId()))
                .issuedAt(Instant.now().minusSeconds(7200))
                .expiresAt(Instant.now().minusSeconds(3600))
                .build();
        var token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        mockMvc.perform(post("/shortener").param("url", "https://example.com").with(bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsValidTokenOfNonExistentUser() throws Exception {
        var ghost = new User();
        ghost.setId(999_999L);
        ghost.setUsername("fantasma");
        ghost.setCurrentTokenId(UUID.randomUUID().toString());

        mockMvc.perform(post("/shortener").param("url", "https://example.com")
                        .with(bearer(jwtService.generateToken(ghost))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createdUrlBelongsToAuthenticatedUser() throws Exception {
        String code = createShortUrl("https://example.com/mia", auth);

        assertEquals(user.getId(), shortenerRepository.findByUrlCode(code).orElseThrow().getUser().getId());
    }

    @Test
    void otherUsersCanFollowButNotDeleteMyUrl() throws Exception {
        String code = createShortUrl("https://example.com/compartida", auth);
        var other = bearer(tokenFor(createUser("otro")));

        mockMvc.perform(get("/shortener/" + code).with(other))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("https://example.com/compartida"));
        mockMvc.perform(delete("/shortener/" + code).with(other))
                .andExpect(status().isNotFound());
        // Sigue existiendo para su dueño
        mockMvc.perform(get("/shortener/" + code).with(auth))
                .andExpect(status().isFound());
    }

    // ---------- funcionalidad ----------

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.riotgames.com/es",
            "HTTP://example.com",
            "http://localhost:8080/a?b=c&d=%20#e",
            "http://192.168.1.1/ruta"
    })
    void shortensAndRedirectsValidUrls(String url) throws Exception {
        var body = mockMvc.perform(post("/shortener").param("url", url).with(auth))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(body, "$.urlCode");
        String shortUrl = JsonPath.read(body, "$.shortedUrl");

        assertTrue(shortUrl.endsWith("/shortener/" + code));
        mockMvc.perform(get(shortUrl).with(auth))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(url));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "   ", "hola", "www.google.com", "ftp://example.com", "javascript:alert(1)",
            "http://", "https:///ruta", "http:example.com", "https://exa mple.com",
            "https://example.com/%zz", "https://example.com:99999"
    })
    void rejectsInvalidUrls(String url) throws Exception {
        mockMvc.perform(post("/shortener").param("url", url).with(auth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.httpStatus").value(400));
    }

    @Test
    void checksUrlLength() throws Exception {
        var prefix = "https://example.com/";

        mockMvc.perform(post("/shortener").param("url", prefix + "a".repeat(2048 - prefix.length())).with(auth))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/shortener").param("url", prefix + "a".repeat(2049 - prefix.length())).with(auth))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generatesDistinctSixCharacterCodes() throws Exception {
        var codes = new java.util.HashSet<String>();

        for (var i = 0; i < 5; i++) {
            var body = mockMvc.perform(post("/shortener").param("url", "https://example.com/" + i).with(auth))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            String code = JsonPath.read(body, "$.urlCode");
            assertTrue(code.matches("[a-zA-Z0-9]{6}"), code);
            codes.add(code);
        }

        assertEquals(5, codes.size());
    }

    @Test
    void returnsNotFoundForUnknownCode() throws Exception {
        mockMvc.perform(get("/shortener/zzzzzz").with(auth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpStatus").value(404));
    }

    @Test
    void deletesShortenedUrl() throws Exception {
        var url = "https://example.com/borrar";
        var body = mockMvc.perform(post("/shortener").param("url", url).with(auth))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(body, "$.id");
        String code = JsonPath.read(body, "$.urlCode");
        String shortUrl = JsonPath.read(body, "$.shortedUrl");

        mockMvc.perform(delete("/shortener/" + code).with(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.originalUrl").value(url))
                .andExpect(jsonPath("$.shortedUrl").value(shortUrl))
                .andExpect(jsonPath("$.urlCode").value(code));

        // Tras borrarla, ni redirige ni se puede borrar de nuevo
        mockMvc.perform(get("/shortener/" + code).with(auth))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/shortener/" + code).with(auth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpStatus").value(404));
    }

    @Test
    void deletesOnlyTheRequestedUrl() throws Exception {
        var first = mockMvc.perform(post("/shortener").param("url", "https://example.com/uno").with(auth))
                .andReturn().getResponse().getContentAsString();
        var second = mockMvc.perform(post("/shortener").param("url", "https://example.com/dos").with(auth))
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(delete("/shortener/" + JsonPath.read(first, "$.urlCode")).with(auth))
                .andExpect(status().isOk());
        mockMvc.perform(get("/shortener/" + JsonPath.read(second, "$.urlCode")).with(auth))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("https://example.com/dos"));
    }

    @Test
    void returnsNotFoundWhenDeletingUnknownCode() throws Exception {
        mockMvc.perform(delete("/shortener/zzzzzz").with(auth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpStatus").value(404))
                .andExpect(jsonPath("$.message").value("El código zzzzzz no está asociado a ninguna URL"));
    }

    @Test
    void keepsDocumentationAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isFound());
    }
}
