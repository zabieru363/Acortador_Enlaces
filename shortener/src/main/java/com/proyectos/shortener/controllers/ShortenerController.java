package com.proyectos.shortener.controllers;

import com.proyectos.shortener.entities.dto.ServiceError;
import com.proyectos.shortener.entities.dto.ShortenedURLDTO;
import com.proyectos.shortener.security.JwtService;
import com.proyectos.shortener.services.ShortenerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.net.URI;

@RestController
@RequestMapping("/shortener")
@RequiredArgsConstructor
@Tag(name = "Acortador", description = "Operaciones permitidas para el acortador")
public class ShortenerController {

    private final ShortenerService shortenerService;

    @Operation(summary = "Crear nueva URL corta",
            description = "Acorta una URL pasada cómo parámetro y guarda en base de datos" +
            " la URL corta asociada a la URL original.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "401",
                    description = "Falta el token JWT, no es válido o ha caducado",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "201",
                    description = "URL acortada creada con éxito",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ShortenedURLDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "La URL enviada no es una URL http o https bien formada",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            )
    })
    @PostMapping
    public ResponseEntity<ShortenedURLDTO> shortenURL(
            @Parameter(description = "La URL original a acortar", example = "https://www.riotgames.com/es")
            @RequestParam("url") String url,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        ShortenedURLDTO shortenedURL = shortenerService
                .shortenURL(url, JwtService.getUserId(jwt));
        return ResponseEntity.created(URI.create(shortenedURL.shortedUrl()))
                .body(shortenedURL);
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
    @SecurityRequirements // Pública: no requiere token
    @GetMapping("/{urlCode}")
    public ResponseEntity<Void> redirectURL(
            @Parameter(description = "El código asociado a URL original", example = "shA238")
            @PathVariable("urlCode") String urlCode) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(shortenerService.redirectURL(urlCode)))
                .build();
    }

    @Operation(summary = "ELiminar URL",
            description = "Elimina una URL corta de la base de datos a través del código asociado a esta." +
                    "Si no existe devolverá un 404.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "401",
                    description = "Falta el token JWT, no es válido o ha caducado",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "200",
                    description = "Se encontró la URL por código y se eliminó correctamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ShortenedURLDTO.class)
                    )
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
    @DeleteMapping("/{urlCode}")
    public ResponseEntity<ShortenedURLDTO> deleteUrl(
            @Parameter(description = "El código asociado a URL original", example = "shA238")
            @PathVariable("urlCode") String urlCode,
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(shortenerService.deleteUrl(urlCode, JwtService.getUserId(jwt)));
    }

}
