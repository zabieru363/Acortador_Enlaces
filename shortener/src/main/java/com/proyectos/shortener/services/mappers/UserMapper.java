package com.proyectos.shortener.services.mappers;

import com.proyectos.shortener.entities.User;
import com.proyectos.shortener.entities.dto.UserDTO;

public class UserMapper {

    private UserMapper() {}

    public static UserDTO fromUserEntityToUserDTO(User user) {
        return new UserDTO(
                user.getId(),
                user.getEmail(),
                user.getUsername()
        );
    }

}