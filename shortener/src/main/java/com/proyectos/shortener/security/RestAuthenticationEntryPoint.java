package com.proyectos.shortener.security;

import com.proyectos.shortener.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

// Los 401 de Spring Security se producen en un filtro, antes de llegar a ningún controlador, así que
// CustomExceptionHandler no los vería. Aquí se convierten en un ServiceException y se resuelven con ese mismo
// handler, de modo que la respuesta tiene el mismo formato (ServiceError) que el resto de errores
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    public static final String MESSAGE = "Se requiere un usuario autenticado para acceder a este recurso";

    private final HandlerExceptionResolver resolver;

    // Mantiene la cabecera WWW-Authenticate: Bearer que exige el estándar para las respuestas 401
    private final BearerTokenAuthenticationEntryPoint bearerEntryPoint = new BearerTokenAuthenticationEntryPoint();

    public RestAuthenticationEntryPoint(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) {
        bearerEntryPoint.commence(request, response, authException);
        resolver.resolveException(request, response, null,
                new ServiceException(MESSAGE, HttpStatus.UNAUTHORIZED));
    }

}
