package io.github.flaxcoder.devnotes.controllers.api;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import io.github.flaxcoder.devnotes.dtos.api.DeleteMeRequest;
import io.github.flaxcoder.devnotes.dtos.api.UpdateMeRequest;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.CommentRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.AccountService;
import io.github.flaxcoder.devnotes.services.AvatarService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users/me")
public class UserMeRestController {

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final ArticleReactionRepository reactionRepository;
    private final CommentRepository commentRepository;
    private final AccountService accountService;
    private final AvatarService avatarService;

    public UserMeRestController(UserRepository userRepository,
                                ArticleRepository articleRepository,
                                ArticleReactionRepository reactionRepository,
                                CommentRepository commentRepository,
                                AccountService accountService,
                                AvatarService avatarService) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.reactionRepository = reactionRepository;
        this.commentRepository = commentRepository;
        this.accountService = accountService;
        this.avatarService = avatarService;
    }

    @GetMapping
    public ResponseEntity<?> me(Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        User u = userRepository.findByEmail(principal.getName());
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

        List<String> roles = u.getRoles().stream().map(r -> r.getName()).toList();

        Map<String, Object> res = new HashMap<>();

        res.put("id", u.getId());
        res.put("username", u.getUsername());
        res.put("handle", u.getHandle());
        res.put("email", u.getEmail());
        res.put("roles", roles);
        res.put("bio", u.getBio());
        res.put("avatarUrl", u.getAvatarUrl());
        res.put("roleTitle", u.getRoleTitle());
        res.put("githubUrl", u.getGithubUrl());
        res.put("linkedinUrl", u.getLinkedinUrl());
        res.put("portfolioUrl", u.getPortfolioUrl());
        res.put("articlesCount", articleRepository.countByUserId(u.getId()));
        res.put("reactionsReceivedCount", reactionRepository.countByArticleUserId(u.getId()));
        res.put("commentsReceivedCount", commentRepository.countByArticleUserId(u.getId()));

        return ResponseEntity.ok(res);
    }

    /**
     * Aggiorna il profilo. Per cambiare email o password serve {@code currentPassword}.
     * Se l'email cambia risponde {@code emailChangePending: true}: la nuova email vale solo dopo
     * aver aperto il link inviato a quell'indirizzo; fino ad allora resta quella vecchia.
     */
    @PutMapping
    public Map<String, Object> update(@Valid @RequestBody UpdateMeRequest dto, Principal principal) {
        AccountService.UpdateResult result = accountService.updateMe(principal.getName(), dto);
        return Map.of("ok", true, "emailChangePending", result.emailChangePending());
    }

    /** Elimina il proprio account e i contenuti collegati; richiede la password attuale. */
    @DeleteMapping
    public ResponseEntity<Void> delete(@Valid @RequestBody DeleteMeRequest dto, Principal principal) {
        accountService.deleteMe(principal.getName(), dto.currentPassword());
        return ResponseEntity.noContent().build();
    }

    /** Carica o sostituisce la foto profilo (JPEG, PNG o WebP, max 2 MB). */
    @PostMapping(path = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> uploadAvatar(@RequestParam("file") MultipartFile file, Principal principal) {
        return Map.of("avatarUrl", avatarService.upload(principal.getName(), file));
    }

    /** Rimuove la foto profilo. */
    @DeleteMapping("/avatar")
    public ResponseEntity<Void> deleteAvatar(Principal principal) {
        avatarService.remove(principal.getName());
        return ResponseEntity.noContent().build();
    }
}
