package com.proyectos.shortener.security;

import com.proyectos.shortener.ServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.servlet.HandlerExceptionResolver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RestAuthenticationEntryPointTests {

    @Mock
    private HandlerExceptionResolver resolver;

    @Test
    void mapsAuthenticationErrorsToUnauthorizedServiceException() {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();

        new RestAuthenticationEntryPoint(resolver)
                .commence(request, response, new InsufficientAuthenticationException("sin credenciales"));

        var exception = ArgumentCaptor.forClass(Exception.class);
        verify(resolver).resolveException(eq(request), eq(response), any(), exception.capture());
        var serviceException = (ServiceException) exception.getValue();
        assertEquals(HttpStatus.UNAUTHORIZED, serviceException.getStatus());
        assertEquals("Se requiere un usuario autenticado para acceder a este recurso",
                serviceException.getMessage());
    }

    @Test
    void doesNotLeakTheInternalCauseAndKeepsWwwAuthenticateHeader() {
        var response = new MockHttpServletResponse();

        new RestAuthenticationEntryPoint(resolver).commence(new MockHttpServletRequest(), response,
                new BadCredentialsException("detalle interno del fallo"));

        var exception = ArgumentCaptor.forClass(Exception.class);
        verify(resolver).resolveException(any(), any(), any(), exception.capture());
        assertTrue(!exception.getValue().getMessage().contains("detalle interno"));
        assertTrue(response.getHeader(HttpHeaders.WWW_AUTHENTICATE).startsWith("Bearer"));
        assertNull(exception.getValue().getCause());
    }
}
