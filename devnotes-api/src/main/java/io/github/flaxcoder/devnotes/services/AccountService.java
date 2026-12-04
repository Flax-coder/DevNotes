package io.github.flaxcoder.devnotes.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.UpdateMeRequest;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CareerRequestRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.ImageRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.PasswordResetTokenRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.utils.Handles;

/** Operazioni dell'utente sul proprio account: modifica profilo e cancellazione. */
@Service
public class AccountService {

    /**
     * Esito della modifica del profilo: emailChangePending = è partito il link di conferma alla nuova email;
     * sessionsRevoked = password cambiata, le altre sessioni non valgono più (serve un token nuovo).
     */
    public record UpdateResult(boolean emailChangePending, boolean sessionsRevoked) {}

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final CommentRepository commentRepository;
    private final ArticleReactionRepository reactionRepository;
    private final ImageRepository imageRepository;
    private final CareerRequestRepository careerRequestRepository;
    private final PasswordEncoder passwordEncoder;
    private final StoredFiles storedFiles;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final EmailVerificationService emailVerificationService;

    public AccountService(UserRepository userRepository,
                          ArticleRepository articleRepository,
                          CommentRepository commentRepository,
                          ArticleReactionRepository reactionRepository,
                          ImageRepository imageRepository,
                          CareerRequestRepository careerRequestRepository,
                          PasswordEncoder passwordEncoder,
                          StoredFiles storedFiles,
                          PasswordResetTokenRepository resetTokenRepository,
                          EmailVerificationService emailVerificationService) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.commentRepository = commentRepository;
        this.reactionRepository = reactionRepository;
        this.imageRepository = imageRepository;
        this.careerRequestRepository = careerRequestRepository;
        this.passwordEncoder = passwordEncoder;
        this.storedFiles = storedFiles;
        this.resetTokenRepository = resetTokenRepository;
        this.emailVerificationService = emailVerificationService;
    }

    @Transactional
    public UpdateResult updateMe(String currentEmail, UpdateMeRequest dto) {

        User u = findUser(currentEmail);

        String newEmail = dto.email.trim();
        boolean emailChanged = !u.getEmail().equalsIgnoreCase(newEmail);
        boolean passwordChanged = dto.password != null && !dto.password.isBlank();

        // Email e password sono le credenziali: per cambiarle serve quella attuale.
        if (emailChanged || passwordChanged) {
            requireCurrentPassword(u, dto.currentPassword);
        }

        // Handle: null = non modificarlo. I vecchi link /u/vecchio_handle smettono di funzionare.
        if (dto.handle != null) {
            String newHandle = Handles.normalize(dto.handle);
            if (!newHandle.equals(u.getHandle())) {
                u.setHandle(requireAvailableHandle(newHandle));
            }
        }

        u.setUsername(dto.username.trim());
        u.setBio(dto.bio);
        u.setRoleTitle(dto.roleTitle);
        u.setGithubUrl(dto.githubUrl);
        u.setLinkedinUrl(dto.linkedinUrl);
        u.setPortfolioUrl(dto.portfolioUrl);

        if (passwordChanged) {
            u.setPassword(passwordEncoder.encode(dto.password));
            // eventuali link di recupero ancora aperti non devono più funzionare
            resetTokenRepository.deleteAllByUserId(u.getId());
            // e chi era entrato con la vecchia password viene buttato fuori da ogni dispositivo
            SessionService.revokeAll(u);
        }

        userRepository.save(u);

        // La nuova email vale solo dopo il link inviato a quell'indirizzo (e al vecchio arriva un avviso).
        // Se è già di un altro account non parte niente, ma la risposta è la stessa.
        if (emailChanged) emailVerificationService.requestEmailChange(u, newEmail);
        return new UpdateResult(emailChanged, passwordChanged);
    }

    /** "Esci da tutti i dispositivi". */
    @Transactional
    public void revokeAllSessions(String currentEmail) {
        User u = findUser(currentEmail);
        SessionService.revokeAll(u);
        userRepository.save(u);
    }

    @Transactional
    public void deleteMe(String currentEmail, String currentPassword) {

        User u = findUser(currentEmail);
        requireCurrentPassword(u, currentPassword);

        boolean isAdmin = u.getRoles().stream()
                .anyMatch(r -> "ROLE_ADMIN".equals(r.getName()));

        if (isAdmin && userRepository.countByRoles_Name("ROLE_ADMIN") <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Sei l'ultimo admin: assegna il ruolo ADMIN a un altro utente prima di eliminare l'account");
        }

        deleteUserAndContent(u);
    }

    /**
     * Elimina l'utente e tutto ciò che lo riguarda, nell'ordine imposto dalle chiavi esterne:
     * reazioni e commenti (suoi e sui suoi articoli), immagini dei suoi articoli, articoli,
     * richieste di ruolo, infine l'utente (users_roles e follows si svuotano in automatico).
     * Usato anche dal pannello admin.
     *
     * La cancellazione è definitiva: anche i file (immagini delle note e foto profilo) vengono
     * tolti dal bucket, appena il database conferma.
     */
    @Transactional
    public void deleteUserAndContent(User u) {
        Long id = u.getId();

        List<String> files = new ArrayList<>(imageRepository.findPathsOnArticlesOf(id));
        if (u.getAvatarUrl() != null) files.add(u.getAvatarUrl());

        reactionRepository.deleteAllInvolvingUser(id);
        commentRepository.deleteAllInvolvingUser(id);
        imageRepository.deleteAllOnArticlesOf(id);
        articleRepository.deleteAllByAuthor(id);
        careerRequestRepository.deleteAllByUserId(id);

        userRepository.delete(u);

        storedFiles.deleteAfterCommit(files);
    }

    /**
     * Handle per un nuovo utente: quello richiesto (se valido e libero) oppure,
     * se non indicato, uno generato dal nome ("Mario Rossi" -> mario_rossi, mario_rossi2, ...).
     */
    public String handleForNewUser(String requestedHandle, String displayName) {
        if (requestedHandle != null && !requestedHandle.isBlank()) {
            return requireAvailableHandle(Handles.normalize(requestedHandle));
        }

        String base = Handles.suggestFrom(displayName);
        String candidate = base;
        for (int n = 2; userRepository.existsByHandle(candidate); n++) {
            String suffix = String.valueOf(n);
            candidate = base.substring(0, Math.min(base.length(), 30 - suffix.length())) + suffix;
        }
        return candidate;
    }

    /** Controlla formato, parole riservate e unicità; restituisce l'handle normalizzato. */
    private String requireAvailableHandle(String handle) {
        if (!Handles.isValid(handle)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Handles.RULES_MESSAGE);
        }
        if (Handles.isReserved(handle) || userRepository.existsByHandle(handle)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Handle già in uso, scegline un altro");
        }
        return handle;
    }

    private User findUser(String email) {
        User u = userRepository.findByEmail(email);
        if (u == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return u;
    }

    private void requireCurrentPassword(User u, String currentPassword) {
        if (currentPassword == null || currentPassword.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Per cambiare email o password inserisci la password attuale");
        }
        if (!passwordEncoder.matches(currentPassword, u.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password attuale non corretta");
        }
    }
}
