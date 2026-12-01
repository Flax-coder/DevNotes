package it.aulab.chronicles.services;

import java.util.List;

import it.aulab.chronicles.dtos.api.UserApiDto;

public interface UserService {

  List<UserApiDto> getAllUsersApi();

  UserApiDto updateUserRoles(Long userId, List<String> roles);

  void deleteUser(Long userId);
}
