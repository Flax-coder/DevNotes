package io.github.flaxcoder.devnotes.repositories;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.Follow;
import io.github.flaxcoder.devnotes.models.User;

public interface FollowRepository extends JpaRepository<Follow, Follow.Key> {

    boolean existsByFollowerIdAndFollowedId(Long followerId, Long followedId);

    @Modifying
    @Query("delete from Follow f where f.followerId = :followerId and f.followedId = :followedId")
    int unfollow(@Param("followerId") Long followerId, @Param("followedId") Long followedId);

    /** Quanti seguono l'utente (follower). */
    long countByFollowedId(Long userId);

    /** Quanti utenti segue (seguiti). */
    long countByFollowerId(Long userId);

    /** Chi segue l'utente, dal follow più recente. */
    @Query(value = """
            select u from Follow f join User u on u.id = f.followerId
            where f.followedId = :userId
            order by f.createdAt desc, u.id desc
            """,
           countQuery = "select count(f) from Follow f where f.followedId = :userId")
    Page<User> findFollowers(@Param("userId") Long userId, Pageable pageable);

    /** Chi è seguito dall'utente, dal follow più recente. */
    @Query(value = """
            select u from Follow f join User u on u.id = f.followedId
            where f.followerId = :userId
            order by f.createdAt desc, u.id desc
            """,
           countQuery = "select count(f) from Follow f where f.followerId = :userId")
    Page<User> findFollowing(@Param("userId") Long userId, Pageable pageable);

    /** Handle delle persone seguite da un utente (per togliere dai suggerimenti chi segui già). */
    @Query("select u.handle from Follow f, User u where u.id = f.followedId and f.followerId = :userId")
    List<String> findFollowedHandles(@Param("userId") Long userId);
}
