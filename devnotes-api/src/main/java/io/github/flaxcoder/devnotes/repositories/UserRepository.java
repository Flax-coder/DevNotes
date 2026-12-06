package io.github.flaxcoder.devnotes.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.User;

public interface UserRepository extends JpaRepository<User, Long> {
    User findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    long countByRoles_Name(String name);

    /** Gli handle sono salvati in minuscolo: cercarli già normalizzati (Handles.normalize). */
    Optional<User> findByHandle(String handle);
    boolean existsByHandle(String handle);

    /** Foto profilo in uso (pulizia dei file orfani). */
    /**
     * Ricerca persone: handle o nome che iniziano con il testo, oppure una parola del nome
     * ("rossi" trova "Giulia Rossi"). Solo account confermati; prima chi ha esattamente quell'handle.
     * likeText va già protetto con '!' davanti a ! % _ (vedi FollowService.searchPeople).
     */
    @Query("""
        select u from User u
        where u.emailVerifiedAt is not null and (
              u.handle like concat(:likeText, '%') escape '!'
           or u.username like concat(:likeText, '%') escape '!'
           or u.username like concat('% ', :likeText, '%') escape '!')
        order by case when u.handle = :exact then 0 else 1 end, u.handle
        """)
    List<User> searchPeople(@Param("likeText") String likeText, @Param("exact") String exact, Pageable pageable);

    @Query("select u.avatarUrl from User u where u.avatarUrl is not null")
    List<String> findAllAvatarUrls();

    /** Account mai confermati, creati da più di {@code hours} ore (ora del database, come created_at). */
    @Query(value = "SELECT id FROM users WHERE email_verified_at IS NULL"
            + " AND created_at < NOW() - INTERVAL :hours HOUR", nativeQuery = true)
    java.util.List<Long> findUnverifiedIdsOlderThan(@org.springframework.data.repository.query.Param("hours") int hours);
}
