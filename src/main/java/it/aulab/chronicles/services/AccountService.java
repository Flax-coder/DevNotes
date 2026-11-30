package it.aulab.chronicles.services;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.dtos.api.UpdateMeRequest;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.CareerRequestRepository;
import it.aulab.chronicles.repositories.CommentRepository;
import it.aulab.chronicles.repositories.ImageRepository;
import it.aulab.chronicles.repositories.PostLikeRepository;
import it.aulab.chronicles.repositories.UserRepository;

/** Operazioni dell'utente sul proprio account: modifica profilo e cancellazione. */
@Service
public class AccountService {

    /** Esito della modifica del profilo: se è cambiata l'email il token attuale non vale più. */
    public record UpdateResult(boolean reloginRequired) {}

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final ImageRepository imageRepository;
    private final CareerRequestRepository careerRequestRepository;
    private final PasswordEncoder passwordEncoder;

    public AccountService(UserRepository userRepository,
                          ArticleRepository articleRepository,
                          CommentRepository commentRepository,
                          PostLikeRepository postLikeRepository,
                          ImageRepository imageRepository,
                          CareerRequestRepository careerRequestRepository,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.commentRepository = commentRepository;
        this.postLikeRepository = postLikeRepository;
        this.imageRepository = imageRepository;
        this.careerRequestRepository = careerRequestRepository;
        this.passwordEncoder = passwordEncoder;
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

        if (emailChanged && userRepository.existsByEmail(newEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email già registrata");
        }

        u.setUsername(dto.username.trim());
        u.setEmail(newEmail);
        u.setBio(dto.bio);
        u.setAvatarUrl(dto.avatarUrl);
        u.setRoleTitle(dto.roleTitle);
        u.setGithubUrl(dto.githubUrl);
        u.setLinkedinUrl(dto.linkedinUrl);
        u.setPortfolioUrl(dto.portfolioUrl);

        if (passwordChanged) {
            u.setPassword(passwordEncoder.encode(dto.password));
        }

        userRepository.save(u);

        // Il JWT identifica l'utente tramite email: dopo il cambio va rifatto il login.
        return new UpdateResult(emailChanged);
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
     * like e commenti (suoi e sui suoi articoli), immagini dei suoi articoli, articoli,
     * richieste di ruolo, infine l'utente (users_roles si svuota in automatico).
     * Usato anche dal pannello admin.
     *
     * Nota: i file delle immagini restano nel bucket MinIO; vengono tolte solo le righe del DB.
     */
    @Transactional
    public void deleteUserAndContent(User u) {
        Long id = u.getId();

        postLikeRepository.deleteAllInvolvingUser(id);
        commentRepository.deleteAllInvolvingUser(id);
        imageRepository.deleteAllOnArticlesOf(id);
        articleRepository.deleteAllByAuthor(id);
        careerRequestRepository.deleteAllByUserId(id);

        userRepository.delete(u);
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
