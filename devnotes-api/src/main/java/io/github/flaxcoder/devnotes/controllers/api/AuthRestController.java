package io.github.flaxcoder.devnotes.controllers.api;

import java.security.Principal;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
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

import io.github.flaxcoder.devnotes.config.JwtService;
import io.github.flaxcoder.devnotes.dtos.api.RegisterRequest;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.AccountService;
import io.github.flaxcoder.devnotes.services.CustomUserDetails;
import io.github.flaxcoder.devnotes.services.EmailVerificationService;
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
    private final EmailVerificationService emailVerificationService;

    private static final Logger log = LoggerFactory.getLogger(AuthRestController.class);

    public AuthRestController(AuthenticationManager authenticationManager,
                                JwtService jwtService,
                                UserRepository userRepository,
                                PasswordEncoder passwordEncoder,
                                AccountService accountService,
                                LoginProtection loginProtection,
                                EmailVerificationService emailVerificationService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.accountService = accountService;
        this.loginProtection = loginProtection;
        this.emailVerificationService = emailVerificationService;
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

        // Password giusta ma email non ancora confermata: niente token. Lo si dice solo a chi
        // conosce la password, quindi non rivela niente a chi prova email a caso.
        User account = userRepository.findByEmail(auth.getName());
        if (account != null && account.getEmailVerifiedAt() == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "status", 403,
                    "code", "EMAIL_NOT_VERIFIED",
                    "message", "Conferma prima la tua email: apri il link che ti abbiamo inviato"));
        }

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

    /**
     * Registrazione: risponde sempre 202 «controlla la tua email», che l'email fosse già iscritta o no.
     * L'account si attiva aprendo il link ricevuto (vedi EmailVerificationService).
     * Solo l'handle scelto può dare 400/409: è pubblico, quindi non rivela niente, e si controlla
     * prima di guardare l'email perché la risposta non dipenda da quella.
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest dto, HttpServletRequest request) {
        loginProtection.checkAndRecordRegister(request.getRemoteAddr());

        String handle = accountService.handleForNewUser(dto.getHandle(), dto.getUsername());
        // la password si cifra sempre, così i tempi di risposta non dicono se l'email esisteva
        String encoded = passwordEncoder.encode(dto.getPassword());

        try {
            emailVerificationService.register(dto.getUsername().trim(), handle, dto.getEmail().trim(), encoded);
        } catch (DataIntegrityViolationException e) {
            // due registrazioni simultanee con la stessa email (o lo stesso handle): stessa risposta
            log.info("Registrazione concorrente ignorata: {}", e.getMostSpecificCause().getMessage());
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("ok", true));
    }

    @PostMapping("/logout")
    public Map<String, Object> logout() {
        return Map.of("ok", true);
    }
}

