package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.FollowStateDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.dtos.api.UserSummaryDto;
import io.github.flaxcoder.devnotes.models.Follow;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.FollowRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.utils.Handles;

/** Segui / smetti di seguire, liste di follower e seguiti, suggerimenti "Persone da seguire". */
@Service
public class FollowService {

    public static final int MAX_PAGE_SIZE = 50;
    public static final int MAX_SUGGESTIONS = 10;

    private final FollowRepository followRepository;
    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;

    public FollowService(FollowRepository followRepository,
                         UserRepository userRepository,
                         ArticleRepository articleRepository) {
        this.followRepository = followRepository;
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
    }

    /** Segue l'utente con questo handle. Seguirlo di nuovo non cambia nulla (idempotente). */
    @Transactional
    public FollowStateDto follow(String handle, Principal principal) {
        User me = currentUser(principal);
        User target = byHandle(handle);

        if (me.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Non puoi seguire te stesso");
        }

        if (!followRepository.existsByFollowerIdAndFollowedId(me.getId(), target.getId())) {
            followRepository.save(new Follow(me.getId(), target.getId()));
        }

        return new FollowStateDto(true, followRepository.countByFollowedId(target.getId()));
    }

    /** Smette di seguire. Se non lo seguivi già, non cambia nulla (idempotente). */
    @Transactional
    public FollowStateDto unfollow(String handle, Principal principal) {
        User me = currentUser(principal);
        User target = byHandle(handle);

        followRepository.unfollow(me.getId(), target.getId());

        return new FollowStateDto(false, followRepository.countByFollowedId(target.getId()));
    }

    public PageDto<UserSummaryDto> followers(String handle, int page, int size) {
        User user = byHandle(handle);
        return PageDto.of(followRepository.findFollowers(user.getId(), pageRequest(page, size)), FollowService::summary);
    }

    public PageDto<UserSummaryDto> following(String handle, int page, int size) {
        User user = byHandle(handle);
        return PageDto.of(followRepository.findFollowing(user.getId(), pageRequest(page, size)), FollowService::summary);
    }

    /**
     * "Persone da seguire": gli autori con più articoli pubblicati,
     * esclusi l'utente stesso e chi segue già. Per i visitatori, i più attivi in assoluto.
     */
    public List<UserSummaryDto> suggestions(Principal principal, int limit) {
        Long excludeId = -1L; // nessun utente ha id -1: per i visitatori non si esclude nessuno
        if (principal != null) {
            User me = userRepository.findByEmail(principal.getName());
            if (me != null) excludeId = me.getId();
        }

        int n = Math.min(Math.max(limit, 1), MAX_SUGGESTIONS);
        return articleRepository.findMostActiveAuthors(excludeId, PageRequest.of(0, n))
                .stream()
                .map(a -> new UserSummaryDto(a.getHandle(), a.getDisplayName(), a.getAvatarUrl(), a.getRoleTitle()))
                .toList();
    }

    public static UserSummaryDto summary(User u) {
        return new UserSummaryDto(u.getHandle(), u.getUsername(), u.getAvatarUrl(), u.getRoleTitle());
    }

    private static PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    private User byHandle(String handle) {
        return userRepository.findByHandle(Handles.normalize(handle))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utente non trovato"));
    }

    private User currentUser(Principal principal) {
        User me = principal == null ? null : userRepository.findByEmail(principal.getName());
        if (me == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return me;
    }
}
