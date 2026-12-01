package it.aulab.chronicles.controllers.api;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.dtos.api.LikeStateDto;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.services.PostLikeService;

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
