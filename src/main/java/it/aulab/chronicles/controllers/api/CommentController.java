package it.aulab.chronicles.controllers.api;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import it.aulab.chronicles.models.Comment;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.services.CommentService;

@RestController
@RequestMapping("/api")
public class CommentController {

    private final CommentService commentService;
    private final UserRepository userRepository;

    public CommentController(CommentService commentService, UserRepository userRepository) {
        this.commentService = commentService;
        this.userRepository = userRepository;
    }

    @GetMapping("/articles/{articleId}/comments")
    public ResponseEntity<List<Comment>> getComments(@PathVariable Long articleId) {
        return ResponseEntity.ok(commentService.getCommentsByArticle(articleId));
    }

    @PostMapping("/articles/{articleId}/comments")
    public ResponseEntity<Comment> createComment(
            @PathVariable Long articleId,
            @RequestBody Comment request,
            Principal principal
    ) {
        User user = userRepository.findByEmail(principal.getName());
        if (user == null) {
            throw new RuntimeException("User not found");
        }

        Comment comment = commentService.createComment(articleId, request.getBody(), user);

        return ResponseEntity.ok(comment);
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<?> deleteComment(
            @PathVariable Long commentId,
            Principal principal
    ) {
        User user = userRepository.findByEmail(principal.getName());
        if (user == null) {
            throw new RuntimeException("User not found");
        }

        commentService.deleteComment(commentId, user);

        return ResponseEntity.ok().build();
    }
}
