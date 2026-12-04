package io.github.flaxcoder.devnotes.controllers.api;

import io.github.flaxcoder.devnotes.services.ContentLimits;
import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.CommentApiDto;
import io.github.flaxcoder.devnotes.dtos.api.CreateCommentRequest;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.CommentService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class CommentController {

    private final ContentLimits contentLimits;
    private final CommentService commentService;
    private final UserRepository userRepository;

    public CommentController(CommentService commentService, UserRepository userRepository, ContentLimits contentLimits) {
        this.contentLimits = contentLimits;
        this.commentService = commentService;
        this.userRepository = userRepository;
    }

    /** Pubblico: i visitatori possono leggere i commenti degli articoli pubblicati. */
    @GetMapping("/articles/{articleId}/comments")
    public List<CommentApiDto> getComments(@PathVariable Long articleId, Principal principal) {
        return commentService.getCommentsByArticle(articleId, principal);
    }

    @PostMapping("/articles/{articleId}/comments")
    public ResponseEntity<CommentApiDto> createComment(
            @PathVariable Long articleId,
            @Valid @RequestBody CreateCommentRequest request,
            Principal principal
    ) {
        User user = userRepository.findByEmail(principal.getName());
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        contentLimits.check(principal, ContentLimits.Action.COMMENT);

        CommentApiDto created = commentService.createComment(articleId, request.body(), user);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(@PathVariable Long commentId, Principal principal) {
        commentService.deleteComment(commentId, principal);
        return ResponseEntity.noContent().build();
    }
}
