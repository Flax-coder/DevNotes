package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
import io.github.flaxcoder.devnotes.utils.TimedCache;

/** Segui / smetti di seguire, liste di follower e seguiti, suggerimenti "Persone da seguire". */
@Service
public class FollowService {

    public static final int MAX_PAGE_SIZE = 50;
    public static final int MAX_SUGGESTIONS = 10;

    private final FollowRepository followRepository;
    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;

    /** Quanti autori più attivi si tengono in memoria per i suggerimenti. */
    static final int ACTIVE_AUTHORS = 100;
    /** Ogni quanto si ricalcolano: la classifica conta tutte le note e cambia lentamente. */
    static final Duration ACTIVE_AUTHORS_TTL = Duration.ofMinutes(10);

    /** I 100 autori con più note pubblicate (classifica di tutti, senza esclusioni). */
    private final TimedCache<List<UserSummaryDto>> activeAuthors;

    public FollowService(FollowRepository followRepository,
                         UserRepository userRepository,
                         ArticleRepository articleRepository) {
        this.followRepository = followRepository;
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.activeAuthors = new TimedCache<>(ACTIVE_AUTHORS_TTL,
                () -> mostActiveAuthors(-1L, ACTIVE_AUTHORS)); // nessun utente ha id -1: non esclude nessuno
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
     *
     * La classifica viene dalla memoria (ricalcolata ogni 10 minuti): compare in ogni pagina,
     * e contarla ogni volta costava 0,1 secondi con 200.000 note. Da lì si tolgono te e chi segui.
     * Solo se segui già quasi tutti i primi 100 si chiede la classifica completa al database.
     */
    public List<UserSummaryDto> suggestions(Principal principal, int limit) {
        int n = Math.min(Math.max(limit, 1), MAX_SUGGESTIONS);
        User me = principal == null ? null : userRepository.findByEmail(principal.getName());
        List<UserSummaryDto> top = activeAuthors.get();
        if (me == null) return top.subList(0, Math.min(n, top.size()));

        Set<String> excluded = new HashSet<>(followRepository.findFollowedHandles(me.getId()));
        excluded.add(me.getHandle());
        List<UserSummaryDto> result = top.stream().filter(a -> !excluded.contains(a.handle())).limit(n).toList();
        if (result.size() < n && top.size() >= ACTIVE_AUTHORS) {
            result = mostActiveAuthors(me.getId(), n);
        }
        return result;
    }

    /** Classifica degli autori dal database, escludendo un utente e chi segue (-1 = nessuno). */
    private List<UserSummaryDto> mostActiveAuthors(Long excludeId, int n) {
        return articleRepository.findMostActiveAuthors(excludeId, PageRequest.of(0, n))
                .stream()
                .map(a -> new UserSummaryDto(a.getHandle(), a.getDisplayName(), a.getAvatarUrl(), a.getRoleTitle()))
                .toList();
    }

    /** Il prossimo suggestions() ricalcola la classifica (per i test). */
    void forgetCachedAuthors() {
        activeAuthors.invalidate();
    }

    /** Quante persone mostra la ricerca, al massimo. */
    public static final int MAX_PEOPLE = 10;

    /**
     * Ricerca persone per handle o nome (almeno 2 caratteri), per la sezione "Persone" dei risultati.
     * Una "@" iniziale si ignora: chi cerca "@giulia" intende l'handle.
     */
    public List<UserSummaryDto> searchPeople(String q, int limit) {
        String text = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (text.startsWith("@")) text = text.substring(1).trim();
        if (text.length() < 2) return List.of();
        if (text.length() > 50) text = text.substring(0, 50);

        // ! % _ sono speciali in LIKE: con '!' davanti valgono come caratteri normali ("bot_0" cerca proprio "_").
        String likeText = text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        int n = Math.min(Math.max(limit, 1), MAX_PEOPLE);
        return userRepository.searchPeople(likeText, text, PageRequest.of(0, n))
                .stream()
                .map(FollowService::summary)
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
