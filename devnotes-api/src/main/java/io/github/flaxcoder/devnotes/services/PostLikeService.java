package io.github.flaxcoder.devnotes.services;

import java.security.Principal;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import io.github.flaxcoder.devnotes.dtos.api.LikeStateDto;
import io.github.flaxcoder.devnotes.models.Article;
import io.github.flaxcoder.devnotes.models.PostLike;
import io.github.flaxcoder.devnotes.models.User;
import io.github.flaxcoder.devnotes.repositories.ArticleRepository;
import io.github.flaxcoder.devnotes.repositories.PostLikeRepository;
import io.github.flaxcoder.devnotes.utils.SecurityUtils;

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
                .filter(Article::isPublished)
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
