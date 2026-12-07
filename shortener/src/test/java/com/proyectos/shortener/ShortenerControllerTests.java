package com.proyectos.shortener;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class ShortenerControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.riotgames.com/es",
            "HTTP://example.com",
            "http://localhost:8080/a?b=c&d=%20#e",
            "http://192.168.1.1/ruta"
    })
    void shortensAndRedirectsValidUrls(String url) throws Exception {
        var body = mockMvc.perform(post("/shortener").param("url", url))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(body, "$.urlCode");
        String shortUrl = JsonPath.read(body, "$.shortedUrl");

        assertTrue(shortUrl.endsWith("/shortener/" + code));
        mockMvc.perform(get(shortUrl))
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
        mockMvc.perform(post("/shortener").param("url", url))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.httpStatus").value(400));
    }

    @Test
    void checksUrlLength() throws Exception {
        var prefix = "https://example.com/";

        mockMvc.perform(post("/shortener").param("url", prefix + "a".repeat(2048 - prefix.length())))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/shortener").param("url", prefix + "a".repeat(2049 - prefix.length())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generatesDistinctSixCharacterCodes() throws Exception {
        var codes = new java.util.HashSet<String>();

        for (var i = 0; i < 5; i++) {
            var body = mockMvc.perform(post("/shortener").param("url", "https://example.com/" + i))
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
        mockMvc.perform(get("/shortener/zzzzzz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpStatus").value(404));
    }

    @Test
    void deletesShortenedUrl() throws Exception {
        var url = "https://example.com/borrar";
        var body = mockMvc.perform(post("/shortener").param("url", url))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(body, "$.id");
        String code = JsonPath.read(body, "$.urlCode");
        String shortUrl = JsonPath.read(body, "$.shortedUrl");

        mockMvc.perform(delete("/shortener/" + code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.originalUrl").value(url))
                .andExpect(jsonPath("$.shortedUrl").value(shortUrl))
                .andExpect(jsonPath("$.urlCode").value(code));

        // Tras borrarla, ni redirige ni se puede borrar de nuevo
        mockMvc.perform(get("/shortener/" + code))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/shortener/" + code))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.httpStatus").value(404));
    }

    @Test
    void deletesOnlyTheRequestedUrl() throws Exception {
        var first = mockMvc.perform(post("/shortener").param("url", "https://example.com/uno"))
                .andReturn().getResponse().getContentAsString();
        var second = mockMvc.perform(post("/shortener").param("url", "https://example.com/dos"))
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(delete("/shortener/" + JsonPath.read(first, "$.urlCode")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/shortener/" + JsonPath.read(second, "$.urlCode")))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("https://example.com/dos"));
    }

    @Test
    void returnsNotFoundWhenDeletingUnknownCode() throws Exception {
        mockMvc.perform(delete("/shortener/zzzzzz"))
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
