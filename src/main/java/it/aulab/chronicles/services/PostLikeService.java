package it.aulab.chronicles.services;

import org.springframework.stereotype.Service;

import it.aulab.chronicles.models.Article;
import it.aulab.chronicles.models.PostLike;
import it.aulab.chronicles.models.User;
import it.aulab.chronicles.repositories.ArticleRepository;
import it.aulab.chronicles.repositories.PostLikeRepository;

import java.util.Optional;

@Service
public class PostLikeService {

    private final PostLikeRepository postLikeRepository;
    private final ArticleRepository articleRepository;

    public PostLikeService(PostLikeRepository postLikeRepository,
                           ArticleRepository articleRepository) {
        this.postLikeRepository = postLikeRepository;
        this.articleRepository = articleRepository;
    }

    public boolean toggleLike(Long articleId, User user) {

        Optional<PostLike> existing = postLikeRepository
                .findByUserIdAndArticleId(user.getId(), articleId);

        if (existing.isPresent()) {
            postLikeRepository.delete(existing.get());
            return false; // unliked
        }

        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new RuntimeException("Article not found"));

        PostLike like = new PostLike();
        like.setUser(user);
        like.setArticle(article);

        postLikeRepository.save(like);

        return true;
    }

    public int getLikesCount(Long articleId) {
        return postLikeRepository.countByArticleId(articleId);
    }
}
