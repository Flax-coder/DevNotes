package io.github.flaxcoder.devnotes.controllers.api;

import io.github.flaxcoder.devnotes.services.ContentLimits;
import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.models.CareerRequest;
import io.github.flaxcoder.devnotes.models.Role;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.RoleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.CareerRequestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/career-requests")
public class CareerRequestRestController {

    private final ContentLimits contentLimits;
    private final CareerRequestService careerRequestService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public CareerRequestRestController(
            CareerRequestService careerRequestService,
            UserRepository userRepository,
            RoleRepository roleRepository,
            ContentLimits contentLimits
    ) {
        this.contentLimits = contentLimits;
        this.careerRequestService = careerRequestService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    private static final String REQUESTABLE_ROLE = "ROLE_MODERATOR";

    public static record CreateCareerRequestDto(
            @NotBlank(message = "Scegli il ruolo da richiedere") String roleName,
            @NotBlank(message = "Scrivi una motivazione")
            @Size(max = 1000, message = "Massimo 1000 caratteri") String body
    ) {}

    @PostMapping
    public void create(@Valid @RequestBody CreateCareerRequestDto dto, Principal principal) {
        User user = userRepository.findByEmail(principal.getName());
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        contentLimits.check(principal, ContentLimits.Action.CAREER_REQUEST);

        String raw = dto.roleName().trim().toUpperCase();
        String dbRoleName = raw.startsWith("ROLE_") ? raw : "ROLE_" + raw;

        // Nel modello social pubblicano tutti: l'unico ruolo che si può chiedere è moderatore.
        if (!REQUESTABLE_ROLE.equals(dbRoleName)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Puoi candidarti solo come moderatore");
        }

        boolean alreadyModerator = user.getRoles().stream()
                .anyMatch(r -> REQUESTABLE_ROLE.equals(r.getName()) || "ROLE_ADMIN".equals(r.getName()));
        if (alreadyModerator) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hai già i permessi di moderazione");
        }

        Role role = roleRepository.findByName(dbRoleName);
        if (role == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ruolo inesistente: " + dbRoleName);
        }

        CareerRequest req = new CareerRequest();
        req.setRole(role);
        req.setBody(dto.body());
        req.setIsChecked(false);

        careerRequestService.save(req, user);
    }
}
