package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.EnumMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ArticleApiDto;
import io.github.flaxcoder.devnotes.dtos.api.PageDto;
import io.github.flaxcoder.devnotes.dtos.api.PublicProfileDto;
import io.github.flaxcoder.devnotes.models.ArticleStatus;
import io.github.flaxcoder.devnotes.models.NoteType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.FollowRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.utils.Handles;

@Service
public class PublicProfileService {

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final ArticleReactionRepository reactionRepository;
    private final FollowRepository followRepository;
    private final ArticleService articleService;
    private final TagService tagService;

    public PublicProfileService(UserRepository userRepository,
                                ArticleRepository articleRepository,
                                ArticleReactionRepository reactionRepository,
                                FollowRepository followRepository,
                                ArticleService articleService,
                                TagService tagService) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.reactionRepository = reactionRepository;
        this.followRepository = followRepository;
        this.articleService = articleService;
        this.tagService = tagService;
    }

    public PublicProfileDto getByHandle(String handle, Principal principal) {
        User u = findUser(handle);

        return new PublicProfileDto(
                u.getHandle(),
                u.getUsername(),
                u.getAvatarUrl(),
                u.getBio(),
                u.getRoleTitle(),
                u.getGithubUrl(),
                u.getLinkedinUrl(),
                u.getPortfolioUrl(),
                u.getCreatedAt() != null ? u.getCreatedAt().toLocalDate() : null,
                articleRepository.countByUserIdAndStatus(u.getId(), ArticleStatus.PUBLISHED),
                noteTypeCounts(u.getId()),
                reactionRepository.countByArticleUserId(u.getId()),
                followRepository.countByFollowedId(u.getId()),
                followRepository.countByFollowerId(u.getId()),
                followedByMe(u, principal),
                tagService.topByAuthor(u.getId())
        );
    }

    /**
     * Note pubblicate di un utente, una pagina alla volta (quelle nascoste dai moderatori non compaiono).
     * Prima arrivavano tutte insieme al profilo: con centinaia di note la pagina diventava lentissima.
     */
    public PageDto<ArticleApiDto> articles(String handle, NoteType noteType, int page, int size) {
        return articleService.readPublishedByAuthorPage(findUser(handle).getId(), noteType, page, size);
    }

    private User findUser(String handle) {
        return userRepository.findByHandle(Handles.normalize(handle))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utente non trovato"));
    }

    private Map<NoteType, Long> noteTypeCounts(Long userId) {
        Map<NoteType, Long> counts = new EnumMap<>(NoteType.class);
        for (Object[] row : articleRepository.countPublishedByNoteType(userId)) {
            counts.put((NoteType) row[0], (Long) row[1]);
        }
        return counts;
    }

    /** true/false se un utente loggato guarda il profilo di un altro; null altrimenti. */
    private Boolean followedByMe(User profileOwner, Principal principal) {
        if (principal == null) return null;
        User me = userRepository.findByEmail(principal.getName());
        if (me == null || me.getId().equals(profileOwner.getId())) return null;
        return followRepository.existsByFollowerIdAndFollowedId(me.getId(), profileOwner.getId());
    }
}
