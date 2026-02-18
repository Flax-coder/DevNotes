package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthRestController {

    @GetMapping("/api/auth/me")
    public Map<String, Object> me(Authentication authentication, Principal principal) {

        if (authentication == null || !authentication.isAuthenticated() || principal == null) {
            // puoi anche scegliere di lanciare 401 da SecurityConfig invece che tornare questo JSON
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

    @PostMapping("/api/auth/login")
    public Map<String, Object> login() {
        return Map.of("ok", true);
    }

    @PostMapping("/api/auth/logout")
    public Map<String, Object> logout() {
        return Map.of("ok", true);
    }
}

