package com.proyectos.shortener.controllers;

import com.proyectos.shortener.entities.dto.LoginRequestDTO;
import com.proyectos.shortener.entities.dto.NewUserDTO;
import com.proyectos.shortener.entities.dto.ServiceError;
import com.proyectos.shortener.entities.dto.UserDTO;
import com.proyectos.shortener.entities.dto.VerifyUserDTO;
import com.proyectos.shortener.services.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "Usuarios", description = "Operaciones permitidas para los usuarios")
public class UserController {

    private final UserService userService;

    @Operation(summary = "Pre-registro",
            description = "Primer paso del registro. Valida los datos y envía un código de 6 dígitos al email " +
                    "indicado. El usuario NO queda creado hasta que se verifique el código con " +
                    "POST /users/register/verify. El código caduca a los 15 minutos y solo se puede pedir uno " +
                    "nuevo cada minuto para el mismo email. Si el email ya tiene un pre-registro pendiente, " +
                    "los nuevos datos y el nuevo código sustituyen a los anteriores.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "202",
                    description = "Datos aceptados y código de verificación enviado al email"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Algún dato no es válido (email mal formado, contraseña demasiado corta...)",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Ya existe un usuario registrado con este email",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Ya se envió un código a este email hace menos de un minuto",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "No se pudo enviar el email con el código",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            )
    })
    // Indica a nivel de Swagger que este endpoint no requiere autenticación
    @SecurityRequirements
    @PostMapping("/register")
    public ResponseEntity<Void> preRegister(@Valid @RequestBody NewUserDTO newUserData) {
        userService.preRegisterUser(newUserData);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Completar registro",
            description = "Segundo paso del registro. Recibe el email y el código de 6 dígitos que llegó por " +
                    "correo y, si coincide y no ha caducado, crea el usuario definitivo. Tras 5 códigos " +
                    "incorrectos el pre-registro se descarta y hay que empezar de nuevo.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Email verificado y usuario creado correctamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "El código es incorrecto o no tiene el formato de 6 dígitos",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No hay ningún pre-registro pendiente para ese email",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Ya existe un usuario registrado con este email",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "410",
                    description = "El código ha caducado",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Se superó el número de intentos fallidos; el pre-registro se ha descartado",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            )
    })
    @SecurityRequirements
    @PostMapping("/register/verify")
    public ResponseEntity<UserDTO> completeRegistration(@Valid @RequestBody VerifyUserDTO verifyUserData) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.completeRegistration(verifyUserData));
    }

    @Operation(summary = "Login",
            description = "Verifica si un usuario existe en la base de datos y si su contraseña " +
                    "coincide con la enviada. Si el email no existe o la contraseña no coincide devolverá " +
                    "un 404. Si todo sale bien devolverá un token JWT que contiene el id del usuario " +
                    "logueado. Cada login invalida los tokens anteriores del usuario aunque no hayan " +
                    "caducado, por lo que solo el último token emitido es válido.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Usuario logueado. El cuerpo es el token JWT en texto plano",
                    content = @Content(
                            mediaType = MediaType.TEXT_PLAIN_VALUE,
                            schema = @Schema(implementation = String.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Falta el email o la contraseña",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No se encontró ningún usuario con ese email o la contraseña es incorrecta",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ServiceError.class)
                    )
            )
    })
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<String> login(@Valid @RequestBody LoginRequestDTO loginRequestDTO) {
        return ResponseEntity.ok(userService.login(loginRequestDTO));
    }

}
