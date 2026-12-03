package io.github.flaxcoder.devnotes.services;

import java.util.List;

import io.github.flaxcoder.devnotes.dtos.api.UserApiDto;

public interface UserService {

  List<UserApiDto> getAllUsersApi();

  UserApiDto updateUserRoles(Long userId, List<String> roles);

  void deleteUser(Long userId);
}
