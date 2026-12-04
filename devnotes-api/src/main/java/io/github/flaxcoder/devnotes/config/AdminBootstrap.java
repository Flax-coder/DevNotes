package io.github.flaxcoder.devnotes.config;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import io.github.flaxcoder.devnotes.models.Role;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.RoleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.AccountService;

/**
 * Primo amministratore di un ambiente nuovo (Docker Compose, Kubernetes).
 *
 * Le credenziali arrivano da variabili d'ambiente (ADMIN_EMAIL, ADMIN_PASSWORD), mai dal codice
 * o da una migrazione: così la password non finisce nel repository.
 * Agisce solo se nel database non c'è ancora nessun ROLE_ADMIN; dopo il primo avvio non fa più nulla,
 * quindi cambiare la password dall'app non viene sovrascritto ai riavvii successivi.
 * Se l'email appartiene già a un utente registrato, gli aggiunge il ruolo invece di crearne uno nuovo.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    static final String ADMIN_ROLE = "ROLE_ADMIN";
    static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccountService accountService;
    private final String email;
    private final String password;
    private final String username;

    public AdminBootstrap(UserRepository userRepository, RoleRepository roleRepository,
            PasswordEncoder passwordEncoder, AccountService accountService,
            @Value("${app.admin.email:}") String email,
            @Value("${app.admin.password:}") String password,
            @Value("${app.admin.username:Admin}") String username) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.accountService = accountService;
        this.email = email == null ? "" : email.trim();
        this.password = password == null ? "" : password;
        this.username = username == null || username.isBlank() ? "Admin" : username.trim();
    }

    /**
     * Niente @Transactional: ogni save ha la sua transazione, così il conflitto sull'email
     * (due repliche che partono insieme) si può intercettare qui invece di far fallire l'avvio.
     */
    @Override
    public void run(ApplicationArguments args) {
        try {
            createAdminIfMissing();
        } catch (DataIntegrityViolationException e) {
            log.info("Amministratore creato nel frattempo da un'altra istanza: niente da fare");
        }
    }

    private void createAdminIfMissing() {
        if (email.isEmpty() || password.isEmpty()) {
            return; // non configurato: comportamento normale in sviluppo
        }
        if (userRepository.countByRoles_Name(ADMIN_ROLE) > 0) {
            log.debug("Esiste già un amministratore: ADMIN_EMAIL/ADMIN_PASSWORD ignorati");
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            log.warn("ADMIN_PASSWORD troppo corta (minimo {} caratteri): amministratore non creato", MIN_PASSWORD_LENGTH);
            return;
        }
        Role adminRole = roleRepository.findByName(ADMIN_ROLE);
        if (adminRole == null) {
            log.error("Ruolo {} assente nel database: amministratore non creato", ADMIN_ROLE);
            return;
        }

        User existing = userRepository.findByEmail(email);
        if (existing != null) {
            existing.getRoles().add(adminRole);
            userRepository.save(existing);
            log.info("Ruolo amministratore assegnato all'utente esistente {}", email);
            return;
        }

        User admin = new User();
        admin.setUsername(username);
        admin.setHandle(accountService.handleForNewUser(null, username));
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setEmailVerifiedAt(java.time.Instant.now());   // l'email la sceglie chi installa
        admin.setRoles(new ArrayList<>(List.of(adminRole)));
        userRepository.save(admin);
        log.info("Creato l'amministratore {} (@{})", email, admin.getHandle());
    }
}
