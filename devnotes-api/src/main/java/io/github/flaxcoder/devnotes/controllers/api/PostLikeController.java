package io.github.flaxcoder.devnotes.controllers.api;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.LikeStateDto;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.PostLikeService;

@RestController
@RequestMapping("/api/articles/{articleId}")
public class PostLikeController {

    private final PostLikeService postLikeService;
    private final UserRepository userRepository;

    public PostLikeController(PostLikeService postLikeService, UserRepository userRepository) {
        this.postLikeService = postLikeService;
        this.userRepository = userRepository;
    }

    @PostMapping("/like")
    public LikeStateDto toggleLike(@PathVariable Long articleId, Principal principal) {

        User user = userRepository.findByEmail(principal.getName());
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        return postLikeService.toggleLike(articleId, user);
    }

    /** Pubblico: contatore dei like e, se loggato, se l'articolo ti piace già. */
    @GetMapping("/likes")
    public LikeStateDto getLikeState(@PathVariable Long articleId, Principal principal) {
        return postLikeService.getLikeState(articleId, principal);
    }
}
