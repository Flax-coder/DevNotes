package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.dtos.api.UpdateMeRequest;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.UserRepository;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users/me")
public class UserMeRestController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserMeRestController(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public ResponseEntity<?> me(Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        User u = userRepository.findByEmail(principal.getName());
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

        List<String> roles = u.getRoles().stream().map(r -> r.getName()).toList();

        return ResponseEntity.ok(Map.of(
            "id", u.getId(),
            "username", u.getUsername(),
            "email", u.getEmail(),
            "roles", roles
        ));
    }

    @PutMapping
    public ResponseEntity<?> update(@Valid @RequestBody UpdateMeRequest dto, Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        User u = userRepository.findByEmail(principal.getName());
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

        // se l'email cambia, verifica che non sia già presa
        if (!u.getEmail().equalsIgnoreCase(dto.email) && userRepository.existsByEmail(dto.email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "Email già registrata"));
        }

        u.setUsername(dto.username);
        u.setEmail(dto.email);

        // password opzionale
        if (dto.password != null && !dto.password.isBlank()) {
            u.setPassword(passwordEncoder.encode(dto.password));
        }

        userRepository.save(u);

        return ResponseEntity.ok(Map.of("ok", true));
    }

    @DeleteMapping
    public ResponseEntity<?> delete(Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        User u = userRepository.findByEmail(principal.getName());
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

        userRepository.delete(u);
        return ResponseEntity.noContent().build();
    }
}
