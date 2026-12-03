package io.github.flaxcoder.devnotes.services;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.UserApiDto;
import io.github.flaxcoder.devnotes.models.Role;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.RoleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;

@Service
public class UserServiceImpl implements UserService {

  private final UserRepository userRepository;
  private final RoleRepository roleRepository;
  private final AccountService accountService;

  public UserServiceImpl(UserRepository userRepository,
                         RoleRepository roleRepository,
                         AccountService accountService) {
    this.userRepository = userRepository;
    this.roleRepository = roleRepository;
    this.accountService = accountService;
  }

  private String currentUserEmail() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || auth.getName() == null) return null;
    return auth.getName();
  }

  private boolean isSelfUser(User user) {
    String me = currentUserEmail();
    return me != null && me.equalsIgnoreCase(user.getEmail());
  }

  private UserApiDto toApiDto(User user) {
    List<String> roles = user.getRoles().stream()
        .map(Role::getName)
        .map(rn -> rn.startsWith("ROLE_") ? rn.substring(5) : rn)
        .collect(Collectors.toList());
    
    long articlesCount = 0L;
    long reactionsReceivedCount = 0L;
    long commentsReceivedCount = 0L;

    return new UserApiDto(
        user.getId(),
        user.getUsername() != null ? user.getUsername() : user.getEmail(),
        user.getEmail(),
        roles,
        user.getBio(),
        user.getAvatarUrl(),
        user.getRoleTitle(),
        user.getGithubUrl(),
        user.getLinkedinUrl(),
        user.getPortfolioUrl(),
        articlesCount,
        reactionsReceivedCount,
        commentsReceivedCount
    );
  }

  @Override
  public List<UserApiDto> getAllUsersApi() {
    return userRepository.findAll().stream()
        .map(this::toApiDto)
        .collect(Collectors.toList());
  }

  @Transactional
  @Override
  public UserApiDto updateUserRoles(Long userId, List<String> roles) {

    User user = userRepository.findById(userId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utente non trovato"));

    List<String> normalized = (roles == null ? List.<String>of() : roles).stream()
        .map(String::trim)
        .filter(s -> !s.isBlank())
        .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
        .toList();

    boolean wantsAdmin = normalized.stream().anyMatch(r -> r.equalsIgnoreCase("ROLE_ADMIN"));
    boolean currentlyAdmin = user.getRoles().stream()
        .anyMatch(r -> "ROLE_ADMIN".equalsIgnoreCase(r.getName()));

    if (isSelfUser(user) && currentlyAdmin && !wantsAdmin) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Non puoi rimuovere il ruolo ADMIN a te stesso.");
    }

    if (currentlyAdmin && !wantsAdmin) {
      long admins = userRepository.countByRoles_Name("ROLE_ADMIN");
      if (admins <= 1) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Impossibile: questo è l'ultimo ADMIN.");
      }
    }

    List<Role> roleEntities = new ArrayList<>();
    for (String roleName : normalized) {
      Role role = roleRepository.findByName(roleName);
      if (role == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ruolo inesistente: " + roleName);
      }
      roleEntities.add(role);
    }

    user.setRoles(roleEntities);
    userRepository.save(user);

    return toApiDto(user);
  }

  @Transactional
  @Override
  public void deleteUser(Long userId) {

    User user = userRepository.findById(userId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utente non trovato"));

    if (isSelfUser(user)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Non puoi eliminare il tuo utente.");
    }

    boolean isAdmin = user.getRoles().stream()
        .anyMatch(r -> "ROLE_ADMIN".equalsIgnoreCase(r.getName()));

    if (isAdmin) {
      long admins = userRepository.countByRoles_Name("ROLE_ADMIN");
      if (admins <= 1) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Impossibile: questo è l'ultimo ADMIN.");
      }
    }

    // Articoli, commenti, like e richieste dell'utente bloccherebbero la delete (chiavi esterne).
    accountService.deleteUserAndContent(user);
  }
}
