package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import it.aulab.chronicles.config.JwtService;
import it.aulab.chronicles.services.CustomUserDetails;

@RestController
public class AuthRestController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthRestController(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @GetMapping("/api/auth/me")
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

    // DTO semplice per il login
    public static class LoginRequest {
        public String email;
        public String password;
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest body) {

        if (body == null || body.email == null || body.password == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Email e password richieste"));
        }

        // 1) Autentica con Spring Security
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(body.email, body.password)
        );

        // 2) Principal = il tuo CustomUserDetails (se il tuo UserDetailsService lo restituisce)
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

        // 3) Token JWT
        String token = jwtService.generateToken(userDetails);

        // 4) Ruoli
        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        // 5) Risposta per Angular
        return ResponseEntity.ok(Map.of(
                "token", token,
                "roles", roles,
                "email", userDetails.getUsername(),
                "fullname", userDetails.getFullname(),
                "id", userDetails.getId()
        ));
    }

    @PostMapping("/api/auth/logout")
    public Map<String, Object> logout() {
        return Map.of("ok", true);
    }
}

