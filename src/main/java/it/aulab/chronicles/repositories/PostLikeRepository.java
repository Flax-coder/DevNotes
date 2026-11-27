package it.aulab.chronicles.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import it.aulab.chronicles.models.PostLike;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    long countByArticleUserId(Long userId);

    Optional<PostLike> findByUserIdAndArticleId(Long userId, Long articleId);

    int countByArticleId(Long articleId);

}
