package io.github.flaxcoder.devnotes.controllers.api;

import io.github.flaxcoder.devnotes.services.ContentLimits;
import java.security.Principal;
import java.util.List;

import org.springframework.web.bind.annotation.*;

import io.github.flaxcoder.devnotes.dtos.api.FollowStateDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.dtos.api.UserSummaryDto;
import io.github.flaxcoder.devnotes.services.FollowService;

/**
 * Follow tra utenti.
 * Pubblici: liste follower/seguiti e suggerimenti. Con login: segui / smetti di seguire.
 */
@RestController
@RequestMapping("/api/users")
public class FollowRestController {

    private final ContentLimits contentLimits;
    private final FollowService followService;

    public FollowRestController(FollowService followService, ContentLimits contentLimits) {
        this.contentLimits = contentLimits;
        this.followService = followService;
    }

    @PostMapping("/{handle}/follow")
    public FollowStateDto follow(@PathVariable String handle, Principal principal) {
        contentLimits.check(principal, ContentLimits.Action.FOLLOW);
        return followService.follow(handle, principal);
    }

    @DeleteMapping("/{handle}/follow")
    public FollowStateDto unfollow(@PathVariable String handle, Principal principal) {
        contentLimits.check(principal, ContentLimits.Action.FOLLOW);
        return followService.unfollow(handle, principal);
    }

    @GetMapping("/{handle}/followers")
    public PageDto<UserSummaryDto> followers(
            @PathVariable String handle,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return followService.followers(handle, page, size);
    }

    @GetMapping("/{handle}/following")
    public PageDto<UserSummaryDto> following(
            @PathVariable String handle,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return followService.following(handle, page, size);
    }

    /**
     * "Persone da seguire". Percorso letterale: Spring lo preferisce a /{handle},
     * e "suggestions" è tra gli handle riservati.
     */
    /** Ricerca persone per handle o nome (/api/users/search?q=giu): "search" è tra gli handle riservati. */
    @GetMapping("/search")
    public List<UserSummaryDto> search(@RequestParam("q") String q,
                                       @RequestParam(defaultValue = "5") int limit) {
        return followService.searchPeople(q, limit);
    }

    @GetMapping("/suggestions")
    public List<UserSummaryDto> suggestions(
            @RequestParam(defaultValue = "5") int limit,
            Principal principal) {
        return followService.suggestions(principal, limit);
    }
}
