package io.github.flaxcoder.devnotes.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import io.github.flaxcoder.devnotes.models.Role;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.RoleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.AccountService;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapTest {

    @Mock UserRepository userRepository;
    @Mock RoleRepository roleRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AccountService accountService;

    private AdminBootstrap bootstrap(String email, String password) {
        return new AdminBootstrap(userRepository, roleRepository, passwordEncoder, accountService,
                email, password, "Admin");
    }

    private Role adminRole() {
        Role role = new Role();
        role.setName("ROLE_ADMIN");
        return role;
    }

    @Test
    void senzaCredenzialiNonFaNulla() {
        bootstrap("", "").run(null);
        verifyNoInteractions(userRepository, roleRepository);
    }

    @Test
    void seEsisteGiaUnAdminNonFaNulla() {
        when(userRepository.countByRoles_Name("ROLE_ADMIN")).thenReturn(1L);

        bootstrap("admin@test.dev", "password-lunga").run(null);

        verify(userRepository, never()).save(any());
    }

    @Test
    void passwordTroppoCortaNonCreaNulla() {
        bootstrap("admin@test.dev", "corta").run(null);
        verify(userRepository, never()).save(any());
    }

    @Test
    void creaLAdminConPasswordCifrata() {
        when(roleRepository.findByName("ROLE_ADMIN")).thenReturn(adminRole());
        when(accountService.handleForNewUser(null, "Admin")).thenReturn("admin");
        when(passwordEncoder.encode("password-lunga")).thenReturn("{hash}");

        bootstrap("admin@test.dev", "password-lunga").run(null);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        User admin = saved.getValue();
        assertEquals("admin@test.dev", admin.getEmail());
        assertEquals("admin", admin.getHandle());
        assertEquals("{hash}", admin.getPassword());
        assertTrue(admin.getRoles().stream().anyMatch(r -> "ROLE_ADMIN".equals(r.getName())));
    }

    @Test
    void dueReplicheInsiemeNonFannoFallireLAvvio() {
        when(roleRepository.findByName("ROLE_ADMIN")).thenReturn(adminRole());
        when(accountService.handleForNewUser(null, "Admin")).thenReturn("admin_dev");
        when(userRepository.save(any())).thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        assertDoesNotThrow(() -> bootstrap("admin@test.dev", "password-lunga").run(null));
    }

    @Test
    void promuoveUnUtenteGiaRegistrato() {
        User existing = new User();
        existing.setEmail("admin@test.dev");
        existing.setRoles(new ArrayList<>());
        when(roleRepository.findByName("ROLE_ADMIN")).thenReturn(adminRole());
        when(userRepository.findByEmail("admin@test.dev")).thenReturn(existing);

        bootstrap("admin@test.dev", "password-lunga").run(null);

        verify(userRepository).save(existing);
        verify(passwordEncoder, never()).encode(any());
        assertEquals(1, existing.getRoles().size());
    }
}
