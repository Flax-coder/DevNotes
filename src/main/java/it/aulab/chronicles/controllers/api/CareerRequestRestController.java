package it.aulab.chronicles.controllers.api;

import java.security.Principal;

import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.models.CareerRequest;
import it.aulab.chronicles.models.Role;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.RoleRepository;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.services.CareerRequestService;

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

    public static record CreateCareerRequestDto(String roleName, String body) {}

    @PostMapping
    public void create(@RequestBody CreateCareerRequestDto dto, Principal principal) {
        User user = userRepository.findByEmail(principal.getName());
        if (user == null) throw new RuntimeException("User not found");

        String raw = dto.roleName().trim().toUpperCase();
        if ("ADMIN".equals(raw) || "ROLE_ADMIN".equals(raw)) {
            throw new RuntimeException("Non puoi richiedere il ruolo ADMIN");
        }

        String dbRoleName = raw.startsWith("ROLE_") ? raw : "ROLE_" + raw;

        Role role = roleRepository.findByName(dbRoleName);
        if (role == null) throw new RuntimeException("Role not found: " + dbRoleName);

        CareerRequest req = new CareerRequest();
        req.setRole(role);
        req.setBody(dto.body());
        req.setIsChecked(false);

        careerRequestService.save(req, user);
    }
}
