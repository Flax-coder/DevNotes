package it.aulab.chronicles.services;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import it.aulab.chronicles.dtos.UserDto;
import it.aulab.chronicles.dtos.api.UserApiDto;
import it.aulab.chronicles.models.Role;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.RoleRepository;
import it.aulab.chronicles.repositories.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private AuthenticationManager authenticationManager;

    private String currentUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) return null;
        return auth.getName(); // di solito è email/username in Spring Security
    }

    private boolean isSelfUser(User user) {
        String me = currentUserEmail();
        return me != null && me.equalsIgnoreCase(user.getEmail());
    }

    private boolean hasAdminRole(List<String> roles) {
        return roles.stream().anyMatch(r -> {
            String x = r.startsWith("ROLE_") ? r : "ROLE_" + r;
            return "ROLE_ADMIN".equalsIgnoreCase(x);
        });
    }

    private UserApiDto toApiDto(User user) {
        List<String> roles = user.getRoles().stream()
            .map(Role::getName)
            .map(rn -> rn.startsWith("ROLE_") ? rn.substring(5) : rn)
            .collect(Collectors.toList());

        return new UserApiDto(
            user.getId(),
            user.getUsername() != null ? user.getUsername() : user.getEmail(),
            user.getEmail(),
            roles
        );
    }

    @Override
    public void saveUser(UserDto userDto, RedirectAttributes redirectAttributes, HttpServletRequest request,
            HttpServletResponse response) {
        User user = new User();
        user.setUsername(userDto.getFirstName() + " " + userDto.getLastName());
        user.setEmail(userDto.getEmail());
        user.setPassword(passwordEncoder.encode(userDto.getPassword()));
        Role role = roleRepository.findByName("ROLE_USER");
        user.setRoles(List.of(role));
        userRepository.save(user);
        authenticateUserAndSetSession(user, userDto, request);
    }

    @Override
    public User findUserByEmail(String email) {
        return userRepository.findByEmail(email);
    }
    
    public void authenticateUserAndSetSession(User user, UserDto userDto, HttpServletRequest request) {
        try {
            CustomUserDetails userDetails = customUserDetailsService.loadUserByUsername(user.getEmail());

            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(userDetails.getUsername(), userDto.getPassword());

            Authentication authentication = authenticationManager.authenticate(authToken);

            SecurityContextHolder.getContext().setAuthentication(authentication);

            HttpSession session = request.getSession(true);
            session.setAttribute("SPRING_SECURITY_CONTEXT", SecurityContextHolder.getContext());
        } catch (AuthenticationException e) {
            e.printStackTrace();
        }
    }

    @Override
    public User find(Long id) {
        return userRepository.findById(id).get();
    }

    @Override
    public List<UserApiDto> getAllUsersApi() {
        return userRepository.findAll()
            .stream()
            .map(this::toApiDto)
            .collect(Collectors.toList());
    }

    @Transactional
    @Override
    public UserApiDto updateUserRoles(Long userId, List<String> roles) {

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        List<String> normalized = roles.stream()
            .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
            .toList();

        boolean wantsAdmin = normalized.stream().anyMatch(r -> r.equalsIgnoreCase("ROLE_ADMIN"));
        boolean currentlyAdmin = user.getRoles().stream()
            .anyMatch(r -> "ROLE_ADMIN".equalsIgnoreCase(r.getName()));

        if (isSelfUser(user) && currentlyAdmin && !wantsAdmin) {
            throw new RuntimeException("Non puoi rimuovere il ruolo ADMIN a te stesso.");
        }

        if (currentlyAdmin && !wantsAdmin) {
            long admins = userRepository.countByRoles_Name("ROLE_ADMIN");
            if (admins <= 1) {
                throw new RuntimeException("Impossibile: questo è l'ultimo ADMIN.");
            }
        }

        List<Role> roleEntities = new ArrayList<>(normalized.stream()
            .map(roleRepository::findByName)
            .toList());

        user.setRoles(roleEntities);
        userRepository.save(user);

        return toApiDto(user);
    }

    @Transactional
    @Override
    public void deleteUser(Long userId) {

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        if (isSelfUser(user)) {
            throw new RuntimeException("Non puoi eliminare il tuo utente.");
        }

        boolean isAdmin = user.getRoles().stream()
            .anyMatch(r -> "ROLE_ADMIN".equalsIgnoreCase(r.getName()));

        if (isAdmin) {
            long admins = userRepository.countByRoles_Name("ROLE_ADMIN");
            if (admins <= 1) {
                throw new RuntimeException("Impossibile: questo è l'ultimo ADMIN.");
            }
        }

        userRepository.delete(user);
    }
}
