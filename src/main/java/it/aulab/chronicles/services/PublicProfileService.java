package it.aulab.chronicles.services;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.dtos.api.PublicProfileDto;
import it.aulab.chronicles.models.ArticleStatus;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.FollowRepository;
import it.aulab.chronicles.repositories.PostLikeRepository;
import it.aulab.chronicles.repositories.UserRepository;
import it.aulab.chronicles.utils.Handles;

@Service
public class PublicProfileService {

    private final UserRepository userRepository;
    private final ArticleRepository articleRepository;
    private final PostLikeRepository postLikeRepository;
    private final FollowRepository followRepository;
    private final ArticleService articleService;

    public PublicProfileService(UserRepository userRepository,
                                ArticleRepository articleRepository,
                                PostLikeRepository postLikeRepository,
                                FollowRepository followRepository,
                                ArticleService articleService) {
        this.userRepository = userRepository;
        this.articleRepository = articleRepository;
        this.postLikeRepository = postLikeRepository;
        this.followRepository = followRepository;
        this.articleService = articleService;
    }

    public PublicProfileDto getByHandle(String handle, Principal principal) {
        User u = userRepository.findByHandle(Handles.normalize(handle))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utente non trovato"));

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
                postLikeRepository.countByArticleUserId(u.getId()),
                followRepository.countByFollowedId(u.getId()),
                followRepository.countByFollowerId(u.getId()),
                followedByMe(u, principal),
                // Solo articoli pubblicati: quelli nascosti dai moderatori non compaiono.
                articleService.readPublishedByAuthor(u.getId())
        );
    }

    /** true/false se un utente loggato guarda il profilo di un altro; null altrimenti. */
    private Boolean followedByMe(User profileOwner, Principal principal) {
        if (principal == null) return null;
        User me = userRepository.findByEmail(principal.getName());
        if (me == null || me.getId().equals(profileOwner.getId())) return null;
        return followRepository.existsByFollowerIdAndFollowedId(me.getId(), profileOwner.getId());
    }
}
