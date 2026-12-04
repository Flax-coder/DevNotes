package io.github.flaxcoder.devnotes.controllers.api;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.config.JwtService;
import io.github.flaxcoder.devnotes.dtos.api.RegisterRequest;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.AccountService;
import io.github.flaxcoder.devnotes.services.CustomUserDetails;
import io.github.flaxcoder.devnotes.services.LoginProtection;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccountService accountService;
    private final LoginProtection loginProtection;

    public AuthRestController(AuthenticationManager authenticationManager,
                                JwtService jwtService,
                                UserRepository userRepository,
                                PasswordEncoder passwordEncoder,
                                AccountService accountService,
                                LoginProtection loginProtection) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.accountService = accountService;
        this.loginProtection = loginProtection;
    }

    @GetMapping("/me")
    public Map<String, Object> me(Authentication authentication, Principal principal) {

        if (authentication == null || !authentication.isAuthenticated() || principal == null) {
            return Map.of("authenticated", false);
        }

        var roles = authentication.getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        return Map.of(
                "authenticated", true,
                "username", principal.getName(),
                "roles", roles
        );
    }

    public static class LoginRequest {
        public String email;
        public String password;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest body, HttpServletRequest request) {

        if (body == null || body.email == null || body.password == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Email e password richieste"));
        }

        // Troppi errori recenti per questa email o da questo IP: 429 senza nemmeno guardare la password.
        String ip = request.getRemoteAddr();
        loginProtection.checkLogin(body.email, ip);

        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(body.email, body.password)
            );
        } catch (AuthenticationException e) {
            loginProtection.loginFailed(body.email, ip);
            throw e;
        }
        loginProtection.loginSucceeded(body.email);

        Object principal = auth.getPrincipal();
        if (!(principal instanceof CustomUserDetails userDetails)) {
            var roles = auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();

            String token = jwtService.generateToken((org.springframework.security.core.userdetails.UserDetails) principal);

            return ResponseEntity.ok(Map.of(
                    "token", token,
                    "roles", roles
            ));
        }

        String token = jwtService.generateToken(userDetails);

        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        // Handle e foto servono al frontend per il menu utente (link al profilo pubblico, avatar).
        User loggedUser = userRepository.findByEmail(userDetails.getUsername());

        return ResponseEntity.ok(Map.of(
                "token", token,
                "roles", roles,
                "email", userDetails.getUsername(),
                "fullname", userDetails.getFullname(),
                "id", userDetails.getId(),
                "handle", loggedUser != null ? loggedUser.getHandle() : "",
                "avatarUrl", loggedUser != null && loggedUser.getAvatarUrl() != null ? loggedUser.getAvatarUrl() : ""
        ));
    }

    @PostMapping("/register")
        public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest dto) {

        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email già registrata");
        }

        User u = new User();
        u.setUsername(dto.getUsername().trim());
        // Handle scelto (400/409 se non valido o già preso) oppure generato dal nome.
        u.setHandle(accountService.handleForNewUser(dto.getHandle(), dto.getUsername()));
        u.setEmail(dto.getEmail());
        u.setPassword(passwordEncoder.encode(dto.getPassword()));

        userRepository.save(u);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("ok", true));
    }

    @PostMapping("/logout")
    public Map<String, Object> logout() {
        return Map.of("ok", true);
    }
}

