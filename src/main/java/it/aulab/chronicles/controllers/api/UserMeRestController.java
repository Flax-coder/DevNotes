package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.dtos.api.UpdateMeRequest;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.CommentRepository;
import it.aulab.chronicles.repositories.PostLikeRepository;
import it.aulab.chronicles.repositories.UserRepository;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users/me")
public class UserMeRestController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ArticleRepository articleRepository;
    private final PostLikeRepository postLikeRepository;
    private final CommentRepository commentRepository;

    public UserMeRestController(UserRepository userRepository, PasswordEncoder passwordEncoder, ArticleRepository articleRepository, PostLikeRepository postLikeRepository, CommentRepository commentRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.articleRepository = articleRepository;
        this.postLikeRepository = postLikeRepository;
        this.commentRepository = commentRepository;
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
        res.put("email", u.getEmail());
        res.put("roles", roles);
        res.put("bio", u.getBio());
        res.put("avatarUrl", u.getAvatarUrl());
        res.put("roleTitle", u.getRoleTitle());
        res.put("githubUrl", u.getGithubUrl());
        res.put("linkedinUrl", u.getLinkedinUrl());
        res.put("portfolioUrl", u.getPortfolioUrl());
        res.put("articlesCount", articleRepository.countByUserId(u.getId()));
        res.put("likesReceivedCount", postLikeRepository.countByArticleUserId(u.getId()));
        res.put("commentsReceivedCount", commentRepository.countByArticleUserId(u.getId()));

        return ResponseEntity.ok(res);
    }

    @PutMapping
    public ResponseEntity<?> update(@Valid @RequestBody UpdateMeRequest dto, Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        User u = userRepository.findByEmail(principal.getName());
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        if (!u.getEmail().equalsIgnoreCase(dto.email) && userRepository.existsByEmail(dto.email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "Email già registrata"));
        }

        u.setUsername(dto.username);
        u.setEmail(dto.email);
        u.setBio(dto.bio);
        u.setAvatarUrl(dto.avatarUrl);
        u.setRoleTitle(dto.roleTitle);
        u.setGithubUrl(dto.githubUrl);
        u.setLinkedinUrl(dto.linkedinUrl);
        u.setPortfolioUrl(dto.portfolioUrl);

        if (dto.password != null && !dto.password.isBlank()) {
            u.setPassword(passwordEncoder.encode(dto.password));
        }

        userRepository.save(u);

        return ResponseEntity.ok(Map.of("ok", true));
    }

    @DeleteMapping
    public ResponseEntity<?> delete(Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();

        User u = userRepository.findByEmail(principal.getName());
        if (u == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

        userRepository.delete(u);
        return ResponseEntity.noContent().build();
    }
}
