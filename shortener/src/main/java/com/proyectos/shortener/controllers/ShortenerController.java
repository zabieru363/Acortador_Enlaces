package com.proyectos.shortener.controllers;

import com.proyectos.shortener.entities.dto.ServiceError;
import com.proyectos.shortener.entities.dto.ShortenedURLDTO;
import com.proyectos.shortener.services.ShortenerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;

@RestController
@RequestMapping(value = "/shortener")
@RequiredArgsConstructor
@Tag(name = "Acortador", description = "Operaciones permitidas para el acortador")
public class ShortenerController {

    private final ShortenerService shortenerService;

    @Operation(summary = "Crear nueva URL corta",
            description = "Acorta una URL pasada cómo parámetro y guarda en base de datos" +
            " la URL corta asociada a la URL original.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "URL acortada creada con éxito",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ShortenedURLDTO.class)
                    )
            )
    })
    @PostMapping
    public ResponseEntity<ShortenedURLDTO> shortenURL(
            @Parameter(description = "La URL original a acortar", example = "https://www.riotgames.com/es")
            @RequestParam("url") String url) {
        ShortenedURLDTO shortenedURL = shortenerService.shortenURL(url);

        URI location = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/shortener")
                .queryParam("urlCode", shortenedURL.urlCode())
                .build().toUri();

        return ResponseEntity.created(location).body(shortenedURL);
    }

    @Operation(summary = "Redireccionar URL",
            description = "Recibe un código asociado a una URL original y si encuentra una URL asociada " +
                    "el servidor redireccionará a la URL original asociada.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "302",
                    description = "Se encontró una URL asociada al código y se redirecciona a la URL original"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "El código que se envió no está asociado a ninguna URL",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            )
    })
    @GetMapping
    public ResponseEntity<Void> redirectURL(
            @Parameter(description = "El código asociado a URL original", example = "shA238")
            @RequestParam("urlCode") String urlCode) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(shortenerService.redirectURL(urlCode)))
                .build();
    }

}
