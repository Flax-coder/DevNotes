package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.ReactionCountDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.ArticleReaction;
import io.github.flaxcoder.devnotes.models.ReactionType;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleReactionRepository;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.UserRepository;
import io.github.flaxcoder.devnotes.utils.SecurityUtils;

/**
 * Reazioni agli articoli. Aggiungere e togliere sono idempotenti: rifare la stessa richiesta
 * non cambia niente (utile con doppi clic o reti lente). Si reagisce solo ad articoli pubblicati.
 */
@Service
public class ReactionService {

    private final ArticleReactionRepository reactionRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;

    public ReactionService(ArticleReactionRepository reactionRepository,
                           ArticleRepository articleRepository,
                           UserRepository userRepository) {
        this.reactionRepository = reactionRepository;
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
    }

    /** Tutte le reazioni (anche a zero, nell'ordine dell'enum) con "l'hai data tu?" per l'utente loggato. */
    public List<ReactionCountDto> list(Long articleId, Principal principal) {
        articleRepository.findById(articleId)
                .filter(a -> SecurityUtils.canViewArticle(a, principal))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        User me = principal == null ? null : userRepository.findByEmail(principal.getName());
        return summary(articleId, me == null ? null : me.getId());
    }

    public List<ReactionCountDto> add(Long articleId, ReactionType type, User user) {
        Article article = publishedOr404(articleId);
        if (!reactionRepository.existsByUserIdAndArticleIdAndType(user.getId(), articleId, type)) {
            try {
                reactionRepository.save(new ArticleReaction(article, user, type));
            } catch (DataIntegrityViolationException alreadyThere) {
                // Due richieste uguali quasi insieme: l'altra l'ha già salvata, va bene così.
            }
        }
        return summary(articleId, user.getId());
    }

    public List<ReactionCountDto> remove(Long articleId, ReactionType type, User user) {
        publishedOr404(articleId);
        reactionRepository.deleteOne(user.getId(), articleId, type);
        return summary(articleId, user.getId());
    }

    private Article publishedOr404(Long articleId) {
        return articleRepository.findById(articleId)
                .filter(Article::isPublished)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private List<ReactionCountDto> summary(Long articleId, Long userId) {
        Map<ReactionType, Long> counts = new EnumMap<>(ReactionType.class);
        for (Object[] row : reactionRepository.countByType(articleId)) {
            counts.put((ReactionType) row[0], (Long) row[1]);
        }
        Set<ReactionType> mine = userId == null
                ? Set.of()
                : Set.copyOf(reactionRepository.findTypesByUser(userId, articleId));

        return Arrays.stream(ReactionType.values())
                .map(t -> new ReactionCountDto(t, counts.getOrDefault(t, 0L), mine.contains(t)))
                .toList();
    }
}
