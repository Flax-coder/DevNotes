package it.aulab.chronicles.controllers.api;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.dtos.api.UserApiDto;
import it.aulab.chronicles.services.UserService;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUsersRestController {

    private final UserService userService;

    public AdminUsersRestController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserApiDto> index() {
        return userService.getAllUsersApi();
    }

    @PutMapping("/{id}/roles")
    public UserApiDto updateRoles(@PathVariable Long id, @RequestBody Map<String, List<String>> body) {
        List<String> roles = body.getOrDefault("roles", List.of());
        return userService.updateUserRoles(id, roles);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}
