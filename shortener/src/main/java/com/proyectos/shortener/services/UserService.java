package com.proyectos.shortener.services;

import com.proyectos.shortener.entities.dto.LoginRequestDTO;
import com.proyectos.shortener.entities.dto.NewUserDTO;
import com.proyectos.shortener.entities.dto.UserDTO;
import com.proyectos.shortener.entities.dto.VerifyUserDTO;
import org.springframework.stereotype.Service;

@Service
public interface UserService {
    void preRegisterUser(NewUserDTO newUserData);
    UserDTO completeRegistration(VerifyUserDTO verifyUserData);
    String login(LoginRequestDTO loginRequestData);
}
