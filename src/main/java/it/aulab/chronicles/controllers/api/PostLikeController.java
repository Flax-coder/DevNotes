package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.services.PostLikeService;

@RestController
@RequestMapping("/api/articles")
public class PostLikeController {

    private final PostLikeService postLikeService;
    private final UserRepository userRepository;

    public PostLikeController(PostLikeService postLikeService, UserRepository userRepository) {
        this.postLikeService = postLikeService;
        this.userRepository = userRepository;
    }

    @PostMapping("/{articleId}/like")
    public ResponseEntity<?> toggleLike(@PathVariable Long articleId, Principal principal) {

        User user = userRepository.findByEmail(principal.getName());
            if (user == null) {
                throw new RuntimeException("User not found");
            }

        boolean liked = postLikeService.toggleLike(articleId, user);
        int likesCount = postLikeService.getLikesCount(articleId);

        return ResponseEntity.ok(Map.of(
                "liked", liked,
                "likesCount", likesCount
        ));
    }

    @GetMapping("/{articleId}/likes/count")
    public ResponseEntity<?> getLikesCount(@PathVariable Long articleId) {

        int likesCount = postLikeService.getLikesCount(articleId);

        return ResponseEntity.ok(Map.of(
                "likesCount", likesCount
        ));
    }
}
