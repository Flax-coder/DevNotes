package io.github.flaxcoder.devnotes.repositories;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.flaxcoder.devnotes.models.EmailToken;

public interface EmailTokenRepository extends JpaRepository<EmailToken, Long> {

    Optional<EmailToken> findByTokenHash(String tokenHash);

    /** Quanti link sono stati inviati all'utente dopo un certo istante (limite di invii). */
    @Query("select count(t) from EmailToken t where t.user.id = :userId and t.createdAt > :since")
    long countRecent(@Param("userId") Long userId, @Param("since") Instant since);

    /** Annulla tutti i link dell'utente (dopo una conferma riuscita). */
    @Modifying
    @Query("delete from EmailToken t where t.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);

    /** Pulizia: i link scaduti non servono più a niente. */
    @Modifying
    @Query("delete from EmailToken t where t.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
