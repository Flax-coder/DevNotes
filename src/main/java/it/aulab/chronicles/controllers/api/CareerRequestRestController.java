package it.aulab.chronicles.controllers.api;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.models.CareerRequest;
import it.aulab.chronicles.models.Role;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.RoleRepository;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.services.CareerRequestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/career-requests")
public class CareerRequestRestController {

    private final CareerRequestService careerRequestService;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public CareerRequestRestController(
            CareerRequestService careerRequestService,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.careerRequestService = careerRequestService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    public static record CreateCareerRequestDto(
            @NotBlank(message = "Scegli il ruolo da richiedere") String roleName,
            @NotBlank(message = "Scrivi una motivazione")
            @Size(max = 1000, message = "Massimo 1000 caratteri") String body
    ) {}

    @PostMapping
    public void create(@Valid @RequestBody CreateCareerRequestDto dto, Principal principal) {
        User user = userRepository.findByEmail(principal.getName());
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);

        String raw = dto.roleName().trim().toUpperCase();
        if ("ADMIN".equals(raw) || "ROLE_ADMIN".equals(raw)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Non puoi richiedere il ruolo ADMIN");
        }

        String dbRoleName = raw.startsWith("ROLE_") ? raw : "ROLE_" + raw;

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
