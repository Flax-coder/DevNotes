package it.aulab.chronicles.services;

import java.util.List;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.aulab.chronicles.dtos.UserDto;
import it.aulab.chronicles.dtos.api.UserApiDto;
import it.aulab.chronicles.models.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface UserService {
    void saveUser(UserDto userDto, RedirectAttributes redirectAttributes, HttpServletRequest httpServletRequest, HttpServletResponse response);
    User findUserByEmail(String email);
    User find(Long id);
    public List<UserApiDto> getAllUsersApi();
    public UserApiDto updateUserRoles(Long userId, List<String> roles);
    public void deleteUser(Long userId);
}
