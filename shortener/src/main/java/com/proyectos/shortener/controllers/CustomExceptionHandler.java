package com.proyectos.shortener.controllers;

import com.proyectos.shortener.ServiceException;
import com.proyectos.shortener.entities.dto.ServiceError;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import java.time.LocalDateTime;

@ControllerAdvice
@Hidden
public class CustomExceptionHandler {

    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<ServiceError> handleServiceError(ServiceException ex) {
        var error = new ServiceError(
                ex.getMessage(),
                ex.getStatus().value(),
                LocalDateTime.now()
        );

        return new ResponseEntity<>(error, ex.getStatus());
    }

}
