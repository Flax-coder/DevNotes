package it.aulab.chronicles.services;

import java.security.Principal;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import it.aulab.chronicles.dtos.api.LikeStateDto;
import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.PostLike;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.PostLikeRepository;
import it.aulab.chronicles.utils.SecurityUtils;

@Service
public class PostLikeService {

    private final PostLikeRepository postLikeRepository;
    private final ArticleRepository articleRepository;

    public PostLikeService(PostLikeRepository postLikeRepository,
                           ArticleRepository articleRepository) {
        this.postLikeRepository = postLikeRepository;
        this.articleRepository = articleRepository;
    }

    /** Mette o toglie il like dell'utente; si può mettere like solo ad articoli pubblicati. */
    public LikeStateDto toggleLike(Long articleId, User user) {

        Article article = articleRepository.findById(articleId)
                .filter(a -> Boolean.TRUE.equals(a.getIsAccepted()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Optional<PostLike> existing = postLikeRepository
                .findByUserIdAndArticleId(user.getId(), articleId);

        boolean liked;
        if (existing.isPresent()) {
            postLikeRepository.delete(existing.get());
            liked = false;
        } else {
            PostLike like = new PostLike();
            like.setUser(user);
            like.setArticle(article);
            postLikeRepository.save(like);
            liked = true;
        }

        return new LikeStateDto(postLikeRepository.countByArticleId(articleId), liked);
    }

    /** Contatore + "ti piace?" per l'utente loggato (false per i visitatori). */
    public LikeStateDto getLikeState(Long articleId, Principal principal) {

        articleRepository.findById(articleId)
                .filter(a -> SecurityUtils.canViewArticle(a, principal))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        long count = postLikeRepository.countByArticleId(articleId);
        boolean liked = principal != null
                && postLikeRepository.existsByUserEmailIgnoreCaseAndArticleId(principal.getName(), articleId);

        return new LikeStateDto(count, liked);
    }
}
