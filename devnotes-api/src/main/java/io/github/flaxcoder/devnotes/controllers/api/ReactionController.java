package io.github.flaxcoder.devnotes.controllers.api;

import io.github.flaxcoder.devnotes.services.ContentLimits;
import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ReactionCountDto;
import io.github.flaxcoder.devnotes.models.ReactionType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.services.ReactionService;

/**
 * Reazioni a un articolo. GET è pubblico; PUT (aggiungi) e DELETE (togli) richiedono il login
 * e rispondono con il riepilogo aggiornato. Un tipo sconosciuto nel percorso dà 400.
 */
@RestController
@RequestMapping("/api/articles/{articleId}/reactions")
public class ReactionController {

    private final ContentLimits contentLimits;
    private final ReactionService reactionService;
    private final UserRepository userRepository;

    public ReactionController(ReactionService reactionService, UserRepository userRepository, ContentLimits contentLimits) {
        this.contentLimits = contentLimits;
        this.reactionService = reactionService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public List<ReactionCountDto> list(@PathVariable Long articleId, Principal principal) {
        return reactionService.list(articleId, principal);
    }

    @PutMapping("/{type}")
    public List<ReactionCountDto> add(@PathVariable Long articleId, @PathVariable ReactionType type, Principal principal) {
        User user = currentUser(principal);
        contentLimits.check(principal, ContentLimits.Action.REACTION);
        return reactionService.add(articleId, type, user);
    }

    @DeleteMapping("/{type}")
    public List<ReactionCountDto> remove(@PathVariable Long articleId, @PathVariable ReactionType type, Principal principal) {
        User user = currentUser(principal);
        contentLimits.check(principal, ContentLimits.Action.REACTION);
        return reactionService.remove(articleId, type, user);
    }

    private User currentUser(Principal principal) {
        User user = principal == null ? null : userRepository.findByEmail(principal.getName());
        if (user == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }
}
